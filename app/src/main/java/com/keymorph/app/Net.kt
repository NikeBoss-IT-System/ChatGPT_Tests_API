package com.keymorph.app

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class Http(val code: Int, val body: String)

data class Msg(
    val role: String,            // "user" | "assistant"
    val text: String,
    val meta: String = "",       // время ответа и скорость
    val error: Boolean = false
)

data class Reply(val text: String, val millis: Long, val tokens: Int)

sealed class Check {
    data class Ok(val models: List<String>) : Check()
    object BadKey : Check()
    data class Fail(val msg: String) : Check()
}

object Net {
    fun call(method: String, url: String, headers: Map<String, String>, body: String?): Http {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = method
        c.connectTimeout = 15000
        c.readTimeout = 120000
        headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
        if (body != null) {
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        }
        val code = c.responseCode
        val stream = if (code in 200..299) c.inputStream else c.errorStream
        val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
        c.disconnect()
        return Http(code, text)
    }

    private fun headers(p: Provider, key: String): Map<String, String> = when (p.api) {
        ApiKind.OPENAI -> mapOf("Authorization" to "Bearer $key")
        ApiKind.ANTHROPIC -> mapOf("x-api-key" to key, "anthropic-version" to "2023-06-01")
        ApiKind.GEMINI -> mapOf("x-goog-api-key" to key)
    }

    private val skipWords = listOf("embed", "whisper", "tts", "moderation", "dall", "image", "guard", "rerank", "audio", "transcribe")

    private fun parseModels(p: Provider, body: String): List<String> {
        val j = JSONObject(body)
        val out = ArrayList<String>()
        when (p.api) {
            ApiKind.OPENAI, ApiKind.ANTHROPIC -> {
                val arr = j.optJSONArray("data") ?: JSONArray()
                for (i in 0 until arr.length()) out += arr.getJSONObject(i).optString("id")
            }
            ApiKind.GEMINI -> {
                val arr = j.optJSONArray("models") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val m = arr.getJSONObject(i)
                    val methods = m.optJSONArray("supportedGenerationMethods")?.toString() ?: ""
                    if (methods.contains("generateContent")) out += m.optString("name").removePrefix("models/")
                }
            }
        }
        val filtered = out.filter { id -> id.isNotBlank() && skipWords.none { id.contains(it, true) } }
        val sorted = filtered.sorted()
        return if (sorted.contains(p.defaultModel)) listOf(p.defaultModel) + sorted.filter { it != p.defaultModel } else sorted
    }

    /** Проверка ключа запросом списка моделей. */
    fun check(p: Provider, key: String): Check = try {
        if (p.baseUrl.isBlank()) {
            Check.Fail("Не указан адрес API")
        } else if (p.modelsPath == null) {
            Check.Ok(listOf(p.defaultModel))
        } else {
            val r = call("GET", p.baseUrl + p.modelsPath, headers(p, key), null)
            when {
                r.code in 200..299 -> Check.Ok(parseModels(p, r.body).ifEmpty { listOf(p.defaultModel) })
                r.code == 401 || r.code == 403 || r.code == 400 -> Check.BadKey
                else -> Check.Fail("HTTP ${r.code}")
            }
        }
    } catch (e: Exception) {
        Check.Fail(e.message ?: "Нет сети")
    }

    private fun errorText(r: Http): String = try {
        val j = JSONObject(r.body)
        val e = j.opt("error")
        val msg = when (e) {
            is JSONObject -> e.optString("message")
            is String -> e
            else -> ""
        }
        "HTTP ${r.code}: ${msg.ifBlank { r.body.take(300) }}"
    } catch (e: Exception) {
        "HTTP ${r.code}: ${r.body.take(300)}"
    }

    fun chat(p: Provider, key: String, model: String, history: List<Msg>): Result<Reply> = try {
        val t0 = System.currentTimeMillis()
        val msgs = history.filter { !it.error }
        val result: Reply = when (p.api) {
            ApiKind.OPENAI -> {
                val arr = JSONArray()
                msgs.forEach { arr.put(JSONObject().put("role", it.role).put("content", it.text)) }
                val body = JSONObject().put("model", model).put("messages", arr).toString()
                val r = call("POST", p.baseUrl + "/chat/completions", headers(p, key), body)
                if (r.code !in 200..299) throw RuntimeException(errorText(r))
                val j = JSONObject(r.body)
                val text = j.getJSONArray("choices").getJSONObject(0).getJSONObject("message").optString("content")
                Reply(text, 0, j.optJSONObject("usage")?.optInt("completion_tokens") ?: 0)
            }
            ApiKind.ANTHROPIC -> {
                val arr = JSONArray()
                msgs.forEach { arr.put(JSONObject().put("role", it.role).put("content", it.text)) }
                val body = JSONObject().put("model", model).put("max_tokens", 2048).put("messages", arr).toString()
                val r = call("POST", p.baseUrl + "/messages", headers(p, key), body)
                if (r.code !in 200..299) throw RuntimeException(errorText(r))
                val j = JSONObject(r.body)
                val content = j.getJSONArray("content")
                val sb = StringBuilder()
                for (i in 0 until content.length()) sb.append(content.getJSONObject(i).optString("text"))
                Reply(sb.toString(), 0, j.optJSONObject("usage")?.optInt("output_tokens") ?: 0)
            }
            ApiKind.GEMINI -> {
                val arr = JSONArray()
                msgs.forEach {
                    arr.put(
                        JSONObject()
                            .put("role", if (it.role == "assistant") "model" else "user")
                            .put("parts", JSONArray().put(JSONObject().put("text", it.text)))
                    )
                }
                val body = JSONObject().put("contents", arr).toString()
                val r = call("POST", "${p.baseUrl}/models/$model:generateContent", headers(p, key), body)
                if (r.code !in 200..299) throw RuntimeException(errorText(r))
                val j = JSONObject(r.body)
                val parts = j.getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts")
                val sb = StringBuilder()
                for (i in 0 until parts.length()) sb.append(parts.getJSONObject(i).optString("text"))
                Reply(sb.toString(), 0, j.optJSONObject("usageMetadata")?.optInt("candidatesTokenCount") ?: 0)
            }
        }
        Result.success(result.copy(millis = System.currentTimeMillis() - t0))
    } catch (e: Exception) {
        Result.failure(e)
    }
}
