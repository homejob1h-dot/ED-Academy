package com.example.ui.screens.admin

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BookItem
import com.example.data.ComboAccess
import com.example.data.ComboOffer
import com.example.data.ComboPurchase
import com.example.data.Course
import com.example.data.FeatureHelpers
import com.example.data.NoteItem
import com.example.data.QuizItem
import com.example.data.StorageFolder
import com.example.ui.components.EdAsyncImage
import com.example.ui.components.EdBadge
import com.example.ui.components.EdEmptyState
import com.example.ui.components.KpiCard
import com.example.util.UrlUtils
import com.example.viewmodel.AdminViewModel

private enum class ComboAdminSubTab(val label: String) {
    CREATE("Create New"),
    ALL("All Combos"),
    ACTIVE("Active"),
    INACTIVE("Inactive"),
    PURCHASES("Purchases & Sales"),
}

@Composable
fun AdminComboOffersTab(
    viewModel: AdminViewModel,
    combos: List<ComboOffer>,
    comboPurchases: List<ComboPurchase>,
    comboAccessList: List<ComboAccess>,
    courses: List<Course>,
    notes: List<NoteItem>,
    quizzes: List<QuizItem>,
    books: List<BookItem>,
    busy: Boolean,
) {
    var subTab by remember { mutableStateOf(ComboAdminSubTab.ALL) }
    var editingCombo by remember { mutableStateOf<ComboOffer?>(null) }
    var deleteTarget by remember { mutableStateOf<ComboOffer?>(null) }

    val pendingCount = remember(comboPurchases) { comboPurchases.count { it.status == "pending" } }
    val approvedPurchases = remember(comboPurchases) { comboPurchases.filter { it.status == "approved" } }
    val totalRevenue = remember(approvedPurchases) { approvedPurchases.sumOf { it.amount } }
    val activeCount = remember(combos) { combos.count { it.status == "active" } }
    val inactiveCount = remember(combos) { combos.count { it.status == "inactive" } }

    Column(modifier = Modifier.fillMaxWidth()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(ComboAdminSubTab.entries) { tab ->
                val suffix = when (tab) {
                    ComboAdminSubTab.ALL -> " (${combos.size})"
                    ComboAdminSubTab.ACTIVE -> " ($activeCount)"
                    ComboAdminSubTab.INACTIVE -> " ($inactiveCount)"
                    ComboAdminSubTab.PURCHASES -> if (pendingCount > 0) " ($pendingCount pending)" else " (${comboPurchases.size})"
                    ComboAdminSubTab.CREATE -> ""
                }
                FilterChip(
                    selected = subTab == tab,
                    onClick = {
                        if (tab == ComboAdminSubTab.CREATE) editingCombo = null
                        subTab = tab
                    },
                    label = { Text("${tab.label}$suffix") },
                    modifier = Modifier.testTag("combo_admin_subtab_${tab.name.lowercase()}"),
                )
            }
        }

        when (subTab) {
            ComboAdminSubTab.CREATE -> ComboOfferEditorForm(
                initialCombo = editingCombo,
                viewModel = viewModel,
                courses = courses,
                notes = notes,
                quizzes = quizzes,
                books = books,
                busy = busy,
                onSaved = {
                    editingCombo = null
                    subTab = ComboAdminSubTab.ALL
                },
                onCancelEdit = {
                    editingCombo = null
                    subTab = ComboAdminSubTab.ALL
                },
            )

            ComboAdminSubTab.ALL, ComboAdminSubTab.ACTIVE, ComboAdminSubTab.INACTIVE -> {
                val filtered = remember(combos, subTab) {
                    when (subTab) {
                        ComboAdminSubTab.ACTIVE -> combos.filter { it.status == "active" }
                        ComboAdminSubTab.INACTIVE -> combos.filter { it.status == "inactive" }
                        else -> combos
                    }
                }
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            KpiCard("Active", activeCount.toString(), Icons.Rounded.Inventory2, Color(0xFF1F7A46), Modifier.weight(1f))
                            KpiCard("Sales", "৳${UrlUtils.formatBdt(totalRevenue)}", Icons.Rounded.AccountBalanceWallet, Color(0xFF176036), Modifier.weight(1f))
                        }
                    }
                    if (filtered.isEmpty()) {
                        item {
                            EdEmptyState(
                                title = "No combo offers here",
                                description = "Create a combo offer bundling Courses, Notes, MCQs, and Books together.",
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { combo ->
                            val soldCount = comboPurchases.count { it.comboId == combo.id && it.status == "approved" }
                            val soldRevenue = comboPurchases.filter { it.comboId == combo.id && it.status == "approved" }.sumOf { it.amount }
                            val buyerAccessCount = comboAccessList.count { it.comboId == combo.id && it.status == "active" }
                            ComboAdminCard(
                                combo = combo,
                                soldCount = soldCount,
                                soldRevenue = soldRevenue,
                                buyerAccessCount = buyerAccessCount,
                                busy = busy,
                                onEdit = {
                                    editingCombo = combo
                                    subTab = ComboAdminSubTab.CREATE
                                },
                                onToggleStatus = {
                                    val next = if (combo.status == "active") "inactive" else "active"
                                    viewModel.setComboStatus(combo.id, next)
                                },
                                onToggleHome = {
                                    viewModel.setComboShowOnHome(combo.id, !combo.showOnHome)
                                },
                                onDelete = { deleteTarget = combo },
                            )
                        }
                    }
                }
            }

            ComboAdminSubTab.PURCHASES -> ComboPurchasesAndSalesList(
                viewModel = viewModel,
                purchases = comboPurchases,
                totalRevenue = totalRevenue,
                pendingCount = pendingCount,
                approvedCount = approvedPurchases.size,
                busy = busy,
            )
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete Combo Offer?") },
            text = {
                Text(
                    "\"${target.title}\" will be removed from the store.\n\n" +
                        "Safe guarantee: All past combo purchase records, revenue history, and existing buyers' unlocked access & course enrollments will be preserved.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteCombo(target.id)
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Delete Safely") }
            },
        )
    }
}

@Composable
private fun ComboOfferEditorForm(
    initialCombo: ComboOffer?,
    viewModel: AdminViewModel,
    courses: List<Course>,
    notes: List<NoteItem>,
    quizzes: List<QuizItem>,
    books: List<BookItem>,
    busy: Boolean,
    onSaved: () -> Unit,
    onCancelEdit: () -> Unit,
) {
    val context = LocalContext.current
    var title by remember(initialCombo?.id) { mutableStateOf(initialCombo?.title.orEmpty()) }
    var description by remember(initialCombo?.id) { mutableStateOf(initialCombo?.description.orEmpty()) }
    var thumbnailUrl by remember(initialCombo?.id) { mutableStateOf(initialCombo?.thumbnailUrl.orEmpty()) }
    var originalPrice by remember(initialCombo?.id) {
        mutableStateOf(if ((initialCombo?.originalPrice ?: 0.0) > 0.0) UrlUtils.formatBdt(initialCombo!!.originalPrice) else "")
    }
    var offerPrice by remember(initialCombo?.id) {
        mutableStateOf(if ((initialCombo?.offerPrice ?: 0.0) > 0.0) UrlUtils.formatBdt(initialCombo!!.offerPrice) else "")
    }
    var discountText by remember(initialCombo?.id) { mutableStateOf(initialCombo?.discountText.orEmpty()) }
    var isActive by remember(initialCombo?.id) { mutableStateOf((initialCombo?.status ?: "active") == "active") }
    var showOnHome by remember(initialCombo?.id) { mutableStateOf(initialCombo?.showOnHome ?: true) }
    var grantFutureContent by remember(initialCombo?.id) { mutableStateOf(initialCombo?.grantFutureContent ?: false) }
    var orderIndex by remember(initialCombo?.id) { mutableStateOf((initialCombo?.orderIndex ?: 0L).toString()) }

    var selectedCourseIds by remember(initialCombo?.id) { mutableStateOf(initialCombo?.courseIds.orEmpty()) }
    var selectedNoteIds by remember(initialCombo?.id) { mutableStateOf(initialCombo?.noteIds.orEmpty()) }
    var selectedQuizIds by remember(initialCombo?.id) { mutableStateOf(initialCombo?.quizIds.orEmpty()) }
    var selectedBookIds by remember(initialCombo?.id) { mutableStateOf(initialCombo?.bookIds.orEmpty()) }

    var thumbError by remember { mutableStateOf<String?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val thumbPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            viewModel.uploadFileToSupabase(context, uri, StorageFolder.COURSE_COVERS) { url ->
                thumbnailUrl = url
                thumbError = null
            }
        }
    }

    val parsedOrig = originalPrice.toDoubleOrNull() ?: 0.0
    val parsedOffer = offerPrice.toDoubleOrNull() ?: 0.0
    val previewBadge = FeatureHelpers.resolveComboDiscountLabel(
        ComboOffer(originalPrice = parsedOrig, offerPrice = parsedOffer, discountText = discountText)
    )
    val previewSavings = FeatureHelpers.computeComboSavings(parsedOrig, parsedOffer)

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (initialCombo == null) "Create New Combo Offer" else "Edit Combo Offer",
                    style = MaterialTheme.typography.titleLarge,
                )
                if (initialCombo != null) {
                    TextButton(onClick = onCancelEdit) { Text("Cancel") }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it; validationError = null },
                        label = { Text("Combo Name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("combo_title_input"),
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Description") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = thumbnailUrl,
                        onValueChange = {
                            thumbnailUrl = it
                            thumbError = if (it.isBlank()) null else UrlUtils.validateImageUrl(it, required = false)
                        },
                        label = { Text("Thumbnail Image URL (Optional)") },
                        isError = thumbError != null,
                        supportingText = thumbError?.let { err -> { Text(err) } },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(
                        onClick = { thumbPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.UploadFile, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Upload Thumbnail (Supabase)")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = originalPrice,
                            onValueChange = { originalPrice = it },
                            label = { Text("Original Price (৳)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = offerPrice,
                            onValueChange = { offerPrice = it; validationError = null },
                            label = { Text("Offer Price (৳) *") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("combo_offer_price_input"),
                        )
                    }
                    OutlinedTextField(
                        value = discountText,
                        onValueChange = { discountText = it },
                        label = { Text("Discount Text (Optional — auto-calculated if blank)") },
                        placeholder = { Text("e.g., ৪০% ছাড়, ঈদ কম্বো") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (previewBadge != null || previewSavings > 0.0) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            previewBadge?.let {
                                EdBadge(it, Color(0xFFFF1744), Color.White)
                            }
                            if (previewSavings > 0.0) {
                                Text(
                                    text = "Students save ৳${UrlUtils.formatBdt(previewSavings)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFF176036),
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = orderIndex,
                        onValueChange = { orderIndex = it },
                        label = { Text("Display Order (0 = first)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    HorizontalDivider()
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Active (Allow New Purchases)")
                        Switch(checked = isActive, onCheckedChange = { isActive = it })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Show on Home Page")
                        Switch(checked = showOnHome, onCheckedChange = { showOnHome = it })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Grant Future Content to Existing Buyers", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "ON হলে পরবর্তীতে এই Combo-তে নতুন Course/Note/MCQ/Book যোগ করলে আগের ক্রেতারাও অ্যাক্সেস পাবে।",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = grantFutureContent, onCheckedChange = { grantFutureContent = it })
                    }
                }
            }
        }

        item {
            SearchableMultiPicker(
                title = "Select Courses",
                items = courses.map { it.id to "${it.title} (${if (it.freeCourse) "FREE" else "৳${UrlUtils.formatBdt(it.price)}"})" },
                selectedIds = selectedCourseIds,
                onSelectionChange = { selectedCourseIds = it },
            )
        }
        item {
            SearchableMultiPicker(
                title = "Select Notes",
                items = notes.map { it.id to "${it.title} · ${it.accessType.uppercase()}" },
                selectedIds = selectedNoteIds,
                onSelectionChange = { selectedNoteIds = it },
            )
        }
        item {
            SearchableMultiPicker(
                title = "Select MCQ / Quizzes",
                items = quizzes.map { it.id to "${it.title} · ${it.accessType.uppercase()}" },
                selectedIds = selectedQuizIds,
                onSelectionChange = { selectedQuizIds = it },
            )
        }
        item {
            SearchableMultiPicker(
                title = "Select Books / Library",
                items = books.map { it.id to "${it.title} · ${it.category}" },
                selectedIds = selectedBookIds,
                onSelectionChange = { selectedBookIds = it },
            )
        }

        item {
            validationError?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(4.dp))
            }
            val totalSelected = selectedCourseIds.size + selectedNoteIds.size + selectedQuizIds.size + selectedBookIds.size
            Button(
                onClick = {
                    val cleanThumb = thumbnailUrl.trim()
                    val tErr = UrlUtils.validateImageUrl(cleanThumb, required = false)
                    if (tErr != null) {
                        thumbError = tErr
                        return@Button
                    }
                    if (title.isBlank()) {
                        validationError = "Please enter a combo name."
                        return@Button
                    }
                    if (parsedOffer <= 0.0) {
                        validationError = "Please enter a valid offer price greater than 0."
                        return@Button
                    }
                    if (totalSelected == 0) {
                        validationError = "Select at least one Course, Note, MCQ, or Book."
                        return@Button
                    }
                    validationError = null
                    val combo = ComboOffer(
                        id = initialCombo?.id.orEmpty(),
                        title = title.trim(),
                        description = description.trim(),
                        thumbnailUrl = cleanThumb,
                        originalPrice = parsedOrig,
                        offerPrice = parsedOffer,
                        discountText = discountText.trim(),
                        status = if (isActive) "active" else "inactive",
                        showOnHome = showOnHome,
                        grantFutureContent = grantFutureContent,
                        courseIds = selectedCourseIds,
                        noteIds = selectedNoteIds,
                        quizIds = selectedQuizIds,
                        bookIds = selectedBookIds,
                        orderIndex = orderIndex.toLongOrNull()?.coerceIn(0L, 10000L) ?: 0L,
                    )
                    viewModel.saveCombo(combo, onSuccess = onSaved)
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().testTag("combo_save_button"),
            ) {
                Text(if (busy) "Saving..." else if (initialCombo == null) "Save & Publish Combo ($totalSelected items)" else "Update Combo ($totalSelected items)")
            }
        }
    }
}

@Composable
private fun SearchableMultiPicker(
    title: String,
    items: List<Pair<String, String>>,
    selectedIds: List<String>,
    onSelectionChange: (List<String>) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }

    val filtered = remember(items, query) {
        if (query.isBlank()) items else items.filter { it.second.contains(query, ignoreCase = true) }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${selectedIds.size} selected of ${items.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = { expanded = !expanded }) {
                    Text(if (expanded) "Hide" else "Select")
                }
            }
            if (expanded) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search $title...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, Modifier.size(18.dp)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (filtered.isEmpty()) {
                    Text("No matching items.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        filtered.forEach { (id, label) ->
                            val isSelected = id in selectedIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSelectionChange(
                                            if (isSelected) selectedIds.filterNot { it == id }
                                            else (selectedIds + id).distinct()
                                        )
                                    }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { checked ->
                                        onSelectionChange(
                                            if (checked) (selectedIds + id).distinct()
                                            else selectedIds.filterNot { it == id }
                                        )
                                    },
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
                if (selectedIds.isNotEmpty()) {
                    TextButton(
                        onClick = { onSelectionChange(emptyList()) },
                        modifier = Modifier.align(Alignment.End),
                    ) { Text("Clear selection") }
                }
            }
        }
    }
}

@Composable
private fun ComboAdminCard(
    combo: ComboOffer,
    soldCount: Int,
    soldRevenue: Double,
    buyerAccessCount: Int,
    busy: Boolean,
    onEdit: () -> Unit,
    onToggleStatus: () -> Unit,
    onToggleHome: () -> Unit,
    onDelete: () -> Unit,
) {
    val badge = FeatureHelpers.resolveComboDiscountLabel(combo)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
                ) {
                    if (combo.thumbnailUrl.isNotBlank()) {
                        EdAsyncImage(
                            imageUrl = combo.thumbnailUrl,
                            fallbackRes = R.drawable.img_course_cover,
                            contentDescription = combo.title,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(64.dp),
                        )
                    } else {
                        Icon(Icons.Rounded.Inventory2, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.align(Alignment.Center))
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(combo.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "৳${UrlUtils.formatBdt(combo.offerPrice)}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (combo.originalPrice > combo.offerPrice) {
                            Text(
                                "৳${UrlUtils.formatBdt(combo.originalPrice)}",
                                style = MaterialTheme.typography.bodySmall.copy(textDecoration = TextDecoration.LineThrough),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        badge?.let { EdBadge(it, Color(0xFFFF1744), Color.White) }
                    }
                    Text(
                        "${combo.courseIds.size}C · ${combo.noteIds.size}N · ${combo.quizIds.size}M · ${combo.bookIds.size}B  |  Sold: $soldCount (৳${UrlUtils.formatBdt(soldRevenue)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EdBadge(
                        text = if (combo.status == "active") "ACTIVE" else "INACTIVE",
                        containerColor = if (combo.status == "active") Color(0xFFE8F5EC) else Color(0xFFFFF4E0),
                        contentColor = if (combo.status == "active") Color(0xFF1F7A46) else Color(0xFF8A5400),
                    )
                    if (combo.showOnHome) EdBadge("HOME")
                    if (buyerAccessCount > 0) EdBadge("$buyerAccessCount buyers")
                }
                Row {
                    IconButton(onClick = onEdit, enabled = !busy) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit combo")
                    }
                    IconButton(onClick = onDelete, enabled = !busy) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete combo", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = combo.status == "active",
                    onClick = onToggleStatus,
                    enabled = !busy,
                    label = { Text(if (combo.status == "active") "Deactivate" else "Activate") },
                )
                FilterChip(
                    selected = combo.showOnHome,
                    onClick = onToggleHome,
                    enabled = !busy,
                    label = { Text(if (combo.showOnHome) "Hide from Home" else "Show on Home") },
                )
            }
        }
    }
}

@Composable
private fun ComboPurchasesAndSalesList(
    viewModel: AdminViewModel,
    purchases: List<ComboPurchase>,
    totalRevenue: Double,
    pendingCount: Int,
    approvedCount: Int,
    busy: Boolean,
) {
    var statusFilter by remember { mutableStateOf("all") }
    var search by remember { mutableStateOf("") }
    var rejectingTarget by remember { mutableStateOf<ComboPurchase?>(null) }
    var rejectReason by remember { mutableStateOf("") }

    val filtered = remember(purchases, statusFilter, search) {
        purchases.filter { p ->
            val okStatus = statusFilter == "all" || p.status == statusFilter
            val q = search.trim()
            val okSearch = q.isEmpty() ||
                p.studentName.contains(q, true) ||
                p.comboTitle.contains(q, true) ||
                p.transactionId.contains(q, true) ||
                p.senderPhone.contains(q, true)
            okStatus && okSearch
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                KpiCard("Combo Revenue", "৳${UrlUtils.formatBdt(totalRevenue)}", Icons.Rounded.AccountBalanceWallet, Color(0xFF1F7A46), Modifier.weight(1f))
                KpiCard("Approved", approvedCount.toString(), Icons.Rounded.CheckCircle, Color(0xFF176036), Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                KpiCard("Pending", pendingCount.toString(), Icons.Rounded.Payments, Color(0xFFC27B1A), Modifier.weight(1f))
                KpiCard("Total Orders", purchases.size.toString(), Icons.Rounded.ShoppingBag, modifier = Modifier.weight(1f))
            }
        }
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search student, combo, phone, or TrxID...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("all" to "All", "pending" to "Pending", "approved" to "Approved", "rejected" to "Rejected")) { (k, label) ->
                    FilterChip(
                        selected = statusFilter == k,
                        onClick = { statusFilter = k },
                        label = { Text(label) },
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EdEmptyState(
                    title = "No combo purchase records",
                    description = "Student combo purchase requests will appear here for verification.",
                )
            }
        } else {
            items(filtered, key = { it.id }) { p ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(p.comboTitle, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            EdBadge(
                                text = p.status.uppercase(),
                                containerColor = when (p.status) {
                                    "approved" -> Color(0xFFE8F5EC)
                                    "rejected" -> MaterialTheme.colorScheme.errorContainer
                                    else -> Color(0xFFFFF4E0)
                                },
                                contentColor = when (p.status) {
                                    "approved" -> Color(0xFF1F7A46)
                                    "rejected" -> MaterialTheme.colorScheme.onErrorContainer
                                    else -> Color(0xFF8A5400)
                                },
                            )
                        }
                        Text("Student: ${p.studentName} (${p.studentEmail.ifBlank { p.userId.take(8) }})", style = MaterialTheme.typography.bodySmall)
                        Text("৳${UrlUtils.formatBdt(p.amount)} · ${p.methodName} · Phone: ${p.senderPhone}", style = MaterialTheme.typography.bodySmall)
                        Text("TrxID: ${p.transactionId} · ${UrlUtils.formatDateTime(p.createdAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "Includes: ${p.courseIds.size} Course, ${p.noteIds.size} Note, ${p.quizIds.size} MCQ, ${p.bookIds.size} Book",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (p.rejectionReason.isNotBlank()) {
                            Text("Reason: ${p.rejectionReason}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        if (p.status == "pending") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { viewModel.approveComboPurchase(p) },
                                    enabled = !busy,
                                    modifier = Modifier.weight(1f).testTag("combo_approve_${p.id}"),
                                ) { Text("Approve & Unlock") }
                                OutlinedButton(
                                    onClick = {
                                        rejectingTarget = p
                                        rejectReason = ""
                                    },
                                    enabled = !busy,
                                    modifier = Modifier.weight(1f),
                                ) { Text("Reject") }
                            }
                        }
                    }
                }
            }
        }
    }

    rejectingTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { rejectingTarget = null },
            title = { Text("Reject Combo Payment") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Reject ${target.studentName}'s payment for \"${target.comboTitle}\"?")
                    OutlinedTextField(
                        value = rejectReason,
                        onValueChange = { rejectReason = it },
                        label = { Text("Reason (optional)") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            dismissButton = { TextButton(onClick = { rejectingTarget = null }) { Text("Cancel") } },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.rejectComboPurchase(target, rejectReason)
                        rejectingTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Confirm Reject") }
            },
        )
    }
}
