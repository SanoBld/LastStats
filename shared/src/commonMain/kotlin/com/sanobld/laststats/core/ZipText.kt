package com.sanobld.laststats.core

/** True when [bytes] start like a zip archive ("PK"). */
fun looksLikeZip(bytes: ByteArray): Boolean =
    bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()

/**
 * Gives [block] the text (UTF-8) of each entry of a zip archive whose path passes [wanted], one at a time, so a
 * big archive never sits in memory as text all at once. False when this platform cannot read zip files or the
 * archive is broken.
 */
expect fun forEachZipText(bytes: ByteArray, wanted: (String) -> Boolean, block: (path: String, text: String) -> Unit): Boolean
