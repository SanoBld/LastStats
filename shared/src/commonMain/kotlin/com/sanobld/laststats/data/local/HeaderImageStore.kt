package com.sanobld.laststats.data.local

import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** The picture the person chose for the top of the dashboard, saved as base64 in the settings. */
@OptIn(ExperimentalEncodingApi::class)
object HeaderImageStore {
    private val key = StringPref("ls_header_local_b64")
    const val MAX_BYTES = 4 * 1024 * 1024

    /** Value of the header setting when this local picture is used. */
    const val MARKER = "local:header"

    private val _bytes = MutableStateFlow<ByteArray?>(null)
    val bytes: StateFlow<ByteArray?> = _bytes

    val has: Boolean get() = _bytes.value != null

    fun load(settings: SettingsStore) {
        if (_bytes.value != null) return
        val b64 = settings.get(key)
        if (b64.isEmpty()) return
        try {
            _bytes.value = Base64.Mime.decode(b64)
        } catch (_: Exception) {
        }
    }

    /** Saves the picture. Returns null on success, else "invalid" or "size". */
    fun save(settings: SettingsStore, data: ByteArray?): String? {
        if (data == null || data.isEmpty()) return "invalid"
        if (data.size > MAX_BYTES) return "size"
        settings.put(key, Base64.Default.encode(data))
        _bytes.value = data
        return null
    }

    fun remove(settings: SettingsStore) {
        settings.remove(key)
        _bytes.value = null
    }
}
