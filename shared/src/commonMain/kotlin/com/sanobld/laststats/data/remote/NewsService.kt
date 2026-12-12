package com.sanobld.laststats.data.remote

import com.sanobld.laststats.core.AppConstants
import com.sanobld.laststats.core.parseJson
import com.sanobld.laststats.data.model.NewsItem
import kotlinx.coroutines.CancellationException

/** Announcements of the project (news.json on the project site). */
object NewsService {
    /** Newest first. Empty when the feed cannot be read. */
    /** Like [fetch], but null when the news could not be loaded (so the screen can offer a retry). */
    suspend fun fetchOrNull(): List<NewsItem>? {
        return try {
            val res = ApiHttp.get(AppConstants.NEWS_URL, timeoutMs = 10_000)
            if (res.status != 200) return null
            NewsItem.listFrom(parseJson(res.text)).sortedByDescending { it.date }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun fetch(): List<NewsItem> {
        return try {
            val res = ApiHttp.get(AppConstants.NEWS_URL, timeoutMs = 10_000)
            if (res.status != 200) return emptyList()
            NewsItem.listFrom(parseJson(res.text)).sortedByDescending { it.date }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }
}
