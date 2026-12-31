package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AccessControlHelpers
import com.example.data.HomeCustomizationConfig
import com.example.ui.theme.parseHexColor
import com.example.viewmodel.AdminViewModel

@Composable
fun AdminHomeCustomizationTab(
    viewModel: AdminViewModel,
    liveConfig: HomeCustomizationConfig,
    draftConfig: HomeCustomizationConfig,
    busy: Boolean,
) {
    // Load draft if it has unsaved changes; otherwise live
    val initial = remember(liveConfig, draftConfig) {
        if (draftConfig.updatedAt != null) draftConfig else liveConfig
    }
    var cfg by remember(initial) { mutableStateOf(initial) }
    var activeGroup by remember { mutableStateOf("header") }
    var showPreview by remember { mutableStateOf(false) }

    val groups = listOf(
        "header" to "Header",
        "search" to "Search",
        "quick" to "Quick Actions",
        "continue" to "Continue Learning",
        "cards" to "Book/Course Cards",
        "nav" to "Bottom Nav",
    )

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Home Page Styling", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            Text(
                                text = if (draftConfig.status == "draft") "Draft saved · Ready to preview or publish" else "Live published configuration",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { showPreview = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_custom_preview_button"),
                        ) { Text("Preview") }
                        OutlinedButton(
                            onClick = { viewModel.saveHomeCustomizationDraft(cfg) },
                            enabled = !busy,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_custom_save_draft_button"),
                        ) { Text("Save Draft") }
                        Button(
                            onClick = { viewModel.publishHomeCustomization(cfg) },
                            enabled = !busy,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_custom_publish_button"),
                        ) { Text("Publish") }
                    }
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(groups) { (key, label) ->
                    FilterChip(
                        selected = activeGroup == key,
                        onClick = { activeGroup = key },
                        label = { Text(label) },
                        modifier = Modifier.testTag("home_custom_group_$key"),
                    )
                }
            }
        }

        when (activeGroup) {
            "header" -> item {
                StyleCard("Header & Personalized Greeting") {
                    OutlinedTextField(
                        value = cfg.greetingTemplate,
                        onValueChange = { cfg = cfg.copy(greetingTemplate = it) },
                        label = { Text("Greeting Template (use {name} for dynamic first name)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = cfg.greetingSubtitle,
                        onValueChange = { cfg = cfg.copy(greetingSubtitle = it) },
                        label = { Text("Subtitle") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = cfg.greetingFontSizeSp.toString(),
                            onValueChange = { cfg = cfg.copy(greetingFontSizeSp = it.toLongOrNull()?.coerceIn(14L, 34L) ?: cfg.greetingFontSizeSp) },
                            label = { Text("Font Size (sp)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = cfg.avatarSizeDp.toString(),
                            onValueChange = { cfg = cfg.copy(avatarSizeDp = it.toLongOrNull()?.coerceIn(28L, 48L) ?: cfg.avatarSizeDp) },
                            label = { Text("Avatar Size (dp)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    HexColorField("Greeting Text Color Hex", cfg.greetingColorHex) { cfg = cfg.copy(greetingColorHex = it) }
                    HexColorField("Subtitle Text Color Hex", cfg.subtitleColorHex) { cfg = cfg.copy(subtitleColorHex = it) }
                    ToggleRow("Show Profile Avatar Beside Bell", cfg.showAvatar) { cfg = cfg.copy(showAvatar = it) }
                }
            }

            "search" -> item {
                StyleCard("Search Bar") {
                    OutlinedTextField(
                        value = cfg.searchPlaceholder,
                        onValueChange = { cfg = cfg.copy(searchPlaceholder = it) },
                        label = { Text("Placeholder Text") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = cfg.searchHeightDp.toString(),
                        onValueChange = { cfg = cfg.copy(searchHeightDp = it.toLongOrNull()?.coerceIn(40L, 60L) ?: cfg.searchHeightDp) },
                        label = { Text("Bar Height (dp, 40–60)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text("Right Trailing Icon Mode", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = cfg.searchIconMode == "filter",
                            onClick = { cfg = cfg.copy(searchIconMode = "filter") },
                            label = { Text("Filter Chips") },
                        )
                        FilterChip(
                            selected = cfg.searchIconMode == "voice",
                            onClick = { cfg = cfg.copy(searchIconMode = "voice") },
                            label = { Text("Voice (if supported)") },
                        )
                    }
                    HexColorField("Background Color Hex", cfg.searchBgColorHex) { cfg = cfg.copy(searchBgColorHex = it) }
                    HexColorField("Icon Color Hex", cfg.searchIconColorHex) { cfg = cfg.copy(searchIconColorHex = it) }
                }
            }

            "quick" -> {
                item {
                    QuickActionEditorCard(
                        title = "Quick Action: Notes",
                        enabled = cfg.quickNotesEnabled,
                        label = cfg.quickNotesLabel,
                        bgHex = cfg.quickNotesBgHex,
                        iconHex = cfg.quickNotesIconHex,
                        textHex = cfg.quickNotesTextHex,
                        order = cfg.quickNotesOrder,
                        onEnabledChange = { cfg = cfg.copy(quickNotesEnabled = it) },
                        onLabelChange = { cfg = cfg.copy(quickNotesLabel = it) },
                        onBgChange = { cfg = cfg.copy(quickNotesBgHex = it) },
                        onIconChange = { cfg = cfg.copy(quickNotesIconHex = it) },
                        onTextChange = { cfg = cfg.copy(quickNotesTextHex = it) },
                        onOrderChange = { cfg = cfg.copy(quickNotesOrder = it) },
                    )
                }
                item {
                    QuickActionEditorCard(
                        title = "Quick Action: MCQ",
                        enabled = cfg.quickMcqEnabled,
                        label = cfg.quickMcqLabel,
                        bgHex = cfg.quickMcqBgHex,
                        iconHex = cfg.quickMcqIconHex,
                        textHex = cfg.quickMcqTextHex,
                        order = cfg.quickMcqOrder,
                        onEnabledChange = { cfg = cfg.copy(quickMcqEnabled = it) },
                        onLabelChange = { cfg = cfg.copy(quickMcqLabel = it) },
                        onBgChange = { cfg = cfg.copy(quickMcqBgHex = it) },
                        onIconChange = { cfg = cfg.copy(quickMcqIconHex = it) },
                        onTextChange = { cfg = cfg.copy(quickMcqTextHex = it) },
                        onOrderChange = { cfg = cfg.copy(quickMcqOrder = it) },
                    )
                }
                item {
                    QuickActionEditorCard(
                        title = "Quick Action: Library",
                        enabled = cfg.quickLibraryEnabled,
                        label = cfg.quickLibraryLabel,
                        bgHex = cfg.quickLibraryBgHex,
                        iconHex = cfg.quickLibraryIconHex,
                        textHex = cfg.quickLibraryTextHex,
                        order = cfg.quickLibraryOrder,
                        onEnabledChange = { cfg = cfg.copy(quickLibraryEnabled = it) },
                        onLabelChange = { cfg = cfg.copy(quickLibraryLabel = it) },
                        onBgChange = { cfg = cfg.copy(quickLibraryBgHex = it) },
                        onIconChange = { cfg = cfg.copy(quickLibraryIconHex = it) },
                        onTextChange = { cfg = cfg.copy(quickLibraryTextHex = it) },
                        onOrderChange = { cfg = cfg.copy(quickLibraryOrder = it) },
                    )
                }
                item {
                    QuickActionEditorCard(
                        title = "Quick Action: Daily Quiz (optional 4th)",
                        enabled = cfg.quickDailyQuizEnabled,
                        label = cfg.quickDailyQuizLabel,
                        bgHex = cfg.quickDailyQuizBgHex,
                        iconHex = cfg.quickDailyQuizIconHex,
                        textHex = cfg.quickDailyQuizTextHex,
                        order = cfg.quickDailyQuizOrder,
                        onEnabledChange = { cfg = cfg.copy(quickDailyQuizEnabled = it) },
                        onLabelChange = { cfg = cfg.copy(quickDailyQuizLabel = it) },
                        onBgChange = { cfg = cfg.copy(quickDailyQuizBgHex = it) },
                        onIconChange = { cfg = cfg.copy(quickDailyQuizIconHex = it) },
                        onTextChange = { cfg = cfg.copy(quickDailyQuizTextHex = it) },
                        onOrderChange = { cfg = cfg.copy(quickDailyQuizOrder = it) },
                    )
                }
            }

            "continue" -> item {
                StyleCard("Continue Learning Section") {
                    ToggleRow("Show Continue Learning Section", cfg.continueEnabled) { cfg = cfg.copy(continueEnabled = it) }
                    ToggleRow("Show Empty State (when no activity)", cfg.continueShowEmptyState) { cfg = cfg.copy(continueShowEmptyState = it) }
                    OutlinedTextField(cfg.continueTitle, { cfg = cfg.copy(continueTitle = it) }, label = { Text("Section Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(cfg.continueSubtitle, { cfg = cfg.copy(continueSubtitle = it) }, label = { Text("Subtitle (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(cfg.continueButtonText, { cfg = cfg.copy(continueButtonText = it) }, label = { Text("Resume Button Text") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("Card Style", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("card" to "Card", "soft" to "Soft", "outlined" to "Outlined").forEach { (k, label) ->
                            FilterChip(selected = cfg.continueCardStyle == k, onClick = { cfg = cfg.copy(continueCardStyle = k) }, label = { Text(label) })
                        }
                    }
                    HexColorField("Background Hex", cfg.continueBgColorHex) { cfg = cfg.copy(continueBgColorHex = it) }
                    HexColorField("Title Text Hex", cfg.continueTextColorHex) { cfg = cfg.copy(continueTextColorHex = it) }
                    HexColorField("Subtitle Text Hex", cfg.continueSubtitleColorHex) { cfg = cfg.copy(continueSubtitleColorHex = it) }
                    HexColorField("Progress Bar Color Hex", cfg.continueProgressColorHex) { cfg = cfg.copy(continueProgressColorHex = it) }
                    HexColorField("Button Background Hex", cfg.continueButtonBgHex) { cfg = cfg.copy(continueButtonBgHex = it) }
                    HexColorField("Button Text Hex", cfg.continueButtonTextHex) { cfg = cfg.copy(continueButtonTextHex = it) }
                }
            }

            "cards" -> item {
                StyleCard("Course & Book Cards (Home Page)") {
                    ToggleRow("Show Digital Library Shelf on Home", cfg.cardSectionVisible) { cfg = cfg.copy(cardSectionVisible = it) }
                    OutlinedTextField(
                        value = cfg.cardSectionTitle,
                        onValueChange = { cfg = cfg.copy(cardSectionTitle = it) },
                        label = { Text("Library Shelf Title Override (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ToggleRow("Show Rating (only if real data exists)", cfg.cardShowRating) { cfg = cfg.copy(cardShowRating = it) }
                    ToggleRow("Show Review Count (only if real data exists)", cfg.cardShowReviewCount) { cfg = cfg.copy(cardShowReviewCount = it) }
                    HexColorField("Card Background Hex", cfg.cardBgColorHex) { cfg = cfg.copy(cardBgColorHex = it) }
                    HexColorField("Card Title Text Hex", cfg.cardTextColorHex) { cfg = cfg.copy(cardTextColorHex = it) }
                    HexColorField("Current Price Color Hex", cfg.cardPriceColorHex) { cfg = cfg.copy(cardPriceColorHex = it) }
                    HexColorField("Original Price (Strikethrough) Hex", cfg.cardOriginalPriceColorHex) { cfg = cfg.copy(cardOriginalPriceColorHex = it) }
                }
            }

            "nav" -> item {
                StyleCard("Bottom Navigation Bar") {
                    OutlinedTextField(
                        value = cfg.navLabelSizeSp.toString(),
                        onValueChange = { cfg = cfg.copy(navLabelSizeSp = it.toLongOrNull()?.coerceIn(9L, 14L) ?: cfg.navLabelSizeSp) },
                        label = { Text("Label Font Size (sp, 9–14)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ToggleRow("Bold Navigation Labels", cfg.navLabelBold) { cfg = cfg.copy(navLabelBold = it) }
                    HexColorField("Inactive Label Color Hex", cfg.navLabelColorHex) { cfg = cfg.copy(navLabelColorHex = it) }
                    HexColorField("Active Pill Background Hex", cfg.navActiveBgColorHex) { cfg = cfg.copy(navActiveBgColorHex = it) }
                    HexColorField("Active Icon & Label Hex", cfg.navActiveIconColorHex) { cfg = cfg.copy(navActiveIconColorHex = it) }
                }
            }
        }
    }

    if (showPreview) {
        HomeCustomizationPreviewDialog(
            config = cfg,
            onDismiss = { showPreview = false },
            onPublish = {
                viewModel.publishHomeCustomization(cfg)
                showPreview = false
            },
        )
    }
}

@Composable
private fun StyleCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
            content()
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
internal fun HexColorField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
) {
    val previewColor = parseHexColor(value, Color.Transparent)
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        trailingIcon = {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(previewColor)
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
            )
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun QuickActionEditorCard(
    title: String,
    enabled: Boolean,
    label: String,
    bgHex: String,
    iconHex: String,
    textHex: String,
    order: Long,
    onEnabledChange: (Boolean) -> Unit,
    onLabelChange: (String) -> Unit,
    onBgChange: (String) -> Unit,
    onIconChange: (String) -> Unit,
    onTextChange: (String) -> Unit,
    onOrderChange: (Long) -> Unit,
) {
    StyleCard(title) {
        ToggleRow("Visible", enabled, onEnabledChange)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(label, onLabelChange, label = { Text("Label") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(
                value = order.toString(),
                onValueChange = { onOrderChange(it.toLongOrNull()?.coerceIn(0L, 10L) ?: order) },
                label = { Text("Order") },
                singleLine = true,
                modifier = Modifier.width(84.dp),
            )
        }
        HexColorField("Pastel Background Hex", bgHex, onBgChange)
        HexColorField("Icon Color Hex", iconHex, onIconChange)
        HexColorField("Text Color Hex", textHex, onTextChange)
    }
}

@Composable
private fun HomeCustomizationPreviewDialog(
    config: HomeCustomizationConfig,
    onDismiss: () -> Unit,
    onPublish: () -> Unit,
) {
    val greetingColor = parseHexColor(config.greetingColorHex, MaterialTheme.colorScheme.onBackground)
    val subColor = parseHexColor(config.subtitleColorHex, MaterialTheme.colorScheme.onSurfaceVariant)
    val searchBg = parseHexColor(config.searchBgColorHex, MaterialTheme.colorScheme.surface)
    val searchIcon = parseHexColor(config.searchIconColorHex, MaterialTheme.colorScheme.primary)
    val continueBg = parseHexColor(config.continueBgColorHex, MaterialTheme.colorScheme.surface)
    val continueTitleColor = parseHexColor(config.continueTextColorHex, MaterialTheme.colorScheme.onSurface)
    val continueProgColor = parseHexColor(config.continueProgressColorHex, MaterialTheme.colorScheme.primary)
    val continueBtnBg = parseHexColor(config.continueButtonBgHex, MaterialTheme.colorScheme.primary)
    val continueBtnText = parseHexColor(config.continueButtonTextHex, Color.White)
    val cardBg = parseHexColor(config.cardBgColorHex, MaterialTheme.colorScheme.surface)
    val cardText = parseHexColor(config.cardTextColorHex, MaterialTheme.colorScheme.onSurface)
    val priceColor = parseHexColor(config.cardPriceColorHex, MaterialTheme.colorScheme.primary)
    val origColor = parseHexColor(config.cardOriginalPriceColorHex, MaterialTheme.colorScheme.onSurfaceVariant)
    val navLabelColor = parseHexColor(config.navLabelColorHex, MaterialTheme.colorScheme.onSurface)
    val navActiveBg = parseHexColor(config.navActiveBgColorHex, MaterialTheme.colorScheme.primaryContainer)
    val navActiveIcon = parseHexColor(config.navActiveIconColorHex, MaterialTheme.colorScheme.primary)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Home Style Preview") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = AccessControlHelpers.formatGreeting(config.greetingTemplate, "Student"),
                    fontSize = config.greetingFontSizeSp.coerceIn(16L, 26L).toInt().sp,
                    fontWeight = FontWeight.Bold,
                    color = greetingColor,
                )
                Text(config.greetingSubtitle, style = MaterialTheme.typography.bodySmall, color = subColor)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = searchBg,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().height(config.searchHeightDp.coerceIn(40L, 54L).toInt().dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Search, null, tint = searchIcon, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(config.searchPlaceholder, style = MaterialTheme.typography.labelSmall, color = subColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(Icons.Rounded.Tune, null, tint = searchIcon, modifier = Modifier.size(16.dp))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    config.quickActionsOrdered().filter { it.enabled }.forEach { a ->
                        val icon = when (a.id) {
                            "notes" -> Icons.Rounded.Description
                            "mcq" -> Icons.Rounded.Quiz
                            "library" -> Icons.Rounded.MenuBook
                            else -> Icons.Rounded.Timer
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = parseHexColor(a.bgColorHex, MaterialTheme.colorScheme.primaryContainer),
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(icon, null, tint = parseHexColor(a.iconColorHex, MaterialTheme.colorScheme.primary), modifier = Modifier.size(18.dp))
                                Text(a.label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = parseHexColor(a.textColorHex, Color.Black), maxLines = 1)
                            }
                        }
                    }
                }
                if (config.continueEnabled) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = continueBg,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(config.continueTitle, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = continueTitleColor)
                            LinearProgressIndicator(
                                progress = { 0.4f },
                                color = continueProgColor,
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp)),
                            )
                            Surface(shape = RoundedCornerShape(8.dp), color = continueBtnBg) {
                                Text(
                                    text = config.continueButtonText,
                                    color = continueBtnText,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Sample Book / Course Card", style = MaterialTheme.typography.labelLarge, color = cardText)
                        if (config.cardShowRating) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Star, null, tint = Color(0xFFD49B1A), modifier = Modifier.size(12.dp))
                                Text(" 4.8" + if (config.cardShowReviewCount) " (24)" else "", style = MaterialTheme.typography.labelSmall, color = cardText)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("৳500", style = MaterialTheme.typography.labelSmall.copy(textDecoration = TextDecoration.LineThrough), color = origColor)
                            Text("৳350", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = priceColor)
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), RoundedCornerShape(10.dp)).padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                ) {
                    val navItems = listOf(
                        "Home" to Icons.Rounded.Home,
                        "Courses" to Icons.Rounded.School,
                        "Library" to Icons.Rounded.MenuBook,
                        "Saved" to Icons.Rounded.Bookmark,
                        "Profile" to Icons.Rounded.Person,
                    )
                    navItems.forEachIndexed { idx, (label, icon) ->
                        val active = idx == 0
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (active) navActiveBg else Color.Transparent)
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Icon(icon, null, tint = if (active) navActiveIcon else navLabelColor.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
                            }
                            Text(
                                text = label,
                                fontSize = config.navLabelSizeSp.coerceIn(9L, 12L).toInt().sp,
                                fontWeight = if (config.navLabelBold) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) navActiveIcon else navLabelColor,
                            )
                        }
                    }
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        confirmButton = { Button(onClick = onPublish) { Text("Publish Live") } },
    )
}
