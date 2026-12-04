package com.lumas.app.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumas.app.data.ChatMessage
import com.lumas.app.data.ChatRole
import com.lumas.app.data.ImageAttachment
import com.lumas.app.data.LinkAttachment
import com.lumas.app.data.ModelOption
import com.lumas.app.data.SshExecutionLog
import com.lumas.app.data.ToolExecutionLog
import com.lumas.app.ui.components.LumasMark
import com.lumas.app.ui.components.MarkdownText
import com.lumas.app.ui.theme.LocalLumasPalette
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.util.UUID

@Composable
fun ChatScreen(
    messages: List<ChatMessage>,
    userName: String,
    activeModel: ModelOption?,
    activeSshCount: Int,
    isGenerating: Boolean,
    retryStatus: String?,
    onSend: (String, List<ImageAttachment>, List<LinkAttachment>) -> Unit,
    onStop: () -> Unit,
    onRetry: () -> Unit,
    onOpenModelPicker: () -> Unit,
    onOpenProviders: () -> Unit,
    onOpenSsh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLumasPalette.current
    val context = LocalContext.current
    var inputText by remember { mutableStateOf("") }
    var attachedImages by remember { mutableStateOf<List<ImageAttachment>>(emptyList()) }
    var attachedLinks by remember { mutableStateOf<List<LinkAttachment>>(emptyList()) }
    var showLinkDialog by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val isAtBottom by remember {
        derivedStateOf {
            val layout = listState.layoutInfo
            val total = layout.totalItemsCount
            if (total == 0) true
            else {
                val last = layout.visibleItemsInfo.lastOrNull() ?: return@derivedStateOf true
                last.index >= total - 1 && (last.offset + last.size) <= (layout.viewportEndOffset + 32)
            }
        }
    }

    var shouldAutoScroll by remember { mutableStateOf(true) }

    LaunchedEffect(listState.isScrollInProgress, isAtBottom) {
        if (listState.isScrollInProgress && !isAtBottom) {
            shouldAutoScroll = false
        } else if (!listState.isScrollInProgress && isAtBottom) {
            shouldAutoScroll = true
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(4)
    ) { uris ->
        if (uris.isNotEmpty()) {
            val loaded = uris.mapNotNull { uri -> decodeAndEncodeImage(context, uri) }
            attachedImages = (attachedImages + loaded).take(4)
        }
    }

    LaunchedEffect(
        messages.size,
        messages.lastOrNull()?.content?.length,
        messages.lastOrNull()?.sshLogs?.size
    ) {
        if (messages.isNotEmpty() && shouldAutoScroll && !listState.isScrollInProgress) {
            listState.scrollToItem(messages.lastIndex, Int.MAX_VALUE)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.app)
            .imePadding()
    ) {
        if (messages.isEmpty()) {
            SessionStartView(
                userName = userName,
                hasActiveModel = activeModel != null,
                activeSshCount = activeSshCount,
                onPickPrompt = { prompt -> inputText = prompt },
                onOpenProviders = onOpenProviders,
                onOpenSsh = onOpenSsh,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
        } else {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(items = messages, key = { it.id }) { msg ->
                        val isLast = msg.id == messages.lastOrNull()?.id
                        val isLastStreaming = isGenerating && isLast
                        MessageBubble(
                            message = msg,
                            isStreaming = isLastStreaming,
                            isLastMessage = isLast,
                            retryStatus = if (isLastStreaming) retryStatus else null,
                            onRetry = onRetry
                        )
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = !isAtBottom,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = palette.surfaceRaised,
                        border = BorderStroke(1.dp, palette.lineStrong),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .size(40.dp)
                            .clickable {
                                shouldAutoScroll = true
                                scope.launch {
                                    if (messages.isNotEmpty()) {
                                        listState.animateScrollToItem(messages.lastIndex, Int.MAX_VALUE)
                                    }
                                }
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = "Scroll to bottom",
                                tint = palette.text,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }

        ComposerBar(
            text = inputText,
            onTextChange = { inputText = it },
            attachedImages = attachedImages,
            attachedLinks = attachedLinks,
            onRemoveImage = { id -> attachedImages = attachedImages.filterNot { it.id == id } },
            onRemoveLink = { id -> attachedLinks = attachedLinks.filterNot { it.id == id } },
            onAttachImage = {
                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onAttachLink = { showLinkDialog = true },
            activeModel = activeModel,
            activeSshCount = activeSshCount,
            isGenerating = isGenerating,
            onSend = {
                val toSend = inputText
                val imgs = attachedImages
                val lnks = attachedLinks
                if (toSend.isNotBlank() || imgs.isNotEmpty() || lnks.isNotEmpty()) {
                    inputText = ""
                    attachedImages = emptyList()
                    attachedLinks = emptyList()
                    shouldAutoScroll = true
                    onSend(toSend, imgs, lnks)
                }
            },
            onStop = onStop,
            onOpenModelPicker = onOpenModelPicker,
            onOpenSsh = onOpenSsh
        )
    }

    if (showLinkDialog) {
        AttachLinkDialog(
            onAdd = { url, title ->
                attachedLinks = attachedLinks + LinkAttachment(
                    id = UUID.randomUUID().toString(),
                    url = url,
                    title = title
                )
                showLinkDialog = false
            },
            onDismiss = { showLinkDialog = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SessionStartView(
    userName: String,
    hasActiveModel: Boolean,
    activeSshCount: Int,
    onPickPrompt: (String) -> Unit,
    onOpenProviders: () -> Unit,
    onOpenSsh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLumasPalette.current
    Column(
        modifier = modifier.padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LumasMark(modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(14.dp))
        if (userName.isNotBlank()) {
            Text(
                text = "Hi, $userName",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = palette.textSoft
            )
            Spacer(Modifier.height(4.dp))
        }
        Text(
            text = "What should we build?",
            fontSize = 26.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = (-0.5).sp,
            color = palette.text,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!hasActiveModel) {
                StarterChip(
                    label = "Add a provider",
                    accent = true,
                    onClick = onOpenProviders
                )
            }
            StarterChip(
                label = if (activeSshCount > 0) "SSH ($activeSshCount active)" else "Connect SSH",
                accent = activeSshCount > 0,
                onClick = onOpenSsh
            )
            StarterChip(
                label = "Check server health",
                onClick = { onPickPrompt("Check disk usage, memory, and running services on my SSH server.") }
            )
            StarterChip(
                label = "Write Kotlin code",
                onClick = { onPickPrompt("Write a clean Kotlin coroutine example with timeout handling.") }
            )
        }
    }
}

@Composable
private fun StarterChip(
    label: String,
    accent: Boolean = false,
    onClick: () -> Unit
) {
    val palette = LocalLumasPalette.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (accent) palette.accent.copy(alpha = 0.14f) else palette.surfaceSoft,
        border = BorderStroke(
            1.dp,
            if (accent) palette.accent.copy(alpha = 0.6f) else palette.line
        ),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (accent) {
                Icon(
                    imageVector = Icons.Default.Hub,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = label,
                fontSize = 13.sp,
                color = if (accent) palette.accent else palette.muted
            )
        }
    }
}

@Composable
private fun MessageBubble(
    message: ChatMessage,
    isStreaming: Boolean,
    isLastMessage: Boolean,
    retryStatus: String?,
    onRetry: () -> Unit
) {
    val palette = LocalLumasPalette.current
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    var showReasoning by remember { mutableStateOf(false) }

    if (message.role == ChatRole.USER) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (message.images.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    message.images.forEach { img ->
                        val bmp = remember(img.id) { decodeBase64Bitmap(img.base64Data) }
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = img.fileName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(96.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        }
                    }
                }
            }

            if (message.links.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    message.links.forEach { link ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = palette.surface,
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.5f)),
                            modifier = Modifier.clickable {
                                runCatching { uriHandler.openUri(link.url) }
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    Icons.Default.Link,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = link.title.ifBlank { link.url },
                                    fontSize = 12.sp,
                                    color = palette.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 220.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (message.content.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.surfaceRaised,
                    border = BorderStroke(1.dp, palette.lineStrong),
                    modifier = Modifier.widthIn(max = 310.dp)
                ) {
                    SelectionContainer {
                        Text(
                            text = message.content,
                            color = palette.text,
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 8.dp)
        ) {
            if (message.modelLabel.isNotBlank()) {
                Text(
                    text = message.modelLabel,
                    fontSize = 11.sp,
                    color = palette.dim,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(4.dp))
            }

            if (message.reasoning.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.surfaceSoft,
                    border = BorderStroke(1.dp, palette.line),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .clickable { showReasoning = !showReasoning }
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Thinking",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.muted
                            )
                            Icon(
                                imageVector = if (showReasoning) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                tint = palette.muted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        AnimatedVisibility(visible = showReasoning) {
                            Text(
                                text = message.reasoning,
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                fontFamily = FontFamily.Monospace,
                                color = palette.muted,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }
                }
            }

            if (message.sshLogs.isNotEmpty()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    message.sshLogs.forEach { log ->
                        SshLogCard(log = log)
                    }
                }
            }

            if (message.toolLogs.isNotEmpty()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    message.toolLogs.forEach { tlog ->
                        ToolLogCard(log = tlog)
                    }
                }
            }

            val visibleContent = remember(message.content) {
                stripSshExecTags(message.content)
            }

            if (visibleContent.isNotBlank()) {
                SelectionContainer {
                    MarkdownText(markdown = visibleContent)
                }
            } else if (isStreaming && message.error == null && message.sshLogs.none { it.isRunning } && message.toolLogs.none { it.isRunning }) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = palette.accent
                    )
                    Text(
                        text = retryStatus ?: "Thinking…",
                        fontSize = 13.sp,
                        color = if (retryStatus != null) palette.warning else palette.muted
                    )
                }
            }

            if (message.error != null) {
                Spacer(Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.danger.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, palette.danger.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = message.error,
                            color = palette.danger,
                            fontSize = 13.sp
                        )
                        if (isLastMessage && !isStreaming) {
                            Spacer(Modifier.height(8.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = palette.surfaceRaised,
                                border = BorderStroke(1.dp, palette.lineStrong),
                                modifier = Modifier.clickable(onClick = onRetry)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Refresh,
                                        contentDescription = "Retry",
                                        tint = palette.accent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text("Retry", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = palette.text)
                                }
                            }
                        }
                    }
                }
            }

            if (visibleContent.isNotBlank() && !isStreaming) {
                Row(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { clipboard.setText(AnnotatedString(visibleContent)) },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy response",
                            tint = palette.dim,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    if (isLastMessage) {
                        IconButton(
                            onClick = onRetry,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Regenerate response",
                                tint = palette.dim,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SshLogCard(log: SshExecutionLog) {
    val palette = LocalLumasPalette.current
    val clipboard = LocalClipboardManager.current
    var expanded by remember(log.id) { mutableStateOf(true) }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.sidebar,
        border = BorderStroke(
            1.dp,
            when {
                log.isRunning -> palette.accent.copy(alpha = 0.7f)
                log.exitCode == 0 -> palette.accent.copy(alpha = 0.45f)
                else -> palette.warning.copy(alpha = 0.6f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (log.isRunning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = palette.accent
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Terminal,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(
                        text = log.serverName,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textSoft
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (log.isRunning) "Running…" else "exit ${log.exitCode}",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = when {
                            log.isRunning -> palette.accent
                            log.exitCode == 0 -> palette.accent
                            else -> palette.warning
                        }
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = palette.muted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = "$ ${log.command}",
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                fontFamily = FontFamily.Monospace,
                color = palette.text
            )

            AnimatedVisibility(visible = expanded && !log.isRunning && log.output.isNotBlank()) {
                Column(modifier = Modifier.padding(top = 8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = palette.app,
                        border = BorderStroke(1.dp, palette.line),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                SelectionContainer {
                                    Text(
                                        text = log.output,
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = palette.textSoft
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.clickable {
                                        clipboard.setText(AnnotatedString(log.output))
                                    }
                                ) {
                                    Icon(
                                        Icons.Default.ContentCopy,
                                        contentDescription = "Copy output",
                                        tint = palette.dim,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text("Copy output", fontSize = 11.sp, color = palette.dim)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolLogCard(log: ToolExecutionLog) {
    val palette = LocalLumasPalette.current
    var expanded by remember(log.id) { mutableStateOf(true) }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.sidebar,
        border = BorderStroke(
            1.dp,
            when {
                log.isRunning -> palette.accent.copy(alpha = 0.7f)
                log.isError -> palette.warning.copy(alpha = 0.6f)
                else -> palette.accent.copy(alpha = 0.45f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (log.isRunning) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = palette.accent)
                    } else {
                        Icon(
                            imageVector = Icons.Default.Hub,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(
                        text = "${log.kind} · ${log.title}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textSoft
                    )
                }
                Text(
                    text = if (log.isRunning) "Running…" else if (log.isError) "Error" else "Done",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = if (log.isError) palette.warning else palette.accent
                )
            }
            AnimatedVisibility(visible = expanded && !log.isRunning && log.output.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = palette.app,
                    border = BorderStroke(1.dp, palette.line),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    SelectionContainer {
                        Text(
                            text = log.output,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            fontFamily = FontFamily.Monospace,
                            color = palette.textSoft,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }
    }
}

private val sshExecFullRegex = Regex("""<ssh_exec(?:\s+server=["'][^"']*["'])?\s*>.*?</ssh_exec>""", RegexOption.DOT_MATCHES_ALL)
private val sshExecPartialRegex = Regex("""<ssh_exec\b[^>]*>.*$""", RegexOption.DOT_MATCHES_ALL)
private val mcpCallFullRegex = Regex("""<mcp_call\b[^>]*>.*?</mcp_call>""", RegexOption.DOT_MATCHES_ALL)
private val mcpCallPartialRegex = Regex("""<mcp_call\b[^>]*>.*$""", RegexOption.DOT_MATCHES_ALL)
private val selfClosingToolRegex = Regex("""<(?:provider_action|skill_action|mcp_action|phone_action)\b[^>]*?/?>""")
private val selfClosingPartialRegex = Regex("""<(?:provider_action|skill_action|mcp_action|phone_action)\b[^>]*$""")

private fun stripSshExecTags(content: String): String {
    return content
        .replace(sshExecFullRegex, "")
        .replace(sshExecPartialRegex, "")
        .replace(mcpCallFullRegex, "")
        .replace(mcpCallPartialRegex, "")
        .replace(selfClosingToolRegex, "")
        .replace(selfClosingPartialRegex, "")
        .replace(Regex("""\n{3,}"""), "\n\n")
        .trim()
}

@Composable
private fun ComposerBar(
    text: String,
    onTextChange: (String) -> Unit,
    attachedImages: List<ImageAttachment>,
    attachedLinks: List<LinkAttachment>,
    onRemoveImage: (String) -> Unit,
    onRemoveLink: (String) -> Unit,
    onAttachImage: () -> Unit,
    onAttachLink: () -> Unit,
    activeModel: ModelOption?,
    activeSshCount: Int,
    isGenerating: Boolean,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onOpenModelPicker: () -> Unit,
    onOpenSsh: () -> Unit
) {
    val palette = LocalLumasPalette.current

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.lineStrong),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                if (attachedImages.isNotEmpty() || attachedLinks.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        attachedImages.forEach { img ->
                            val bmp = remember(img.id) { decodeBase64Bitmap(img.base64Data) }
                            Box {
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = img.fileName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = palette.sidebar.copy(alpha = 0.85f),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(2.dp)
                                        .size(18.dp)
                                        .clickable { onRemoveImage(img.id) }
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Remove image",
                                        tint = palette.text,
                                        modifier = Modifier.padding(2.dp)
                                    )
                                }
                            }
                        }

                        attachedLinks.forEach { link ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = palette.surfaceSoft,
                                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Link,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = link.title.ifBlank { link.url },
                                        fontSize = 11.sp,
                                        color = palette.textSoft,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 150.dp)
                                    )
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Remove link",
                                        tint = palette.muted,
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clickable { onRemoveLink(link.id) }
                                    )
                                }
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp, vertical = 4.dp)
                ) {
                    if (text.isEmpty()) {
                        Text(
                            text = if (activeModel != null) "Ask anything…" else "Add a provider to start chatting…",
                            color = palette.dim,
                            fontSize = 15.sp
                        )
                    }
                    BasicTextField(
                        value = text,
                        onValueChange = onTextChange,
                        textStyle = TextStyle(
                            color = palette.text,
                            fontSize = 15.sp,
                            lineHeight = 21.sp
                        ),
                        cursorBrush = SolidColor(palette.accent),
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onAttachImage,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Image,
                                contentDescription = "Attach image",
                                tint = palette.muted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = onAttachLink,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Link,
                                contentDescription = "Attach link",
                                tint = palette.muted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        if (activeSshCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = palette.accent.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)),
                                modifier = Modifier.clickable(onClick = onOpenSsh)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Terminal,
                                        contentDescription = "SSH active",
                                        tint = palette.accent,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "$activeSshCount",
                                        fontSize = 11.sp,
                                        color = palette.accent,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.surfaceSoft,
                            border = BorderStroke(1.dp, palette.line),
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .clickable(onClick = onOpenModelPicker)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = activeModel?.modelId ?: "Select model",
                                    fontSize = 12.sp,
                                    color = if (activeModel != null) palette.textSoft else palette.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Choose model",
                                    tint = palette.muted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.width(8.dp))

                    val canSend = (text.isNotBlank() || attachedImages.isNotEmpty() || attachedLinks.isNotEmpty()) && !isGenerating
                    Surface(
                        shape = CircleShape,
                        color = when {
                            isGenerating -> palette.danger
                            canSend -> palette.accent
                            else -> palette.surfaceRaised
                        },
                        modifier = Modifier
                            .size(36.dp)
                            .clickable(enabled = isGenerating || canSend) {
                                if (isGenerating) onStop() else onSend()
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isGenerating) Icons.Default.Stop else Icons.AutoMirrored.Filled.Send,
                                contentDescription = if (isGenerating) "Stop" else "Send",
                                tint = if (isGenerating || canSend) palette.accentInk else palette.dim,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AttachLinkDialog(
    onAdd: (url: String, title: String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLumasPalette.current
    var url by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panel,
        titleContentColor = palette.text,
        title = { Text("Attach Link", fontWeight = FontWeight.SemiBold, fontSize = 17.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("URL (https://...)") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Label (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = url.trim()
                    if (clean.isNotEmpty()) {
                        val normalized = if (clean.startsWith("http://") || clean.startsWith("https://")) {
                            clean
                        } else {
                            "https://$clean"
                        }
                        onAdd(normalized, title.trim())
                    }
                },
                enabled = url.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.accentInk
                )
            ) {
                Text("Attach", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.muted)
            }
        }
    )
}

private fun decodeAndEncodeImage(context: Context, uri: Uri): ImageAttachment? {
    return runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val original = BitmapFactory.decodeStream(stream) ?: return null
            val maxDim = 1400
            val scale = minOf(1f, maxDim.toFloat() / maxOf(original.width, original.height))
            val resized = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    original,
                    (original.width * scale).toInt(),
                    (original.height * scale).toInt(),
                    true
                )
            } else {
                original
            }
            val out = ByteArrayOutputStream()
            resized.compress(Bitmap.CompressFormat.JPEG, 85, out)
            val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            ImageAttachment(
                id = UUID.randomUUID().toString(),
                mimeType = "image/jpeg",
                base64Data = b64,
                fileName = "screenshot.jpg"
            )
        }
    }.getOrNull()
}

private fun decodeBase64Bitmap(base64Data: String): Bitmap? {
    return runCatching {
        val bytes = Base64.decode(base64Data, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()
}
