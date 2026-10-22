package com.gabedev.mangako.ui.screens.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gabedev.mangako.R
import com.gabedev.mangako.backup.BackupManager
import com.gabedev.mangako.data.local.*
import com.gabedev.mangako.ui.components.AppSearchBar
import kotlinx.coroutines.launch

private enum class SettingsCategory(
    val title: Int,
    val description: Int,
    val icon: ImageVector,
    val tint: Color,
) {
    APPEARANCE(R.string.appearance_settings_title, R.string.appearance_settings_description, Icons.Outlined.Palette, Color(0xFF9C6ADE)),
    LANGUAGE(R.string.language_settings_title, R.string.language_settings_description, Icons.Outlined.Translate, Color(0xFF4285B4)),
    COVERS(R.string.cover_language_title, R.string.cover_language_description, Icons.Outlined.CollectionsBookmark, Color(0xFF319A82)),
    CATALOG(R.string.integration_settings_title, R.string.integration_settings_description, Icons.Outlined.CloudSync, Color(0xFFD58A36)),
    BACKUP(R.string.backup_settings_title, R.string.backup_settings_description, Icons.Outlined.Backup, Color(0xFF6089CC)),
    UPDATES(R.string.updates_title, R.string.updates_description, Icons.Outlined.SystemUpdate, Color(0xFF4D9C8D)),
    CREDITS(R.string.credits_title, R.string.settings_credits_summary, Icons.Outlined.FavoriteBorder, Color(0xFFC96784)),
}

@Composable
fun IntegrationSettingsScreen(
    backupManager: BackupManager,
    modifier: Modifier = Modifier,
    contentBottomPadding: Dp = 0.dp,
) {
    var selectedName by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var appliedQuery by rememberSaveable { mutableStateOf("") }
    val selected = SettingsCategory.entries.firstOrNull { it.name == selectedName }
    val categories = SettingsCategory.entries.filter {
        val title = stringResource(it.title)
        val description = stringResource(it.description)
        appliedQuery.isBlank() || title.contains(appliedQuery, ignoreCase = true) ||
            description.contains(appliedQuery, ignoreCase = true)
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val wide = maxWidth >= 720.dp
        BackHandler(enabled = !wide && selected != null) { selectedName = null }
        Column(Modifier.fillMaxSize()) {
            AppSearchBar(
                query = query,
                onQueryChange = {
                    query = it
                    selectedName = null
                },
                onDebouncedQuery = { appliedQuery = it },
                placeholderRes = R.string.settings_search_hint,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                inputModifier = Modifier.testTag("settings-search"),
            )
        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            if (wide || selected == null) {
                Column(
                    Modifier
                        .then(if (wide) Modifier.width(300.dp) else Modifier.weight(1f))
                        .verticalScroll(rememberScrollState())
                        .padding(start = 16.dp, end = if (wide) 0.dp else 16.dp, top = 12.dp, bottom = 24.dp + contentBottomPadding),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    if (categories.isEmpty()) {
                        Text(stringResource(R.string.settings_no_results), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    listOf(
                        R.string.settings_personalization to SettingsCategory.entries.take(3),
                        R.string.settings_data_services to listOf(SettingsCategory.CATALOG, SettingsCategory.BACKUP, SettingsCategory.UPDATES),
                        R.string.settings_about to listOf(SettingsCategory.CREDITS),
                    ).forEach { (label, group) ->
                        val visible = group.filter { it in categories }
                        if (visible.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    stringResource(label),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(start = 16.dp),
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    visible.forEachIndexed { index, category ->
                                        SettingsCategoryRow(
                                            category = category,
                                            selected = wide && (selected ?: SettingsCategory.APPEARANCE) == category,
                                            shape = RoundedCornerShape(
                                                topStart = if (index == 0) 24.dp else 4.dp,
                                                topEnd = if (index == 0) 24.dp else 4.dp,
                                                bottomStart = if (index == visible.lastIndex) 24.dp else 4.dp,
                                                bottomEnd = if (index == visible.lastIndex) 24.dp else 4.dp,
                                            ),
                                            onClick = { selectedName = category.name },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (wide || selected != null) {
                val category = selected ?: SettingsCategory.APPEARANCE
                key(category) {
                    Column(
                        Modifier.weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(start = if (wide) 0.dp else 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp + contentBottomPadding),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        if (!wide) {
                            TextButton(onClick = { selectedName = null }, modifier = Modifier.testTag("settings-back")) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.nav_settings))
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(28.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(20.dp)) {
                                when (category) {
                                    SettingsCategory.APPEARANCE -> AppearanceSettingsSection()
                                    SettingsCategory.LANGUAGE -> LanguageSettingsSection()
                                    SettingsCategory.COVERS -> CoverLanguageSettingsSection()
                                    SettingsCategory.CATALOG -> CatalogSettingsSection()
                                    SettingsCategory.BACKUP -> BackupSettingsSection(backupManager)
                                    SettingsCategory.UPDATES -> AppUpdateSettingsSection()
                                    SettingsCategory.CREDITS -> CreditsSettingsSection()
                                }
                            }
                        }
                        if (category == SettingsCategory.APPEARANCE) {
                            Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                                Column(Modifier.fillMaxWidth().padding(20.dp)) { NavigationSettingsSection() }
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
private fun SettingsCategoryRow(category: SettingsCategory, selected: Boolean, shape: RoundedCornerShape, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = shape,
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().testTag("settings-category-${category.name.lowercase()}"),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Surface(shape = RoundedCornerShape(14.dp), color = category.tint.copy(alpha = 0.16f)) {
                Icon(category.icon, contentDescription = null, tint = category.tint, modifier = Modifier.padding(10.dp).size(24.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(category.title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(category.description), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun CatalogSettingsSection() {
    val context = LocalContext.current
    val selected by remember(context) { context.getCatalogIntegration() }.collectAsState(initial = CatalogIntegration.MANGAKO)
    val scope = rememberCoroutineScope()
    SettingsSectionHeading(R.string.integration_settings_title, R.string.integration_settings_description)
    Column(Modifier.selectableGroup()) {
        IntegrationOption(stringResource(R.string.integration_mangadex), stringResource(R.string.integration_mangadex_description), selected == CatalogIntegration.MANGADEX) {
            scope.launch { context.saveCatalogIntegration(CatalogIntegration.MANGADEX) }
        }
        IntegrationOption(stringResource(R.string.integration_mangako), stringResource(R.string.integration_mangako_description), selected == CatalogIntegration.MANGAKO) {
            scope.launch { context.saveCatalogIntegration(CatalogIntegration.MANGAKO) }
        }
    }
    Text(stringResource(R.string.integration_fallback_description), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
}

@Composable
private fun NavigationSettingsSection() {
    val context = LocalContext.current
    val selected by remember(context) { context.getNavigationBarStyle() }.collectAsState(initial = NavigationBarStyle.CLASSIC)
    val scope = rememberCoroutineScope()
    SettingsSectionHeading(R.string.navigation_settings_title, R.string.navigation_settings_description)
    Column(Modifier.selectableGroup()) {
        IntegrationOption(stringResource(R.string.navigation_style_classic), stringResource(R.string.navigation_style_classic_description), selected == NavigationBarStyle.CLASSIC) {
            scope.launch { context.saveNavigationBarStyle(NavigationBarStyle.CLASSIC) }
        }
        IntegrationOption(stringResource(R.string.navigation_style_floating), stringResource(R.string.navigation_style_floating_description), selected == NavigationBarStyle.FLOATING) {
            scope.launch { context.saveNavigationBarStyle(NavigationBarStyle.FLOATING) }
        }
    }
}

@Composable
private fun SettingsSectionHeading(title: Int, description: Int) {
    Text(stringResource(title), style = MaterialTheme.typography.headlineSmall)
    Text(stringResource(description), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp, bottom = 16.dp))
}

@Composable
private fun IntegrationOption(title: String, description: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().selectable(selected = selected, role = Role.RadioButton, onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
