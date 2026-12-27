package com.mikepenz.uisdk.agent.protocol

private const val NONCE_BYTES = 32

/** [count] bytes from the platform's cryptographically secure generator. */
internal expect fun secureRandomBytes(count: Int): ByteArray

/**
 * How app and host prove to each other that they hold the same token without either sending it.
 *
 * Each side picks a nonce. The host proves itself first with `HMAC-SHA256(token, "host|appNonce|hostNonce")`, then the app
 * with `HMAC-SHA256(token, "app|hostNonce|appNonce")`. A proof is good for one connection and one direction only. Nonces are
 * 64 lowercase hex digits, so the fields cannot run into each other.
 *
 * This authenticates the two ends, it does not protect what they say afterwards.
 */
public object AgentHandshake {
    /** A new random nonce. */
    public fun newNonce(): String = secureRandomBytes(NONCE_BYTES).toHexString()

    /** True when [text] has the form of a nonce. Check a peer's nonce before computing a proof over it. */
    public fun isNonce(text: String): Boolean = text.length == NONCE_BYTES * 2 && text.all { it in '0'..'9' || it in 'a'..'f' }

    /**
     * What the host sends to prove it holds [token].
     *
     * @throws IllegalArgumentException if either nonce is not [isNonce].
     */
    public fun hostProof(token: String, appNonce: String, hostNonce: String): String = proof(token, "host", appNonce, hostNonce)

    /**
     * What the app sends to prove it holds [token].
     *
     * @throws IllegalArgumentException if either nonce is not [isNonce].
     */
    public fun appProof(token: String, hostNonce: String, appNonce: String): String = proof(token, "app", hostNonce, appNonce)

    /** Compares a proof in time that does not depend on where the strings differ. */
    public fun matches(expected: String, actual: String): Boolean {
        var difference = expected.length xor actual.length
        for (i in expected.indices) difference = difference or (expected[i].code xor (if (i < actual.length) actual[i].code else 0))
        return difference == 0
    }

    private fun proof(token: String, role: String, first: String, second: String): String {
        require(isNonce(first) && isNonce(second)) { "Not a nonce" }
        return hmacSha256(token.encodeToByteArray(), "$role|$first|$second".encodeToByteArray()).toHexString()
    }
}
