package com.lumas.app.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumas.app.data.ProviderCategory
import com.lumas.app.data.ProviderProtocol
import com.lumas.app.data.ProviderRecord
import com.lumas.app.ui.theme.LocalLumasPalette

private enum class ProviderFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    CLOUD("Cloud"),
    LOCAL("Local"),
    CUSTOM("Custom")
}

@Composable
fun ProvidersScreen(
    providers: List<ProviderRecord>,
    fetchingProviderIds: Set<String>,
    notice: String?,
    onDismissNotice: () -> Unit,
    onSaveProvider: (ProviderRecord) -> Unit,
    onAddCustomProvider: (name: String, protocol: ProviderProtocol, baseUrl: String, apiKey: String, modelId: String, cachedModels: List<String>) -> Unit,
    onRemoveProvider: (String) -> Unit,
    onResetProvider: (String) -> Unit,
    onFetchModels: (ProviderRecord) -> Unit,
    onFetchDraftModels: (ProviderRecord, (List<String>) -> Unit) -> Unit,
    onTestProvider: (ProviderRecord) -> Unit,
    onAddModel: (providerId: String, modelId: String) -> Unit,
    onRemoveModel: (providerId: String, modelId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLumasPalette.current
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(ProviderFilter.ALL) }
    var editingProvider by remember { mutableStateOf<ProviderRecord?>(null) }
    var addingCustom by remember { mutableStateOf(false) }

    val filtered = remember(providers, search, filter) {
        val q = search.trim().lowercase()
        providers.filter { p ->
            val matchesFilter = when (filter) {
                ProviderFilter.ALL -> true
                ProviderFilter.ACTIVE -> p.enabled
                ProviderFilter.CLOUD -> p.category == ProviderCategory.CLOUD
                ProviderFilter.LOCAL -> p.category == ProviderCategory.LOCAL
                ProviderFilter.CUSTOM -> p.category == ProviderCategory.CUSTOM
            }
            val matchesQuery = q.isEmpty() ||
                p.name.lowercase().contains(q) ||
                p.baseUrl.lowercase().contains(q) ||
                p.modelId.lowercase().contains(q) ||
                p.summary.lowercase().contains(q)
            matchesFilter && matchesQuery
        }.sortedByDescending { it.enabled }
    }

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
                    text = "Providers",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.text
                )
                Text(
                    text = "${providers.count { it.enabled }} active · ${providers.size} total",
                    fontSize = 12.sp,
                    color = palette.muted
                )
            }
            Button(
                onClick = { addingCustom = true },
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.accentInk
                ),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Custom", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, softWrap = false)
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

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search providers…", color = palette.dim) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = palette.muted) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = palette.accent,
                unfocusedBorderColor = palette.line,
                focusedContainerColor = palette.surface,
                unfocusedContainerColor = palette.surface,
                focusedTextColor = palette.text,
                unfocusedTextColor = palette.text
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ProviderFilter.entries.forEach { item ->
                val selected = filter == item
                FilterChip(
                    selected = selected,
                    onClick = { filter = item },
                    label = { Text(item.label, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = palette.surface,
                        labelColor = palette.muted,
                        selectedContainerColor = palette.accent.copy(alpha = 0.2f),
                        selectedLabelColor = palette.accent
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = palette.line,
                        selectedBorderColor = palette.accent
                    )
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(items = filtered, key = { it.id }) { provider ->
                ProviderCard(
                    provider = provider,
                    isFetching = provider.id in fetchingProviderIds,
                    onClick = { editingProvider = provider }
                )
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    editingProvider?.let { current ->
        val latest = providers.firstOrNull { it.id == current.id } ?: current
        ProviderEditSheet(
            provider = latest,
            fetchingProviderIds = fetchingProviderIds,
            sheetNotice = notice,
            onFetchModels = { draft, _ -> onFetchModels(draft) },
            onTestProvider = { onTestProvider(it) },
            onAddModel = { mid -> onAddModel(latest.id, mid) },
            onRemoveModel = { mid -> onRemoveModel(latest.id, mid) },
            onSave = {
                onSaveProvider(it)
                editingProvider = null
            },
            onDelete = if (latest.category == ProviderCategory.CUSTOM) {
                {
                    onRemoveProvider(latest.id)
                    editingProvider = null
                }
            } else null,
            onReset = if (latest.category != ProviderCategory.CUSTOM) {
                {
                    onResetProvider(latest.id)
                    editingProvider = null
                }
            } else null,
            onDismiss = {
                onDismissNotice()
                editingProvider = null
            }
        )
    }

    if (addingCustom) {
        ProviderEditSheet(
            provider = null,
            fetchingProviderIds = fetchingProviderIds,
            sheetNotice = notice,
            onFetchModels = { draft, onLoaded -> onFetchDraftModels(draft, onLoaded) },
            onTestProvider = { onTestProvider(it) },
            onAddModel = {},
            onRemoveModel = {},
            onSave = { newRecord ->
                onAddCustomProvider(
                    newRecord.name,
                    newRecord.protocol,
                    newRecord.baseUrl,
                    newRecord.apiKey,
                    newRecord.modelId,
                    newRecord.cachedModels
                )
                addingCustom = false
            },
            onDelete = null,
            onReset = null,
            onDismiss = {
                onDismissNotice()
                addingCustom = false
            }
        )
    }
}

@Composable
private fun ProviderCard(
    provider: ProviderRecord,
    isFetching: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalLumasPalette.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (provider.enabled) palette.surfaceRaised else palette.surface,
        border = BorderStroke(
            1.dp,
            if (provider.enabled) palette.accent.copy(alpha = 0.55f) else palette.line
        ),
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
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(
                                if (provider.enabled) palette.accent else palette.dim,
                                CircleShape
                            )
                    )
                    Text(
                        text = provider.name,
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
                            text = provider.protocol.label,
                            fontSize = 10.sp,
                            color = palette.muted,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (provider.enabled && provider.modelId.isNotBlank()) {
                        "Default: ${provider.modelId} · ${provider.cachedModels.size} models"
                    } else {
                        provider.summary.ifBlank { provider.baseUrl }
                    },
                    fontSize = 12.sp,
                    color = palette.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isFetching) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = palette.accent
                )
            } else {
                Text(
                    text = if (provider.enabled) "Configure" else "Setup",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (provider.enabled) palette.accent else palette.textSoft
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ProviderEditSheet(
    provider: ProviderRecord?,
    fetchingProviderIds: Set<String>,
    sheetNotice: String?,
    onFetchModels: (ProviderRecord, (List<String>) -> Unit) -> Unit,
    onTestProvider: (ProviderRecord) -> Unit,
    onAddModel: (String) -> Unit,
    onRemoveModel: (String) -> Unit,
    onSave: (ProviderRecord) -> Unit,
    onDelete: (() -> Unit)?,
    onReset: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    val palette = LocalLumasPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isNew = provider == null
    val stableId = remember(provider?.id) { provider?.id ?: "draft-new-provider" }
    val isFetching = stableId in fetchingProviderIds

    var name by remember(provider?.id) { mutableStateOf(provider?.name ?: "") }
    var protocol by remember(provider?.id) { mutableStateOf(provider?.protocol ?: ProviderProtocol.OPENAI) }
    var baseUrl by remember(provider?.id) { mutableStateOf(provider?.baseUrl ?: "https://api.openai.com/v1") }
    var apiKey by remember(provider?.id) { mutableStateOf(provider?.apiKey ?: "") }
    var modelId by remember(provider?.id) { mutableStateOf(provider?.modelId ?: "") }
    var enabled by remember(provider?.id) { mutableStateOf(provider?.enabled ?: true) }
    var showKey by remember { mutableStateOf(false) }
    var newModelInput by remember { mutableStateOf("") }
    var draftModels by remember(provider?.id, provider?.cachedModels) {
        mutableStateOf(provider?.cachedModels.orEmpty())
    }

    val cachedModels = if (isNew) draftModels else provider?.cachedModels.orEmpty()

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
                    text = if (isNew) "Add Custom Provider" else "Configure ${provider?.name}",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.text,
                    modifier = Modifier.weight(1f)
                )
                if (onReset != null) {
                    IconButton(onClick = onReset) {
                        Icon(Icons.Default.RestartAlt, contentDescription = "Reset", tint = palette.muted)
                    }
                }
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = palette.danger)
                    }
                }
            }

            if (isNew || provider?.category == ProviderCategory.CUSTOM) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Provider Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Protocol", fontSize = 12.sp, color = palette.muted)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    ProviderProtocol.entries.forEach { proto ->
                        val selected = protocol == proto
                        FilterChip(
                            selected = selected,
                            onClick = { protocol = proto },
                            label = { Text(proto.label, fontSize = 12.sp) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = baseUrl,
                onValueChange = { baseUrl = it },
                label = { Text("Base URL") },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                label = { Text(if (provider?.requiresApiKey == false) "API Key (optional)" else "API Key") },
                singleLine = true,
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showKey = !showKey }) {
                        Icon(
                            imageVector = if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = "Toggle key visibility",
                            tint = palette.muted
                        )
                    }
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = modelId,
                onValueChange = { modelId = it },
                label = { Text("Default Model ID") },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            )

            val draftProvider = ProviderRecord(
                id = stableId,
                kind = provider?.kind ?: "custom",
                name = name.trim().ifEmpty { provider?.name ?: "Custom Provider" },
                category = provider?.category ?: ProviderCategory.CUSTOM,
                protocol = protocol,
                baseUrl = baseUrl.trim(),
                apiKey = apiKey.trim(),
                modelId = modelId.trim(),
                enabled = enabled,
                requiresApiKey = apiKey.isNotBlank(),
                summary = baseUrl.trim(),
                cachedModels = cachedModels
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onTestProvider(draftProvider) },
                    enabled = !isFetching && baseUrl.isNotBlank(),
                    border = BorderStroke(1.dp, palette.lineStrong),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        Icons.Default.Bolt,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Test", color = palette.text, fontSize = 13.sp)
                }

                OutlinedButton(
                    onClick = {
                        onFetchModels(draftProvider) { fetched ->
                            draftModels = fetched
                            if (modelId.isBlank() && fetched.isNotEmpty()) {
                                modelId = fetched.first()
                            }
                        }
                    },
                    enabled = !isFetching && baseUrl.isNotBlank(),
                    border = BorderStroke(1.dp, palette.lineStrong),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (isFetching) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.dp,
                            color = palette.accent
                        )
                    } else {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("Fetch Models", color = palette.text, fontSize = 13.sp)
                }
            }

            if (!sheetNotice.isNullOrBlank()) {
                val isErr = sheetNotice.contains("failed", ignoreCase = true) ||
                    sheetNotice.contains("error", ignoreCase = true)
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
                        text = sheetNotice,
                        fontSize = 12.sp,
                        color = if (isErr) palette.danger else palette.text,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = newModelInput,
                    onValueChange = { newModelInput = it },
                    label = { Text("Add Model ID") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        if (newModelInput.isNotBlank()) {
                            val trimmed = newModelInput.trim()
                            if (isNew) {
                                draftModels = (draftModels + trimmed).distinct()
                            } else {
                                onAddModel(trimmed)
                            }
                            if (modelId.isBlank()) modelId = trimmed
                            newModelInput = ""
                        }
                    },
                    enabled = newModelInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.accentInk
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add model", modifier = Modifier.size(18.dp))
                }
            }

            if (cachedModels.isNotEmpty()) {
                Text(
                    text = "Models (${cachedModels.size}) · Tap to select, × to delete",
                    fontSize = 12.sp,
                    color = palette.muted
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    cachedModels.take(32).forEach { m ->
                        val selected = m == modelId
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) palette.accent.copy(alpha = 0.2f) else palette.surface,
                            border = BorderStroke(1.dp, if (selected) palette.accent else palette.line),
                            modifier = Modifier.clickable { modelId = m }
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 8.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = m,
                                    fontSize = 11.sp,
                                    color = if (selected) palette.accent else palette.textSoft
                                )
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Delete model",
                                    tint = palette.dim,
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clickable {
                                            if (isNew) {
                                                draftModels = draftModels.filterNot { it == m }
                                            } else {
                                                onRemoveModel(m)
                                            }
                                        }
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Enable Provider", fontWeight = FontWeight.Medium, color = palette.text)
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
                    val baseRecord = provider ?: ProviderRecord(
                        id = "",
                        kind = "custom",
                        name = name,
                        category = ProviderCategory.CUSTOM,
                        protocol = protocol,
                        baseUrl = baseUrl
                    )
                    onSave(
                        baseRecord.copy(
                            name = name.trim().ifEmpty { baseRecord.name },
                            protocol = protocol,
                            baseUrl = baseUrl.trim(),
                            apiKey = apiKey.trim(),
                            modelId = modelId.trim(),
                            enabled = enabled,
                            cachedModels = cachedModels
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.accentInk
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isNew) "Add Provider" else "Save", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
