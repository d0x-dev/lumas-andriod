package com.lumas.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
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
import com.lumas.app.data.ModelOption
import com.lumas.app.ui.components.LumasMark
import com.lumas.app.ui.theme.LocalLumasPalette

@Composable
fun ChatScreen(
    messages: List<ChatMessage>,
    userName: String,
    activeModel: ModelOption?,
    isGenerating: Boolean,
    onSend: (String) -> Unit,
    onStop: () -> Unit,
    onOpenModelPicker: () -> Unit,
    onOpenProviders: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLumasPalette.current
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, messages.lastOrNull()?.content?.length) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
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
                onPickPrompt = { prompt ->
                    inputText = prompt
                },
                onOpenProviders = onOpenProviders,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                items(items = messages, key = { it.id }) { msg ->
                    val isLastStreaming = isGenerating && msg.id == messages.lastOrNull()?.id
                    MessageBubble(
                        message = msg,
                        isStreaming = isLastStreaming
                    )
                }
            }
        }

        ComposerBar(
            text = inputText,
            onTextChange = { inputText = it },
            activeModel = activeModel,
            isGenerating = isGenerating,
            onSend = {
                val toSend = inputText
                if (toSend.isNotBlank()) {
                    inputText = ""
                    onSend(toSend)
                }
            },
            onStop = onStop,
            onOpenModelPicker = onOpenModelPicker
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SessionStartView(
    userName: String,
    hasActiveModel: Boolean,
    onPickPrompt: (String) -> Unit,
    onOpenProviders: () -> Unit,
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
                label = "Write Kotlin code",
                onClick = { onPickPrompt("Write a clean Kotlin coroutine example with timeout handling.") }
            )
            StarterChip(
                label = "Explain a concept",
                onClick = { onPickPrompt("Explain how SSE streaming works in LLM APIs.") }
            )
            StarterChip(
                label = "Brainstorm ideas",
                onClick = { onPickPrompt("Give me 5 focused Android app ideas I can build this weekend.") }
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
    isStreaming: Boolean
) {
    val palette = LocalLumasPalette.current
    val clipboard = LocalClipboardManager.current
    var showReasoning by remember { mutableStateOf(false) }

    if (message.role == ChatRole.USER) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.CenterEnd
        ) {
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
    } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 12.dp)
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

            if (message.content.isNotBlank()) {
                SelectionContainer {
                    Text(
                        text = message.content,
                        color = palette.text,
                        fontSize = 15.sp,
                        lineHeight = 23.sp
                    )
                }
            } else if (isStreaming && message.error == null) {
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
                    Text("Thinking…", fontSize = 13.sp, color = palette.muted)
                }
            }

            if (message.error != null) {
                Spacer(Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.danger.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, palette.danger.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = message.error,
                        color = palette.danger,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (message.content.isNotBlank() && !isStreaming) {
                Row(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.Start
                ) {
                    IconButton(
                        onClick = { clipboard.setText(AnnotatedString(message.content)) },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy response",
                            tint = palette.dim,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ComposerBar(
    text: String,
    onTextChange: (String) -> Unit,
    activeModel: ModelOption?,
    isGenerating: Boolean,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onOpenModelPicker: () -> Unit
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
                                text = activeModel?.let { "${it.providerName} · ${it.modelId}" } ?: "Select model",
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

                    Spacer(Modifier.width(10.dp))

                    val canSend = text.isNotBlank() && !isGenerating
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
