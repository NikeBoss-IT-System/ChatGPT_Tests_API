package com.keymorph.app

import org.json.JSONObject

enum class ApiKind { OPENAI, ANTHROPIC, GEMINI }
enum class AnimKind { WAVES, BURST, SPARKLE, RING, STREAK, NEURAL, ORBIT }

/** Визуальный стиль приложения. Цвета в формате ARGB (Long). */
data class Style(
    val id: String,
    val title: String,
    val bg1: Long,
    val bg2: Long,
    val accent: Long,
    val text: Long,
    val anim: AnimKind,
    val corner: Int = 18,
    val dark: Boolean = true
) {
    fun toJson(): String = JSONObject().apply {
        put("id", id); put("title", title)
        put("bg1", bg1); put("bg2", bg2); put("accent", accent); put("text", text)
        put("anim", anim.name); put("corner", corner); put("dark", dark)
    }.toString()

    companion object {
        fun fromJson(s: String?): Style? = try {
            if (s == null) null else JSONObject(s).let {
                Style(
                    it.getString("id"), it.getString("title"),
                    it.getLong("bg1"), it.getLong("bg2"), it.getLong("accent"), it.getLong("text"),
                    AnimKind.valueOf(it.getString("anim")), it.getInt("corner"), it.getBoolean("dark")
                )
            }
        } catch (e: Exception) {
            null
        }
    }
}

data class Provider(
    val id: String,
    val name: String,
    val api: ApiKind,
    val baseUrl: String,
    val defaultModel: String,
    /** Путь списка моделей для проверки ключа. null = проверка по префиксу ключа. */
    val modelsPath: String?,
    /** Собственный стиль бренда. null = у сервиса нет своего приложения, стиль выбирает пользователь. */
    val style: Style?
)

object Styles {
    // Оригинальные абстрактные темы в фирменных цветах (логотипы не копируются).
    val DEEPSEEK = Style("deepseek", "DeepSeek", 0xFF0A1330, 0xFF0B2A66, 0xFF4D6BFE, 0xFFEAF0FF, AnimKind.WAVES, 20)
    val OPENAI = Style("openai", "OpenAI", 0xFF0D0D0D, 0xFF202123, 0xFF10A37F, 0xFFECECEC, AnimKind.RING, 24)
    val ANTHROPIC = Style("anthropic", "Anthropic", 0xFF1E1915, 0xFF30241B, 0xFFD97757, 0xFFF4ECE4, AnimKind.BURST, 16)
    val GEMINI = Style("gemini", "Gemini", 0xFF0E1120, 0xFF1C2250, 0xFF8AB4F8, 0xFFE8EEFF, AnimKind.SPARKLE, 28)
    val XAI = Style("xai", "xAI", 0xFF000000, 0xFF121212, 0xFFFFFFFF, 0xFFF2F2F2, AnimKind.STREAK, 6)
    val PERPLEXITY = Style("perplexity", "Perplexity", 0xFF0A1A1F, 0xFF12343D, 0xFF20B8CD, 0xFFE6F8FA, AnimKind.ORBIT, 14)
    val MISTRAL = Style("mistral", "Mistral", 0xFF1A0E00, 0xFF3A1D00, 0xFFFF7000, 0xFFFFF1E5, AnimKind.STREAK, 4)
    val KIMI = Style("kimi", "Kimi", 0xFF07090F, 0xFF0F1C3A, 0xFF3D8BFF, 0xFFE9F1FF, AnimKind.NEURAL, 22)
    val QWEN = Style("qwen", "Qwen", 0xFF120E29, 0xFF241A55, 0xFF7C5CFF, 0xFFEFEAFF, AnimKind.ORBIT, 18)

    val NEUTRAL = Style("neutral", "KeyMorph", 0xFF0E0B1F, 0xFF1C1445, 0xFF7C5CFF, 0xFFF0ECFF, AnimKind.NEURAL, 18)

    /** Готовые стили на выбор для нейросетей без собственного приложения. */
    val PRESETS = listOf(
        Style("p_neon", "Неон", 0xFF0B0620, 0xFF2A0B5E, 0xFFFF3DCB, 0xFFFFEAFA, AnimKind.NEURAL, 20),
        Style("p_ocean", "Океан", 0xFF03141F, 0xFF063B5C, 0xFF2BD4FF, 0xFFE3F8FF, AnimKind.WAVES, 22),
        Style("p_sunset", "Закат", 0xFF200A12, 0xFF5C1A2A, 0xFFFF8A3D, 0xFFFFEFE3, AnimKind.BURST, 16),
        Style("p_forest", "Лес", 0xFF07140C, 0xFF0F3A22, 0xFF4ADE80, 0xFFE8FFF0, AnimKind.ORBIT, 14),
        Style("p_speed", "Скорость", 0xFF0A0A0A, 0xFF1A1A1A, 0xFFFFD60A, 0xFFFFFBE0, AnimKind.STREAK, 8),
        Style("p_light", "Светлая", 0xFFF7F7FB, 0xFFE4E6F5, 0xFF4F46E5, 0xFF16162A, AnimKind.SPARKLE, 20, dark = false)
    )
}

object Providers {
    private fun oa(id: String, name: String, base: String, model: String, style: Style?, models: String? = "/models") =
        Provider(id, name, ApiKind.OPENAI, base, model, models, style)

    val DEEPSEEK = oa("deepseek", "DeepSeek", "https://api.deepseek.com", "deepseek-chat", Styles.DEEPSEEK)
    val OPENAI = oa("openai", "OpenAI", "https://api.openai.com/v1", "gpt-4o-mini", Styles.OPENAI)
    val ANTHROPIC = Provider(
        "anthropic", "Claude (Anthropic)", ApiKind.ANTHROPIC, "https://api.anthropic.com/v1",
        "claude-sonnet-4-5", "/models?limit=100", Styles.ANTHROPIC
    )
    val GEMINI = Provider(
        "gemini", "Google Gemini", ApiKind.GEMINI, "https://generativelanguage.googleapis.com/v1beta",
        "gemini-2.0-flash", "/models?pageSize=200", Styles.GEMINI
    )
    val XAI = oa("xai", "xAI Grok", "https://api.x.ai/v1", "grok-3", Styles.XAI)
    // У Perplexity нет списка моделей — ключ принимается по префиксу pplx-.
    val PERPLEXITY = oa("perplexity", "Perplexity", "https://api.perplexity.ai", "sonar", Styles.PERPLEXITY, models = null)
    val MISTRAL = oa("mistral", "Mistral", "https://api.mistral.ai/v1", "mistral-small-latest", Styles.MISTRAL)
    val KIMI = oa("kimi", "Kimi (Moonshot)", "https://api.moonshot.ai/v1", "kimi-k2-0905-preview", Styles.KIMI)
    val QWEN = oa("qwen", "Qwen (Alibaba)", "https://dashscope-intl.aliyuncs.com/compatible-mode/v1", "qwen-plus", Styles.QWEN)

    // Нет собственного приложения — пользователь выбирает или создаёт стиль.
    val GROQ = oa("groq", "Groq", "https://api.groq.com/openai/v1", "llama-3.3-70b-versatile", null)
    val OPENROUTER = oa("openrouter", "OpenRouter", "https://openrouter.ai/api/v1", "openai/gpt-4o-mini", null)
    val TOGETHER = oa("together", "Together AI", "https://api.together.xyz/v1", "meta-llama/Llama-3.3-70B-Instruct-Turbo", null)
    val FIREWORKS = oa("fireworks", "Fireworks AI", "https://api.fireworks.ai/inference/v1", "accounts/fireworks/models/llama-v3p3-70b-instruct", null)
    val CEREBRAS = oa("cerebras", "Cerebras", "https://api.cerebras.ai/v1", "llama3.1-8b", null)
    val NVIDIA = oa("nvidia", "NVIDIA NIM", "https://integrate.api.nvidia.com/v1", "meta/llama-3.3-70b-instruct", null)
    val CUSTOM = oa("custom", "Другая (OpenAI-совместимая)", "", "", null)

    val all = listOf(
        DEEPSEEK, OPENAI, ANTHROPIC, GEMINI, XAI, PERPLEXITY, MISTRAL, KIMI, QWEN,
        GROQ, OPENROUTER, TOGETHER, FIREWORKS, CEREBRAS, NVIDIA, CUSTOM
    )

    fun byId(id: String?): Provider? = all.firstOrNull { it.id == id }

    /** Кандидаты по формату ключа. Если префикс неоднозначен, перебираются по очереди. */
    fun candidates(rawKey: String): List<Provider> {
        val k = rawKey.trim()
        return when {
            k.startsWith("sk-ant-") -> listOf(ANTHROPIC)
            k.startsWith("sk-or-") -> listOf(OPENROUTER)
            k.startsWith("sk-proj-") || k.startsWith("sk-svcacct-") || k.startsWith("sk-admin-") -> listOf(OPENAI)
            k.startsWith("gsk_") -> listOf(GROQ)
            k.startsWith("AIza") -> listOf(GEMINI)
            k.startsWith("xai-") -> listOf(XAI)
            k.startsWith("pplx-") -> listOf(PERPLEXITY)
            k.startsWith("csk-") -> listOf(CEREBRAS)
            k.startsWith("nvapi-") -> listOf(NVIDIA)
            k.startsWith("fw_") -> listOf(FIREWORKS)
            // sk-... у DeepSeek, Kimi, Qwen и старых ключей OpenAI
            k.startsWith("sk-") -> listOf(DEEPSEEK, OPENAI, KIMI, QWEN)
            // ключи без префикса: Mistral, Together и т.п.
            else -> listOf(MISTRAL, TOGETHER, OPENAI, DEEPSEEK)
        }
    }
}
