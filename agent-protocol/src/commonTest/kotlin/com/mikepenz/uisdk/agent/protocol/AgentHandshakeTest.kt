package com.mikepenz.uisdk.agent.protocol

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

private fun bytes(value: Int, count: Int) = ByteArray(count) { value.toByte() }

class AgentHandshakeTest {
    /** FIPS 180-4 examples: empty, one block, a message that pads into a second block, and many blocks. */
    @Test
    fun sha256MatchesThePublishedExamples() {
        listOf(
            "" to "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            "abc" to "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            "abcdbcdecdefdefgefghfghighijhijkijkljklmklmnlmnomnopnopq" to
                "248d6a61d20638b8e5c026930c3e6039a33ce45964ff2167f6ecedd419db06c1",
            "a".repeat(1_000_000) to "cdc76e5c9914fb9281a1c7e284d73e67f1809a48a497200e046d39ccc7112cd0",
        ).forEach { (input, digest) ->
            assertEquals(digest, sha256(input.encodeToByteArray()).toHexString(), "${input.length} bytes")
        }
    }

    /** RFC 4231, test cases 1 to 7. Case 5 publishes the first 128 bits only. */
    @Test
    fun hmacSha256MatchesRfc4231() {
        val longKey = bytes(0xaa, 131)
        listOf(
            Triple(bytes(0x0b, 20), "Hi There".encodeToByteArray(), "b0344c61d8db38535ca8afceaf0bf12b881dc200c9833da726e9376c2e32cff7"),
            Triple(
                "Jefe".encodeToByteArray(),
                "what do ya want for nothing?".encodeToByteArray(),
                "5bdcc146bf60754e6a042426089575c75a003f089d2739839dec58b964ec3843",
            ),
            Triple(bytes(0xaa, 20), bytes(0xdd, 50), "773ea91e36800e46854db8ebd09181a72959098b3ef8c122d9635514ced565fe"),
            Triple(
                ByteArray(25) { (it + 1).toByte() },
                bytes(0xcd, 50),
                "82558a389a443c0ea4cc819899f2083a85f0faa3e578f8077a2e3ff46729665b",
            ),
            Triple(bytes(0x0c, 20), "Test With Truncation".encodeToByteArray(), "a3b6167473100ee06e0c796c2955552b"),
            Triple(
                longKey,
                "Test Using Larger Than Block-Size Key - Hash Key First".encodeToByteArray(),
                "60e431591ee0b67f0d8a26aacbf5b77f8e0bc6213728c5140546040f0ee37f54",
            ),
            Triple(
                longKey,
                (
                    "This is a test using a larger than block-size key and a larger than block-size data. " +
                        "The key needs to be hashed before being used by the HMAC algorithm."
                    ).encodeToByteArray(),
                "9b09ffa71b942fcb27635fbcd5b0e944bfdc63644f0713938a7f51535c3a35e2",
            ),
        ).forEachIndexed { case, (key, data, mac) ->
            assertEquals(mac, hmacSha256(key, data).toHexString().take(mac.length), "case ${case + 1}")
        }
    }

    private val appNonce = "0".repeat(62) + "01"
    private val hostNonce = "f".repeat(64)

    /** The wire format, computed independently: `HMAC-SHA256(token, "role|first|second")` in lowercase hex. */
    @Test
    fun proofsHaveTheDocumentedForm() {
        assertEquals(
            "73a3444ed8e1d5afb967ff97c6a08006dac575b4269e92a532e82d2c78f52eec",
            AgentHandshake.hostProof("test-token", appNonce, hostNonce),
        )
        assertEquals(
            "3f517fd7745ea3c56009b8a37a5790e39ddc85863f71b0ea46e978b4d8be5d4c",
            AgentHandshake.appProof("test-token", hostNonce, appNonce),
        )
    }

    @Test
    fun aProofBelongsToOneDirectionTokenAndPairOfNonces() {
        val proof = AgentHandshake.hostProof("token", appNonce, hostNonce)
        assertNotEquals(proof, AgentHandshake.appProof("token", hostNonce, appNonce))
        assertNotEquals(proof, AgentHandshake.appProof("token", appNonce, hostNonce))
        assertNotEquals(proof, AgentHandshake.hostProof("tokem", appNonce, hostNonce))
        assertNotEquals(proof, AgentHandshake.hostProof("token", hostNonce, appNonce))
        assertFalse(AgentHandshake.matches(proof, proof.dropLast(1)))
        assertFalse(AgentHandshake.matches(proof, proof + "0"))
        assertFalse(AgentHandshake.matches(proof, ""))
        assertTrue(AgentHandshake.matches(proof, proof.toCharArray().concatToString()))
    }

    @Test
    fun noncesAreRandomAndOfOneForm() {
        val nonces = List(8) { AgentHandshake.newNonce() }
        assertEquals(8, nonces.toSet().size)
        nonces.forEach { assertTrue(AgentHandshake.isNonce(it), it) }
        listOf("", "ab", "g".repeat(64), "A".repeat(64), "0".repeat(65), "0".repeat(63) + "|").forEach {
            assertFalse(AgentHandshake.isNonce(it), it)
            // Otherwise fields could be shifted across the separator.
            assertFailsWith<IllegalArgumentException> { AgentHandshake.hostProof("token", it, hostNonce) }
            assertFailsWith<IllegalArgumentException> { AgentHandshake.appProof("token", hostNonce, it) }
        }
    }
}
