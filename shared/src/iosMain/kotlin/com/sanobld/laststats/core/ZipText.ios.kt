package com.sanobld.laststats.core

/** Not read on iPhone for now: the person picks the JSON files of the archive instead. */
actual fun readZipTexts(bytes: ByteArray, wanted: (String) -> Boolean): Map<String, String>? = null
