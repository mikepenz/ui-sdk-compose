package com.mikepenz.uisdk.agent.host

import com.mikepenz.uisdk.agent.protocol.AgentEndpoint
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.PosixFilePermissions
import java.security.SecureRandom

/** A new random token: 256 bits, as hex. */
internal fun newToken(): String = ByteArray(32).also(SecureRandom()::nextBytes).toHexString()

/** `~/.ui-sdk-agent/token`, with `-<port>` for another port than the default: hosts on different ports keep their own. */
internal fun defaultTokenFile(port: Int): Path {
    val name = if (port == AgentEndpoint.DEFAULT_PORT) "token" else "token-$port"
    return Path.of(System.getProperty("user.home"), ".ui-sdk-agent", name)
}

/** Puts [token] into [file], replacing what is there with a file only its owner can read. */
internal fun writeToken(file: Path, token: String) {
    val posix = "posix" in file.fileSystem.supportedFileAttributeViews()
    val directory = file.toAbsolutePath().parent
    if (posix) {
        Files.createDirectories(directory, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")))
    } else {
        Files.createDirectories(directory)
    }
    // Temporary files are created owner-only; moving keeps that and never exposes a half-written token.
    val temporary = Files.createTempFile(directory, "token", null)
    try {
        Files.writeString(temporary, token)
        Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE)
    } finally {
        Files.deleteIfExists(temporary)
    }
}
