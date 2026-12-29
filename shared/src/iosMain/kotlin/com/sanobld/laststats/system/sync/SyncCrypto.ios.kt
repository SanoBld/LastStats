@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.sanobld.laststats.system.sync

import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.CoreCrypto.CCCryptorCreateWithMode
import platform.CoreCrypto.CCCryptorRefVar
import platform.CoreCrypto.CCCryptorRelease
import platform.CoreCrypto.CCCryptorUpdate
import platform.CoreCrypto.CCHmac
import platform.CoreCrypto.CCKeyDerivationPBKDF
import platform.CoreCrypto.kCCAlgorithmAES
import platform.CoreCrypto.kCCEncrypt
import platform.CoreCrypto.kCCHmacAlgSHA256
import platform.CoreCrypto.kCCModeCTR
import platform.CoreCrypto.kCCPBKDF2
import platform.CoreCrypto.kCCPRFHmacAlgSHA256
import platform.CoreCrypto.kCCSuccess
import platform.posix.arc4random_buf

actual object SyncCryptoPlatform {
    actual fun random(n: Int): ByteArray = ByteArray(n).also { out ->
        out.usePinned { arc4random_buf(it.addressOf(0), n.convert()) }
    }

    actual fun pbkdf2(password: String, salt: ByteArray, iterations: Int, length: Int): ByteArray {
        val out = ByteArray(length)
        salt.usePinned { s ->
            out.usePinned { o ->
                val status = CCKeyDerivationPBKDF(
                    kCCPBKDF2, password, password.encodeToByteArray().size.convert(),
                    s.addressOf(0).reinterpret(), salt.size.convert(), kCCPRFHmacAlgSHA256,
                    iterations.convert(), o.addressOf(0).reinterpret(), length.convert(),
                )
                check(status == 0) { "pbkdf2" }
            }
        }
        return out
    }

    actual fun aesCtr(key: ByteArray, iv: ByteArray, data: ByteArray): ByteArray {
        if (data.isEmpty()) return data
        val out = ByteArray(data.size)
        memScoped {
            val ref = alloc<CCCryptorRefVar>()
            val moved = alloc<platform.posix.size_tVar>()
            key.usePinned { k ->
                iv.usePinned { v ->
                    val status = CCCryptorCreateWithMode(
                        kCCEncrypt, kCCModeCTR, kCCAlgorithmAES, 0u, v.addressOf(0), k.addressOf(0), key.size.convert(),
                        null, 0u.convert(), 0, 0u, ref.ptr,
                    )
                    check(status == kCCSuccess) { "aes" }
                }
            }
            data.usePinned { d ->
                out.usePinned { o ->
                    val status = CCCryptorUpdate(ref.value, d.addressOf(0), data.size.convert(), o.addressOf(0), out.size.convert(), moved.ptr)
                    check(status == kCCSuccess) { "aes" }
                }
            }
            CCCryptorRelease(ref.value)
        }
        return out
    }

    actual fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray {
        val out = ByteArray(32)
        key.usePinned { k ->
            data.usePinned { d ->
                out.usePinned { o ->
                    CCHmac(kCCHmacAlgSHA256, k.addressOf(0), key.size.convert(), d.addressOf(0), data.size.convert(), o.addressOf(0))
                }
            }
        }
        return out
    }
}
