package com.lumas.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumas.app.data.AppSettings
import com.lumas.app.ui.AppPage
import com.lumas.app.ui.theme.LocalLumasPalette

@Composable
fun SettingsScreen(
    settings: AppSettings,
    activeProvidersCount: Int,
    totalProvidersCount: Int,
    activeSshCount: Int,
    totalSshCount: Int,
    activeMcpCount: Int,
    totalMcpCount: Int,
    activeSkillsCount: Int,
    totalSkillsCount: Int,
    accessibilityEnabled: Boolean,
    onSaveSettings: (userName: String, darkTheme: Boolean) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onRefreshAccessibility: () -> Unit,
    onNavigate: (AppPage) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLumasPalette.current
    var userName by remember(settings.userName) { mutableStateOf(settings.userName) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.app)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Settings", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = palette.text)

        // Profile & Appearance
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.line),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Profile & Appearance", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = palette.muted)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = userName,
                        onValueChange = { userName = it },
                        label = { Text("Your Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { onSaveSettings(userName, settings.darkTheme) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.accentInk
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Save", fontWeight = FontWeight.SemiBold)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Dark Mode", fontWeight = FontWeight.Medium, color = palette.text)
                        Text(
                            if (settings.darkTheme) "Lumas Charcoal" else "Lumas Light",
                            fontSize = 12.sp,
                            color = palette.muted
                        )
                    }
                    Switch(
                        checked = settings.darkTheme,
                        onCheckedChange = { onSaveSettings(userName, it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.accentInk,
                            checkedTrackColor = palette.accent
                        )
                    )
                }
            }
        }

        // Phone Control & Accessibility
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = palette.surface,
            border = BorderStroke(
                1.dp,
                if (accessibilityEnabled) palette.accent.copy(alpha = 0.55f) else palette.line
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.AccessibilityNew, contentDescription = null, tint = palette.accent)
                        Column {
                            Text("Phone Control & Accessibility", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .background(if (accessibilityEnabled) palette.accent else palette.warning, CircleShape)
                                )
                                Text(
                                    if (accessibilityEnabled) "Enabled (AI can see screen, tap, type & screenshot)"
                                    else "Not enabled — tap below to grant Accessibility",
                                    fontSize = 12.sp,
                                    color = palette.muted
                                )
                            }
                        }
                    }
                    IconButton(onClick = onRefreshAccessibility) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = palette.muted)
                    }
                }

                OutlinedButton(
                    onClick = onOpenAccessibilitySettings,
                    border = BorderStroke(1.dp, palette.lineStrong),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (accessibilityEnabled) "Manage Accessibility Permission" else "Enable Lumas Accessibility",
                        color = palette.text
                    )
                }
            }
        }

        // Management Hub
        Text("Workspace & Integrations", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = palette.muted)

        SettingsHubCard(
            icon = Icons.Default.Hub,
            title = "AI Providers & Models",
            subtitle = "$activeProvidersCount active · $totalProvidersCount total",
            onClick = { onNavigate(AppPage.PROVIDERS) }
        )
        SettingsHubCard(
            icon = Icons.Default.Terminal,
            title = "SSH Servers",
            subtitle = "$activeSshCount active · $totalSshCount total",
            onClick = { onNavigate(AppPage.SSH) }
        )
        SettingsHubCard(
            icon = Icons.Default.Extension,
            title = "MCP Servers",
            subtitle = "$activeMcpCount active · $totalMcpCount total",
            onClick = { onNavigate(AppPage.MCP) }
        )
        SettingsHubCard(
            icon = Icons.Default.AutoAwesome,
            title = "Skills",
            subtitle = "$activeSkillsCount active · $totalSkillsCount total",
            onClick = { onNavigate(AppPage.SKILLS) }
        )

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun SettingsHubCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val palette = LocalLumasPalette.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.line),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(22.dp))
                Column {
                    Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = palette.text)
                    Text(subtitle, fontSize = 12.sp, color = palette.muted)
                }
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = palette.dim)
        }
    }
}
