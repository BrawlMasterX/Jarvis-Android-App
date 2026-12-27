package com.example.jarvis.tools

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue

/**
 * Freigabe-Dialog für die KI: Erscheint automatisch, sobald die KI ein Werkzeug
 * einer Sicherheitsstufe nutzen will, deren Modus auf [ToolApprovalMode.ASK] steht.
 *
 * Der Host beobachtet [ToolSecurityManager.pendingApproval] und muss daher im
 * Haupt-UI gemountet sein (siehe MainActivity.setContent).
 */
@Composable
fun ToolApprovalDialogHost() {
    val pending by ToolSecurityManager.pendingApproval.collectAsState()
    val request = pending ?: return

    AlertDialog(
        onDismissRequest = { ToolSecurityManager.resolve(ToolApprovalDecision.DENY) },
        title = { Text("Werkzeug-Freigabe") },
        text = {
            Text(
                "Die KI möchte das Werkzeug <${request.tag}> nutzen.\n" +
                    "Sicherheitsstufe ${request.level.level} — ${request.level.label}.\n\n" +
                    request.description
            )
        },
        confirmButton = {
            TextButton(onClick = { ToolSecurityManager.resolve(ToolApprovalDecision.ALLOW_ONCE) }) {
                Text("Erlauben")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { ToolSecurityManager.resolve(ToolApprovalDecision.ALWAYS_ALLOW) }) {
                    Text("Immer erlauben")
                }
                TextButton(onClick = { ToolSecurityManager.resolve(ToolApprovalDecision.DENY) }) {
                    Text("Ablehnen")
                }
            }
        }
    )
}