package com.lumas.app.network

import com.lumas.app.data.McpServerRecord
import com.lumas.app.data.McpToolInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class McpClient {
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val reqId = AtomicInteger(1)

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun listTools(server: McpServerRecord): Result<List<McpToolInfo>> = withContext(Dispatchers.IO) {
        runCatching {
            val sessionId = initializeSession(server)
            val respObj = rpcCall(
                server = server,
                sessionId = sessionId,
                method = "tools/list",
                params = buildJsonObject {}
            )
            val toolsArr = respObj["result"]?.jsonObject?.get("tools")?.jsonArray
                ?: throw IllegalStateException("No tools array in MCP response")

            toolsArr.mapNotNull { item ->
                val obj = item.jsonObject
                val name = obj["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val desc = obj["description"]?.jsonPrimitive?.contentOrNull.orEmpty()
                McpToolInfo(name = name, description = desc)
            }
        }
    }

    suspend fun callTool(
        server: McpServerRecord,
        toolName: String,
        argumentsJson: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val sessionId = initializeSession(server)
            val argsElem: JsonObject = runCatching {
                if (argumentsJson.isBlank()) buildJsonObject {}
                else json.parseToJsonElement(argumentsJson).jsonObject
            }.getOrElse { buildJsonObject {} }

            val respObj = rpcCall(
                server = server,
                sessionId = sessionId,
                method = "tools/call",
                params = buildJsonObject {
                    put("name", toolName)
                    put("arguments", argsElem)
                }
            )
            val err = respObj["error"]
            if (err != null) {
                throw IllegalStateException(err.toString())
            }
            val resultObj = respObj["result"]?.jsonObject ?: return@runCatching respObj.toString()
            val contentArr = resultObj["content"]?.jsonArray
            if (contentArr != null) {
                contentArr.mapNotNull { part ->
                    part.jsonObject["text"]?.jsonPrimitive?.contentOrNull
                }.joinToString("\n").ifBlank { resultObj.toString() }
            } else {
                resultObj.toString()
            }
        }
    }

    private fun initializeSession(server: McpServerRecord): String? {
        val payload = buildJsonObject {
            put("jsonrpc", "2.0")
            put("id", reqId.getAndIncrement())
            put("method", "initialize")
            put("params", buildJsonObject {
                put("protocolVersion", "2024-11-05")
                put("capabilities", buildJsonObject {})
                put("clientInfo", buildJsonObject {
                    put("name", "LumasAndroid")
                    put("version", "1.0.0")
                })
            })
        }.toString()

        val req = buildRequest(server, payload, sessionId = null)
        client.newCall(req).execute().use { resp ->
            return resp.header("Mcp-Session-Id") ?: resp.header("mcp-session-id")
        }
    }

    private fun rpcCall(
        server: McpServerRecord,
        sessionId: String?,
        method: String,
        params: JsonObject
    ): JsonObject {
        val payload = buildJsonObject {
            put("jsonrpc", "2.0")
            put("id", reqId.getAndIncrement())
            put("method", method)
            put("params", params)
        }.toString()

        val req = buildRequest(server, payload, sessionId)
        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("HTTP ${resp.code}: ${raw.take(250)}")
            }
            val contentType = resp.header("Content-Type").orEmpty()
            val jsonText = if (contentType.contains("text/event-stream", ignoreCase = true) || raw.startsWith("event:") || raw.startsWith("data:")) {
                extractLastSseData(raw) ?: throw IllegalStateException("Empty SSE response from MCP server")
            } else {
                raw
            }
            return json.parseToJsonElement(jsonText).jsonObject
        }
    }

    private fun buildRequest(server: McpServerRecord, bodyJson: String, sessionId: String?): Request {
        val builder = Request.Builder()
            .url(server.url.trim())
            .header("Accept", "application/json, text/event-stream")
            .post(bodyJson.toRequestBody(jsonMediaType))
        if (sessionId != null) {
            builder.header("Mcp-Session-Id", sessionId)
        }
        val auth = server.authHeader.trim()
        if (auth.isNotEmpty()) {
            val headerVal = if (auth.contains(" ")) auth else "Bearer $auth"
            builder.header("Authorization", headerVal)
        }
        return builder.build()
    }

    private fun extractLastSseData(raw: String): String? {
        return raw.lines()
            .filter { it.startsWith("data:") }
            .map { it.removePrefix("data:").trim() }
            .lastOrNull { it.isNotEmpty() && it != "[DONE]" }
    }
}
