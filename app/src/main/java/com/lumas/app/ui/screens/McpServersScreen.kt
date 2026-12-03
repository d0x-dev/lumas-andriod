package com.lumas.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumas.app.data.McpServerRecord
import com.lumas.app.ui.theme.LocalLumasPalette
import java.util.UUID

@Composable
fun McpServersScreen(
    servers: List<McpServerRecord>,
    fetchingIds: Set<String>,
    notice: String?,
    onDismissNotice: () -> Unit,
    onSaveServer: (McpServerRecord) -> Unit,
    onRemoveServer: (String) -> Unit,
    onFetchTools: (McpServerRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLumasPalette.current
    var editingServer by remember { mutableStateOf<McpServerRecord?>(null) }
    var addingNew by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.app)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp)
            ) {
                Text("MCP Servers", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
                Text(
                    "${servers.count { it.enabled }} active · HTTP / JSON-RPC tools",
                    fontSize = 12.sp,
                    color = palette.muted
                )
            }
            Button(
                onClick = {
                    onDismissNotice()
                    addingNew = true
                },
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.accentInk
                ),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add MCP", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, softWrap = false)
            }
        }

        if (notice != null) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = palette.surfaceRaised,
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 10.dp)
                    .clickable(onClick = onDismissNotice)
            ) {
                Text(notice, fontSize = 12.sp, color = palette.text, modifier = Modifier.padding(10.dp))
            }
        }

        if (servers.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.line),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Default.Extension,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text("No MCP servers configured", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Connect HTTP / Streamable MCP servers so Lumas can discover and call external tools.",
                            fontSize = 13.sp,
                            color = palette.muted
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(items = servers, key = { it.id }) { server ->
                    val isFetching = server.id in fetchingIds
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (server.enabled) palette.surfaceRaised else palette.surface,
                        border = BorderStroke(1.dp, if (server.enabled) palette.accent.copy(alpha = 0.55f) else palette.line),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onDismissNotice()
                                editingServer = server
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .background(if (server.enabled) palette.accent else palette.dim, CircleShape)
                                    )
                                    Text(server.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${server.url} · ${server.cachedTools.size} tools",
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = palette.muted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isFetching) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = palette.accent)
                            } else {
                                Text("Edit", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = palette.accent)
                            }
                        }
                    }
                }
            }
        }
    }

    editingServer?.let { current ->
        val latest = servers.firstOrNull { it.id == current.id } ?: current
        McpEditSheet(
            server = latest,
            fetchingIds = fetchingIds,
            sheetNotice = notice,
            onFetchTools = onFetchTools,
            onSave = {
                onSaveServer(it)
                editingServer = null
            },
            onDelete = {
                onRemoveServer(latest.id)
                editingServer = null
            },
            onDismiss = { editingServer = null }
        )
    }

    if (addingNew) {
        McpEditSheet(
            server = null,
            fetchingIds = fetchingIds,
            sheetNotice = notice,
            onFetchTools = onFetchTools,
            onSave = {
                onSaveServer(it)
                addingNew = false
            },
            onDelete = null,
            onDismiss = { addingNew = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun McpEditSheet(
    server: McpServerRecord?,
    fetchingIds: Set<String>,
    sheetNotice: String?,
    onFetchTools: (McpServerRecord) -> Unit,
    onSave: (McpServerRecord) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    val palette = LocalLumasPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isNew = server == null
    val stableId = remember(server?.id) { server?.id ?: "mcp-${UUID.randomUUID().toString().take(8)}" }
    val isFetching = stableId in fetchingIds

    var name by remember(server?.id) { mutableStateOf(server?.name ?: "") }
    var url by remember(server?.id) { mutableStateOf(server?.url ?: "") }
    var authHeader by remember(server?.id) { mutableStateOf(server?.authHeader ?: "") }
    var enabled by remember(server?.id) { mutableStateOf(server?.enabled ?: true) }
    var showAuth by remember { mutableStateOf(false) }

    val cachedTools = server?.cachedTools.orEmpty()

    fun buildRecord() = McpServerRecord(
        id = stableId,
        name = name.trim().ifEmpty { "MCP Server" },
        url = url.trim(),
        authHeader = authHeader.trim(),
        enabled = enabled,
        cachedTools = cachedTools
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.panel,
        contentColor = palette.text
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isNew) "Add MCP Server" else "Edit ${server?.name}",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.text
                )
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = palette.danger)
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Server Name") },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text("MCP Endpoint URL (https://...)") },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = authHeader,
                onValueChange = { authHeader = it },
                label = { Text("Bearer Token / Auth Header (optional)") },
                singleLine = true,
                visualTransformation = if (showAuth) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showAuth = !showAuth }) {
                        Icon(
                            if (showAuth) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = null,
                            tint = palette.muted
                        )
                    }
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedButton(
                onClick = { onFetchTools(buildRecord()) },
                enabled = !isFetching && url.isNotBlank(),
                border = BorderStroke(1.dp, palette.lineStrong),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isFetching) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = palette.accent)
                } else {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(if (isFetching) "Discovering…" else "Fetch MCP Tools", color = palette.text)
            }

            if (!sheetNotice.isNullOrBlank()) {
                val isErr = sheetNotice.contains("failed", ignoreCase = true)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isErr) palette.danger.copy(alpha = 0.14f) else palette.accent.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, if (isErr) palette.danger.copy(alpha = 0.5f) else palette.accent.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(sheetNotice, fontSize = 12.sp, color = if (isErr) palette.danger else palette.text, modifier = Modifier.padding(10.dp))
                }
            }

            if (cachedTools.isNotEmpty()) {
                Text("Discovered Tools (${cachedTools.size})", fontSize = 12.sp, color = palette.muted)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    cachedTools.forEach { tool ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = palette.surface,
                            border = BorderStroke(1.dp, palette.line)
                        ) {
                            Text(
                                text = tool.name,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = palette.textSoft,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Enable MCP Server", fontWeight = FontWeight.Medium, color = palette.text)
                Switch(
                    checked = enabled,
                    onCheckedChange = { enabled = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.accentInk,
                        checkedTrackColor = palette.accent
                    )
                )
            }

            Button(
                onClick = { onSave(buildRecord()) },
                enabled = url.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.accentInk
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isNew) "Add Server" else "Save", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
