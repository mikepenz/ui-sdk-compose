package com.mikepenz.uisdk.agent

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.semantics.agentConfirm
import com.mikepenz.uisdk.compose.semantics.agentLabel
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Without `key()`, Compose hands a removed row's element to the next row: the approval must not travel with it. */
class ApprovalRowTest {
    @Test
    fun anApprovalDoesNotMoveToAnotherRow(): TestResult {
        var rows by mutableStateOf(listOf("draft.txt", "taxes.pdf"))
        val deleted = mutableListOf<String>()
        return agentTest(
            Via.Semantics,
            AgentPolicy(allow = { rows = rows.drop(1); true }),
            {
                Column {
                    rows.forEach { name ->
                        Row {
                            BasicText(name)
                            Box(Modifier.size(20.dp).agentLabel("Delete").agentConfirm("Deletes the file").clickable { deleted += name })
                        }
                    }
                }
            },
        ) {
            val first = snapshot().lines().first { "Delete" in it }.trim().substringBefore(' ')
            val reply = act(click(first))
            assertTrue(reply.isError && "changed while waiting" in reply.text, reply.text)
            assertEquals(emptyList(), deleted)
        }
    }
}
