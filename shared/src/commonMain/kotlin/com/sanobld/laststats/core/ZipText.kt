package com.sanobld.laststats.core

/** True when [bytes] start like a zip archive ("PK"). */
fun looksLikeZip(bytes: ByteArray): Boolean =
    bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()

/**
 * The text (UTF-8) of the entries of a zip archive whose path passes [wanted], by path.
 * Null when this platform cannot read zip files or the archive is broken.
 */
expect fun readZipTexts(bytes: ByteArray, wanted: (String) -> Boolean): Map<String, String>?
