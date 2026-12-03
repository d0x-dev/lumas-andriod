package com.lumas.app.ui.screens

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumas.app.data.SkillRecord
import com.lumas.app.ui.theme.LocalLumasPalette
import java.util.UUID

@Composable
fun SkillsScreen(
    skills: List<SkillRecord>,
    onSaveSkill: (SkillRecord) -> Unit,
    onRemoveSkill: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLumasPalette.current
    var editingSkill by remember { mutableStateOf<SkillRecord?>(null) }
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
                Text("Skills", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
                Text(
                    "${skills.count { it.enabled }} active · Custom instructions for Lumas",
                    fontSize = 12.sp,
                    color = palette.muted
                )
            }
            Button(
                onClick = { addingNew = true },
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.accentInk
                ),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add Skill", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, softWrap = false)
            }
        }

        if (skills.isEmpty()) {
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
                            Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text("No skills added yet", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Add reusable skills or ask Lumas in chat to create a skill for you.",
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
                items(items = skills, key = { it.id }) { skill ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (skill.enabled) palette.surfaceRaised else palette.surface,
                        border = BorderStroke(1.dp, if (skill.enabled) palette.accent.copy(alpha = 0.55f) else palette.line),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editingSkill = skill }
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
                                            .background(if (skill.enabled) palette.accent else palette.dim, CircleShape)
                                    )
                                    Text(skill.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = skill.description.ifBlank { skill.instructions },
                                    fontSize = 12.sp,
                                    color = palette.muted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text("Edit", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = palette.accent)
                        }
                    }
                }
            }
        }
    }

    editingSkill?.let { current ->
        SkillEditSheet(
            skill = current,
            onSave = {
                onSaveSkill(it)
                editingSkill = null
            },
            onDelete = {
                onRemoveSkill(current.id)
                editingSkill = null
            },
            onDismiss = { editingSkill = null }
        )
    }

    if (addingNew) {
        SkillEditSheet(
            skill = null,
            onSave = {
                onSaveSkill(it)
                addingNew = false
            },
            onDelete = null,
            onDismiss = { addingNew = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SkillEditSheet(
    skill: SkillRecord?,
    onSave: (SkillRecord) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    val palette = LocalLumasPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isNew = skill == null
    val stableId = remember(skill) { skill?.id ?: "skill-${UUID.randomUUID().toString().take(8)}" }

    var name by remember(skill) { mutableStateOf(skill?.name ?: "") }
    var description by remember(skill) { mutableStateOf(skill?.description ?: "") }
    var instructions by remember(skill) { mutableStateOf(skill?.instructions ?: "") }
    var enabled by remember(skill) { mutableStateOf(skill?.enabled ?: true) }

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
                    text = if (isNew) "Add Skill" else "Edit ${skill?.name}",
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
                label = { Text("Skill Name") },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Short Description") },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = instructions,
                onValueChange = { instructions = it },
                label = { Text("Skill Instructions") },
                minLines = 5,
                maxLines = 10,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Enable Skill", fontWeight = FontWeight.Medium, color = palette.text)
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
                onClick = {
                    onSave(
                        SkillRecord(
                            id = stableId,
                            name = name.trim().ifEmpty { "Skill" },
                            description = description.trim(),
                            instructions = instructions.trim(),
                            enabled = enabled
                        )
                    )
                },
                enabled = name.isNotBlank() && instructions.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.accentInk
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isNew) "Add Skill" else "Save", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
