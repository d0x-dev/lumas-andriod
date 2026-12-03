package com.lumas.app.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumas.app.data.SshAuthType
import com.lumas.app.data.SshServerRecord
import com.lumas.app.ui.theme.LocalLumasPalette
import java.util.UUID

@Composable
fun SshServersScreen(
    servers: List<SshServerRecord>,
    testingServerIds: Set<String>,
    notice: String?,
    onDismissNotice: () -> Unit,
    onSaveServer: (SshServerRecord) -> Unit,
    onRemoveServer: (String) -> Unit,
    onTestServer: (SshServerRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLumasPalette.current
    var editingServer by remember { mutableStateOf<SshServerRecord?>(null) }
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
                Text(
                    text = "SSH Servers",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.text
                )
                Text(
                    text = "${servers.count { it.enabled }} active · AI can run commands",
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
                Text("Add SSH", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, softWrap = false)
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
                Text(
                    text = notice,
                    fontSize = 12.sp,
                    color = palette.text,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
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
                            imageVector = Icons.Default.Terminal,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "No SSH servers configured",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.text
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Add one or more servers with password or SSH key pair so the AI can run commands and manage them for you.",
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
                    val isTesting = server.id in testingServerIds
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (server.enabled) palette.surfaceRaised else palette.surface,
                        border = BorderStroke(
                            1.dp,
                            if (server.enabled) palette.accent.copy(alpha = 0.55f) else palette.line
                        ),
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
                                            .background(
                                                if (server.enabled) palette.accent else palette.dim,
                                                CircleShape
                                            )
                                    )
                                    Text(
                                        text = server.name,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.text
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = palette.surfaceSoft,
                                        border = BorderStroke(1.dp, palette.line)
                                    ) {
                                        Text(
                                            text = server.authType.label,
                                            fontSize = 10.sp,
                                            color = palette.muted,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${server.username}@${server.host}:${server.port}",
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = palette.muted
                                )
                            }
                            if (isTesting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = palette.accent
                                )
                            } else {
                                Text(
                                    text = "Edit",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.accent
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editingServer?.let { current ->
        SshEditSheet(
            server = current,
            testingServerIds = testingServerIds,
            testNotice = notice,
            onTest = onTestServer,
            onSave = {
                onSaveServer(it)
                editingServer = null
            },
            onDelete = {
                onRemoveServer(current.id)
                editingServer = null
            },
            onDismiss = { editingServer = null }
        )
    }

    if (addingNew) {
        SshEditSheet(
            server = null,
            testingServerIds = testingServerIds,
            testNotice = notice,
            onTest = onTestServer,
            onSave = {
                onSaveServer(it)
                addingNew = false
            },
            onDelete = null,
            onDismiss = { addingNew = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SshEditSheet(
    server: SshServerRecord?,
    testingServerIds: Set<String>,
    testNotice: String?,
    onTest: (SshServerRecord) -> Unit,
    onSave: (SshServerRecord) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    val palette = LocalLumasPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isNew = server == null
    val stableId = remember(server) { server?.id ?: "ssh-${UUID.randomUUID().toString().take(8)}" }
    val isTesting = stableId in testingServerIds

    var name by remember(server) { mutableStateOf(server?.name ?: "") }
    var host by remember(server) { mutableStateOf(server?.host ?: "") }
    var portText by remember(server) { mutableStateOf((server?.port ?: 22).toString()) }
    var username by remember(server) { mutableStateOf(server?.username ?: "root") }
    var authType by remember(server) { mutableStateOf(server?.authType ?: SshAuthType.PASSWORD) }
    var password by remember(server) { mutableStateOf(server?.password ?: "") }
    var privateKey by remember(server) { mutableStateOf(server?.privateKey ?: "") }
    var passphrase by remember(server) { mutableStateOf(server?.passphrase ?: "") }
    var enabled by remember(server) { mutableStateOf(server?.enabled ?: true) }
    var showSecret by remember { mutableStateOf(false) }
    var importedKeyName by remember(server) { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    val keyFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val fileName = context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (cursor.moveToFirst() && nameIdx >= 0) cursor.getString(nameIdx) else null
                } ?: "key file"
                val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (!content.isNullOrBlank()) {
                    privateKey = content.trim()
                    importedKeyName = fileName
                }
            }
        }
    }

    fun buildRecord(): SshServerRecord {
        return SshServerRecord(
            id = stableId,
            name = name.trim().ifEmpty { host.trim().ifEmpty { "SSH Server" } },
            host = host.trim(),
            port = portText.toIntOrNull()?.coerceIn(1, 65535) ?: 22,
            username = username.trim(),
            authType = authType,
            password = password,
            privateKey = privateKey.trim(),
            passphrase = passphrase,
            enabled = enabled
        )
    }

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
                    text = if (isNew) "Add SSH Server" else "Edit ${server?.name}",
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
                label = { Text("Server Name (e.g. prod-vps)") },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it },
                    label = { Text("Host / IP") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(2f)
                )
                OutlinedTextField(
                    value = portText,
                    onValueChange = { portText = it.filter { c -> c.isDigit() } },
                    label = { Text("Port") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text("Username") },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Text("Authentication", fontSize = 12.sp, color = palette.muted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SshAuthType.entries.forEach { type ->
                    FilterChip(
                        selected = authType == type,
                        onClick = { authType = type },
                        label = { Text(type.label, fontSize = 12.sp) }
                    )
                }
            }

            if (authType == SshAuthType.PASSWORD) {
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showSecret = !showSecret }) {
                            Icon(
                                imageVector = if (showSecret) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = null,
                                tint = palette.muted
                            )
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                OutlinedButton(
                    onClick = { keyFilePicker.launch(arrayOf("*/*")) },
                    border = BorderStroke(1.dp, palette.lineStrong),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        Icons.Default.FileOpen,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = importedKeyName?.let { "Imported: $it" } ?: "Import .pem / .psk / Key File",
                        color = palette.text
                    )
                }
                OutlinedTextField(
                    value = privateKey,
                    onValueChange = {
                        privateKey = it
                        importedKeyName = null
                    },
                    label = { Text("Private Key (PEM / OpenSSH / PSK)") },
                    minLines = 4,
                    maxLines = 8,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text("Key Passphrase (optional)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedButton(
                onClick = { onTest(buildRecord()) },
                enabled = !isTesting && host.isNotBlank() && username.isNotBlank(),
                border = BorderStroke(1.dp, palette.lineStrong),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isTesting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = palette.accent
                    )
                } else {
                    Icon(
                        Icons.Default.Terminal,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(if (isTesting) "Testing…" else "Test Connection", color = palette.text)
            }

            if (!testNotice.isNullOrBlank()) {
                val isErr = testNotice.contains("failed", ignoreCase = true) ||
                    testNotice.contains("error", ignoreCase = true)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isErr) palette.danger.copy(alpha = 0.14f) else palette.accent.copy(alpha = 0.14f),
                    border = BorderStroke(
                        1.dp,
                        if (isErr) palette.danger.copy(alpha = 0.5f) else palette.accent.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = testNotice,
                        fontSize = 12.sp,
                        color = if (isErr) palette.danger else palette.text,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Allow AI Access", fontWeight = FontWeight.Medium, color = palette.text)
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
                enabled = host.isNotBlank() && username.isNotBlank(),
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
