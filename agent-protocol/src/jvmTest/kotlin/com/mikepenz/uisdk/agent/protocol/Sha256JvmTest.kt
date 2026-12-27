package com.mikepenz.uisdk.agent.protocol

import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals

class Sha256JvmTest {
    /** Every length around the padding boundaries, against the JDK. */
    @Test
    fun agreesWithTheJdk() {
        val random = Random(1)
        for (length in 0..200) {
            val data = random.nextBytes(length)
            val key = random.nextBytes(1 + length % 150)
            assertContentEquals(MessageDigest.getInstance("SHA-256").digest(data), sha256(data), "$length bytes")
            val mac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key, "HmacSHA256")) }
            assertContentEquals(mac.doFinal(data), hmacSha256(key, data), "$length bytes, ${key.size} byte key")
        }
    }
}
