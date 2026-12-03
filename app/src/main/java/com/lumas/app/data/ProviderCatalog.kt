package com.lumas.app.data

object ProviderCatalog {
    val defaultPresets: List<ProviderRecord> = listOf(
        ProviderRecord(
            id = "preset-openai",
            kind = "openai",
            name = "OpenAI",
            category = ProviderCategory.CLOUD,
            protocol = ProviderProtocol.OPENAI,
            baseUrl = "https://api.openai.com/v1",
            modelId = "gpt-4.1",
            summary = "GPT-4.1, o3, o4-mini & OpenAI models",
            cachedModels = listOf("gpt-4.1", "gpt-4.1-mini", "gpt-4o", "o3", "o4-mini")
        ),
        ProviderRecord(
            id = "preset-anthropic",
            kind = "anthropic",
            name = "Anthropic",
            category = ProviderCategory.CLOUD,
            protocol = ProviderProtocol.ANTHROPIC,
            baseUrl = "https://api.anthropic.com",
            modelId = "claude-sonnet-4-20250514",
            summary = "Claude Sonnet 4, Claude Opus 4 & Haiku",
            cachedModels = listOf(
                "claude-sonnet-4-20250514",
                "claude-opus-4-20250514",
                "claude-3-5-haiku-20241022"
            )
        ),
        ProviderRecord(
            id = "preset-gemini",
            kind = "gemini",
            name = "Google Gemini",
            category = ProviderCategory.CLOUD,
            protocol = ProviderProtocol.GEMINI,
            baseUrl = "https://generativelanguage.googleapis.com/v1beta",
            modelId = "gemini-2.5-flash",
            summary = "Gemini 2.5 Pro, Flash & Flash-Lite",
            cachedModels = listOf("gemini-2.5-flash", "gemini-2.5-pro", "gemini-2.0-flash")
        ),
        ProviderRecord(
            id = "preset-openrouter",
            kind = "openrouter",
            name = "OpenRouter",
            category = ProviderCategory.CLOUD,
            protocol = ProviderProtocol.OPENAI,
            baseUrl = "https://openrouter.ai/api/v1",
            modelId = "openrouter/free",
            summary = "Unified gateway to 200+ cloud & free models",
            cachedModels = listOf("openrouter/free", "anthropic/claude-sonnet-4", "openai/gpt-4.1")
        ),
        ProviderRecord(
            id = "preset-groq",
            kind = "groq",
            name = "Groq",
            category = ProviderCategory.CLOUD,
            protocol = ProviderProtocol.OPENAI,
            baseUrl = "https://api.groq.com/openai/v1",
            modelId = "llama-3.3-70b-versatile",
            summary = "Ultra-fast LPU inference for Llama & Qwen",
            cachedModels = listOf("llama-3.3-70b-versatile", "llama-3.1-8b-instant", "qwen-qwq-32b")
        ),
        ProviderRecord(
            id = "preset-nvidia",
            kind = "nvidia",
            name = "NVIDIA NIM",
            category = ProviderCategory.CLOUD,
            protocol = ProviderProtocol.OPENAI,
            baseUrl = "https://integrate.api.nvidia.com/v1",
            modelId = "meta/llama-3.3-70b-instruct",
            summary = "Hosted NIM endpoints for open-weights models",
            cachedModels = listOf("meta/llama-3.3-70b-instruct", "deepseek-ai/deepseek-r1")
        ),
        ProviderRecord(
            id = "preset-deepseek",
            kind = "deepseek",
            name = "DeepSeek",
            category = ProviderCategory.CLOUD,
            protocol = ProviderProtocol.OPENAI,
            baseUrl = "https://api.deepseek.com/v1",
            modelId = "deepseek-chat",
            summary = "DeepSeek-V3 & DeepSeek-R1 reasoning models",
            cachedModels = listOf("deepseek-chat", "deepseek-reasoner")
        ),
        ProviderRecord(
            id = "preset-xai",
            kind = "xai",
            name = "xAI (Grok)",
            category = ProviderCategory.CLOUD,
            protocol = ProviderProtocol.OPENAI,
            baseUrl = "https://api.x.ai/v1",
            modelId = "grok-3",
            summary = "Grok flagship & fast reasoning models",
            cachedModels = listOf("grok-3", "grok-3-mini")
        ),
        ProviderRecord(
            id = "preset-together",
            kind = "together",
            name = "Together AI",
            category = ProviderCategory.CLOUD,
            protocol = ProviderProtocol.OPENAI,
            baseUrl = "https://api.together.xyz/v1",
            modelId = "meta-llama/Llama-3.3-70B-Instruct-Turbo",
            summary = "Open-source models at scale",
            cachedModels = listOf("meta-llama/Llama-3.3-70B-Instruct-Turbo")
        ),
        ProviderRecord(
            id = "preset-mistral",
            kind = "mistral",
            name = "Mistral AI",
            category = ProviderCategory.CLOUD,
            protocol = ProviderProtocol.OPENAI,
            baseUrl = "https://api.mistral.ai/v1",
            modelId = "mistral-large-latest",
            summary = "Mistral Large, Small & Codestral",
            cachedModels = listOf("mistral-large-latest", "mistral-small-latest", "codestral-latest")
        ),
        ProviderRecord(
            id = "preset-ollama",
            kind = "ollama",
            name = "Ollama",
            category = ProviderCategory.LOCAL,
            protocol = ProviderProtocol.OPENAI,
            baseUrl = "http://127.0.0.1:11434/v1",
            modelId = "llama3.2",
            requiresApiKey = false,
            summary = "Local Ollama server (or LAN IP)",
            cachedModels = listOf("llama3.2", "qwen2.5-coder")
        ),
        ProviderRecord(
            id = "preset-lmstudio",
            kind = "lmstudio",
            name = "LM Studio",
            category = ProviderCategory.LOCAL,
            protocol = ProviderProtocol.OPENAI,
            baseUrl = "http://127.0.0.1:1234/v1",
            modelId = "local-model",
            requiresApiKey = false,
            summary = "Local LM Studio OpenAI-compatible server",
            cachedModels = emptyList()
        )
    )
}
