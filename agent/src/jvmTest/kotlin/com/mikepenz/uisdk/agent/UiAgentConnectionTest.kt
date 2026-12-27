@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.v2.runComposeUiTest
import com.mikepenz.uisdk.agent.protocol.AgentEndpoint
import com.mikepenz.uisdk.agent.protocol.AgentHandshake
import com.mikepenz.uisdk.agent.protocol.AgentMessage
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.CompletableFuture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class UiAgentConnectionTest {
    @Test
    fun aTokenSourceMadeDuringCompositionKeepsTheConnectionAndIsAskedAsItIsNow() = runComposeUiTest {
        ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { server ->
            server.soTimeout = 10_000
            var token by mutableStateOf("first")
            setContent {
                val agent = rememberUiAgent()
                val current = token
                // Another lambda on every recomposition.
                UiAgentConnection(agent, AgentEndpoint(port = server.localPort) { current }, "app")
            }
            waitForIdle()
            // The socket is used off the test's thread, which the connection needs.
            val accepted = CompletableFuture.supplyAsync {
                val socket = server.accept().apply { soTimeout = 10_000 }
                val reader = socket.getInputStream().bufferedReader()
                Triple(socket, reader, assertIs<AgentMessage.Hello>(AgentMessage.decode(reader.readLine())))
            }
            waitUntil(timeoutMillis = 20_000) { accepted.isDone }
            val (socket, reader, hello) = accepted.get()
            socket.use {
                token = "second"
                waitForIdle()
                val nonce = AgentHandshake.newNonce()
                val auth = AgentMessage.Auth(nonce, AgentHandshake.hostProof("second", hello.nonce, nonce))
                socket.getOutputStream().write("${auth.encode()}\n".encodeToByteArray())
                val answer = CompletableFuture.supplyAsync { reader.readLine().orEmpty() }
                waitUntil(timeoutMillis = 20_000) { answer.isDone }
                val ready = assertIs<AgentMessage.Ready>(AgentMessage.decode(answer.get()), "the same connection answers")
                assertEquals(AgentHandshake.appProof("second", nonce, hello.nonce), ready.proof)
            }
        }
    }
}
