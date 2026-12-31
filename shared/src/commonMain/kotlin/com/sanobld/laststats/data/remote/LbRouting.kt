package com.sanobld.laststats.data.remote

import com.sanobld.laststats.core.Service
import kotlinx.serialization.json.JsonElement

/** Answers Last.fm style calls from ListenBrainz data (see the ListenBrainz adapter). */
interface LbHandler {
    /** Same input and output shape as a Last.fm read call. */
    suspend fun call(params: Map<String, String>, username: String): JsonElement

    /** Same for the signed calls (love, unlove...). [token] is the ListenBrainz token. */
    suspend fun callSigned(params: Map<String, String>, token: String): JsonElement
}

/**
 * When the main service is not Last.fm, [LastFmService] sends its calls here: each service has
 * its handler, registered at startup.
 */
object LbRouting {
    private val handlers = HashMap<Service, LbHandler>()

    fun register(service: Service, handler: LbHandler) {
        handlers[service] = handler
    }

    private fun ready(service: Service): LbHandler =
        handlers[service] ?: throw IllegalStateException("${service.label} is not ready yet")

    suspend fun call(service: Service, params: Map<String, String>, username: String): JsonElement =
        ready(service).call(params, username)

    suspend fun callSigned(service: Service, params: Map<String, String>, token: String): JsonElement =
        ready(service).callSigned(params, token)
}
