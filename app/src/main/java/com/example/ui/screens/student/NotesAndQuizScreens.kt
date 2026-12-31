package com.example.ui.screens.student

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BookItem
import com.example.data.CategoryItem
import com.example.data.Course
import com.example.data.Enrollment
import com.example.data.McqSection
import com.example.data.McqSubject
import com.example.data.NoteChapter
import com.example.data.NoteItem
import com.example.data.NoteSubject
import com.example.data.NoteTypes
import com.example.data.QuizItem
import com.example.data.QuizQuestion
import com.example.data.QuizResult
import com.example.data.SavedItem
import com.example.ui.components.EdAsyncImage
import com.example.ui.components.EdBadge
import com.example.ui.components.EdEmptyState
import com.example.util.UrlUtils
import com.example.viewmodel.StudentViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    categories: List<CategoryItem>,
    noteSubjects: List<NoteSubject>,
    noteChapters: List<NoteChapter>,
    notes: List<NoteItem>,
    enrollments: List<Enrollment>,
    courses: List<Course>,
    isAdmin: Boolean,
    viewModel: StudentViewModel,
    savedItems: List<SavedItem>,
    onBack: () -> Unit,
    onToggleSave: (NoteItem) -> Unit,
    onOpenPdfUrl: (BookItem) -> Unit,
    onOpenCourse: (Course) -> Unit,
    comboAccessList: List<com.example.data.ComboAccess> = emptyList(),
    liveCombos: List<com.example.data.ComboOffer> = emptyList(),
) {
    val context = LocalContext.current
    var selectedCategoryId by remember { mutableStateOf("all") }
    var selectedSubjectId by remember { mutableStateOf<String?>(null) }
    var selectedChapterId by remember { mutableStateOf<String?>(null) }
    var activeNote by remember { mutableStateOf<NoteItem?>(null) }
    var lockedTarget by remember { mutableStateOf<Pair<String, List<Course>>?>(null) }

    val activeEnrolledIds = remember(enrollments) {
        enrollments.filter { it.status == "active" }.map { it.courseId }.toSet()
    }
    val comboUnlockedNoteIds = remember(comboAccessList, liveCombos) {
        com.example.data.FeatureHelpers.unlockedNoteIdsFromCombos(comboAccessList, liveCombos)
    }
    val activeComboIds = remember(comboAccessList) {
        comboAccessList.filter { it.status == "active" }.map { it.comboId }.distinct()
    }
    val savedIds = remember(savedItems) {
        savedItems.filter { it.itemType == "note" }.map { it.refId }.toSet()
    }
    val noteCategories = remember(categories) {
        categories.filter { it.scope == "notes" && it.active && it.status != "draft" }.sortedBy { it.orderIndex }
    }
    val subjectMap = remember(noteSubjects) { noteSubjects.associateBy { it.id } }
    val chapterMap = remember(noteChapters) { noteChapters.associateBy { it.id } }
    val courseMap = remember(courses) { courses.associateBy { it.id } }

    // Collect note secrets only for courses/combos the user is entitled to read (active enrollment/combo or Admin)
    val secretCourseIds = remember(noteSubjects, noteChapters, notes, activeEnrolledIds, isAdmin) {
        val referenced = buildSet {
            noteSubjects.forEach { addAll(it.effectiveCourseIds()) }
            noteChapters.forEach { addAll(it.effectiveCourseIds()) }
            notes.forEach { addAll(it.effectiveCourseIds()) }
        }
        if (isAdmin) referenced else (referenced intersect activeEnrolledIds)
    }
    val noteSecrets = remember { mutableStateMapOf<String, String>() }
    LaunchedEffect(secretCourseIds, activeComboIds) {
        secretCourseIds.forEach { courseId ->
            launch {
                viewModel.observeNoteSecretsForCourse(courseId).collect { map ->
                    map.forEach { (noteId, url) -> noteSecrets[noteId] = url }
                }
            }
        }
        activeComboIds.forEach { comboId ->
            launch {
                viewModel.observeNoteSecretsForCombo(comboId).collect { map ->
                    map.forEach { (noteId, url) -> noteSecrets[noteId] = url }
                }
            }
        }
    }

    fun resolveSubjectAccess(subject: NoteSubject): Pair<Boolean, List<String>> {
        val isPaid = subject.accessType == "paid"
        val ids = subject.effectiveCourseIds()
        val unlocked = com.example.data.AccessControlHelpers.hasAnyCourseAccess(isPaid, isAdmin, ids, activeEnrolledIds)
        return unlocked to ids
    }

    fun resolveChapterAccess(chapter: NoteChapter): Pair<Boolean, List<String>> {
        val parent = subjectMap[chapter.subjectId]
        val isPaid = chapter.accessType == "paid" || parent?.accessType == "paid"
        val ids = chapter.effectiveCourseIds().ifEmpty { parent?.effectiveCourseIds().orEmpty() }
        val unlocked = com.example.data.AccessControlHelpers.hasAnyCourseAccess(isPaid, isAdmin, ids, activeEnrolledIds)
        return unlocked to ids
    }

    fun resolveNoteAccess(note: NoteItem): Pair<Boolean, List<String>> {
        val chapter = chapterMap[note.chapterId]
        val subject = subjectMap[note.subjectId] ?: chapter?.let { subjectMap[it.subjectId] }
        val isPaid = note.accessType == "paid" || chapter?.accessType == "paid" || subject?.accessType == "paid"
        val ids = note.effectiveCourseIds()
            .ifEmpty { chapter?.effectiveCourseIds().orEmpty() }
            .ifEmpty { subject?.effectiveCourseIds().orEmpty() }
        val unlocked = (note.id in comboUnlockedNoteIds) ||
            com.example.data.AccessControlHelpers.hasAnyCourseAccess(isPaid, isAdmin, ids, activeEnrolledIds)
        return unlocked to ids
    }

    val handleBack: () -> Unit = {
        when {
            selectedChapterId != null -> selectedChapterId = null
            selectedSubjectId != null -> selectedSubjectId = null
            else -> onBack()
        }
    }
    BackHandler(onBack = handleBack)

    val visibleSubjects = remember(noteSubjects, selectedCategoryId) {
        noteSubjects.filter {
            selectedCategoryId == "all" || it.categoryId == selectedCategoryId
        }.sortedBy { it.orderIndex }
    }
    val legacyNotes = remember(notes, selectedCategoryId) {
        notes.filter {
            it.subjectId.isBlank() && (selectedCategoryId == "all" || it.categoryId == selectedCategoryId)
        }.sortedBy { it.orderIndex }
    }

    val activeSubject = selectedSubjectId?.let { subjectMap[it] }
    val activeChapter = selectedChapterId?.let { chapterMap[it] }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when {
                            activeChapter != null -> activeChapter.title
                            activeSubject != null -> activeSubject.name
                            else -> "Educational Notes"
                        },
                        maxLines = 1,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = handleBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background),
        ) {
            if (selectedSubjectId == null && noteCategories.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        FilterChip(
                            selected = selectedCategoryId == "all",
                            onClick = { selectedCategoryId = "all" },
                            label = { Text("All") },
                        )
                    }
                    items(noteCategories, key = { it.id }) { cat ->
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = { selectedCategoryId = cat.id },
                            label = { Text(cat.name) },
                        )
                    }
                }
            }

            when {
                // Level 3: Chapter -> Notes
                activeChapter != null -> {
                    val (chapterUnlocked, chapterCourseIds) = resolveChapterAccess(activeChapter)
                    val chapterNotes = remember(notes, activeChapter.id) {
                        notes.filter { it.chapterId == activeChapter.id }.sortedBy { it.orderIndex }
                    }
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (!chapterUnlocked) {
                            item {
                                LockedBanner(
                                    message = "এই নোট আনলক করতে নিচের যেকোনো একটি প্যাকেজ কিনুন:",
                                    linkedCourses = chapterCourseIds.mapNotNull { courseMap[it] },
                                    onOpenCourse = onOpenCourse,
                                )
                            }
                        }
                        if (chapterNotes.isEmpty()) {
                            item {
                                EdEmptyState(
                                    title = "No notes in this chapter yet",
                                    description = "Notes published under ${activeChapter.title} will appear here.",
                                )
                            }
                        } else {
                            items(chapterNotes, key = { it.id }) { note ->
                                val (unlocked, courseIds) = resolveNoteAccess(note)
                                NoteRowCard(
                                    note = note,
                                    unlocked = unlocked,
                                    isPaid = note.accessType == "paid" || activeChapter.accessType == "paid" || activeSubject?.accessType == "paid",
                                    saved = note.id in savedIds,
                                    onClick = {
                                        if (unlocked) activeNote = note
                                        else lockedTarget = note.title to courseIds.mapNotNull { courseMap[it] }
                                    },
                                    onToggleSave = { onToggleSave(note) },
                                )
                            }
                        }
                    }
                }

                // Level 2: Subject -> Chapters (+ any direct subject notes)
                activeSubject != null -> {
                    val (subjUnlocked, subjCourseIds) = resolveSubjectAccess(activeSubject)
                    val chapters = remember(noteChapters, activeSubject.id) {
                        noteChapters.filter { it.subjectId == activeSubject.id }.sortedBy { it.orderIndex }
                    }
                    val directNotes = remember(notes, activeSubject.id) {
                        notes.filter { it.subjectId == activeSubject.id && it.chapterId.isBlank() }.sortedBy { it.orderIndex }
                    }
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (!subjUnlocked) {
                            item {
                                LockedBanner(
                                    message = "এই নোট আনলক করতে নিচের যেকোনো একটি প্যাকেজ কিনুন:",
                                    linkedCourses = subjCourseIds.mapNotNull { courseMap[it] },
                                    onOpenCourse = onOpenCourse,
                                )
                            }
                        }
                        if (chapters.isNotEmpty()) {
                            item { Text("Chapters (${chapters.size})", style = MaterialTheme.typography.titleMedium) }
                            items(chapters, key = { it.id }) { ch ->
                                val (chUnlocked, chCourseIds) = resolveChapterAccess(ch)
                                val count = notes.count { it.chapterId == ch.id }
                                Surface(
                                    onClick = {
                                        if (chUnlocked) selectedChapterId = ch.id
                                        else lockedTarget = ch.title to chCourseIds.mapNotNull { courseMap[it] }
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(
                                                    if (chUnlocked) MaterialTheme.colorScheme.primaryContainer
                                                    else Color(0xFFFFF4E0)
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = if (chUnlocked) Icons.Rounded.FolderOpen else Icons.Rounded.Lock,
                                                contentDescription = null,
                                                tint = if (chUnlocked) MaterialTheme.colorScheme.primary else Color(0xFF8A5400),
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(ch.title, style = MaterialTheme.typography.titleMedium)
                                            if (ch.description.isNotBlank()) {
                                                Text(
                                                    ch.description,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                EdBadge("$count note${if (count == 1) "" else "s"}")
                                                AccessBadge(
                                                    isPaid = ch.accessType == "paid" || activeSubject.accessType == "paid",
                                                    unlocked = chUnlocked,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (directNotes.isNotEmpty()) {
                            item { Text("Subject Notes", style = MaterialTheme.typography.titleMedium) }
                            items(directNotes, key = { it.id }) { note ->
                                val (unlocked, courseIds) = resolveNoteAccess(note)
                                NoteRowCard(
                                    note = note,
                                    unlocked = unlocked,
                                    isPaid = note.accessType == "paid" || activeSubject.accessType == "paid",
                                    saved = note.id in savedIds,
                                    onClick = {
                                        if (unlocked) activeNote = note
                                        else lockedTarget = note.title to courseIds.mapNotNull { courseMap[it] }
                                    },
                                    onToggleSave = { onToggleSave(note) },
                                )
                            }
                        }
                        if (chapters.isEmpty() && directNotes.isEmpty()) {
                            item {
                                EdEmptyState(
                                    title = "No chapters published yet",
                                    description = "Chapters and notes for ${activeSubject.name} will appear here.",
                                )
                            }
                        }
                    }
                }

                // Level 1: Subjects + Legacy / General Notes
                else -> {
                    if (visibleSubjects.isEmpty() && legacyNotes.isEmpty()) {
                        EdEmptyState(
                            title = "No notes published yet",
                            description = "Notes published in the Admin Dashboard will appear here.",
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (visibleSubjects.isNotEmpty()) {
                                item { Text("Subjects (${visibleSubjects.size})", style = MaterialTheme.typography.titleMedium) }
                                items(visibleSubjects, key = { it.id }) { subject ->
                                    val (unlocked, courseIds) = resolveSubjectAccess(subject)
                                    val chapterCount = noteChapters.count { it.subjectId == subject.id }
                                    val noteCount = notes.count { it.subjectId == subject.id }
                                    Surface(
                                        onClick = {
                                            if (unlocked) selectedSubjectId = subject.id
                                            else lockedTarget = subject.name to courseIds.mapNotNull { courseMap[it] }
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            if (UrlUtils.isHttpUrl(subject.imageUrl)) {
                                                EdAsyncImage(
                                                    imageUrl = subject.imageUrl,
                                                    fallbackRes = R.drawable.img_library_books,
                                                    contentDescription = subject.name,
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier.size(48.dp),
                                                )
                                            } else {
                                                Box(
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(
                                                            if (unlocked) MaterialTheme.colorScheme.primaryContainer
                                                            else Color(0xFFFFF4E0)
                                                        ),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(
                                                        imageVector = if (unlocked) Icons.Rounded.Layers else Icons.Rounded.Lock,
                                                        contentDescription = null,
                                                        tint = if (unlocked) MaterialTheme.colorScheme.primary else Color(0xFF8A5400),
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(subject.name, style = MaterialTheme.typography.titleMedium)
                                                if (subject.description.isNotBlank()) {
                                                    Text(
                                                        subject.description,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 2,
                                                    )
                                                }
                                                Spacer(Modifier.height(4.dp))
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    EdBadge("$chapterCount ch · $noteCount notes")
                                                    AccessBadge(isPaid = subject.accessType == "paid", unlocked = unlocked)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            if (legacyNotes.isNotEmpty()) {
                                if (visibleSubjects.isNotEmpty()) {
                                    item {
                                        Spacer(Modifier.height(4.dp))
                                        Text("General Notes (${legacyNotes.size})", style = MaterialTheme.typography.titleMedium)
                                    }
                                }
                                items(legacyNotes, key = { it.id }) { note ->
                                    val (unlocked, courseIds) = resolveNoteAccess(note)
                                    NoteRowCard(
                                        note = note,
                                        unlocked = unlocked,
                                        isPaid = note.accessType == "paid",
                                        saved = note.id in savedIds,
                                        onClick = {
                                            if (unlocked) activeNote = note
                                            else lockedTarget = note.title to courseIds.mapNotNull { courseMap[it] }
                                        },
                                        onToggleSave = { onToggleSave(note) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    activeNote?.let { note ->
        val resolvedUrl = note.fileUrl.ifBlank { noteSecrets[note.id].orEmpty() }
        val isImage = note.contentType == "image" || note.noteType == "image"
        val isPdf = note.contentType == "pdf" || note.noteType == "pdf"
        val hasHttpUrl = UrlUtils.isHttpUrl(resolvedUrl)

        AlertDialog(
            onDismissRequest = { activeNote = null },
            title = { Text(note.title) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val subtitle = listOf(note.className, note.subject, note.chapter)
                        .filter { it.isNotBlank() }
                        .joinToString(" · ")
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (hasHttpUrl) {
                        EdBadge(UrlUtils.detectPlatformLabel(resolvedUrl))
                    }
                    if (isImage && hasHttpUrl) {
                        EdAsyncImage(
                            imageUrl = resolvedUrl,
                            fallbackRes = R.drawable.img_library_books,
                            contentDescription = note.title,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp),
                        )
                    }
                    if (note.description.isNotBlank()) {
                        Text(note.description, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (note.contentText.isNotBlank()) {
                        Text(note.contentText, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (hasHttpUrl) {
                        OutlinedButton(
                            onClick = {
                                val res = UrlUtils.openExternalUrl(context, resolvedUrl)
                                res.onFailure { viewModel.showFeedback(it.message ?: "Unable to open link.") }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.OpenInBrowser, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open in Browser / Viewer")
                        }
                    } else if (note.accessType == "paid" && resolvedUrl.isBlank()) {
                        Text(
                            "Loading protected content link or no link has been added yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { activeNote = null }) { Text("Close") }
            },
            confirmButton = {
                if (isPdf && hasHttpUrl) {
                    Button(
                        onClick = {
                            activeNote = null
                            onOpenPdfUrl(
                                BookItem(
                                    id = "note_${note.id}",
                                    title = note.title,
                                    author = note.subject,
                                    category = note.className.ifBlank { "Notes" },
                                    pdfUrl = resolvedUrl,
                                    permission = "read_only",
                                )
                            )
                        },
                    ) {
                        Text("Open PDF")
                    }
                } else {
                    TextButton(onClick = { activeNote = null }) { Text("Done") }
                }
            },
        )
    }

    lockedTarget?.let { (label, eligibleCourses) ->
        LockedContentDialog(
            title = label,
            promptHeading = "এই নোট আনলক করতে নিচের যেকোনো একটি প্যাকেজ কিনুন:",
            linkedCourses = eligibleCourses,
            onDismiss = { lockedTarget = null },
            onOpenCourse = { c ->
                lockedTarget = null
                onOpenCourse(c)
            },
        )
    }
}

@Composable
private fun NoteRowCard(
    note: NoteItem,
    unlocked: Boolean,
    isPaid: Boolean,
    saved: Boolean,
    onClick: () -> Unit,
    onToggleSave: () -> Unit,
) {
    val isImage = note.contentType == "image" || note.noteType == "image"
    val isPdf = note.contentType == "pdf" || note.noteType == "pdf"
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (unlocked) MaterialTheme.colorScheme.primaryContainer
                        else Color(0xFFFFF4E0)
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = when {
                        !unlocked -> Icons.Rounded.Lock
                        isPdf -> Icons.Rounded.PictureAsPdf
                        isImage -> Icons.Rounded.Image
                        else -> Icons.Rounded.Description
                    },
                    contentDescription = null,
                    tint = if (unlocked) MaterialTheme.colorScheme.primary else Color(0xFF8A5400),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EdBadge(NoteTypes.label(note.noteType))
                    AccessBadge(isPaid = isPaid, unlocked = unlocked)
                }
                Spacer(Modifier.height(4.dp))
                Text(note.title, style = MaterialTheme.typography.titleMedium)
                val meta = listOf(note.className, note.subject, note.chapter)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onToggleSave) {
                Icon(
                    imageVector = if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    contentDescription = "Save note",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizzesScreen(
    mcqSections: List<McqSection>,
    mcqDepartments: List<com.example.data.McqDepartment> = emptyList(),
    mcqSubjects: List<McqSubject>,
    quizzes: List<QuizItem>,
    quizResults: List<QuizResult>,
    enrollments: List<Enrollment>,
    courses: List<Course>,
    isAdmin: Boolean,
    navState: com.example.data.McqNavState = com.example.data.McqNavState(),
    onNavStateChange: (com.example.data.McqNavState) -> Unit = {},
    onBack: () -> Unit,
    onStartQuiz: (QuizItem) -> Unit,
    onStartAllChapters: (McqSubject, List<QuizItem>) -> Unit,
    onOpenCourse: (Course) -> Unit,
    comboAccessList: List<com.example.data.ComboAccess> = emptyList(),
    liveCombos: List<com.example.data.ComboOffer> = emptyList(),
) {
    var lockedTarget by remember { mutableStateOf<Pair<String, List<Course>>?>(null) }

    val activeEnrolledIds = remember(enrollments) {
        enrollments.filter { it.status == "active" }.map { it.courseId }.toSet()
    }
    val comboUnlockedQuizIds = remember(comboAccessList, liveCombos) {
        com.example.data.FeatureHelpers.unlockedQuizIdsFromCombos(comboAccessList, liveCombos)
    }
    val courseMap = remember(courses) { courses.associateBy { it.id } }
    val sectionMap = remember(mcqSections) { mcqSections.associateBy { it.id } }
    val departmentMap = remember(mcqDepartments) { mcqDepartments.associateBy { it.id } }
    val subjectMap = remember(mcqSubjects) { mcqSubjects.associateBy { it.id } }

    val activeSection = navState.selectedSectionId?.let { sectionMap[it] }
    val sectionDepartments = remember(mcqDepartments, activeSection?.id) {
        if (activeSection == null) emptyList()
        else com.example.data.FeatureHelpers.departmentsForSection(mcqDepartments, activeSection.id, activeOnly = true)
    }
    val activeDepartment = navState.selectedDepartmentId
        ?.let { departmentMap[it] }
        ?.takeIf { activeSection != null && it.sectionId == activeSection.id && it.active && it.status == "published" }
    val activeSubject = navState.selectedSubjectId?.let { subjectMap[it] }

    val handleBack: () -> Unit = {
        val next = navState.stepBack(sectionHasActiveDepartments = sectionDepartments.isNotEmpty())
        if (next == null) onBack() else onNavStateChange(next)
    }
    BackHandler(onBack = handleBack)

    val legacyQuizzes = remember(quizzes, subjectMap) {
        quizzes.filter { it.subjectId.isBlank() || it.subjectId !in subjectMap }.sortedBy { it.orderIndex }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when {
                            activeSubject != null -> activeSubject.name
                            activeDepartment != null -> activeDepartment.name
                            activeSection != null -> activeSection.name
                            else -> "MCQ"
                        },
                        maxLines = 1,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = handleBack,
                        modifier = Modifier.testTag("mcq_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background),
        ) {
            when {
                // Level 4: Subject -> All Chapters + Individual Chapters
                activeSubject != null -> {
                    val subjectChapters = remember(quizzes, activeSubject.id) {
                        quizzes.filter { it.subjectId == activeSubject.id }.sortedBy { it.orderIndex }
                    }
                    val allPaid = activeSubject.allChaptersAccessType == "paid"
                    val allIds = activeSubject.effectiveAllChaptersCourseIds()
                    val allUnlocked = com.example.data.AccessControlHelpers.hasAnyCourseAccess(
                        allPaid, isAdmin, allIds, activeEnrolledIds
                    )

                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (subjectChapters.isEmpty()) {
                            item {
                                EdEmptyState(
                                    title = "No MCQ chapters published",
                                    description = "Chapters added under ${activeSubject.name} will appear here.",
                                )
                            }
                        } else {
                            // Combined All Chapters Practice card
                            item {
                                Surface(
                                    onClick = {
                                        if (allUnlocked) onStartAllChapters(activeSubject, subjectChapters)
                                        else lockedTarget = "${activeSubject.name} — All Chapters" to allIds.mapNotNull { courseMap[it] }
                                    },
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (allUnlocked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f) else Color(0xFFFFF4E0),
                                    border = BorderStroke(
                                        1.dp,
                                        if (allUnlocked) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else Color(0xFFE7C27D),
                                    ),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = if (allUnlocked) Icons.Rounded.Layers else Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = if (allUnlocked) MaterialTheme.colorScheme.primary else Color(0xFF8A5400),
                                            modifier = Modifier.size(30.dp),
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("All Chapters Practice", style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                if (allUnlocked) "Practice combined questions across ${subjectChapters.size} chapter(s)"
                                                else "Locked — enroll in any linked course/package to unlock combined practice.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            AccessBadge(isPaid = allPaid, unlocked = allUnlocked)
                                        }
                                    }
                                }
                            }

                            item { Text("Chapters (${subjectChapters.size})", style = MaterialTheme.typography.titleMedium) }
                            items(subjectChapters, key = { it.id }) { quiz ->
                                val isPaid = quiz.accessType == "paid"
                                val qIds = quiz.effectiveCourseIds()
                                val unlocked = (quiz.id in comboUnlockedQuizIds) ||
                                    com.example.data.AccessControlHelpers.hasAnyCourseAccess(
                                        isPaid, isAdmin, qIds, activeEnrolledIds
                                    )
                                McqChapterCard(
                                    quiz = quiz,
                                    best = quizResults.filter { it.quizId == quiz.id }.maxByOrNull { it.percentage },
                                    isPaid = isPaid,
                                    unlocked = unlocked,
                                    onClick = {
                                        if (unlocked) onStartQuiz(quiz)
                                        else lockedTarget = quiz.title to qIds.mapNotNull { courseMap[it] }
                                    },
                                )
                            }
                        }
                    }
                }

                // Level 2: Section has active Departments and none selected yet
                activeSection != null && sectionDepartments.isNotEmpty() && activeDepartment == null -> {
                    val unassignedSubjects = remember(mcqSubjects, mcqDepartments, activeSection.id) {
                        com.example.data.FeatureHelpers.unassignedSubjectsForSection(
                            subjects = mcqSubjects,
                            departments = mcqDepartments,
                            sectionId = activeSection.id,
                            activeOnly = true,
                        )
                    }
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            Text("Departments", style = MaterialTheme.typography.titleMedium)
                        }
                        items(sectionDepartments, key = { it.id }) { dept ->
                            val subCount = com.example.data.FeatureHelpers.subjectsForDepartment(
                                subjects = mcqSubjects,
                                sectionId = activeSection.id,
                                departmentId = dept.id,
                                activeOnly = true,
                            ).size
                            Surface(
                                onClick = { onNavStateChange(navState.openDepartment(dept.id)) },
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("mcq_department_card_${dept.id}"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.Layers, null, tint = MaterialTheme.colorScheme.primary)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(dept.name, style = MaterialTheme.typography.titleMedium)
                                        if (dept.description.isNotBlank()) {
                                            Text(
                                                dept.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        EdBadge("$subCount subject${if (subCount == 1) "" else "s"}")
                                    }
                                }
                            }
                        }

                        if (unassignedSubjects.isNotEmpty()) {
                            item {
                                Spacer(Modifier.height(4.dp))
                                Text("Other Subjects", style = MaterialTheme.typography.titleMedium)
                            }
                            items(unassignedSubjects, key = { "unassigned_${it.id}" }) { subject ->
                                val chCount = quizzes.count { it.subjectId == subject.id }
                                val allPaid = subject.allChaptersAccessType == "paid"
                                val allUnlocked = com.example.data.AccessControlHelpers.hasAnyCourseAccess(
                                    allPaid, isAdmin, subject.effectiveAllChaptersCourseIds(), activeEnrolledIds
                                )
                                McqSubjectCard(
                                    subject = subject,
                                    chapterCount = chCount,
                                    allPaid = allPaid,
                                    allUnlocked = allUnlocked,
                                    onClick = { onNavStateChange(navState.openSubject(subject.id)) },
                                )
                            }
                        }
                    }
                }

                // Level 3: Department -> Subjects (or Section -> Subjects when no departments exist)
                activeSection != null -> {
                    val sectionSubjects = remember(mcqSubjects, activeSection.id, activeDepartment?.id) {
                        if (activeDepartment != null) {
                            com.example.data.FeatureHelpers.subjectsForDepartment(
                                subjects = mcqSubjects,
                                sectionId = activeSection.id,
                                departmentId = activeDepartment.id,
                                activeOnly = true,
                            )
                        } else {
                            mcqSubjects.filter { it.sectionId == activeSection.id }.sortedBy { it.orderIndex }
                        }
                    }
                    if (sectionSubjects.isEmpty()) {
                        EdEmptyState(
                            title = if (activeDepartment != null) {
                                "No subjects have been added to this department yet."
                            } else {
                                "No MCQ subjects yet"
                            },
                            description = if (activeDepartment != null) {
                                "Subjects assigned to ${activeDepartment.name} will appear here."
                            } else {
                                "Subjects published under ${activeSection.name} will appear here."
                            },
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(sectionSubjects, key = { it.id }) { subject ->
                                val chCount = quizzes.count { it.subjectId == subject.id }
                                val allPaid = subject.allChaptersAccessType == "paid"
                                val allUnlocked = com.example.data.AccessControlHelpers.hasAnyCourseAccess(
                                    allPaid, isAdmin, subject.effectiveAllChaptersCourseIds(), activeEnrolledIds
                                )
                                McqSubjectCard(
                                    subject = subject,
                                    chapterCount = chCount,
                                    allPaid = allPaid,
                                    allUnlocked = allUnlocked,
                                    onClick = { onNavStateChange(navState.openSubject(subject.id)) },
                                )
                            }
                        }
                    }
                }

                // Level 1: Sections (+ General MCQ for legacy items)
                else -> {
                    if (mcqSections.isEmpty() && quizzes.isEmpty()) {
                        EdEmptyState(
                            title = "No MCQ published",
                            description = "Timed MCQ tests created in the Admin Dashboard will appear here.",
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (mcqSections.isNotEmpty()) {
                                item { Text("MCQ Sections", style = MaterialTheme.typography.titleMedium) }
                                items(mcqSections, key = { it.id }) { sec ->
                                    val subCount = mcqSubjects.count { it.sectionId == sec.id }
                                    Surface(
                                        onClick = { onNavStateChange(navState.openSection(sec.id)) },
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("mcq_section_card_${sec.id}"),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(Icons.Rounded.Layers, null, tint = MaterialTheme.colorScheme.primary)
                                            }
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(sec.name, style = MaterialTheme.typography.titleMedium)
                                                if (sec.description.isNotBlank()) {
                                                    Text(
                                                        sec.description,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                Spacer(Modifier.height(6.dp))
                                                EdBadge("$subCount subject${if (subCount == 1) "" else "s"}")
                                            }
                                        }
                                    }
                                }
                            }
                            if (legacyQuizzes.isNotEmpty()) {
                                if (mcqSections.isNotEmpty()) {
                                    item {
                                        Spacer(Modifier.height(4.dp))
                                        Text("General MCQ", style = MaterialTheme.typography.titleMedium)
                                    }
                                }
                                items(legacyQuizzes, key = { it.id }) { quiz ->
                                    val isPaid = quiz.accessType == "paid"
                                    val qIds = quiz.effectiveCourseIds()
                                    val unlocked = (quiz.id in comboUnlockedQuizIds) ||
                                        com.example.data.AccessControlHelpers.hasAnyCourseAccess(
                                            isPaid, isAdmin, qIds, activeEnrolledIds
                                        )
                                    McqChapterCard(
                                        quiz = quiz,
                                        best = quizResults.filter { it.quizId == quiz.id }.maxByOrNull { it.percentage },
                                        isPaid = isPaid,
                                        unlocked = unlocked,
                                        onClick = {
                                            if (unlocked) onStartQuiz(quiz)
                                            else lockedTarget = quiz.title to qIds.mapNotNull { courseMap[it] }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    lockedTarget?.let { (label, eligibleCourses) ->
        LockedContentDialog(
            title = label,
            promptHeading = "এই MCQ আনলক করতে নিচের যেকোনো একটি প্যাকেজ কিনুন:",
            linkedCourses = eligibleCourses,
            onDismiss = { lockedTarget = null },
            onOpenCourse = { c ->
                lockedTarget = null
                onOpenCourse(c)
            },
        )
    }
}

@Composable
private fun McqSubjectCard(
    subject: McqSubject,
    chapterCount: Int,
    allPaid: Boolean,
    allUnlocked: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("mcq_subject_card_${subject.id}"),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Quiz, null, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(subject.name, style = MaterialTheme.typography.titleMedium)
                if (subject.description.isNotBlank()) {
                    Text(
                        subject.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EdBadge("$chapterCount chapter${if (chapterCount == 1) "" else "s"}")
                    EdBadge(if (allPaid && !allUnlocked) "ALL CH: LOCKED" else "ALL CH: FREE")
                }
            }
        }
    }
}

@Composable
private fun McqChapterCard(
    quiz: QuizItem,
    best: QuizResult?,
    isPaid: Boolean,
    unlocked: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (unlocked) MaterialTheme.colorScheme.primaryContainer else Color(0xFFFFF4E0)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (unlocked) Icons.Rounded.Quiz else Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = if (unlocked) MaterialTheme.colorScheme.primary else Color(0xFF8A5400),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(quiz.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${quiz.subject}${if (quiz.chapter.isNotBlank()) " · ${quiz.chapter}" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AccessBadge(isPaid = isPaid, unlocked = unlocked)
                    EdBadge("${quiz.timeLimitMinutes} min")
                    EdBadge("${quiz.totalMarks} marks")
                    if (best != null) {
                        EdBadge(
                            text = "Best ${best.percentage.toInt()}%",
                            containerColor = if (best.passed) Color(0xFFE3F5EA) else Color(0xFFFFEBEB),
                            contentColor = if (best.passed) Color(0xFF1F7A46) else Color(0xFFC63D3D),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AccessBadge(isPaid: Boolean, unlocked: Boolean) {
    when {
        !isPaid -> EdBadge("FREE", Color(0xFFE3F5EA), Color(0xFF1F7A46))
        unlocked -> EdBadge("UNLOCKED", Color(0xFFE3F5EA), Color(0xFF1F7A46))
        else -> EdBadge("LOCKED", Color(0xFFFFF4E0), Color(0xFF8A5400))
    }
}

@Composable
private fun LockedBanner(
    message: String,
    linkedCourses: List<Course>,
    onOpenCourse: (Course) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFFFFF4E0),
        border = BorderStroke(1.dp, Color(0xFFE7C27D)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Lock, null, tint = Color(0xFF8A5400))
                Text(message, style = MaterialTheme.typography.bodySmall, color = Color(0xFF5A3700))
            }
            linkedCourses.forEach { course ->
                Surface(
                    onClick = { onOpenCourse(course) },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, Color(0xFFE7C27D)),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(course.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (course.freeCourse) "Free Enrollment" else "৳${course.price.toInt()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Text("Unlock →", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun LockedContentDialog(
    title: String,
    promptHeading: String,
    linkedCourses: List<Course>,
    onDismiss: () -> Unit,
    onOpenCourse: (Course) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Lock, null, tint = Color(0xFF8A5400)) },
        title = { Text("Paid Content Locked") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (linkedCourses.isNotEmpty()) {
                    Text(
                        "\"$title\"\n$promptHeading",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    linkedCourses.forEach { course ->
                        Surface(
                            onClick = { onOpenCourse(course) },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("unlock_option_card_${course.id}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(course.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        buildString {
                                            if (course.category.isNotBlank()) append(course.category).append(" · ")
                                            append(if (course.freeCourse) "FREE" else "৳${course.price.toInt()}")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Text("কিনুন →", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                } else {
                    Text("\"$title\" is currently locked for enrolled students only.")
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        confirmButton = {
            if (linkedCourses.size == 1) {
                Button(onClick = { onOpenCourse(linkedCourses.first()) }) { Text("View Course & Enroll") }
            }
        },
    )
}

@Composable
private fun rememberMcqQuestions(
    targetQuizzes: List<QuizItem>,
    enrollments: List<Enrollment>,
    isAdmin: Boolean,
    viewModel: StudentViewModel,
    comboAccessList: List<com.example.data.ComboAccess>,
    liveCombos: List<com.example.data.ComboOffer>,
): Pair<List<QuizQuestion>, Boolean> {
    val targetIds = remember(targetQuizzes) { targetQuizzes.map { it.id }.toSet() }
    val activeEnrolledIds = remember(enrollments) {
        enrollments.filter { it.status == "active" }.map { it.courseId }.toSet()
    }
    val secretComboIds = remember(targetQuizzes, comboAccessList, liveCombos) {
        targetQuizzes
            .filter { it.accessType == "paid" }
            .flatMap { q ->
                com.example.data.FeatureHelpers.comboIdsUnlockingQuiz(q.id, comboAccessList, liveCombos)
            }
            .distinct()
    }

    val questionBuckets = remember { mutableStateMapOf<String, List<QuizQuestion>>() }
    var hasLoaded by remember(targetIds, activeEnrolledIds, secretComboIds, isAdmin) { mutableStateOf(false) }

    LaunchedEffect(targetQuizzes, activeEnrolledIds, secretComboIds, isAdmin) {
        questionBuckets.clear()
        val freeQuizzes = targetQuizzes.filter { it.accessType != "paid" }
        val secretCourseIds = targetQuizzes
            .filter { it.accessType == "paid" }
            .flatMap { q ->
                val ids = q.effectiveCourseIds()
                if (isAdmin) ids else ids.filter { it in activeEnrolledIds }
            }
            .distinct()

        val totalStreams = freeQuizzes.size + secretCourseIds.size + secretComboIds.size
        if (totalStreams == 0) {
            hasLoaded = true
            return@LaunchedEffect
        }

        freeQuizzes.forEach { q ->
            launch {
                viewModel.observeQuizQuestions(q.id).collect { list ->
                    questionBuckets["pub_${q.id}"] = list.filter { it.quizId in targetIds }
                    hasLoaded = true
                }
            }
        }
        secretCourseIds.forEach { courseId ->
            launch {
                viewModel.observeQuizQuestionSecretsForCourse(courseId).collect { list ->
                    questionBuckets["sec_$courseId"] = list.filter { it.quizId in targetIds }
                    hasLoaded = true
                }
            }
        }
        secretComboIds.forEach { comboId ->
            launch {
                viewModel.observeQuizQuestionSecretsForCombo(comboId).collect { list ->
                    questionBuckets["combo_$comboId"] = list.filter { it.quizId in targetIds }
                    hasLoaded = true
                }
            }
        }
    }

    val questions = remember(questionBuckets.values.toList()) {
        questionBuckets.values.flatten()
            .distinctBy { it.id }
            .sortedWith(compareBy({ it.quizId }, { it.orderIndex }))
    }
    return questions to hasLoaded
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChapterMcqReadingScreen(
    quiz: QuizItem,
    subjectName: String,
    chapterNumber: Int? = null,
    enrollments: List<Enrollment> = emptyList(),
    isAdmin: Boolean = false,
    viewModel: StudentViewModel,
    onBack: () -> Unit,
    onPracticeMcq: () -> Unit,
    comboAccessList: List<com.example.data.ComboAccess> = emptyList(),
    liveCombos: List<com.example.data.ComboOffer> = emptyList(),
) {
    BackHandler(onBack = onBack)
    val targetQuizzes = remember(quiz) { listOf(quiz) }
    val (questions, hasLoaded) = rememberMcqQuestions(
        targetQuizzes = targetQuizzes,
        enrollments = enrollments,
        isAdmin = isAdmin,
        viewModel = viewModel,
        comboAccessList = comboAccessList,
        liveCombos = liveCombos,
    )
    var revealedQuestionIds by remember(quiz.id) { mutableStateOf<Set<String>>(emptySet()) }
    val displaySubject = subjectName.ifBlank { quiz.subject }
    val displayChapter = quiz.chapter.ifBlank { quiz.title }
    val optionLetters = remember { listOf("A", "B", "C", "D", "E", "F") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(quiz.title, maxLines = 1) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("mcq_reading_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Chapter Header Card
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (chapterNumber != null) {
                                EdBadge("Chapter $chapterNumber")
                            }
                            if (displaySubject.isNotBlank()) {
                                Text(
                                    text = displaySubject,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        Text(
                            text = displayChapter,
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            EdBadge("${questions.size} MCQ")
                            EdBadge("${quiz.timeLimitMinutes} min")
                            EdBadge("${quiz.totalMarks} marks")
                        }
                        if (questions.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Button(
                                onClick = onPracticeMcq,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("mcq_reading_practice_top_button"),
                            ) {
                                Icon(Icons.Rounded.Quiz, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Practice MCQ")
                            }
                        }
                    }
                }
            }

            if (!hasLoaded && questions.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
            } else if (questions.isEmpty()) {
                item {
                    EdEmptyState(
                        title = "No questions added yet",
                        description = "Add MCQ questions in the Admin Dashboard to read and practice this chapter.",
                        actionLabel = "Go Back",
                        onAction = onBack,
                    )
                }
            } else {
                itemsIndexed(questions, key = { _, q -> q.id }) { idx, q ->
                    val isRevealed = q.id in revealedQuestionIds
                    val correctIdx = q.correctIndex.toInt()
                    val correctOptionText = q.options.getOrNull(correctIdx).orEmpty()
                    val correctLetter = optionLetters.getOrElse(correctIdx) { "" }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mcq_reading_question_card_${q.id}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Question ${idx + 1}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                EdBadge("${q.marks} mark${if (q.marks > 1) "s" else ""}")
                            }
                            Text(
                                text = q.questionText,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                q.options.forEachIndexed { optIdx, optText ->
                                    val isCorrectOption = isRevealed && optIdx == correctIdx
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isCorrectOption) Color(0xFFE3F5EA) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                        border = BorderStroke(
                                            width = if (isCorrectOption) 1.5.dp else 1.dp,
                                            color = if (isCorrectOption) Color(0xFF56A376) else MaterialTheme.colorScheme.outlineVariant,
                                        ),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(26.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isCorrectOption) Color(0xFF1F7A46) else MaterialTheme.colorScheme.surfaceVariant),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = optionLetters.getOrElse(optIdx) { "${optIdx + 1}" },
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = if (isCorrectOption) Color.White else MaterialTheme.colorScheme.onSurface,
                                                )
                                            }
                                            Spacer(Modifier.width(10.dp))
                                            Text(
                                                text = optText,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontWeight = if (isCorrectOption) FontWeight.SemiBold else FontWeight.Normal,
                                                ),
                                                color = if (isCorrectOption) Color(0xFF14522E) else MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (isCorrectOption) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircle,
                                                    contentDescription = "Correct Answer",
                                                    tint = Color(0xFF1F7A46),
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (isRevealed) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFE3F5EA).copy(alpha = 0.7f),
                                    border = BorderStroke(1.dp, Color(0xFF56A376).copy(alpha = 0.6f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("mcq_reading_answer_box_${q.id}"),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = "Correct Answer: ${if (correctLetter.isNotBlank()) "$correctLetter. " else ""}$correctOptionText",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = Color(0xFF14522E),
                                        )
                                        if (q.explanation.isNotBlank()) {
                                            Text(
                                                text = "Explanation: ${q.explanation}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    revealedQuestionIds = com.example.data.FeatureHelpers.toggleRevealedQuestionId(
                                        revealed = revealedQuestionIds,
                                        questionId = q.id,
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("mcq_reading_show_answer_${q.id}"),
                            ) {
                                Text(if (isRevealed) "Hide Answer" else "Show Answer")
                            }
                        }
                    }
                }

                // Bottom Practice MCQ button (always visible at end of reading list)
                item {
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onPracticeMcq,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("mcq_reading_practice_bottom_button"),
                    ) {
                        Icon(Icons.Rounded.Quiz, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Practice MCQ")
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizRunnerScreen(
    quiz: QuizItem? = null,
    initialQuestionId: String? = null,
    allChaptersSubject: McqSubject? = null,
    quizList: List<QuizItem> = emptyList(),
    enrollments: List<Enrollment> = emptyList(),
    isAdmin: Boolean = false,
    viewModel: StudentViewModel,
    onBack: () -> Unit,
    comboAccessList: List<com.example.data.ComboAccess> = emptyList(),
    liveCombos: List<com.example.data.ComboOffer> = emptyList(),
) {
    BackHandler(onBack = onBack)
    val isCombined = quizList.isNotEmpty() && allChaptersSubject != null
    val targetQuizzes = remember(quiz, quizList) {
        if (quizList.isNotEmpty()) quizList else listOfNotNull(quiz)
    }
    val targetIds = remember(targetQuizzes) { targetQuizzes.map { it.id }.toSet() }
    val (questions, _) = rememberMcqQuestions(
        targetQuizzes = targetQuizzes,
        enrollments = enrollments,
        isAdmin = isAdmin,
        viewModel = viewModel,
        comboAccessList = comboAccessList,
        liveCombos = liveCombos,
    )

    val displayTitle = when {
        isCombined -> "${allChaptersSubject?.name.orEmpty()} · All Chapters"
        quiz != null -> quiz.title
        else -> "MCQ"
    }
    val totalMinutes = remember(targetQuizzes) {
        if (isCombined) targetQuizzes.sumOf { it.timeLimitMinutes }.coerceIn(5L, 180L)
        else quiz?.timeLimitMinutes?.coerceAtLeast(1L) ?: 10L
    }

    var currentIndex by remember { mutableIntStateOf(0) }
    var appliedInitialQuestion by remember(initialQuestionId, targetIds) { mutableStateOf(false) }
    LaunchedEffect(questions, initialQuestionId) {
        if (!appliedInitialQuestion && !initialQuestionId.isNullOrBlank() && questions.isNotEmpty()) {
            val foundIdx = questions.indexOfFirst { it.id == initialQuestionId }
            if (foundIdx >= 0) currentIndex = foundIdx
            appliedInitialQuestion = true
        }
    }
    val answers = remember { mutableStateMapOf<Int, Int>() }
    var secondsLeft by remember(displayTitle, totalMinutes) {
        mutableIntStateOf((totalMinutes * 60L).toInt().coerceAtLeast(60))
    }
    var submitted by remember { mutableStateOf(false) }

    val effectiveTotalMarks = remember(questions, quiz, isCombined) {
        if (isCombined) questions.sumOf { it.marks }.coerceAtLeast(1L)
        else (quiz?.totalMarks ?: questions.sumOf { it.marks }).coerceAtLeast(1L)
    }
    val effectivePassMarks = remember(effectiveTotalMarks, quiz, isCombined) {
        if (isCombined) ((effectiveTotalMarks * 4L) / 10L).coerceAtLeast(1L)
        else (quiz?.passMarks ?: 4L).coerceAtMost(effectiveTotalMarks)
    }

    fun submitNow() {
        if (submitted || questions.isEmpty()) return
        submitted = true
        var correct = 0
        var wrong = 0
        var unanswered = 0
        var marks = 0
        questions.forEachIndexed { idx, q ->
            val picked = answers[idx]
            when {
                picked == null -> unanswered++
                picked == q.correctIndex.toInt() -> {
                    correct++
                    marks += q.marks.toInt()
                }
                else -> wrong++
            }
        }
        val resultQuiz = if (isCombined && allChaptersSubject != null) {
            QuizItem(
                id = "all_${allChaptersSubject.id}",
                title = displayTitle,
                subject = allChaptersSubject.name,
                totalMarks = effectiveTotalMarks,
                passMarks = effectivePassMarks,
                timeLimitMinutes = totalMinutes,
            )
        } else {
            quiz ?: return
        }
        viewModel.submitQuizResult(resultQuiz, correct, wrong, unanswered, marks)
    }

    LaunchedEffect(submitted, questions.size) {
        if (submitted || questions.isEmpty()) return@LaunchedEffect
        while (secondsLeft > 0 && !submitted) {
            delay(1000L)
            secondsLeft--
        }
        if (secondsLeft <= 0 && !submitted) submitNow()
    }

    val mins = secondsLeft / 60
    val secs = secondsLeft % 60

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(displayTitle, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Exit MCQ")
                    }
                },
                actions = {
                    if (!submitted) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.padding(end = 12.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.Timer, null, Modifier.size(16.dp), MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(4.dp))
                                Text("%02d:%02d".format(mins, secs), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                },
            )
        },
    ) { padding ->
        if (questions.isEmpty()) {
            Box(Modifier.padding(padding)) {
                EdEmptyState(
                    title = "No questions added yet",
                    description = "Add MCQ questions in the Admin Dashboard to enable students to attempt it.",
                    actionLabel = "Go Back",
                    onAction = onBack,
                )
            }
        } else if (submitted) {
            var correct = 0
            var wrong = 0
            var unanswered = 0
            var marks = 0
            questions.forEachIndexed { idx, q ->
                when (answers[idx]) {
                    null -> unanswered++
                    q.correctIndex.toInt() -> { correct++; marks += q.marks.toInt() }
                    else -> wrong++
                }
            }
            val percent = (marks * 100.0 / effectiveTotalMarks.toDouble()).coerceIn(0.0, 100.0)
            val passed = marks >= effectivePassMarks

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .background(MaterialTheme.colorScheme.background),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (passed) MaterialTheme.colorScheme.primaryContainer else Color(0xFFFFEBEB),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = if (passed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(44.dp),
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(if (passed) "Passed! Great job" else "Keep Practicing", style = MaterialTheme.typography.headlineSmall)
                            Text("${percent.toInt()}%  ·  $marks / $effectiveTotalMarks marks", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                Text("Correct: $correct", color = Color(0xFF1F7A46), style = MaterialTheme.typography.labelLarge)
                                Text("Wrong: $wrong", color = Color(0xFFC63D3D), style = MaterialTheme.typography.labelLarge)
                                Text("Skipped: $unanswered", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
                item { Text("Answer Explanations", style = MaterialTheme.typography.titleLarge) }
                items(questions.size) { idx ->
                    val q = questions[idx]
                    val picked = answers[idx]
                    val isRight = picked == q.correctIndex.toInt()
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, if (isRight) Color(0xFF56A376) else Color(0xFFE0A0A0)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Q${idx + 1}. ${q.questionText}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Correct: ${q.options.getOrNull(q.correctIndex.toInt()).orEmpty()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF1F7A46),
                            )
                            if (picked != null && !isRight) {
                                Text(
                                    text = "Your answer: ${q.options.getOrNull(picked).orEmpty()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFC63D3D),
                                )
                            }
                            if (q.explanation.isNotBlank()) {
                                Text(q.explanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                item {
                    Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Done") }
                }
            }
        } else {
            val q = questions[currentIndex.coerceIn(0, questions.lastIndex)]
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    LinearProgressIndicator(
                        progress = { (currentIndex + 1).toFloat() / questions.size.toFloat() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp)),
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(questions.size) { idx ->
                            val isCurrent = idx == currentIndex
                            val isAnswered = answers.containsKey(idx)
                            Surface(
                                onClick = { currentIndex = idx },
                                shape = CircleShape,
                                color = when {
                                    isCurrent -> MaterialTheme.colorScheme.primary
                                    isAnswered -> MaterialTheme.colorScheme.primaryContainer
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isCurrent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "Question ${currentIndex + 1} of ${questions.size} (${q.marks} mark${if (q.marks > 1) "s" else ""})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(q.questionText, style = MaterialTheme.typography.titleLarge)

                    q.options.forEachIndexed { optIdx, optText ->
                        val selected = answers[currentIndex] == optIdx
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { answers[currentIndex] = optIdx },
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = listOf("A", "B", "C", "D").getOrElse(optIdx) { "?" },
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Text(optText, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { if (currentIndex > 0) currentIndex-- },
                        enabled = currentIndex > 0,
                        modifier = Modifier.weight(1f),
                    ) { Text("Previous") }
                    if (currentIndex < questions.lastIndex) {
                        Button(
                            onClick = { currentIndex++ },
                            modifier = Modifier.weight(1f),
                        ) { Text("Next") }
                    } else {
                        Button(
                            onClick = { submitNow() },
                            modifier = Modifier.weight(1f),
                        ) { Text("Submit") }
                    }
                }
            }
        }
    }
}
