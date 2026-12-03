package com.lumas.app.network

import com.jcraft.jsch.ChannelExec
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import com.lumas.app.data.SshAuthType
import com.lumas.app.data.SshExecutionLog
import com.lumas.app.data.SshServerRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.Properties

class SshClientManager {

    suspend fun testConnection(server: SshServerRecord): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val result = executeInternal(server, "uname -a && whoami", timeoutMs = 15_000)
            if (result.exitCode == 0) {
                result.output.trim().ifBlank { "Connected to ${server.host}:${server.port}" }
            } else {
                throw IllegalStateException("Exit ${result.exitCode}: ${result.output.take(300)}")
            }
        }
    }

    suspend fun executeCommand(
        server: SshServerRecord,
        command: String,
        timeoutMs: Int = 30_000
    ): SshExecutionLog = withContext(Dispatchers.IO) {
        runCatching {
            executeInternal(server, command, timeoutMs)
        }.getOrElse { err ->
            SshExecutionLog(
                serverName = server.name,
                command = command,
                output = "SSH Error: ${err.message ?: "Connection failed"}",
                exitCode = -1
            )
        }
    }

    private fun executeInternal(
        server: SshServerRecord,
        command: String,
        timeoutMs: Int
    ): SshExecutionLog {
        val jsch = JSch()
        if (server.authType == SshAuthType.PRIVATE_KEY) {
            val keyBytes = server.privateKey.trim().toByteArray(Charsets.UTF_8)
            val passBytes = server.passphrase.takeIf { it.isNotEmpty() }?.toByteArray(Charsets.UTF_8)
            jsch.addIdentity("lumas-${server.id}", keyBytes, null, passBytes)
        }

        var session: Session? = null
        var channel: ChannelExec? = null
        try {
            session = jsch.getSession(server.username.trim(), server.host.trim(), server.port)
            if (server.authType == SshAuthType.PASSWORD) {
                session.setPassword(server.password)
            }
            val config = Properties().apply {
                put("StrictHostKeyChecking", "no")
                put("PreferredAuthentications", "publickey,keyboard-interactive,password")
            }
            session.setConfig(config)
            session.connect(15_000)

            channel = session.openChannel("exec") as ChannelExec
            channel.setCommand(command)
            channel.inputStream = null

            val stdout = ByteArrayOutputStream()
            val stderr = ByteArrayOutputStream()
            channel.outputStream = stdout
            channel.setErrStream(stderr)

            channel.connect(10_000)

            val deadline = System.currentTimeMillis() + timeoutMs
            while (!channel.isClosed && System.currentTimeMillis() < deadline) {
                Thread.sleep(50)
            }

            val exitCode = if (channel.isClosed) channel.exitStatus else -1
            val outText = stdout.toString("UTF-8")
            val errText = stderr.toString("UTF-8")
            val combined = buildString {
                if (outText.isNotBlank()) append(outText.trimEnd())
                if (errText.isNotBlank()) {
                    if (isNotEmpty()) append("\n")
                    append("[stderr]\n").append(errText.trimEnd())
                }
                if (!channel.isClosed) {
                    if (isNotEmpty()) append("\n")
                    append("[timed out after ${timeoutMs / 1000}s]")
                }
            }.ifBlank { "(no output)" }

            // Cap output so we don't blow up model context
            val capped = if (combined.length > 12_000) {
                combined.take(12_000) + "\n...[truncated ${combined.length - 12_000} chars]"
            } else {
                combined
            }

            return SshExecutionLog(
                serverName = server.name,
                command = command,
                output = capped,
                exitCode = exitCode
            )
        } finally {
            runCatching { channel?.disconnect() }
            runCatching { session?.disconnect() }
        }
    }
}
