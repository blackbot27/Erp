package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AuditLogEntity
import com.example.ui.AiUiState
import com.example.ui.theme.Amber100
import com.example.ui.theme.Amber600
import com.example.ui.theme.Navy900

@Composable
fun MerchaiAiScreen(
    aiState: AiUiState,
    auditLogs: List<AuditLogEntity>,
    onAskAi: (String) -> Unit,
    onConfirmAction: (String) -> Unit
) {
    var prompt by remember { mutableStateOf("") }
    var pendingConfirmationSummary by remember { mutableStateOf<String?>(null) }

    val quickPrompts = listOf(
        "Show all delayed orders",
        "Calculate the FOB of PO-1001",
        "Show fabric consumption",
        "Show today's production performance",
        "Which orders have shipment risks?",
        "Prepare a professional buyer email",
        "Show pending fabric approvals",
        "Inventory forecast & low stock"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Amber100),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Info, contentDescription = "Notice", tint = Amber600)
                        Column {
                            Text(
                                "Placeholder AI Mode — Firebase Required for Live Gemini",
                                fontWeight = FontWeight.Bold,
                                color = Navy900,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                "AI queries currently return clearly labeled sample responses computed strictly from your factory's local Room ERP database. Enable Firebase AI Logic to connect live Gemini models.",
                                color = Navy900,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }

            item {
                SectionHeader(
                    title = "MERCHAI Intelligence",
                    subtitle = "Authorized tenant ERP queries & action audit"
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    quickPrompts.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { q ->
                                AssistChip(
                                    onClick = { prompt = q; onAskAi(q) },
                                    label = { Text(q, maxLines = 1) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            item {
                when (aiState) {
                    AiUiState.Idle -> EmptyStateCard(
                        icon = Icons.Default.AutoAwesome,
                        title = "Ready for Factory Queries",
                        message = "Tap a quick prompt or ask about orders, costing, production efficiency, shipment risks, or buyer emails."
                    )
                    AiUiState.Loading -> Box(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                    is AiUiState.Error -> Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.12f))
                    ) {
                        Text(aiState.message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(14.dp))
                    }
                    is AiUiState.Success -> ElevatedCard(shape = RoundedCornerShape(16.dp)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(aiState.response.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                StatusPill("Placeholder Sample", Amber100, Amber600)
                            }
                            Text(aiState.response.body, style = MaterialTheme.typography.bodyMedium)
                            if (aiState.response.requiresConfirmation && !aiState.response.suggestedActionLabel.isNullOrBlank()) {
                                Button(
                                    onClick = {
                                        pendingConfirmationSummary = aiState.response.pendingActionSummary ?: aiState.response.title
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(aiState.response.suggestedActionLabel)
                                }
                            }
                        }
                    }
                }
            }

            val aiLogs = auditLogs.filter { it.isAiAction }
            item {
                SectionHeader(title = "AI Action Audit Log", subtitle = "${aiLogs.size} audited AI interactions")
            }
            items(aiLogs.take(12), key = { it.id }) { log ->
                OutlinedCard(shape = RoundedCornerShape(12.dp)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                        Text("${log.action} • ${log.actorEmail}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                        Text(log.details, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        Surface(tonalElevation = 2.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    placeholder = { Text("Ask MERCHAI Intelligence...") },
                    modifier = Modifier.weight(1f).testTag("ai_prompt_input"),
                    singleLine = true
                )
                Button(
                    onClick = { onAskAi(prompt) },
                    modifier = Modifier.height(54.dp).testTag("ai_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Ask AI")
                }
            }
        }
    }

    pendingConfirmationSummary?.let { summary ->
        AlertDialog(
            onDismissRequest = { pendingConfirmationSummary = null },
            title = { Text("Confirm AI Action") },
            text = { Text("MERCHAI Intelligence requires confirmation before recording:\n\n$summary") },
            confirmButton = {
                Button(onClick = {
                    onConfirmAction(summary)
                    pendingConfirmationSummary = null
                }) { Text("Confirm & Audit") }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirmationSummary = null }) { Text("Cancel") }
            }
        )
    }
}
