package com.sanobld.laststats.system.sync

/** Platform parts of the encryption of synced accounts. */
expect object SyncCryptoPlatform {
    fun random(n: Int): ByteArray
    fun pbkdf2(password: String, salt: ByteArray, iterations: Int, length: Int): ByteArray
    fun aesCtr(key: ByteArray, iv: ByteArray, data: ByteArray): ByteArray
    fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray
}

/** Password protection of a file: "LSE1", salt, iv, AES-256-CTR data, then HMAC-SHA256 of all of it. */
object SyncCrypto {
    private val MAGIC = "LSE1".encodeToByteArray()
    private const val ITERATIONS = 120_000

    fun isEncrypted(b: ByteArray): Boolean = b.size > 4 + 16 + 16 + 32 && b.copyOfRange(0, 4).contentEquals(MAGIC)

    fun encrypt(data: ByteArray, password: String): ByteArray {
        val salt = SyncCryptoPlatform.random(16)
        val iv = SyncCryptoPlatform.random(16)
        val keys = SyncCryptoPlatform.pbkdf2(password, salt, ITERATIONS, 64)
        val head = MAGIC + salt + iv + SyncCryptoPlatform.aesCtr(keys.copyOfRange(0, 32), iv, data)
        return head + SyncCryptoPlatform.hmacSha256(keys.copyOfRange(32, 64), head)
    }

    /** Null when the password is wrong or the file damaged. */
    fun decrypt(file: ByteArray, password: String): ByteArray? {
        if (!isEncrypted(file) || password.isEmpty()) return null
        val salt = file.copyOfRange(4, 20)
        val iv = file.copyOfRange(20, 36)
        val body = file.copyOfRange(0, file.size - 32)
        val keys = SyncCryptoPlatform.pbkdf2(password, salt, ITERATIONS, 64)
        val mac = SyncCryptoPlatform.hmacSha256(keys.copyOfRange(32, 64), body)
        var diff = 0
        for (i in 0 until 32) diff = diff or (mac[i].toInt() xor file[body.size + i].toInt())
        if (diff != 0) return null
        return SyncCryptoPlatform.aesCtr(keys.copyOfRange(0, 32), iv, body.copyOfRange(36, body.size))
    }
}
