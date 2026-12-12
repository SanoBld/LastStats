package com.sanobld.laststats.data.remote

import kotlinx.coroutines.withContext
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.coroutineContext

/**
 * In ListenBrainz mode the Last.fm API is never contacted. The only exception is the history merge,
 * which reads the Last.fm history inside [allow]. The permission lives in the coroutine context, so it
 * covers that request chain only and never leaks to other work.
 */
object LfmInLb {
    private class Allowed : AbstractCoroutineContextElement(Allowed) {
        companion object Key : CoroutineContext.Key<Allowed>
    }

    /** True inside [allow]. */
    suspend fun active(): Boolean = coroutineContext[Allowed] != null

    /** Runs [block] with the "Last.fm is off" guard lifted. */
    suspend fun <T> allow(block: suspend () -> T): T = withContext(Allowed()) { block() }
}
