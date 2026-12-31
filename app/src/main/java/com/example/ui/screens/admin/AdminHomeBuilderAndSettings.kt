package com.example.ui.screens.admin

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BannerItem
import com.example.data.HomeCustomizationConfig
import com.example.data.HomepageSection
import com.example.data.HomepageVersion
import com.example.data.PaymentMethod
import com.example.data.PaymentRequest
import com.example.data.SectionTypes
import com.example.data.StorageFolder
import com.example.ui.components.EdAsyncImage
import com.example.ui.components.EdBadge
import com.example.util.UrlUtils
import com.example.viewmodel.AdminViewModel

@Composable
fun AdminHomeBuilderTab(
    viewModel: AdminViewModel,
    sections: List<HomepageSection>,
    banners: List<BannerItem>,
    versions: List<HomepageVersion>,
    homeCustomization: HomeCustomizationConfig = HomeCustomizationConfig(),
    homeCustomizationDraft: HomeCustomizationConfig = HomeCustomizationConfig(),
    busy: Boolean,
) {
    val context = LocalContext.current
    var builderMode by remember { mutableStateOf("layout") } // "layout" or "style"
    var bannerTitle by remember { mutableStateOf("") }
    var bannerSubtitle by remember { mutableStateOf("") }
    var bannerImgUrl by remember { mutableStateOf("") }
    var bannerBtnText by remember { mutableStateOf("Explore") }
    var bannerDest by remember { mutableStateOf("courses") }
    var editingBanner by remember { mutableStateOf<BannerItem?>(null) }

    var secTitle by remember { mutableStateOf("") }
    var secDesc by remember { mutableStateOf("") }
    var secType by remember { mutableStateOf(SectionTypes.POPULAR_COURSES) }
    var acadTitle by remember { mutableStateOf("") }
    var acadDesc by remember { mutableStateOf("") }
    var editingAcadSection by remember { mutableStateOf<HomepageSection?>(null) }
    var deletingAcadSection by remember { mutableStateOf<HomepageSection?>(null) }
    var versionLabel by remember { mutableStateOf("") }
    var showPreview by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = builderMode == "layout",
                onClick = { builderMode = "layout" },
                label = { Text("Layout & Banners") },
                modifier = Modifier.testTag("home_builder_mode_layout"),
            )
            FilterChip(
                selected = builderMode == "style",
                onClick = { builderMode = "style" },
                label = { Text("Home Style") },
                modifier = Modifier.testTag("home_builder_mode_style"),
            )
        }
        if (builderMode == "style") {
            AdminHomeCustomizationTab(
                viewModel = viewModel,
                liveConfig = homeCustomization,
                draftConfig = homeCustomizationDraft,
                busy = busy,
            )
            return@Column
        }

    val academicSections = remember(sections) {
        sections.filter { it.sectionType == SectionTypes.ACADEMIC_GROUP }.sortedBy { it.orderIndex }
    }
    val generalSections = remember(sections) {
        sections.filter { it.sectionType != SectionTypes.ACADEMIC_GROUP }.sortedBy { it.orderIndex }
    }

    val bannerPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            viewModel.uploadFileToSupabase(context, uri, StorageFolder.BANNERS) { bannerImgUrl = it }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Preview & Publish Snapshot Toolbar
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Homepage Builder & Version Control", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(versionLabel, { versionLabel = it }, label = { Text("Snapshot Label (e.g., Exam Season v2)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { showPreview = true }, modifier = Modifier.weight(1f)) { Text("Preview") }
                        OutlinedButton(
                            onClick = {
                                viewModel.saveHomepageDraft(versionLabel.ifBlank { "Draft Snapshot" })
                                versionLabel = ""
                            },
                            enabled = !busy,
                            modifier = Modifier.weight(1f),
                        ) { Text("Save Draft") }
                        Button(
                            onClick = {
                                viewModel.publishHomepageSnapshot(versionLabel.ifBlank { "Published Snapshot" })
                                versionLabel = ""
                            },
                            enabled = !busy,
                            modifier = Modifier.weight(1f),
                        ) { Text("Publish") }
                    }
                }
            }
        }

        // Banners
        item {
            Text("Banners (${banners.size})", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(bannerTitle, { bannerTitle = it }, label = { Text("Banner Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(bannerSubtitle, { bannerSubtitle = it }, label = { Text("Banner Subtitle") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(bannerBtnText, { bannerBtnText = it }, label = { Text("Button Text") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("courses", "library", "notes", "quizzes")) { dest ->
                            val label = if (dest == "quizzes") "MCQ" else dest.replaceFirstChar { it.uppercase() }
                            FilterChip(selected = bannerDest == dest, onClick = { bannerDest = dest }, label = { Text(label) })
                        }
                    }
                    OutlinedTextField(bannerImgUrl, { bannerImgUrl = it }, label = { Text("Image URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { bannerPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.weight(1f)) {
                            Text("Upload Image")
                        }
                        Button(
                            onClick = {
                                viewModel.saveBanner(
                                    BannerItem(
                                        title = bannerTitle,
                                        subtitle = bannerSubtitle,
                                        imageUrl = bannerImgUrl,
                                        buttonText = bannerBtnText,
                                        destination = bannerDest,
                                        orderIndex = banners.size.toLong(),
                                        active = true,
                                    )
                                )
                                bannerTitle = ""
                                bannerSubtitle = ""
                                bannerImgUrl = ""
                            },
                            enabled = !busy && bannerTitle.isNotBlank(),
                            modifier = Modifier.weight(1f),
                        ) { Text("Add Banner") }
                    }
                }
            }
        }
        items(banners, key = { it.id }) { b ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(b.title.ifBlank { "Banner #${b.orderIndex + 1}" }, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${b.destination.uppercase()} · Overlay ${if (b.showTextOverlay) "ON" else "OFF"} · CTA ${b.ctaPosition}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    IconButton(onClick = { editingBanner = b }) {
                        Icon(Icons.Rounded.Edit, "Customize banner")
                    }
                    Switch(checked = b.active, onCheckedChange = { viewModel.saveBanner(b.copy(active = it)) })
                    IconButton(onClick = { viewModel.deleteBanner(b.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, "Delete banner", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        // Academic Sections (Below Homepage Banner)
        item {
            Spacer(Modifier.height(6.dp))
            Text("Academic Sections Below Banner (${academicSections.size})", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Create dynamic academic section cards rendered right below the homepage banner. Assign courses to a section inside Courses.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = acadTitle,
                        onValueChange = { acadTitle = it },
                        label = { Text("Section Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = acadDesc,
                        onValueChange = { acadDesc = it },
                        label = { Text("Short Description (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            viewModel.saveSection(
                                HomepageSection(
                                    title = acadTitle.trim(),
                                    description = acadDesc.trim(),
                                    sectionType = SectionTypes.ACADEMIC_GROUP,
                                    orderIndex = academicSections.size.toLong(),
                                    visible = true,
                                    status = "published",
                                )
                            )
                            acadTitle = ""
                            acadDesc = ""
                        },
                        enabled = !busy && acadTitle.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Add Academic Section") }
                }
            }
        }
        items(academicSections, key = { "acad_${it.id}" }) { sec ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(sec.title, style = MaterialTheme.typography.titleSmall)
                        if (sec.description.isNotBlank()) {
                            Text(sec.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            EdBadge("#${sec.orderIndex + 1}")
                            EdBadge(if (sec.status == "draft") "DRAFT" else "PUBLISHED")
                            if (!sec.visible) EdBadge("HIDDEN")
                        }
                    }
                    IconButton(onClick = { viewModel.saveSection(sec.copy(orderIndex = (sec.orderIndex - 1L).coerceAtLeast(0L))) }) {
                        Icon(Icons.Rounded.ArrowUpward, "Move up")
                    }
                    IconButton(onClick = { viewModel.saveSection(sec.copy(orderIndex = sec.orderIndex + 1L)) }) {
                        Icon(Icons.Rounded.ArrowDownward, "Move down")
                    }
                    IconButton(onClick = { editingAcadSection = sec }) {
                        Icon(Icons.Rounded.Edit, "Edit academic section")
                    }
                    IconButton(onClick = { viewModel.saveSection(sec.copy(visible = !sec.visible)) }) {
                        Icon(
                            imageVector = if (sec.visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            contentDescription = "Toggle visibility",
                            tint = if (sec.visible) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { deletingAcadSection = sec }) {
                        Icon(Icons.Rounded.DeleteOutline, "Delete academic section", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        // Homepage Sections
        item {
            Spacer(Modifier.height(6.dp))
            Text("Homepage Sections (${generalSections.size})", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(secTitle, { secTitle = it }, label = { Text("Section Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(secDesc, { secDesc = it }, label = { Text("Description") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(SectionTypes.all.filter { it.first != SectionTypes.ACADEMIC_GROUP }) { (key, label) ->
                            FilterChip(selected = secType == key, onClick = { secType = key }, label = { Text(label) })
                        }
                    }
                    Button(
                        onClick = {
                            viewModel.saveSection(
                                HomepageSection(
                                    title = secTitle,
                                    description = secDesc,
                                    sectionType = secType,
                                    orderIndex = generalSections.size.toLong(),
                                    visible = true,
                                    status = "published",
                                )
                            )
                            secTitle = ""
                            secDesc = ""
                        },
                        enabled = !busy && secTitle.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Add Section") }
                }
            }
        }
        items(generalSections, key = { it.id }) { sec ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(sec.title, style = MaterialTheme.typography.titleSmall)
                        Text("${sec.sectionType} · #${sec.orderIndex}", style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick = { viewModel.saveSection(sec.copy(orderIndex = (sec.orderIndex - 1L).coerceAtLeast(0L))) }) {
                        Icon(Icons.Rounded.ArrowUpward, "Move up")
                    }
                    IconButton(onClick = { viewModel.saveSection(sec.copy(orderIndex = sec.orderIndex + 1L)) }) {
                        Icon(Icons.Rounded.ArrowDownward, "Move down")
                    }
                    IconButton(onClick = { viewModel.saveSection(sec.copy(visible = !sec.visible)) }) {
                        Icon(
                            imageVector = if (sec.visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            contentDescription = "Toggle visibility",
                            tint = if (sec.visible) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { viewModel.deleteSection(sec.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, "Delete section", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        if (versions.isNotEmpty()) {
            item { Text("Version History", style = MaterialTheme.typography.titleLarge) }
            items(versions, key = { it.id }) { ver ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ver.label, style = MaterialTheme.typography.titleSmall)
                            EdBadge(ver.status.uppercase())
                        }
                        OutlinedButton(onClick = { viewModel.restoreVersion(ver) }) { Text("Restore") }
                    }
                }
            }
        }
    }

    if (showPreview) {
        AlertDialog(
            onDismissRequest = { showPreview = false },
            title = { Text("Published Homepage Layout Preview") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Active Banners: ${banners.count { it.active }}", style = MaterialTheme.typography.labelLarge)
                    Text("Academic Sections Below Banner: ${academicSections.count { it.visible && it.status != "draft" }}", style = MaterialTheme.typography.bodySmall)
                    generalSections.filter { it.visible && it.status != "draft" }.sortedBy { it.orderIndex }.forEachIndexed { idx, s ->
                        Text("${idx + 1}. ${s.title} (${s.sectionType})", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPreview = false }) { Text("Close") } },
        )
    }

    editingAcadSection?.let { sec ->
        var editTitle by remember(sec.id) { mutableStateOf(sec.title) }
        var editDesc by remember(sec.id) { mutableStateOf(sec.description) }
        var editVisible by remember(sec.id) { mutableStateOf(sec.visible) }
        var editPublished by remember(sec.id) { mutableStateOf(sec.status != "draft") }

        AlertDialog(
            onDismissRequest = { editingAcadSection = null },
            title = { Text("Edit Academic Section") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(editTitle, { editTitle = it }, label = { Text("Section Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(editDesc, { editDesc = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Visible on Homepage")
                        Switch(checked = editVisible, onCheckedChange = { editVisible = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Published")
                        Switch(checked = editPublished, onCheckedChange = { editPublished = it })
                    }
                }
            },
            dismissButton = { TextButton(onClick = { editingAcadSection = null }) { Text("Cancel") } },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveSection(
                            sec.copy(
                                title = editTitle.trim(),
                                description = editDesc.trim(),
                                visible = editVisible,
                                status = if (editPublished) "published" else "draft",
                            )
                        )
                        editingAcadSection = null
                    },
                    enabled = !busy && editTitle.isNotBlank(),
                ) { Text("Save") }
            },
        )
    }

    deletingAcadSection?.let { sec ->
        ConfirmDeleteDialog(
            title = "Delete Academic Section?",
            body = "Remove \"${sec.title}\" from the homepage? Assigned courses will not be deleted.",
            onDismiss = { deletingAcadSection = null },
            onConfirm = {
                viewModel.deleteSection(sec.id)
                deletingAcadSection = null
            },
        )
    }

    editingBanner?.let { b ->
        var eTitle by remember(b.id) { mutableStateOf(b.title) }
        var eSub by remember(b.id) { mutableStateOf(b.subtitle) }
        var eImg by remember(b.id) { mutableStateOf(b.imageUrl) }
        var eBtn by remember(b.id) { mutableStateOf(b.buttonText) }
        var eDest by remember(b.id) { mutableStateOf(b.destination) }
        var eShowText by remember(b.id) { mutableStateOf(b.showTextOverlay) }
        var eShowCta by remember(b.id) { mutableStateOf(b.showCtaButton) }
        var eCtaBg by remember(b.id) { mutableStateOf(b.ctaBgColorHex) }
        var eCtaText by remember(b.id) { mutableStateOf(b.ctaTextColorHex) }
        var eCtaPos by remember(b.id) { mutableStateOf(b.ctaPosition) }
        var eShowGrad by remember(b.id) { mutableStateOf(b.showGradient) }
        var eGradInt by remember(b.id) { mutableStateOf(b.gradientIntensity.toString()) }

        AlertDialog(
            onDismissRequest = { editingBanner = null },
            title = { Text("Customize Banner") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(eTitle, { eTitle = it }, label = { Text("Title (used if overlay ON)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(eSub, { eSub = it }, label = { Text("Subtitle (used if overlay ON)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(eImg, { eImg = it }, label = { Text("Image URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(eBtn, { eBtn = it }, label = { Text("CTA Button Text") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("Destination", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("courses", "library", "notes", "quizzes")) { dest ->
                            val label = if (dest == "quizzes") "MCQ" else dest.replaceFirstChar { it.uppercase() }
                            FilterChip(selected = eDest == dest, onClick = { eDest = dest }, label = { Text(label) })
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Show Text Overlay")
                        Switch(checked = eShowText, onCheckedChange = { eShowText = it })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Show Gradient Overlay")
                        Switch(checked = eShowGrad, onCheckedChange = { eShowGrad = it })
                    }
                    if (eShowGrad) {
                        OutlinedTextField(eGradInt, { eGradInt = it }, label = { Text("Gradient Intensity (0.0 – 0.9)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Show CTA Button")
                        Switch(checked = eShowCta, onCheckedChange = { eShowCta = it })
                    }
                    if (eShowCta) {
                        Text("CTA Button Position", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf("bottom_end" to "Bottom End", "bottom_start" to "Bottom Start", "center_start" to "Center Start")) { (pos, label) ->
                                FilterChip(selected = eCtaPos == pos, onClick = { eCtaPos = pos }, label = { Text(label) })
                            }
                        }
                        HexColorField("CTA Background Hex", eCtaBg) { eCtaBg = it }
                        HexColorField("CTA Text Color Hex", eCtaText) { eCtaText = it }
                    }
                }
            },
            dismissButton = { TextButton(onClick = { editingBanner = null }) { Text("Cancel") } },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveBanner(
                            b.copy(
                                title = eTitle.trim(),
                                subtitle = eSub.trim(),
                                imageUrl = eImg.trim(),
                                buttonText = eBtn.trim().ifBlank { "Explore" },
                                destination = eDest,
                                showTextOverlay = eShowText,
                                showCtaButton = eShowCta,
                                ctaBgColorHex = eCtaBg.trim(),
                                ctaTextColorHex = eCtaText.trim(),
                                ctaPosition = eCtaPos,
                                showGradient = eShowGrad,
                                gradientIntensity = (eGradInt.toDoubleOrNull() ?: b.gradientIntensity).coerceIn(0.0, 0.9),
                            )
                        )
                        editingBanner = null
                    },
                    enabled = !busy,
                ) { Text("Save") }
            },
        )
    }
    } // end Column
}

private val PAYMENT_ACCOUNT_TYPES = listOf("Personal", "Agent", "Merchant", "Bank Account")

@Composable
fun AdminPaymentsTab(
    viewModel: AdminViewModel,
    paymentRequests: List<PaymentRequest>,
    paymentMethods: List<PaymentMethod>,
    busy: Boolean,
    focusedPaymentRequestId: String? = null,
    onClearFocusedPaymentRequest: () -> Unit = {},
) {
    var detailTarget by remember { mutableStateOf<PaymentRequest?>(null) }
    var rejectTarget by remember { mutableStateOf<PaymentRequest?>(null) }
    var rejectReason by remember { mutableStateOf("") }
    var editMethodTarget by remember { mutableStateOf<PaymentMethod?>(null) }

    LaunchedEffect(focusedPaymentRequestId, paymentRequests) {
        if (!focusedPaymentRequestId.isNullOrBlank()) {
            val match = paymentRequests.firstOrNull { it.id == focusedPaymentRequestId }
            if (match != null) {
                detailTarget = match
                onClearFocusedPaymentRequest()
            }
        }
    }

    var mName by remember { mutableStateOf("") }
    var mAccount by remember { mutableStateOf("") }
    var mType by remember { mutableStateOf("Personal") }
    var mLogoUrl by remember { mutableStateOf("") }
    var mLogoError by remember { mutableStateOf<String?>(null) }
    var mInstructions by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                "Payment Verification Queue (${paymentRequests.count { it.status == "pending" }} pending)",
                style = MaterialTheme.typography.titleLarge,
            )
        }
        if (paymentRequests.isEmpty()) {
            item {
                Text(
                    "No payment requests submitted yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(paymentRequests, key = { it.id }) { req ->
            val dateLabel = remember(req.createdAt) { UrlUtils.formatDateTime(req.createdAt) }
            Surface(
                onClick = { detailTarget = req },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_payment_request_${req.id}"),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(req.courseTitle, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        EdBadge(
                            text = req.status.uppercase(),
                            containerColor = when (req.status) {
                                "approved" -> Color(0xFFE8F5EC)
                                "rejected" -> MaterialTheme.colorScheme.errorContainer
                                else -> Color(0xFFFFF4E0)
                            },
                            contentColor = when (req.status) {
                                "approved" -> Color(0xFF1F7A46)
                                "rejected" -> MaterialTheme.colorScheme.onErrorContainer
                                else -> Color(0xFF8A5400)
                            },
                        )
                    }
                    Text(
                        text = buildString {
                            append(req.studentName)
                            if (req.studentEmail.isNotBlank()) append(" (${req.studentEmail})")
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = "${req.methodName} · ৳${UrlUtils.formatBdt(req.amount)} BDT · TrxID: ${req.transactionId}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    )
                    if (req.couponCode.isNotBlank()) {
                        val orig = if (req.originalAmount > 0.0) req.originalAmount else (req.amount + req.discountAmount)
                        Text(
                            text = "Coupon: ${req.couponCode} (Original ৳${UrlUtils.formatBdt(orig)} − Discount ৳${UrlUtils.formatBdt(req.discountAmount)})",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(0xFF1F7A46),
                        )
                    }
                    if (req.senderPhone.isNotBlank()) {
                        Text(
                            text = "Sender Phone: ${req.senderPhone}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (req.status == "pending") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { viewModel.approvePayment(req) },
                                enabled = !busy,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F7A46)),
                                modifier = Modifier.weight(1f),
                            ) { Text("Approve & Enroll") }
                            OutlinedButton(
                                onClick = { rejectTarget = req; rejectReason = "" },
                                enabled = !busy,
                                modifier = Modifier.weight(1f),
                            ) { Text("Reject") }
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(8.dp))
            Text("Payment Methods", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Add Payment Method", style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(
                        value = mName,
                        onValueChange = { mName = it },
                        label = { Text("Payment Method Name (e.g., bKash, Nagad, Rocket)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = mAccount,
                        onValueChange = { mAccount = it },
                        label = { Text("Account Number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text("Account Type", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(PAYMENT_ACCOUNT_TYPES) { typeOption ->
                            FilterChip(
                                selected = mType.equals(typeOption, ignoreCase = true),
                                onClick = { mType = typeOption },
                                label = { Text(typeOption) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = mType,
                        onValueChange = { mType = it },
                        label = { Text("Account Type (Personal / Agent / Custom)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = mLogoUrl,
                        onValueChange = {
                            mLogoUrl = it
                            mLogoError = if (it.isBlank()) null else UrlUtils.validateImageUrl(it, required = false)
                        },
                        label = { Text("Logo / Icon URL (Optional)") },
                        placeholder = { Text("https://example.com/logo.png") },
                        isError = mLogoError != null,
                        supportingText = mLogoError?.let { err -> { Text(err) } },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = mInstructions,
                        onValueChange = { mInstructions = it },
                        label = { Text("Payment Instructions (Optional)") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            val cleanLogo = mLogoUrl.trim()
                            val err = UrlUtils.validateImageUrl(cleanLogo, required = false)
                            if (err != null) {
                                mLogoError = err
                                return@Button
                            }
                            viewModel.savePaymentMethod(
                                PaymentMethod(
                                    name = mName.trim(),
                                    accountNumber = mAccount.trim(),
                                    accountType = mType.trim().ifBlank { "Personal" },
                                    logoUrl = cleanLogo,
                                    instructions = mInstructions.trim(),
                                    active = true,
                                    orderIndex = paymentMethods.size.toLong(),
                                ),
                                onSuccess = {
                                    mName = ""
                                    mAccount = ""
                                    mLogoUrl = ""
                                    mLogoError = null
                                    mInstructions = ""
                                },
                            )
                        },
                        enabled = !busy && mName.isNotBlank() && mAccount.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Add Payment Method") }
                }
            }
        }
        items(paymentMethods, key = { it.id }) { m ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (UrlUtils.isHttpUrl(m.logoUrl)) {
                        EdAsyncImage(
                            imageUrl = m.logoUrl,
                            fallbackRes = R.drawable.ic_ed_academy_mark,
                            contentDescription = m.name,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.size(34.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AccountBalanceWallet,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${m.name} (${m.accountType})", style = MaterialTheme.typography.titleSmall)
                        Text(m.accountNumber, style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = if (m.active) "Enabled" else "Disabled",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (m.active) Color(0xFF1F7A46) else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { editMethodTarget = m }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit payment method")
                    }
                    Switch(
                        checked = m.active,
                        onCheckedChange = { viewModel.savePaymentMethod(m.copy(active = it)) },
                    )
                    IconButton(onClick = { viewModel.deletePaymentMethod(m.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, "Delete method", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    detailTarget?.let { req ->
        val dateLabel = remember(req.createdAt) { UrlUtils.formatDateTime(req.createdAt) }
        AlertDialog(
            onDismissRequest = { detailTarget = null },
            title = { Text("Payment Request Details") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    EdBadge(
                        text = req.status.uppercase(),
                        containerColor = when (req.status) {
                            "approved" -> Color(0xFFE8F5EC)
                            "rejected" -> MaterialTheme.colorScheme.errorContainer
                            else -> Color(0xFFFFF4E0)
                        },
                        contentColor = when (req.status) {
                            "approved" -> Color(0xFF1F7A46)
                            "rejected" -> MaterialTheme.colorScheme.onErrorContainer
                            else -> Color(0xFF8A5400)
                        },
                    )
                    Text("Student: ${req.studentName}", style = MaterialTheme.typography.bodyMedium)
                    Text("Student ID: ${req.userId}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (req.studentEmail.isNotBlank()) {
                        Text("Email: ${req.studentEmail}", style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(2.dp))
                    Text("Course: ${req.courseTitle}", style = MaterialTheme.typography.bodyMedium)
                    Text("Course ID: ${req.courseId}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(2.dp))
                    if (req.couponCode.isNotBlank()) {
                        val orig = if (req.originalAmount > 0.0) req.originalAmount else (req.amount + req.discountAmount)
                        Text("Original Price: ৳${UrlUtils.formatBdt(orig)} BDT", style = MaterialTheme.typography.bodySmall)
                        Text("Coupon Code: ${req.couponCode}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
                        Text("Discount Amount: −৳${UrlUtils.formatBdt(req.discountAmount)} BDT", style = MaterialTheme.typography.bodySmall, color = Color(0xFF1F7A46))
                    }
                    Text(
                        "Amount Payable: ৳${UrlUtils.formatBdt(req.amount)} BDT",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text("Payment Method: ${req.methodName}", style = MaterialTheme.typography.bodyMedium)
                    Text("Sender Phone: ${req.senderPhone.ifBlank { "Not provided" }}", style = MaterialTheme.typography.bodyMedium)
                    Text("Transaction ID: ${req.transactionId}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                    Text("Submitted: $dateLabel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (req.rejectionReason.isNotBlank()) {
                        Text("Rejection Reason: ${req.rejectionReason}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            dismissButton = {
                if (req.status == "pending") {
                    TextButton(
                        onClick = {
                            rejectTarget = req
                            rejectReason = ""
                            detailTarget = null
                        },
                    ) { Text("Reject", color = MaterialTheme.colorScheme.error) }
                } else {
                    TextButton(onClick = { detailTarget = null }) { Text("Close") }
                }
            },
            confirmButton = {
                if (req.status == "pending") {
                    Button(
                        onClick = {
                            viewModel.approvePayment(req)
                            detailTarget = null
                        },
                        enabled = !busy,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F7A46)),
                    ) { Text("Approve & Enroll") }
                }
            },
        )
    }

    editMethodTarget?.let { method ->
        var editName by remember(method.id) { mutableStateOf(method.name) }
        var editAccount by remember(method.id) { mutableStateOf(method.accountNumber) }
        var editType by remember(method.id) { mutableStateOf(method.accountType) }
        var editLogo by remember(method.id) { mutableStateOf(method.logoUrl) }
        var editLogoErr by remember(method.id) { mutableStateOf<String?>(null) }
        var editInstructions by remember(method.id) { mutableStateOf(method.instructions) }
        var editActive by remember(method.id) { mutableStateOf(method.active) }

        AlertDialog(
            onDismissRequest = { editMethodTarget = null },
            title = { Text("Edit Payment Method") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text("Payment Method Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text("Account Type", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(PAYMENT_ACCOUNT_TYPES) { typeOption ->
                            FilterChip(
                                selected = editType.equals(typeOption, ignoreCase = true),
                                onClick = { editType = typeOption },
                                label = { Text(typeOption) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = editType,
                        onValueChange = { editType = it },
                        label = { Text("Account Type") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = editAccount,
                        onValueChange = { editAccount = it },
                        label = { Text("Account Number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = editLogo,
                        onValueChange = {
                            editLogo = it
                            editLogoErr = if (it.isBlank()) null else UrlUtils.validateImageUrl(it, required = false)
                        },
                        label = { Text("Logo / Icon URL (Optional)") },
                        placeholder = { Text("https://example.com/logo.png") },
                        isError = editLogoErr != null,
                        supportingText = editLogoErr?.let { err -> { Text(err) } },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = editInstructions,
                        onValueChange = { editInstructions = it },
                        label = { Text("Payment Instructions") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (editActive) "Enabled" else "Disabled")
                        Switch(checked = editActive, onCheckedChange = { editActive = it })
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { editMethodTarget = null }) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleanLogo = editLogo.trim()
                        val err = UrlUtils.validateImageUrl(cleanLogo, required = false)
                        if (err != null) {
                            editLogoErr = err
                            return@Button
                        }
                        viewModel.savePaymentMethod(
                            method.copy(
                                name = editName.trim(),
                                accountNumber = editAccount.trim(),
                                accountType = editType.trim().ifBlank { "Personal" },
                                logoUrl = cleanLogo,
                                instructions = editInstructions.trim(),
                                active = editActive,
                            ),
                            onSuccess = { editMethodTarget = null },
                        )
                    },
                    enabled = !busy && editName.isNotBlank() && editAccount.isNotBlank(),
                ) { Text("Save Payment Settings") }
            },
        )
    }

    rejectTarget?.let { req ->
        AlertDialog(
            onDismissRequest = { rejectTarget = null },
            title = { Text("Reject Payment Request") },
            text = {
                OutlinedTextField(
                    value = rejectReason,
                    onValueChange = { rejectReason = it },
                    label = { Text("Rejection Reason") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            dismissButton = { TextButton(onClick = { rejectTarget = null }) { Text("Cancel") } },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.rejectPayment(req, rejectReason)
                        rejectTarget = null
                    },
                ) { Text("Confirm Reject") }
            },
        )
    }
}
