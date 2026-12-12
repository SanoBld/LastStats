package com.sanobld.laststats.data.remote

import com.sanobld.laststats.core.asArray
import com.sanobld.laststats.core.parseJson
import com.sanobld.laststats.core.text
import kotlinx.coroutines.CancellationException

/** Translates a text with the public Google Translate endpoint. Returns "" on any problem. */
object TranslationService {
    suspend fun translate(text: String, target: String): String {
        if (text.isEmpty()) return ""
        return try {
            val url = ApiHttp.url(
                "translate.googleapis.com", "/translate_a/single",
                mapOf("client" to "gtx", "sl" to "auto", "tl" to target, "dt" to "t", "q" to text),
            )
            val res = ApiHttp.get(url, timeoutMs = 8_000)
            if (res.status != 200) return ""
            val segments = parseJson(res.text).asArray()?.firstOrNull().asArray() ?: return ""
            val sb = StringBuilder()
            for (seg in segments) seg.asArray()?.firstOrNull()?.let { sb.append(it.text()) }
            sb.toString()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            ""
        }
    }
}
