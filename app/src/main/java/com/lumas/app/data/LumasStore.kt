package com.lumas.app.data

import android.content.Context
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class LumasStore(context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    private val providersFile = File(context.filesDir, "providers.json")
    private val conversationsFile = File(context.filesDir, "conversations.json")
    private val settingsFile = File(context.filesDir, "settings.json")
    private val sshServersFile = File(context.filesDir, "ssh_servers.json")
    private val skillsFile = File(context.filesDir, "skills.json")
    private val mcpServersFile = File(context.filesDir, "mcp_servers.json")

    fun loadProviders(): List<ProviderRecord> {
        if (!providersFile.exists()) {
            return ProviderCatalog.defaultPresets
        }
        return runCatching {
            val saved = json.decodeFromString<List<ProviderRecord>>(providersFile.readText())
            val savedById = saved.associateBy { it.id }
            val mergedPresets = ProviderCatalog.defaultPresets.map { preset ->
                savedById[preset.id] ?: preset
            }
            val presetIds = ProviderCatalog.defaultPresets.map { it.id }.toSet()
            val custom = saved.filter { it.id !in presetIds }
            mergedPresets + custom
        }.getOrElse { ProviderCatalog.defaultPresets }
    }

    fun saveProviders(providers: List<ProviderRecord>) {
        runCatching {
            providersFile.writeText(json.encodeToString(providers))
        }
    }

    fun loadConversations(): List<Conversation> {
        if (!conversationsFile.exists()) return emptyList()
        return runCatching {
            json.decodeFromString<List<Conversation>>(conversationsFile.readText())
                .sortedByDescending { it.updatedAt }
        }.getOrElse { emptyList() }
    }

    fun saveConversations(conversations: List<Conversation>) {
        runCatching {
            conversationsFile.writeText(json.encodeToString(conversations))
        }
    }

    fun loadSettings(): AppSettings {
        if (!settingsFile.exists()) return AppSettings()
        return runCatching {
            json.decodeFromString<AppSettings>(settingsFile.readText())
        }.getOrElse { AppSettings() }
    }

    fun saveSettings(settings: AppSettings) {
        runCatching {
            settingsFile.writeText(json.encodeToString(settings))
        }
    }

    fun loadSshServers(): List<SshServerRecord> {
        if (!sshServersFile.exists()) return emptyList()
        return runCatching {
            json.decodeFromString<List<SshServerRecord>>(sshServersFile.readText())
        }.getOrElse { emptyList() }
    }

    fun saveSshServers(servers: List<SshServerRecord>) {
        runCatching {
            sshServersFile.writeText(json.encodeToString(servers))
        }
    }

    fun loadSkills(): List<SkillRecord> {
        if (!skillsFile.exists()) return emptyList()
        return runCatching {
            json.decodeFromString<List<SkillRecord>>(skillsFile.readText())
        }.getOrElse { emptyList() }
    }

    fun saveSkills(skills: List<SkillRecord>) {
        runCatching {
            skillsFile.writeText(json.encodeToString(skills))
        }
    }

    fun loadMcpServers(): List<McpServerRecord> {
        if (!mcpServersFile.exists()) return emptyList()
        return runCatching {
            json.decodeFromString<List<McpServerRecord>>(mcpServersFile.readText())
        }.getOrElse { emptyList() }
    }

    fun saveMcpServers(servers: List<McpServerRecord>) {
        runCatching {
            mcpServersFile.writeText(json.encodeToString(servers))
        }
    }
}
