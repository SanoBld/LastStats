package com.sanobld.laststats.data.remote

import com.sanobld.laststats.core.DataSource
import com.sanobld.laststats.core.Service
import com.sanobld.laststats.data.local.SettingsStore

object ServiceClients {
    /** A client reading the connected account [acc]. Null when Last.fm has no key to use. */
    fun of(settings: SettingsStore, acc: DataSource.Account): LastFmService? {
        if (acc.service != Service.LFM) {
            return LastFmService(apiKey = acc.token, username = acc.user, route = acc.service.id)
        }
        val key = InternalKeys.pool.firstOrNull { it.isNotEmpty() } ?: return null
        return LastFmService(apiKey = key, username = acc.user, route = Service.LFM.id)
    }
}
