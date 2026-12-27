package com.mikepenz.uisdk.agent.protocol

// SHA-256 (FIPS 180-4) and HMAC (RFC 2104). Written out because no common API offers them synchronously and the module takes
// no dependency for it; checked against the published vectors in `Sha256Test`.

private const val BLOCK_BYTES = 64
private const val DIGEST_WORDS = 8

private val ROUND_CONSTANTS: IntArray = longArrayOf(
    0x428a2f98, 0x71374491, 0xb5c0fbcf, 0xe9b5dba5, 0x3956c25b, 0x59f111f1, 0x923f82a4, 0xab1c5ed5,
    0xd807aa98, 0x12835b01, 0x243185be, 0x550c7dc3, 0x72be5d74, 0x80deb1fe, 0x9bdc06a7, 0xc19bf174,
    0xe49b69c1, 0xefbe4786, 0x0fc19dc6, 0x240ca1cc, 0x2de92c6f, 0x4a7484aa, 0x5cb0a9dc, 0x76f988da,
    0x983e5152, 0xa831c66d, 0xb00327c8, 0xbf597fc7, 0xc6e00bf3, 0xd5a79147, 0x06ca6351, 0x14292967,
    0x27b70a85, 0x2e1b2138, 0x4d2c6dfc, 0x53380d13, 0x650a7354, 0x766a0abb, 0x81c2c92e, 0x92722c85,
    0xa2bfe8a1, 0xa81a664b, 0xc24b8b70, 0xc76c51a3, 0xd192e819, 0xd6990624, 0xf40e3585, 0x106aa070,
    0x19a4c116, 0x1e376c08, 0x2748774c, 0x34b0bcb5, 0x391c0cb3, 0x4ed8aa4a, 0x5b9cca4f, 0x682e6ff3,
    0x748f82ee, 0x78a5636f, 0x84c87814, 0x8cc70208, 0x90befffa, 0xa4506ceb, 0xbef9a3f7, 0xc67178f2,
).let { constants -> IntArray(constants.size) { constants[it].toInt() } }

internal fun sha256(input: ByteArray): ByteArray {
    // The message, a 1 bit, zeros, and the bit length in the last 8 bytes of a whole number of blocks.
    val padded = input.copyOf((input.size + 8) / BLOCK_BYTES * BLOCK_BYTES + BLOCK_BYTES)
    padded[input.size] = 0x80.toByte()
    val bits = input.size.toLong() * 8
    for (i in 0 until 8) padded[padded.size - 1 - i] = (bits ushr (8 * i)).toByte()

    val state = intArrayOf(
        0x6a09e667, 0xbb67ae85.toInt(), 0x3c6ef372, 0xa54ff53a.toInt(),
        0x510e527f, 0x9b05688c.toInt(), 0x1f83d9ab, 0x5be0cd19,
    )
    val schedule = IntArray(BLOCK_BYTES)
    val working = IntArray(DIGEST_WORDS)
    for (block in padded.indices step BLOCK_BYTES) {
        for (t in 0 until 16) {
            var word = 0
            for (i in 0 until 4) word = (word shl 8) or (padded[block + t * 4 + i].toInt() and 0xFF)
            schedule[t] = word
        }
        for (t in 16 until BLOCK_BYTES) {
            val x = schedule[t - 15]
            val y = schedule[t - 2]
            val s0 = x.rotateRight(7) xor x.rotateRight(18) xor (x ushr 3)
            val s1 = y.rotateRight(17) xor y.rotateRight(19) xor (y ushr 10)
            schedule[t] = schedule[t - 16] + s0 + schedule[t - 7] + s1
        }
        state.copyInto(working)
        for (t in 0 until BLOCK_BYTES) {
            val (a, b, c, d) = working
            val e = working[4]
            val f = working[5]
            val g = working[6]
            val sum1 = e.rotateRight(6) xor e.rotateRight(11) xor e.rotateRight(25)
            val choose = (e and f) xor (e.inv() and g)
            val t1 = working[7] + sum1 + choose + ROUND_CONSTANTS[t] + schedule[t]
            val sum0 = a.rotateRight(2) xor a.rotateRight(13) xor a.rotateRight(22)
            val majority = (a and b) xor (a and c) xor (b and c)
            working.copyInto(working, destinationOffset = 1, startIndex = 0, endIndex = DIGEST_WORDS - 1)
            working[4] = d + t1
            working[0] = t1 + sum0 + majority
        }
        for (i in 0 until DIGEST_WORDS) state[i] += working[i]
    }
    return ByteArray(DIGEST_WORDS * 4) { (state[it / 4] ushr (24 - 8 * (it % 4))).toByte() }
}

internal fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray {
    val block = (if (key.size > BLOCK_BYTES) sha256(key) else key).copyOf(BLOCK_BYTES)
    val inner = ByteArray(BLOCK_BYTES) { (block[it].toInt() xor 0x36).toByte() }
    val outer = ByteArray(BLOCK_BYTES) { (block[it].toInt() xor 0x5c).toByte() }
    return sha256(outer + sha256(inner + data))
}
