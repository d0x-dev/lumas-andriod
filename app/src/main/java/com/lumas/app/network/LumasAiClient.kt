package com.lumas.app.network

import com.lumas.app.data.ChatMessage
import com.lumas.app.data.ChatRole
import com.lumas.app.data.ProviderProtocol
import com.lumas.app.data.ProviderRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

class LumasAiClient {
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun testProvider(provider: ProviderRecord): Result<String> {
        val modelsRes = fetchModels(provider)
        return modelsRes.map { list ->
            "Connected to ${provider.name} · ${list.size} models available"
        }
    }

    suspend fun fetchModels(provider: ProviderRecord): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val base = provider.baseUrl.trimEnd('/')
            when (provider.protocol) {
                ProviderProtocol.OPENAI -> {
                    val reqBuilder = Request.Builder()
                        .url("$base/models")
                        .get()
                    if (provider.apiKey.isNotBlank()) {
                        reqBuilder.header("Authorization", "Bearer ${provider.apiKey.trim()}")
                    }
                    client.newCall(reqBuilder.build()).execute().use { resp ->
                        val bodyStr = resp.body?.string().orEmpty()
                        if (!resp.isSuccessful) {
                            throw IllegalStateException("HTTP ${resp.code}: ${extractErrorMessage(bodyStr)}")
                        }
                        val root = json.parseToJsonElement(bodyStr).jsonObject
                        val data = root["data"]?.jsonArray ?: JsonArray(emptyList())
                        data.mapNotNull { it.jsonObject["id"]?.jsonPrimitive?.contentOrNull }
                            .distinct()
                            .sorted()
                    }
                }

                ProviderProtocol.ANTHROPIC -> {
                    val req = Request.Builder()
                        .url("$base/v1/models")
                        .header("x-api-key", provider.apiKey.trim())
                        .header("anthropic-version", "2023-06-01")
                        .get()
                        .build()
                    client.newCall(req).execute().use { resp ->
                        val bodyStr = resp.body?.string().orEmpty()
                        if (!resp.isSuccessful) {
                            throw IllegalStateException("HTTP ${resp.code}: ${extractErrorMessage(bodyStr)}")
                        }
                        val root = json.parseToJsonElement(bodyStr).jsonObject
                        val data = root["data"]?.jsonArray ?: JsonArray(emptyList())
                        data.mapNotNull { it.jsonObject["id"]?.jsonPrimitive?.contentOrNull }
                            .distinct()
                            .sorted()
                    }
                }

                ProviderProtocol.GEMINI -> {
                    val key = provider.apiKey.trim()
                    val req = Request.Builder()
                        .url("$base/models?key=$key")
                        .get()
                        .build()
                    client.newCall(req).execute().use { resp ->
                        val bodyStr = resp.body?.string().orEmpty()
                        if (!resp.isSuccessful) {
                            throw IllegalStateException("HTTP ${resp.code}: ${extractErrorMessage(bodyStr)}")
                        }
                        val root = json.parseToJsonElement(bodyStr).jsonObject
                        val models = root["models"]?.jsonArray ?: JsonArray(emptyList())
                        models.mapNotNull { item ->
                            val obj = item.jsonObject
                            val methods = obj["supportedGenerationMethods"]?.jsonArray
                                ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                                ?: emptyList()
                            if (methods.isEmpty() || "generateContent" in methods) {
                                obj["name"]?.jsonPrimitive?.contentOrNull?.removePrefix("models/")
                            } else {
                                null
                            }
                        }.distinct().sorted()
                    }
                }
            }
        }
    }

    fun startStreamChat(
        provider: ProviderRecord,
        modelId: String,
        messages: List<ChatMessage>,
        systemPrompt: String,
        onDelta: (contentDelta: String, reasoningDelta: String) -> Unit,
        onStatus: (String?) -> Unit = {},
        onComplete: () -> Unit,
        onError: (String) -> Unit
    ): Call {
        val request = buildChatRequest(provider, modelId, messages, systemPrompt)
        val handle = RetryableCallHandle()

        Thread {
            val maxRetries = 3
            var attempt = 0
            while (true) {
                if (handle.cancelled) {
                    onComplete()
                    return@Thread
                }

                val call = client.newCall(request)
                handle.currentCall = call
                var emittedAny = false

                try {
                    call.execute().use { response ->
                        if (!response.isSuccessful) {
                            val errBody = response.body?.string().orEmpty()
                            val retryAfter = ProviderResilience.parseRetryAfterMs(response.header("Retry-After"))
                            throw HttpStatusError(
                                status = response.code,
                                message = "HTTP ${response.code}: ${extractErrorMessage(errBody)}",
                                retryAfterMs = retryAfter
                            )
                        }

                        val body = response.body ?: throw HttpStatusError(500, "Empty response body")
                        val contentType = response.header("Content-Type").orEmpty()
                        if (!contentType.contains("text/event-stream", ignoreCase = true) &&
                            contentType.contains("application/json", ignoreCase = true)
                        ) {
                            val raw = body.string()
                            parseSingleJsonResponse(provider.protocol, raw) { c, r ->
                                if (c.isNotEmpty() || r.isNotEmpty()) emittedAny = true
                                onDelta(c, r)
                            }
                            if (!emittedAny) {
                                throw IllegalStateException("Empty stream response")
                            }
                            onStatus(null)
                            onComplete()
                            return@Thread
                        }

                        val reader = BufferedReader(InputStreamReader(body.byteStream(), Charsets.UTF_8))
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isBlank() || line.startsWith(":")) continue
                            if (!line.startsWith("data:")) continue
                            val payload = line.removePrefix("data:").trim()
                            if (payload == "[DONE]") break
                            parseSsePayload(provider.protocol, payload) { c, r ->
                                if (c.isNotEmpty() || r.isNotEmpty()) {
                                    if (!emittedAny) onStatus(null)
                                    emittedAny = true
                                }
                                onDelta(c, r)
                            }
                        }
                        if (!emittedAny && !handle.cancelled) {
                            throw IllegalStateException("Empty stream response")
                        }
                        onStatus(null)
                        onComplete()
                        return@Thread
                    }
                } catch (e: Exception) {
                    if (handle.cancelled || call.isCanceled()) {
                        onStatus(null)
                        onComplete()
                        return@Thread
                    }

                    val kind = ProviderResilience.classifyError(e, handle.cancelled)
                    if (!emittedAny && ProviderResilience.isRetryable(kind) && attempt < maxRetries) {
                        val waitMs = ProviderResilience.computeBackoffMs(
                            attempt = attempt,
                            retryAfterMs = (e as? HttpStatusError)?.retryAfterMs
                        )
                        val label = if (kind == ProviderErrorKind.RATE_LIMIT) "Rate limited" else "Connection issue"
                        onStatus("$label, retrying in ${(waitMs / 1000.0).let { String.format("%.1fs", it) }} (attempt ${attempt + 2}/${maxRetries + 1})…")
                        try {
                            Thread.sleep(waitMs)
                        } catch (_: InterruptedException) {
                            onStatus(null)
                            onComplete()
                            return@Thread
                        }
                        attempt++
                        continue
                    }

                    onStatus(null)
                    onError(e.message ?: "Network error")
                    return@Thread
                }
            }
        }.start()

        return handle
    }

    private class RetryableCallHandle : Call {
        @Volatile
        var cancelled = false
        @Volatile
        var currentCall: Call? = null

        override fun cancel() {
            cancelled = true
            currentCall?.cancel()
        }

        override fun isCanceled(): Boolean = cancelled
        override fun isExecuted(): Boolean = currentCall?.isExecuted() ?: false
        override fun request(): Request = currentCall?.request() ?: Request.Builder().url("http://localhost").build()
        override fun execute(): okhttp3.Response = throw UnsupportedOperationException()
        override fun enqueue(responseCallback: okhttp3.Callback) = throw UnsupportedOperationException()
        override fun timeout(): okio.Timeout = okio.Timeout.NONE
        override fun clone(): Call = this
    }

    private fun buildUserText(msg: ChatMessage): String {
        if (msg.links.isEmpty()) return msg.content
        val linksText = msg.links.joinToString("\n") { link ->
            if (link.title.isNotBlank()) "- [${link.title}](${link.url})" else "- ${link.url}"
        }
        return if (msg.content.isBlank()) {
            "Attached links:\n$linksText"
        } else {
            "${msg.content}\n\nAttached links:\n$linksText"
        }
    }

    private fun buildChatRequest(
        provider: ProviderRecord,
        modelId: String,
        messages: List<ChatMessage>,
        systemPrompt: String
    ): Request {
        val base = provider.baseUrl.trimEnd('/')
        val validMessages = messages.filter {
            it.error == null && (it.content.isNotBlank() || it.images.isNotEmpty() || it.links.isNotEmpty() || it.role == ChatRole.USER)
        }
        return when (provider.protocol) {
            ProviderProtocol.OPENAI -> {
                val msgArray = buildJsonArray {
                    if (systemPrompt.isNotBlank()) {
                        add(buildJsonObject {
                            put("role", "system")
                            put("content", systemPrompt)
                        })
                    }
                    validMessages.forEach { msg ->
                        val text = buildUserText(msg)
                        if (msg.role == ChatRole.USER && msg.images.isNotEmpty()) {
                            add(buildJsonObject {
                                put("role", "user")
                                put("content", buildJsonArray {
                                    if (text.isNotBlank()) {
                                        add(buildJsonObject {
                                            put("type", "text")
                                            put("text", text)
                                        })
                                    }
                                    msg.images.forEach { img ->
                                        add(buildJsonObject {
                                            put("type", "image_url")
                                            put("image_url", buildJsonObject {
                                                put("url", "data:${img.mimeType};base64,${img.base64Data}")
                                            })
                                        })
                                    }
                                })
                            })
                        } else {
                            add(buildJsonObject {
                                put("role", if (msg.role == ChatRole.USER) "user" else "assistant")
                                put("content", text)
                            })
                        }
                    }
                }
                val payload = buildJsonObject {
                    put("model", modelId)
                    put("messages", msgArray)
                    put("stream", true)
                }.toString()

                val builder = Request.Builder()
                    .url("$base/chat/completions")
                    .post(payload.toRequestBody(jsonMediaType))
                if (provider.apiKey.isNotBlank()) {
                    builder.header("Authorization", "Bearer ${provider.apiKey.trim()}")
                }
                builder.build()
            }

            ProviderProtocol.ANTHROPIC -> {
                val msgArray = buildJsonArray {
                    validMessages.forEach { msg ->
                        val text = buildUserText(msg)
                        if (msg.role == ChatRole.USER && msg.images.isNotEmpty()) {
                            add(buildJsonObject {
                                put("role", "user")
                                put("content", buildJsonArray {
                                    msg.images.forEach { img ->
                                        add(buildJsonObject {
                                            put("type", "image")
                                            put("source", buildJsonObject {
                                                put("type", "base64")
                                                put("media_type", img.mimeType)
                                                put("data", img.base64Data)
                                            })
                                        })
                                    }
                                    if (text.isNotBlank()) {
                                        add(buildJsonObject {
                                            put("type", "text")
                                            put("text", text)
                                        })
                                    }
                                })
                            })
                        } else {
                            add(buildJsonObject {
                                put("role", if (msg.role == ChatRole.USER) "user" else "assistant")
                                put("content", text)
                            })
                        }
                    }
                }
                val payload = buildJsonObject {
                    put("model", modelId)
                    put("max_tokens", 4096)
                    if (systemPrompt.isNotBlank()) {
                        put("system", systemPrompt)
                    }
                    put("messages", msgArray)
                    put("stream", true)
                }.toString()

                Request.Builder()
                    .url("$base/v1/messages")
                    .header("x-api-key", provider.apiKey.trim())
                    .header("anthropic-version", "2023-06-01")
                    .post(payload.toRequestBody(jsonMediaType))
                    .build()
            }

            ProviderProtocol.GEMINI -> {
                val contentsArray = buildJsonArray {
                    validMessages.forEach { msg ->
                        val text = buildUserText(msg)
                        add(buildJsonObject {
                            put("role", if (msg.role == ChatRole.USER) "user" else "model")
                            put("parts", buildJsonArray {
                                if (msg.role == ChatRole.USER) {
                                    msg.images.forEach { img ->
                                        add(buildJsonObject {
                                            put("inlineData", buildJsonObject {
                                                put("mimeType", img.mimeType)
                                                put("data", img.base64Data)
                                            })
                                        })
                                    }
                                }
                                if (text.isNotBlank()) {
                                    add(buildJsonObject { put("text", text) })
                                }
                            })
                        })
                    }
                }
                val payload = buildJsonObject {
                    if (systemPrompt.isNotBlank()) {
                        put("systemInstruction", buildJsonObject {
                            put("parts", buildJsonArray {
                                add(buildJsonObject { put("text", systemPrompt) })
                            })
                        })
                    }
                    put("contents", contentsArray)
                }.toString()

                val cleanModel = modelId.removePrefix("models/")
                val key = provider.apiKey.trim()
                Request.Builder()
                    .url("$base/models/$cleanModel:streamGenerateContent?alt=sse&key=$key")
                    .post(payload.toRequestBody(jsonMediaType))
                    .build()
            }
        }
    }

    private fun parseSsePayload(
        protocol: ProviderProtocol,
        payload: String,
        onDelta: (String, String) -> Unit
    ) {
        val obj = runCatching { json.parseToJsonElement(payload).jsonObject }.getOrNull() ?: return
        when (protocol) {
            ProviderProtocol.OPENAI -> {
                val delta = obj["choices"]?.jsonArray?.firstOrNull()
                    ?.jsonObject?.get("delta")?.jsonObject ?: return
                val content = delta["content"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val reasoning = delta["reasoning_content"]?.jsonPrimitive?.contentOrNull
                    ?: delta["reasoning"]?.jsonPrimitive?.contentOrNull
                    ?: ""
                if (content.isNotEmpty() || reasoning.isNotEmpty()) {
                    onDelta(content, reasoning)
                }
            }

            ProviderProtocol.ANTHROPIC -> {
                val type = obj["type"]?.jsonPrimitive?.contentOrNull
                if (type == "content_block_delta") {
                    val delta = obj["delta"]?.jsonObject ?: return
                    when (delta["type"]?.jsonPrimitive?.contentOrNull) {
                        "text_delta" -> {
                            val text = delta["text"]?.jsonPrimitive?.contentOrNull.orEmpty()
                            if (text.isNotEmpty()) onDelta(text, "")
                        }
                        "thinking_delta" -> {
                            val thinking = delta["thinking"]?.jsonPrimitive?.contentOrNull.orEmpty()
                            if (thinking.isNotEmpty()) onDelta("", thinking)
                        }
                    }
                }
            }

            ProviderProtocol.GEMINI -> {
                val parts = obj["candidates"]?.jsonArray?.firstOrNull()
                    ?.jsonObject?.get("content")?.jsonObject?.get("parts")?.jsonArray ?: return
                for (part in parts) {
                    val pObj = part.jsonObject
                    val text = pObj["text"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val isThought = pObj["thought"]?.jsonPrimitive?.contentOrNull == "true"
                    if (text.isNotEmpty()) {
                        if (isThought) onDelta("", text) else onDelta(text, "")
                    }
                }
            }
        }
    }

    private fun parseSingleJsonResponse(
        protocol: ProviderProtocol,
        raw: String,
        onDelta: (String, String) -> Unit
    ) {
        val obj = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull() ?: return
        when (protocol) {
            ProviderProtocol.OPENAI -> {
                val msg = obj["choices"]?.jsonArray?.firstOrNull()
                    ?.jsonObject?.get("message")?.jsonObject ?: return
                val content = msg["content"]?.jsonPrimitive?.contentOrNull.orEmpty()
                if (content.isNotEmpty()) onDelta(content, "")
            }

            ProviderProtocol.ANTHROPIC -> {
                val contentArr = obj["content"]?.jsonArray ?: return
                val text = contentArr.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
                    .joinToString("")
                if (text.isNotEmpty()) onDelta(text, "")
            }

            ProviderProtocol.GEMINI -> {
                val parts = obj["candidates"]?.jsonArray?.firstOrNull()
                    ?.jsonObject?.get("content")?.jsonObject?.get("parts")?.jsonArray ?: return
                val text = parts.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
                    .joinToString("")
                if (text.isNotEmpty()) onDelta(text, "")
            }
        }
    }

    private fun extractErrorMessage(body: String): String {
        if (body.isBlank()) return "Unknown error"
        return runCatching {
            val root = json.parseToJsonElement(body).jsonObject
            val err = root["error"]
            when (err) {
                is JsonObject -> err["message"]?.jsonPrimitive?.contentOrNull ?: body.take(200)
                is JsonPrimitive -> err.contentOrNull ?: body.take(200)
                else -> root["message"]?.jsonPrimitive?.contentOrNull ?: body.take(200)
            }
        }.getOrElse { body.take(200) }
    }
}
