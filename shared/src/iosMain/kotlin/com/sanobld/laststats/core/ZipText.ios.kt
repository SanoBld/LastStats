package com.sanobld.laststats.core

/** Not read on iPhone for now: the person picks the JSON files of the archive instead. */
actual fun forEachZipText(bytes: ByteArray, wanted: (String) -> Boolean, block: (path: String, text: String) -> Unit): Boolean = false
