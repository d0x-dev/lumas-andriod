package com.lumas.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lumas.app.data.Conversation
import com.lumas.app.ui.AppPage
import com.lumas.app.ui.LumasViewModel
import com.lumas.app.ui.components.LumasMark
import com.lumas.app.ui.components.ModelPickerSheet
import com.lumas.app.ui.components.OnboardingDialog
import com.lumas.app.ui.screens.ChatScreen
import com.lumas.app.ui.screens.McpServersScreen
import com.lumas.app.ui.screens.ProvidersScreen
import com.lumas.app.ui.screens.SettingsScreen
import com.lumas.app.ui.screens.SkillsScreen
import com.lumas.app.ui.screens.SshServersScreen
import com.lumas.app.ui.theme.LocalLumasPalette
import com.lumas.app.ui.theme.LumasTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: LumasViewModel = viewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        viewModel.refreshAccessibilityStatus()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            LumasTheme(darkTheme = state.settings.darkTheme) {
                LumasAppShell(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun LumasAppShell(viewModel: LumasViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalLumasPalette.current
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    var showModelPicker by remember { mutableStateOf(false) }

    BackHandler(enabled = drawerState.isOpen || state.page != AppPage.CHAT) {
        if (drawerState.isOpen) {
            scope.launch { drawerState.close() }
        } else if (state.page != AppPage.CHAT) {
            viewModel.navigateTo(AppPage.CHAT)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = palette.sidebar,
                drawerContentColor = palette.text,
                modifier = Modifier.width(290.dp)
            ) {
                WorkspaceDrawerContent(
                    page = state.page,
                    conversations = state.conversations,
                    activeConversationId = state.activeConversationId,
                    activeProviderCount = state.enabledProviders.size,
                    activeSshCount = state.enabledSshServers.size,
                    activeMcpCount = state.enabledMcpServers.size,
                    activeSkillsCount = state.enabledSkills.size,
                    darkTheme = state.settings.darkTheme,
                    onNewChat = {
                        viewModel.newChat()
                        scope.launch { drawerState.close() }
                    },
                    onSelectConversation = { conv ->
                        viewModel.selectConversation(conv.id)
                        scope.launch { drawerState.close() }
                    },
                    onDeleteConversation = { conv -> viewModel.deleteConversation(conv.id) },
                    onNavigate = { page ->
                        viewModel.navigateTo(page)
                        scope.launch { drawerState.close() }
                    },
                    onToggleTheme = { viewModel.toggleTheme() }
                )
            }
        }
    ) {
        Scaffold(
            containerColor = palette.app,
            topBar = {
                LumasTopBar(
                    title = when (state.page) {
                        AppPage.CHAT -> state.activeConversation?.title ?: "Lumas"
                        AppPage.PROVIDERS -> "Providers"
                        AppPage.SSH -> "SSH Servers"
                        AppPage.MCP -> "MCP Servers"
                        AppPage.SKILLS -> "Skills"
                        AppPage.SETTINGS -> "Settings"
                    },
                    page = state.page,
                    onMenuClick = { scope.launch { drawerState.open() } },
                    onNewChat = { viewModel.newChat() },
                    onOpenSsh = {
                        viewModel.navigateTo(if (state.page == AppPage.SSH) AppPage.CHAT else AppPage.SSH)
                    },
                    onOpenSettings = {
                        viewModel.navigateTo(if (state.page == AppPage.SETTINGS) AppPage.CHAT else AppPage.SETTINGS)
                    }
                )
            }
        ) { innerPadding ->
            when (state.page) {
                AppPage.CHAT -> {
                    ChatScreen(
                        messages = state.activeConversation?.messages.orEmpty(),
                        userName = state.settings.userName,
                        activeModel = state.activeModel,
                        activeSshCount = state.enabledSshServers.size,
                        isGenerating = state.isGenerating,
                        retryStatus = state.retryStatus,
                        onSend = { text, imgs, links -> viewModel.sendMessage(text, imgs, links) },
                        onStop = { viewModel.stopGeneration() },
                        onRetry = { viewModel.retryLastMessage() },
                        onOpenModelPicker = { showModelPicker = true },
                        onOpenProviders = { viewModel.navigateTo(AppPage.PROVIDERS) },
                        onOpenSsh = { viewModel.navigateTo(AppPage.SSH) },
                        modifier = Modifier.padding(innerPadding)
                    )
                }

                AppPage.PROVIDERS -> {
                    ProvidersScreen(
                        providers = state.providers,
                        fetchingProviderIds = state.fetchingProviderIds,
                        notice = state.providerNotice,
                        onDismissNotice = { viewModel.clearNotice() },
                        onSaveProvider = { viewModel.saveProvider(it) },
                        onAddCustomProvider = { name, proto, url, key, model, models ->
                            viewModel.addCustomProvider(name, proto, url, key, model, models)
                        },
                        onRemoveProvider = { viewModel.removeProvider(it) },
                        onResetProvider = { viewModel.resetPresetProvider(it) },
                        onFetchModels = { viewModel.fetchModels(it) },
                        onFetchDraftModels = { draft, cb -> viewModel.fetchModelsForDraft(draft, cb) },
                        onTestProvider = { viewModel.testProvider(it) },
                        onAddModel = { pid, mid -> viewModel.addModelToProvider(pid, mid) },
                        onRemoveModel = { pid, mid -> viewModel.removeModelFromProvider(pid, mid) },
                        modifier = Modifier.padding(innerPadding)
                    )
                }

                AppPage.SSH -> {
                    SshServersScreen(
                        servers = state.sshServers,
                        testingServerIds = state.testingSshIds,
                        notice = state.sshNotice,
                        onDismissNotice = { viewModel.clearSshNotice() },
                        onSaveServer = { viewModel.saveSshServer(it) },
                        onRemoveServer = { viewModel.removeSshServer(it) },
                        onTestServer = { viewModel.testSshServer(it) },
                        modifier = Modifier.padding(innerPadding)
                    )
                }

                AppPage.MCP -> {
                    McpServersScreen(
                        servers = state.mcpServers,
                        fetchingIds = state.fetchingMcpIds,
                        notice = state.mcpNotice,
                        onDismissNotice = { viewModel.clearMcpNotice() },
                        onSaveServer = { viewModel.saveMcpServer(it) },
                        onRemoveServer = { viewModel.removeMcpServer(it) },
                        onFetchTools = { viewModel.fetchMcpTools(it) },
                        modifier = Modifier.padding(innerPadding)
                    )
                }

                AppPage.SKILLS -> {
                    SkillsScreen(
                        skills = state.skills,
                        onSaveSkill = { viewModel.saveSkill(it) },
                        onRemoveSkill = { viewModel.removeSkill(it) },
                        modifier = Modifier.padding(innerPadding)
                    )
                }

                AppPage.SETTINGS -> {
                    SettingsScreen(
                        settings = state.settings,
                        activeProvidersCount = state.enabledProviders.size,
                        totalProvidersCount = state.providers.size,
                        activeSshCount = state.enabledSshServers.size,
                        totalSshCount = state.sshServers.size,
                        activeMcpCount = state.enabledMcpServers.size,
                        totalMcpCount = state.mcpServers.size,
                        activeSkillsCount = state.enabledSkills.size,
                        totalSkillsCount = state.skills.size,
                        accessibilityEnabled = state.accessibilityEnabled,
                        onSaveSettings = { name, dark -> viewModel.updateSettings(name, dark) },
                        onOpenAccessibilitySettings = { viewModel.openAccessibilitySettings() },
                        onRefreshAccessibility = { viewModel.refreshAccessibilityStatus() },
                        onNavigate = { viewModel.navigateTo(it) },
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }

    if (showModelPicker) {
        ModelPickerSheet(
            models = state.availableModels,
            enabledProviders = state.enabledProviders,
            activeModel = state.activeModel,
            onSelect = { option -> viewModel.selectModel(option.providerId, option.modelId) },
            onRefreshProvider = { provider -> viewModel.fetchModels(provider) },
            onOpenProviders = { viewModel.navigateTo(AppPage.PROVIDERS) },
            onDismiss = { showModelPicker = false }
        )
    }

    if (!state.settings.hasCompletedOnboarding) {
        OnboardingDialog(
            onComplete = { name -> viewModel.completeOnboarding(name) }
        )
    }
}

@Composable
private fun LumasTopBar(
    title: String,
    page: AppPage,
    onMenuClick: () -> Unit,
    onNewChat: () -> Unit,
    onOpenSsh: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val palette = LocalLumasPalette.current
    Surface(
        color = palette.sidebar,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(52.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onMenuClick) {
                    Icon(Icons.Default.Menu, contentDescription = "Open menu", tint = palette.textSoft)
                }
                LumasMark(modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onOpenSsh) {
                    Icon(
                        Icons.Default.Terminal,
                        contentDescription = "SSH Servers",
                        tint = if (page == AppPage.SSH) palette.accent else palette.muted
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        Icons.Default.Settings,
                        contentDescription = "Settings",
                        tint = if (page == AppPage.SETTINGS) palette.accent else palette.muted
                    )
                }
                IconButton(onClick = onNewChat) {
                    Icon(Icons.Default.Edit, contentDescription = "New chat", tint = palette.textSoft)
                }
            }
            HorizontalDivider(color = palette.line, thickness = 1.dp)
        }
    }
}

@Composable
private fun WorkspaceDrawerContent(
    page: AppPage,
    conversations: List<Conversation>,
    activeConversationId: String?,
    activeProviderCount: Int,
    activeSshCount: Int,
    activeMcpCount: Int,
    activeSkillsCount: Int,
    darkTheme: Boolean,
    onNewChat: () -> Unit,
    onSelectConversation: (Conversation) -> Unit,
    onDeleteConversation: (Conversation) -> Unit,
    onNavigate: (AppPage) -> Unit,
    onToggleTheme: () -> Unit
) {
    val palette = LocalLumasPalette.current
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .padding(horizontal = 12.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LumasMark(modifier = Modifier.size(22.dp))
                Text("Lumas", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.lineStrong),
                modifier = Modifier.clickable(onClick = onNewChat)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = palette.accent, modifier = Modifier.size(15.dp))
                    Text("New", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = palette.text)
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = palette.line)
        Spacer(Modifier.height(8.dp))

        Text(
            text = "Conversations",
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.dim,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (conversations.isEmpty()) {
                item {
                    Text(
                        text = "No conversations yet",
                        fontSize = 12.sp,
                        color = palette.dim,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                    )
                }
            } else {
                items(items = conversations, key = { it.id }) { conv ->
                    val selected = page == AppPage.CHAT && conv.id == activeConversationId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (selected) palette.surfaceRaised else palette.sidebar,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { onSelectConversation(conv) }
                            .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = conv.title,
                            fontSize = 13.sp,
                            color = if (selected) palette.text else palette.textSoft,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onDeleteConversation(conv) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete chat", tint = palette.dim, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = palette.line)
        Spacer(Modifier.height(8.dp))

        DrawerNavItem(
            icon = Icons.Default.ChatBubbleOutline,
            label = "Chat",
            selected = page == AppPage.CHAT,
            onClick = { onNavigate(AppPage.CHAT) }
        )
        DrawerNavItem(
            icon = Icons.Default.Hub,
            label = "Providers",
            badge = if (activeProviderCount > 0) "$activeProviderCount" else null,
            selected = page == AppPage.PROVIDERS,
            onClick = { onNavigate(AppPage.PROVIDERS) }
        )
        DrawerNavItem(
            icon = Icons.Default.Terminal,
            label = "SSH Servers",
            badge = if (activeSshCount > 0) "$activeSshCount" else null,
            selected = page == AppPage.SSH,
            onClick = { onNavigate(AppPage.SSH) }
        )
        DrawerNavItem(
            icon = Icons.Default.Extension,
            label = "MCP Servers",
            badge = if (activeMcpCount > 0) "$activeMcpCount" else null,
            selected = page == AppPage.MCP,
            onClick = { onNavigate(AppPage.MCP) }
        )
        DrawerNavItem(
            icon = Icons.Default.AutoAwesome,
            label = "Skills",
            badge = if (activeSkillsCount > 0) "$activeSkillsCount" else null,
            selected = page == AppPage.SKILLS,
            onClick = { onNavigate(AppPage.SKILLS) }
        )
        DrawerNavItem(
            icon = if (darkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
            label = if (darkTheme) "Light Theme" else "Dark Theme",
            selected = false,
            onClick = onToggleTheme
        )
        DrawerNavItem(
            icon = Icons.Default.Settings,
            label = "Settings",
            selected = page == AppPage.SETTINGS,
            onClick = { onNavigate(AppPage.SETTINGS) }
        )
    }
}

@Composable
private fun DrawerNavItem(
    icon: ImageVector,
    label: String,
    badge: String? = null,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalLumasPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (selected) palette.surfaceRaised else palette.sidebar,
                RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) palette.accent else palette.muted,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) palette.text else palette.textSoft,
            modifier = Modifier.weight(1f)
        )
        if (badge != null) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = palette.accent.copy(alpha = 0.2f)
            ) {
                Text(
                    text = badge,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.accent,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }
    }
}
