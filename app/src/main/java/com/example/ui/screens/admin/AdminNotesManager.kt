package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.CategoryItem
import com.example.data.Course
import com.example.data.NoteChapter
import com.example.data.NoteItem
import com.example.data.NoteSubject
import com.example.data.NoteTypes
import com.example.ui.components.EdBadge
import com.example.util.UrlUtils
import com.example.viewmodel.AdminViewModel

@Composable
fun AdminNotesManager(
    viewModel: AdminViewModel,
    categories: List<CategoryItem>,
    noteSubjects: List<NoteSubject>,
    noteChapters: List<NoteChapter>,
    notes: List<NoteItem>,
    noteSecrets: Map<String, String>,
    courses: List<Course>,
    busy: Boolean,
) {
    val noteCategories = remember(categories) {
        categories.filter { it.scope == "notes" }.sortedBy { it.orderIndex }
    }
    var subTab by remember { mutableStateOf("notes") } // "notes", "subjects", "categories"

    // Category form state
    var newCatName by remember { mutableStateOf("") }
    var editingCat by remember { mutableStateOf<CategoryItem?>(null) }
    var deletingCat by remember { mutableStateOf<CategoryItem?>(null) }

    // Subject form state
    var subjName by remember { mutableStateOf("") }
    var subjDesc by remember { mutableStateOf("") }
    var subjImg by remember { mutableStateOf("") }
    var subjCatId by remember { mutableStateOf("") }
    var subjAccess by remember { mutableStateOf("free") }
    var subjCourseIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var editingSubj by remember { mutableStateOf<NoteSubject?>(null) }
    var deletingSubj by remember { mutableStateOf<NoteSubject?>(null) }

    // Chapter form state
    var selectedSubjId by remember { mutableStateOf<String?>(null) }
    var chTitle by remember { mutableStateOf("") }
    var chDesc by remember { mutableStateOf("") }
    var chAccess by remember { mutableStateOf("free") }
    var chCourseIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var editingCh by remember { mutableStateOf<NoteChapter?>(null) }
    var deletingCh by remember { mutableStateOf<NoteChapter?>(null) }

    // Note (URL Upload) form state
    var noteTitle by remember { mutableStateOf("") }
    var noteDesc by remember { mutableStateOf("") }
    var noteClass by remember { mutableStateOf("") }
    var noteCategoryId by remember { mutableStateOf("") }
    var noteSubjectId by remember { mutableStateOf("") }
    var noteChapterId by remember { mutableStateOf("") }
    var noteLegacySubject by remember { mutableStateOf("") }
    var noteLegacyChapter by remember { mutableStateOf("") }
    var noteContentType by remember { mutableStateOf("pdf") } // "pdf" or "image"
    var noteUrl by remember { mutableStateOf("") }
    var noteUrlError by remember { mutableStateOf<String?>(null) }
    var noteAccess by remember { mutableStateOf("free") }
    var noteCourseIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var notePublished by remember { mutableStateOf(true) }
    var editingNote by remember { mutableStateOf<NoteItem?>(null) }
    var deletingNote by remember { mutableStateOf<NoteItem?>(null) }

    val paidCourses = remember(courses) { courses.filter { !it.freeCourse } }
    val activeSelectedSubj = remember(noteSubjects, selectedSubjId) {
        noteSubjects.firstOrNull { it.id == selectedSubjId } ?: noteSubjects.firstOrNull()
    }
    val noteChaptersForForm = remember(noteChapters, noteSubjectId) {
        noteChapters.filter { it.subjectId == noteSubjectId }.sortedBy { it.orderIndex }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = subTab == "notes",
                        onClick = { subTab = "notes" },
                        label = { Text("URL Notes (${notes.size})") },
                        modifier = Modifier.testTag("admin_notes_subtab_notes"),
                    )
                }
                item {
                    FilterChip(
                        selected = subTab == "subjects",
                        onClick = { subTab = "subjects" },
                        label = { Text("Subjects & Chapters (${noteSubjects.size})") },
                        modifier = Modifier.testTag("admin_notes_subtab_subjects"),
                    )
                }
                item {
                    FilterChip(
                        selected = subTab == "categories",
                        onClick = { subTab = "categories" },
                        label = { Text("Categories (${noteCategories.size})") },
                        modifier = Modifier.testTag("admin_notes_subtab_categories"),
                    )
                }
            }
        }

        if (subTab == "categories") {
            item {
                Text("Notes Categories", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = newCatName,
                            onValueChange = { newCatName = it },
                            label = { Text("Category Name") },
                            placeholder = { Text("e.g., Handwriting, Suggestions") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                viewModel.saveCategory(
                                    CategoryItem(
                                        name = newCatName.trim(),
                                        scope = "notes",
                                        orderIndex = noteCategories.size.toLong(),
                                        active = true,
                                        status = "published",
                                    )
                                )
                                newCatName = ""
                            },
                            enabled = !busy && newCatName.isNotBlank(),
                        ) {
                            Icon(Icons.Rounded.Add, "Add category")
                        }
                    }
                }
            }
            if (noteCategories.isEmpty()) {
                item {
                    Text(
                        "No Notes categories yet. Add custom categories above to show them dynamically on the student Notes page.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(noteCategories, key = { it.id }) { cat ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cat.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${if (cat.status == "draft") "Draft" else "Published"} · ${if (cat.active) "Enabled" else "Disabled"} · #${cat.orderIndex}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { viewModel.saveCategory(cat.copy(orderIndex = (cat.orderIndex - 1L).coerceAtLeast(0L))) }) {
                            Icon(Icons.Rounded.ArrowUpward, "Move up")
                        }
                        IconButton(onClick = { viewModel.saveCategory(cat.copy(orderIndex = cat.orderIndex + 1L)) }) {
                            Icon(Icons.Rounded.ArrowDownward, "Move down")
                        }
                        IconButton(onClick = {
                            viewModel.saveCategory(cat.copy(status = if (cat.status == "draft") "published" else "draft"))
                        }) {
                            Icon(
                                if (cat.status == "draft") Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                "Toggle publish",
                            )
                        }
                        IconButton(onClick = { editingCat = cat }) {
                            Icon(Icons.Rounded.Edit, "Edit category")
                        }
                        IconButton(onClick = { deletingCat = cat }) {
                            Icon(Icons.Rounded.DeleteOutline, "Delete category", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        if (subTab == "subjects") {
            item {
                Text("Add Notes Subject", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(subjName, { subjName = it }, label = { Text("Subject Name") }, placeholder = { Text("e.g., Bangla, English, ICT") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(subjDesc, { subjDesc = it }, label = { Text("Description (Optional)") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(subjImg, { subjImg = it }, label = { Text("Image / Icon URL (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        if (noteCategories.isNotEmpty()) {
                            Text("Notes Category (Optional)", style = MaterialTheme.typography.labelLarge)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item {
                                    FilterChip(selected = subjCatId.isBlank(), onClick = { subjCatId = "" }, label = { Text("None") })
                                }
                                items(noteCategories, key = { "sc_${it.id}" }) { c ->
                                    FilterChip(selected = subjCatId == c.id, onClick = { subjCatId = c.id }, label = { Text(c.name) })
                                }
                            }
                        }
                        MultiCourseAccessSelector(
                            label = "Subject Access",
                            accessType = subjAccess,
                            onAccessChange = { subjAccess = it },
                            selectedCourseIds = subjCourseIds,
                            onSelectedCoursesChange = { subjCourseIds = it },
                            courses = paidCourses,
                        )
                        Button(
                            onClick = {
                                val ids = if (subjAccess == "paid") subjCourseIds else emptyList()
                                viewModel.saveNoteSubject(
                                    NoteSubject(
                                        name = subjName.trim(),
                                        description = subjDesc.trim(),
                                        imageUrl = subjImg.trim(),
                                        categoryId = subjCatId,
                                        orderIndex = noteSubjects.size.toLong(),
                                        active = true,
                                        status = "published",
                                        accessType = subjAccess,
                                        linkedCourseId = ids.firstOrNull().orEmpty(),
                                        linkedCourseIds = ids,
                                    ),
                                    onSuccess = {
                                        subjName = ""
                                        subjDesc = ""
                                        subjImg = ""
                                    },
                                )
                            },
                            enabled = !busy && subjName.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Add Subject") }
                    }
                }
            }

            items(noteSubjects, key = { it.id }) { sub ->
                val isSelected = activeSelectedSubj?.id == sub.id
                Surface(
                    onClick = { selectedSubjId = sub.id },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        if (isSelected) 2.dp else 1.dp,
                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(sub.name, style = MaterialTheme.typography.titleSmall)
                                EdBadge(
                                    text = if (sub.accessType == "paid") "PAID" else "FREE",
                                    containerColor = if (sub.accessType == "paid") Color(0xFFFFF4E0) else Color(0xFFE8F5EC),
                                    contentColor = if (sub.accessType == "paid") Color(0xFF8A5400) else Color(0xFF1F7A46),
                                )
                            }
                            Text(
                                "${if (sub.status == "draft") "Draft" else "Published"} · #${sub.orderIndex}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { viewModel.saveNoteSubject(sub.copy(orderIndex = (sub.orderIndex - 1L).coerceAtLeast(0L))) }) {
                            Icon(Icons.Rounded.ArrowUpward, "Move up")
                        }
                        IconButton(onClick = { viewModel.saveNoteSubject(sub.copy(orderIndex = sub.orderIndex + 1L)) }) {
                            Icon(Icons.Rounded.ArrowDownward, "Move down")
                        }
                        IconButton(onClick = { editingSubj = sub }) {
                            Icon(Icons.Rounded.Edit, "Edit subject")
                        }
                        IconButton(onClick = { deletingSubj = sub }) {
                            Icon(Icons.Rounded.DeleteOutline, "Delete subject", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            if (activeSelectedSubj != null) {
                val subChapters = noteChapters.filter { it.subjectId == activeSelectedSubj.id }.sortedBy { it.orderIndex }
                item {
                    Spacer(Modifier.height(6.dp))
                    Text("Chapters in ${activeSelectedSubj.name} (${subChapters.size})", style = MaterialTheme.typography.titleLarge)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(chTitle, { chTitle = it }, label = { Text("Chapter Title") }, placeholder = { Text("e.g., Chapter 1") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(chDesc, { chDesc = it }, label = { Text("Description (Optional)") }, modifier = Modifier.fillMaxWidth())
                            MultiCourseAccessSelector(
                                label = "Chapter Access",
                                accessType = chAccess,
                                onAccessChange = { chAccess = it },
                                selectedCourseIds = chCourseIds,
                                onSelectedCoursesChange = { chCourseIds = it },
                                courses = paidCourses,
                            )
                            Button(
                                onClick = {
                                    val ids = if (chAccess == "paid") {
                                        chCourseIds.ifEmpty { activeSelectedSubj.effectiveCourseIds() }
                                    } else emptyList()
                                    viewModel.saveNoteChapter(
                                        NoteChapter(
                                            subjectId = activeSelectedSubj.id,
                                            title = chTitle.trim(),
                                            description = chDesc.trim(),
                                            orderIndex = subChapters.size.toLong(),
                                            status = "published",
                                            accessType = chAccess,
                                            linkedCourseId = ids.firstOrNull().orEmpty(),
                                            linkedCourseIds = ids,
                                        ),
                                        onSuccess = {
                                            chTitle = ""
                                            chDesc = ""
                                        },
                                    )
                                },
                                enabled = !busy && chTitle.isNotBlank(),
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Add Chapter") }
                        }
                    }
                }
                items(subChapters, key = { it.id }) { ch ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (ch.accessType == "paid") Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                contentDescription = null,
                                tint = if (ch.accessType == "paid") Color(0xFF8A5400) else Color(0xFF1F7A46),
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ch.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${if (ch.accessType == "paid") "PAID" else "FREE"} · ${if (ch.status == "draft") "Draft" else "Published"} · #${ch.orderIndex}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { viewModel.saveNoteChapter(ch.copy(orderIndex = (ch.orderIndex - 1L).coerceAtLeast(0L))) }) {
                                Icon(Icons.Rounded.ArrowUpward, "Move up")
                            }
                            IconButton(onClick = { viewModel.saveNoteChapter(ch.copy(orderIndex = ch.orderIndex + 1L)) }) {
                                Icon(Icons.Rounded.ArrowDownward, "Move down")
                            }
                            IconButton(onClick = { editingCh = ch }) {
                                Icon(Icons.Rounded.Edit, "Edit chapter")
                            }
                            IconButton(onClick = { deletingCh = ch }) {
                                Icon(Icons.Rounded.DeleteOutline, "Delete chapter", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }

        if (subTab == "notes") {
            item {
                Text("Create Note (URL Upload)", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(noteTitle, { noteTitle = it }, label = { Text("Note Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(noteDesc, { noteDesc = it }, label = { Text("Note Description / Summary") }, modifier = Modifier.fillMaxWidth())

                        if (noteCategories.isNotEmpty()) {
                            Text("Notes Category", style = MaterialTheme.typography.labelLarge)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item { FilterChip(selected = noteCategoryId.isBlank(), onClick = { noteCategoryId = "" }, label = { Text("General") }) }
                                items(noteCategories, key = { "nc_${it.id}" }) { c ->
                                    FilterChip(selected = noteCategoryId == c.id, onClick = { noteCategoryId = c.id }, label = { Text(c.name) })
                                }
                            }
                        }

                        if (noteSubjects.isNotEmpty()) {
                            Text("Subject", style = MaterialTheme.typography.labelLarge)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item {
                                    FilterChip(
                                        selected = noteSubjectId.isBlank(),
                                        onClick = { noteSubjectId = ""; noteChapterId = "" },
                                        label = { Text("Unassigned") },
                                    )
                                }
                                items(noteSubjects, key = { "ns_${it.id}" }) { s ->
                                    FilterChip(
                                        selected = noteSubjectId == s.id,
                                        onClick = {
                                            noteSubjectId = s.id
                                            noteChapterId = ""
                                            if (noteCourseIds.isEmpty()) noteCourseIds = s.effectiveCourseIds()
                                            if (s.accessType == "paid") noteAccess = "paid"
                                        },
                                        label = { Text(s.name) },
                                    )
                                }
                            }
                        }

                        if (noteChaptersForForm.isNotEmpty()) {
                            Text("Chapter", style = MaterialTheme.typography.labelLarge)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item { FilterChip(selected = noteChapterId.isBlank(), onClick = { noteChapterId = "" }, label = { Text("None") }) }
                                items(noteChaptersForForm, key = { "nch_${it.id}" }) { ch ->
                                    FilterChip(
                                        selected = noteChapterId == ch.id,
                                        onClick = {
                                            noteChapterId = ch.id
                                            val chIds = ch.effectiveCourseIds()
                                            if (chIds.isNotEmpty()) noteCourseIds = chIds
                                            if (ch.accessType == "paid") noteAccess = "paid"
                                        },
                                        label = { Text(ch.title) },
                                    )
                                }
                            }
                        }

                        if (noteSubjectId.isBlank()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(noteClass, { noteClass = it }, label = { Text("Class (Optional)") }, singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(noteLegacySubject, { noteLegacySubject = it }, label = { Text("Subject Name") }, singleLine = true, modifier = Modifier.weight(1f))
                            }
                            OutlinedTextField(noteLegacyChapter, { noteLegacyChapter = it }, label = { Text("Chapter Name (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        }

                        Text("Content Type", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = noteContentType == "pdf", onClick = { noteContentType = "pdf" }, label = { Text("PDF URL") })
                            FilterChip(selected = noteContentType == "image", onClick = { noteContentType = "image" }, label = { Text("Image URL") })
                        }

                        // Replaced direct Supabase file upload UI with URL Upload
                        Text("URL Upload", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        OutlinedTextField(
                            value = noteUrl,
                            onValueChange = {
                                noteUrl = it
                                noteUrlError = if (it.isBlank()) null else UrlUtils.validateExternalUrl(it, required = false)
                            },
                            label = { Text("External PDF or Image URL") },
                            placeholder = { Text("https://drive.google.com/... or https://...") },
                            isError = noteUrlError != null,
                            supportingText = {
                                Text(
                                    noteUrlError ?: if (noteUrl.isNotBlank()) {
                                        "Detected: ${UrlUtils.detectPlatformLabel(noteUrl)}"
                                    } else {
                                        "Supports Google Drive, Dropbox, and external PDF/image URLs."
                                    }
                                )
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_note_url_upload_input"),
                        )

                        MultiCourseAccessSelector(
                            label = "Note Access",
                            accessType = noteAccess,
                            onAccessChange = { noteAccess = it },
                            selectedCourseIds = noteCourseIds,
                            onSelectedCoursesChange = { noteCourseIds = it },
                            courses = paidCourses,
                        )

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Published")
                            Switch(checked = notePublished, onCheckedChange = { notePublished = it })
                        }

                        Button(
                            onClick = {
                                val cleanUrl = noteUrl.trim()
                                val urlErr = UrlUtils.validateExternalUrl(cleanUrl, required = noteDesc.isBlank())
                                if (urlErr != null) {
                                    noteUrlError = urlErr
                                    return@Button
                                }
                                val selectedCat = noteCategories.firstOrNull { it.id == noteCategoryId }
                                val selectedSubj = noteSubjects.firstOrNull { it.id == noteSubjectId }
                                val selectedCh = noteChapters.firstOrNull { it.id == noteChapterId }
                                val subjectLabel = selectedSubj?.name ?: noteLegacySubject.trim().ifBlank { "General" }
                                val chapterLabel = selectedCh?.title ?: noteLegacyChapter.trim()
                                val ids = if (noteAccess == "paid") noteCourseIds else emptyList()
                                viewModel.saveNote(
                                    NoteItem(
                                        title = noteTitle.trim(),
                                        description = noteDesc.trim(),
                                        contentText = noteDesc.trim(),
                                        className = noteClass.trim(),
                                        subject = subjectLabel,
                                        chapter = chapterLabel,
                                        categoryId = noteCategoryId,
                                        categoryName = selectedCat?.name.orEmpty(),
                                        subjectId = noteSubjectId,
                                        chapterId = noteChapterId,
                                        noteType = if (noteContentType == "image") "image" else "pdf",
                                        contentType = noteContentType,
                                        fileUrl = cleanUrl,
                                        orderIndex = notes.size.toLong(),
                                        accessType = noteAccess,
                                        linkedCourseId = ids.firstOrNull().orEmpty(),
                                        linkedCourseIds = ids,
                                        status = if (notePublished) "published" else "draft",
                                    ),
                                    onSuccess = {
                                        noteTitle = ""
                                        noteDesc = ""
                                        noteUrl = ""
                                        noteUrlError = null
                                    },
                                )
                            },
                            enabled = !busy && noteTitle.isNotBlank() && (noteSubjectId.isNotBlank() || noteLegacySubject.isNotBlank()),
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(if (busy) "Saving..." else "Save Note") }
                    }
                }
            }

            items(notes, key = { it.id }) { n ->
                val effectiveUrl = n.fileUrl.ifBlank { noteSecrets[n.id].orEmpty() }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(n.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f, fill = false))
                                EdBadge(
                                    text = if (n.accessType == "paid") "PAID" else "FREE",
                                    containerColor = if (n.accessType == "paid") Color(0xFFFFF4E0) else Color(0xFFE8F5EC),
                                    contentColor = if (n.accessType == "paid") Color(0xFF8A5400) else Color(0xFF1F7A46),
                                )
                            }
                            Text(
                                listOf(n.categoryName, n.subject, n.chapter, NoteTypes.label(n.noteType))
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (effectiveUrl.isNotBlank()) {
                                Text(
                                    UrlUtils.detectPlatformLabel(effectiveUrl),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        IconButton(onClick = { editingNote = n }) {
                            Icon(Icons.Rounded.Edit, "Edit note")
                        }
                        IconButton(onClick = { deletingNote = n }) {
                            Icon(Icons.Rounded.DeleteOutline, "Delete note", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    // Dialogs
    editingCat?.let { cat ->
        var name by remember(cat.id) { mutableStateOf(cat.name) }
        var active by remember(cat.id) { mutableStateOf(cat.active) }
        var published by remember(cat.id) { mutableStateOf(cat.status != "draft") }
        AlertDialog(
            onDismissRequest = { editingCat = null },
            title = { Text("Edit Notes Category") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Category Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text("Enabled"); Switch(active, { active = it })
                    }
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text("Published"); Switch(published, { published = it })
                    }
                }
            },
            dismissButton = { TextButton(onClick = { editingCat = null }) { Text("Cancel") } },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveCategory(cat.copy(name = name.trim(), active = active, status = if (published) "published" else "draft"))
                        editingCat = null
                    },
                    enabled = name.isNotBlank(),
                ) { Text("Save") }
            },
        )
    }

    deletingCat?.let { cat ->
        ConfirmDeleteDialog("Delete Category?", "Remove \"${cat.name}\"? Existing notes will not be deleted.", { deletingCat = null }) {
            viewModel.deleteCategory(cat.id); deletingCat = null
        }
    }

    editingSubj?.let { sub ->
        var name by remember(sub.id) { mutableStateOf(sub.name) }
        var desc by remember(sub.id) { mutableStateOf(sub.description) }
        var img by remember(sub.id) { mutableStateOf(sub.imageUrl) }
        var active by remember(sub.id) { mutableStateOf(sub.active) }
        var pub by remember(sub.id) { mutableStateOf(sub.status != "draft") }
        var acc by remember(sub.id) { mutableStateOf(sub.accessType) }
        var cids by remember(sub.id) { mutableStateOf(sub.effectiveCourseIds()) }
        AlertDialog(
            onDismissRequest = { editingSubj = null },
            title = { Text("Edit Subject") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Subject Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(desc, { desc = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(img, { img = it }, label = { Text("Image URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    MultiCourseAccessSelector("Subject Access", acc, { acc = it }, cids, { cids = it }, paidCourses)
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text("Enabled"); Switch(active, { active = it }) }
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text("Published"); Switch(pub, { pub = it }) }
                }
            },
            dismissButton = { TextButton(onClick = { editingSubj = null }) { Text("Cancel") } },
            confirmButton = {
                Button(onClick = {
                    val ids = if (acc == "paid") cids else emptyList()
                    viewModel.saveNoteSubject(sub.copy(name = name.trim(), description = desc.trim(), imageUrl = img.trim(), active = active, status = if (pub) "published" else "draft", accessType = acc, linkedCourseId = ids.firstOrNull().orEmpty(), linkedCourseIds = ids)) { editingSubj = null }
                }, enabled = name.isNotBlank()) { Text("Save") }
            },
        )
    }

    deletingSubj?.let { sub ->
        ConfirmDeleteDialog("Delete Subject?", "Remove \"${sub.name}\"? Existing notes remain preserved.", { deletingSubj = null }) {
            viewModel.deleteNoteSubject(sub.id); deletingSubj = null
        }
    }

    editingCh?.let { ch ->
        var title by remember(ch.id) { mutableStateOf(ch.title) }
        var desc by remember(ch.id) { mutableStateOf(ch.description) }
        var pub by remember(ch.id) { mutableStateOf(ch.status != "draft") }
        var acc by remember(ch.id) { mutableStateOf(ch.accessType) }
        var cids by remember(ch.id) { mutableStateOf(ch.effectiveCourseIds()) }
        AlertDialog(
            onDismissRequest = { editingCh = null },
            title = { Text("Edit Chapter") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Chapter Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(desc, { desc = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                    MultiCourseAccessSelector("Chapter Access", acc, { acc = it }, cids, { cids = it }, paidCourses)
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text("Published"); Switch(pub, { pub = it }) }
                }
            },
            dismissButton = { TextButton(onClick = { editingCh = null }) { Text("Cancel") } },
            confirmButton = {
                Button(onClick = {
                    val ids = if (acc == "paid") cids else emptyList()
                    viewModel.saveNoteChapter(ch.copy(title = title.trim(), description = desc.trim(), status = if (pub) "published" else "draft", accessType = acc, linkedCourseId = ids.firstOrNull().orEmpty(), linkedCourseIds = ids)) { editingCh = null }
                }, enabled = title.isNotBlank()) { Text("Save") }
            },
        )
    }

    deletingCh?.let { ch ->
        ConfirmDeleteDialog("Delete Chapter?", "Remove \"${ch.title}\"? Notes inside stay safe.", { deletingCh = null }) {
            viewModel.deleteNoteChapter(ch.id); deletingCh = null
        }
    }

    editingNote?.let { n ->
        val initialUrl = n.fileUrl.ifBlank { noteSecrets[n.id].orEmpty() }
        var title by remember(n.id) { mutableStateOf(n.title) }
        var desc by remember(n.id) { mutableStateOf(n.description.ifBlank { n.contentText }) }
        var cType by remember(n.id) { mutableStateOf(if (n.noteType == "image" || n.contentType == "image") "image" else "pdf") }
        var url by remember(n.id) { mutableStateOf(initialUrl) }
        var urlErr by remember(n.id) { mutableStateOf<String?>(null) }
        var acc by remember(n.id) { mutableStateOf(n.accessType) }
        var cids by remember(n.id) { mutableStateOf(n.effectiveCourseIds()) }
        var pub by remember(n.id) { mutableStateOf(n.status != "draft") }
        AlertDialog(
            onDismissRequest = { editingNote = null },
            title = { Text("Edit Note") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Note Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(desc, { desc = it }, label = { Text("Description / Summary") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = cType == "pdf", onClick = { cType = "pdf" }, label = { Text("PDF URL") })
                        FilterChip(selected = cType == "image", onClick = { cType = "image" }, label = { Text("Image URL") })
                    }
                    OutlinedTextField(
                        value = url,
                        onValueChange = {
                            url = it
                            urlErr = if (it.isBlank()) null else UrlUtils.validateExternalUrl(it, required = false)
                        },
                        label = { Text("URL Upload") },
                        isError = urlErr != null,
                        supportingText = urlErr?.let { e -> { Text(e) } },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    MultiCourseAccessSelector("Note Access", acc, { acc = it }, cids, { cids = it }, paidCourses)
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text("Published"); Switch(pub, { pub = it }) }
                }
            },
            dismissButton = { TextButton(onClick = { editingNote = null }) { Text("Cancel") } },
            confirmButton = {
                Button(onClick = {
                    val cleanUrl = url.trim()
                    val err = UrlUtils.validateExternalUrl(cleanUrl, required = false)
                    if (err != null) {
                        urlErr = err
                        return@Button
                    }
                    val ids = if (acc == "paid") cids else emptyList()
                    viewModel.saveNote(
                        n.copy(
                            title = title.trim(),
                            description = desc.trim(),
                            contentText = desc.trim(),
                            noteType = if (cType == "image") "image" else "pdf",
                            contentType = cType,
                            fileUrl = cleanUrl,
                            accessType = acc,
                            linkedCourseId = ids.firstOrNull().orEmpty(),
                            linkedCourseIds = ids,
                            status = if (pub) "published" else "draft",
                        ),
                        onSuccess = { editingNote = null },
                    )
                }, enabled = !busy && title.isNotBlank()) { Text("Save") }
            },
        )
    }

    deletingNote?.let { n ->
        ConfirmDeleteDialog("Delete Note?", "Permanently delete \"${n.title}\"?", { deletingNote = null }) {
            viewModel.deleteNote(n.id); deletingNote = null
        }
    }
}

@Composable
internal fun AccessControlSelector(
    label: String,
    accessType: String,
    onAccessChange: (String) -> Unit,
    linkedCourseId: String,
    onLinkedCourseChange: (String) -> Unit,
    courses: List<Course>,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = accessType != "paid",
                onClick = { onAccessChange("free") },
                label = { Text("Free") },
            )
            FilterChip(
                selected = accessType == "paid",
                onClick = { onAccessChange("paid") },
                label = { Text("Paid (Enrolled Only)") },
            )
        }
        if (accessType == "paid") {
            Text(
                if (courses.isEmpty()) "Create a paid Course first so students can purchase access via the existing payment flow."
                else "Unlocks with approved enrollment in:",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = linkedCourseId.isBlank(),
                        onClick = { onLinkedCourseChange("") },
                        label = { Text("Admin Only / None") },
                    )
                }
                items(courses, key = { "ac_${it.id}" }) { c ->
                    FilterChip(
                        selected = linkedCourseId == c.id,
                        onClick = { onLinkedCourseChange(c.id) },
                        label = { Text(c.title) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun ConfirmDeleteDialog(
    title: String,
    body: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        confirmButton = {
            Button(onClick = onConfirm) { Text("Delete") }
        },
    )
}
