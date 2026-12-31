package com.example.ui.screens.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.TextSnippet
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Course
import com.example.data.CourseChapter
import com.example.data.CourseContentTypes
import com.example.data.CourseLesson
import com.example.ui.components.EdBadge
import com.example.util.UrlUtils
import com.example.viewmodel.AdminViewModel

@Composable
fun AdminCourseContentManager(
    course: Course,
    viewModel: AdminViewModel,
    busy: Boolean,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val chapters by remember(course.id) { viewModel.observeChapters(course.id) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val lessons by remember(course.id) { viewModel.observeLessons(course.id) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val secretUrls by remember(course.id) { viewModel.observeLessonSecrets(course.id) }
        .collectAsStateWithLifecycle(initialValue = emptyMap())

    var newChapterTitle by remember(chapters.size) {
        mutableStateOf("Chapter ${chapters.size + 1}")
    }
    var newChapterPublished by remember { mutableStateOf(true) }

    var editingChapter by remember { mutableStateOf<CourseChapter?>(null) }
    var deletingChapter by remember { mutableStateOf<CourseChapter?>(null) }
    var contentDialogChapter by remember { mutableStateOf<CourseChapter?>(null) }
    var editingLesson by remember { mutableStateOf<CourseLesson?>(null) }
    var deletingLesson by remember { mutableStateOf<CourseLesson?>(null) }
    var linkError by remember { mutableStateOf<String?>(null) }

    val chapterIds = remember(chapters) { chapters.map { it.id }.toSet() }
    val lessonsByChapter = remember(lessons) { lessons.groupBy { it.chapterId } }
    val orphanLessons = remember(lessons, chapterIds) {
        lessons.filter { it.chapterId !in chapterIds }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("manage_chapters_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to courses")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = course.title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${chapters.size} chapters · ${lessons.size} content items",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (!linkError.isNullOrBlank()) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = linkError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { linkError = null }) { Text("Dismiss") }
                    }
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
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Add New Chapter", style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(
                        value = newChapterTitle,
                        onValueChange = { newChapterTitle = it },
                        label = { Text("Chapter Title") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("new_chapter_title_input"),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Publish immediately", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = newChapterPublished,
                            onCheckedChange = { newChapterPublished = it },
                        )
                    }
                    Button(
                        onClick = {
                            viewModel.addChapter(
                                courseId = course.id,
                                title = newChapterTitle,
                                orderIndex = chapters.size.toLong(),
                                status = if (newChapterPublished) "published" else "draft",
                            )
                        },
                        enabled = !busy && newChapterTitle.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_chapter_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Chapter")
                    }
                }
            }
        }

        if (chapters.isEmpty()) {
            item {
                Text(
                    text = "No chapters yet. Create Chapter 1 above, then add Video, PDF, Image, or Link URLs inside it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            itemsIndexed(chapters, key = { _, ch -> ch.id }) { index, chapter ->
                val itemsInChapter = (lessonsByChapter[chapter.id] ?: emptyList()).sortedBy { it.orderIndex }
                val isPublished = chapter.status != "draft"

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(chapter.title, style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    EdBadge(
                                        text = if (isPublished) "PUBLISHED" else "DRAFT",
                                        containerColor = if (isPublished) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        },
                                        contentColor = if (isPublished) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                    EdBadge("${itemsInChapter.size} items")
                                }
                            }
                            IconButton(
                                onClick = {
                                    val ids = chapters.map { it.id }.toMutableList()
                                    if (index > 0) {
                                        val tmp = ids[index - 1]
                                        ids[index - 1] = ids[index]
                                        ids[index] = tmp
                                        viewModel.reorderChapters(ids)
                                    }
                                },
                                enabled = !busy && index > 0,
                            ) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move chapter up")
                            }
                            IconButton(
                                onClick = {
                                    val ids = chapters.map { it.id }.toMutableList()
                                    if (index < ids.lastIndex) {
                                        val tmp = ids[index + 1]
                                        ids[index + 1] = ids[index]
                                        ids[index] = tmp
                                        viewModel.reorderChapters(ids)
                                    }
                                },
                                enabled = !busy && index < chapters.lastIndex,
                            ) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move chapter down")
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = {
                                    viewModel.updateChapter(
                                        chapterId = chapter.id,
                                        title = chapter.title,
                                        orderIndex = chapter.orderIndex,
                                        status = if (isPublished) "draft" else "published",
                                    )
                                },
                                enabled = !busy,
                            ) {
                                Icon(
                                    imageVector = if (isPublished) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                    contentDescription = if (isPublished) "Unpublish chapter" else "Publish chapter",
                                )
                            }
                            IconButton(
                                onClick = { editingChapter = chapter },
                                enabled = !busy,
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit chapter")
                            }
                            IconButton(
                                onClick = { deletingChapter = chapter },
                                enabled = !busy,
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete chapter",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            OutlinedButton(
                                onClick = {
                                    editingLesson = null
                                    contentDialogChapter = chapter
                                },
                                enabled = !busy,
                                modifier = Modifier.testTag("add_content_btn_${chapter.id}"),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add Content")
                            }
                        }

                        if (itemsInChapter.isNotEmpty()) {
                            HorizontalDivider()
                            itemsInChapter.forEachIndexed { itemIdx, item ->
                                val resolvedUrl = secretUrls[item.id]?.takeIf { it.isNotBlank() } ?: item.contentUrl
                                val legacyUnprotected = !item.previewFree && item.contentUrl.isNotBlank()
                                AdminContentItemRow(
                                    item = item,
                                    displayUrl = resolvedUrl,
                                    legacyUnprotected = legacyUnprotected,
                                    busy = busy,
                                    canMoveUp = itemIdx > 0,
                                    canMoveDown = itemIdx < itemsInChapter.lastIndex,
                                    onMoveUp = {
                                        val ids = itemsInChapter.map { it.id }.toMutableList()
                                        val tmp = ids[itemIdx - 1]
                                        ids[itemIdx - 1] = ids[itemIdx]
                                        ids[itemIdx] = tmp
                                        viewModel.reorderLessons(ids)
                                    },
                                    onMoveDown = {
                                        val ids = itemsInChapter.map { it.id }.toMutableList()
                                        val tmp = ids[itemIdx + 1]
                                        ids[itemIdx + 1] = ids[itemIdx]
                                        ids[itemIdx] = tmp
                                        viewModel.reorderLessons(ids)
                                    },
                                    onToggleAccess = {
                                        viewModel.updateLesson(
                                            item.copy(
                                                previewFree = !item.previewFree,
                                                contentUrl = resolvedUrl,
                                            )
                                        )
                                    },
                                    onTogglePublish = {
                                        viewModel.updateLesson(
                                            item.copy(
                                                status = if (item.status == "draft") "published" else "draft",
                                                contentUrl = resolvedUrl,
                                            )
                                        )
                                    },
                                    onOpen = {
                                        if (resolvedUrl.isNotBlank()) {
                                            UrlUtils.openExternalUrl(context, resolvedUrl)
                                                .onFailure { linkError = it.message }
                                        } else {
                                            linkError = "No URL is set for \"${item.title}\"."
                                        }
                                    },
                                    onEdit = {
                                        editingLesson = item
                                        contentDialogChapter = chapter
                                    },
                                    onDelete = { deletingLesson = item },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (orphanLessons.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Existing Unassigned Items", style = MaterialTheme.typography.titleMedium)
                        orphanLessons.forEachIndexed { idx, item ->
                            val resolvedUrl = secretUrls[item.id]?.takeIf { it.isNotBlank() } ?: item.contentUrl
                            val legacyUnprotected = !item.previewFree && item.contentUrl.isNotBlank()
                            AdminContentItemRow(
                                item = item,
                                displayUrl = resolvedUrl,
                                legacyUnprotected = legacyUnprotected,
                                busy = busy,
                                canMoveUp = idx > 0,
                                canMoveDown = idx < orphanLessons.lastIndex,
                                onMoveUp = {
                                    val ids = orphanLessons.map { it.id }.toMutableList()
                                    val tmp = ids[idx - 1]
                                    ids[idx - 1] = ids[idx]
                                    ids[idx] = tmp
                                    viewModel.reorderLessons(ids)
                                },
                                onMoveDown = {
                                    val ids = orphanLessons.map { it.id }.toMutableList()
                                    val tmp = ids[idx + 1]
                                    ids[idx + 1] = ids[idx]
                                    ids[idx] = tmp
                                    viewModel.reorderLessons(ids)
                                },
                                onToggleAccess = {
                                    viewModel.updateLesson(
                                        item.copy(
                                            previewFree = !item.previewFree,
                                            contentUrl = resolvedUrl,
                                        )
                                    )
                                },
                                onTogglePublish = {
                                    viewModel.updateLesson(
                                        item.copy(
                                            status = if (item.status == "draft") "published" else "draft",
                                            contentUrl = resolvedUrl,
                                        )
                                    )
                                },
                                onOpen = {
                                    if (resolvedUrl.isNotBlank()) {
                                        UrlUtils.openExternalUrl(context, resolvedUrl)
                                            .onFailure { linkError = it.message }
                                    } else {
                                        linkError = "No URL is set for \"${item.title}\"."
                                    }
                                },
                                onEdit = {
                                    editingLesson = item
                                    contentDialogChapter = CourseChapter(id = item.chapterId, courseId = course.id, title = "Unassigned")
                                },
                                onDelete = { deletingLesson = item },
                            )
                        }
                    }
                }
            }
        }
    }

    editingChapter?.let { chapter ->
        var editedTitle by remember(chapter.id) { mutableStateOf(chapter.title) }
        var editedPublished by remember(chapter.id) { mutableStateOf(chapter.status != "draft") }
        AlertDialog(
            onDismissRequest = { editingChapter = null },
            title = { Text("Edit Chapter") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editedTitle,
                        onValueChange = { editedTitle = it },
                        label = { Text("Chapter Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Published")
                        Switch(checked = editedPublished, onCheckedChange = { editedPublished = it })
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { editingChapter = null }) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateChapter(
                            chapterId = chapter.id,
                            title = editedTitle,
                            orderIndex = chapter.orderIndex,
                            status = if (editedPublished) "published" else "draft",
                        )
                        editingChapter = null
                    },
                    enabled = !busy && editedTitle.isNotBlank(),
                ) { Text("Save") }
            },
        )
    }

    deletingChapter?.let { chapter ->
        AlertDialog(
            onDismissRequest = { deletingChapter = null },
            title = { Text("Delete Chapter?") },
            text = {
                Text("This will permanently remove \"${chapter.title}\" and all content items inside it.")
            },
            dismissButton = {
                TextButton(onClick = { deletingChapter = null }) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteChapter(course.id, chapter.id)
                        deletingChapter = null
                    },
                    enabled = !busy,
                ) { Text("Delete") }
            },
        )
    }

    deletingLesson?.let { lesson ->
        AlertDialog(
            onDismissRequest = { deletingLesson = null },
            title = { Text("Delete Content Item?") },
            text = {
                Text("Remove \"${lesson.title}\" from this chapter?")
            },
            dismissButton = {
                TextButton(onClick = { deletingLesson = null }) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteLesson(lesson.id)
                        deletingLesson = null
                    },
                    enabled = !busy,
                ) { Text("Delete") }
            },
        )
    }

    contentDialogChapter?.let { chapter ->
        val existing = editingLesson
        val existingResolvedUrl = existing?.let {
            secretUrls[it.id]?.takeIf { url -> url.isNotBlank() } ?: it.contentUrl
        }.orEmpty()
        val chapterLessons = lessonsByChapter[chapter.id] ?: emptyList()
        CourseContentEditorDialog(
            chapterTitle = chapter.title,
            existing = existing,
            existingUrl = existingResolvedUrl,
            busy = busy,
            onDismiss = {
                contentDialogChapter = null
                editingLesson = null
            },
            onSave = { title, type, url, desc, published, previewFree ->
                if (existing == null) {
                    viewModel.addLesson(
                        CourseLesson(
                            courseId = course.id,
                            chapterId = chapter.id,
                            title = title,
                            lessonType = type,
                            contentUrl = url,
                            bodyText = desc,
                            orderIndex = chapterLessons.size.toLong(),
                            previewFree = previewFree,
                            status = if (published) "published" else "draft",
                        ),
                        onDone = {
                            contentDialogChapter = null
                            editingLesson = null
                        },
                    )
                } else {
                    viewModel.updateLesson(
                        existing.copy(
                            title = title,
                            lessonType = type,
                            contentUrl = url,
                            bodyText = desc,
                            previewFree = previewFree,
                            status = if (published) "published" else "draft",
                        ),
                        onDone = {
                            contentDialogChapter = null
                            editingLesson = null
                        },
                    )
                }
            },
        )
    }
}

@Composable
private fun AdminContentItemRow(
    item: CourseLesson,
    displayUrl: String,
    legacyUnprotected: Boolean,
    busy: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onToggleAccess: () -> Unit,
    onTogglePublish: () -> Unit,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val isPublished = item.status != "draft"
    val platform = remember(displayUrl) {
        if (displayUrl.isNotBlank()) UrlUtils.detectPlatformLabel(displayUrl) else ""
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = contentTypeIcon(item.lessonType),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.title, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = buildString {
                            append(CourseContentTypes.label(item.lessonType))
                            if (platform.isNotBlank()) append(" · $platform")
                            if (!isPublished) append(" · Draft")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    EdBadge(
                        text = if (item.previewFree) "FREE PREVIEW" else "PAID",
                        containerColor = if (item.previewFree) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        contentColor = if (item.previewFree) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                    )
                }
                IconButton(onClick = onOpen, enabled = !busy) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open link")
                }
            }
            if (legacyUnprotected) {
                Text(
                    text = "Legacy URL: tap Edit & Save or toggle lock to move into protected storage.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (item.bodyText.isNotBlank()) {
                Text(
                    text = item.bodyText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (displayUrl.isNotBlank()) {
                Text(
                    text = displayUrl,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onMoveUp, enabled = !busy && canMoveUp) {
                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onMoveDown, enabled = !busy && canMoveDown) {
                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onToggleAccess, enabled = !busy) {
                    Icon(
                        imageVector = if (item.previewFree) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                        contentDescription = if (item.previewFree) "Switch to Paid" else "Switch to Free Preview",
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(onClick = onTogglePublish, enabled = !busy) {
                    Icon(
                        imageVector = if (isPublished) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                        contentDescription = if (isPublished) "Unpublish" else "Publish",
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(onClick = onEdit, enabled = !busy) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit content", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete, enabled = !busy) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete content",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CourseContentEditorDialog(
    chapterTitle: String,
    existing: CourseLesson?,
    existingUrl: String,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (title: String, type: String, url: String, description: String, published: Boolean, previewFree: Boolean) -> Unit,
) {
    var contentType by remember(existing?.id) {
        mutableStateOf(existing?.lessonType ?: CourseContentTypes.VIDEO)
    }
    var title by remember(existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
    var url by remember(existing?.id, existingUrl) { mutableStateOf(existingUrl) }
    var description by remember(existing?.id) { mutableStateOf(existing?.bodyText.orEmpty()) }
    var published by remember(existing?.id) { mutableStateOf(existing?.status != "draft") }
    // Default new items to Paid (false) so paid content is never accidentally exposed.
    var previewFree by remember(existing?.id) { mutableStateOf(existing?.previewFree ?: false) }
    var urlError by remember { mutableStateOf<String?>(null) }

    val legacyNonUrl = existing != null && existing.lessonType in setOf("note", "quiz") && existingUrl.isBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (existing == null) "Add Content · $chapterTitle" else "Edit Content · $chapterTitle"
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Content Type", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CourseContentTypes.selectable) { (key, label) ->
                        FilterChip(
                            selected = contentType == key,
                            onClick = { contentType = key },
                            label = { Text(label) },
                        )
                    }
                }
                Text("Content Access Type", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = previewFree,
                            onClick = { previewFree = true },
                            label = { Text("Free Preview") },
                        )
                    }
                    item {
                        FilterChip(
                            selected = !previewFree,
                            onClick = { previewFree = false },
                            label = { Text("Paid – Enrolled Only") },
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Content Title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("content_title_input"),
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        if (urlError != null) urlError = null
                    },
                    label = { Text("Content URL (YouTube, Drive, Facebook, Telegram, etc.)") },
                    placeholder = { Text("https://...") },
                    isError = urlError != null,
                    supportingText = urlError?.let { err -> { Text(err) } },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("content_url_input"),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (Optional)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (published) "Status: Published" else "Status: Draft")
                    Switch(checked = published, onCheckedChange = { published = it })
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        confirmButton = {
            Button(
                onClick = {
                    val err = UrlUtils.validateExternalUrl(url, required = !legacyNonUrl)
                    if (err != null) {
                        urlError = err
                        return@Button
                    }
                    onSave(title, contentType, url, description, published, previewFree)
                },
                enabled = !busy && title.isNotBlank() && (legacyNonUrl || url.isNotBlank()),
                modifier = Modifier.testTag("save_content_button"),
            ) {
                Text(
                    when {
                        existing != null -> "Save Changes"
                        published -> "Publish"
                        else -> "Add Content"
                    }
                )
            }
        },
    )
}

private fun contentTypeIcon(type: String) = when (type) {
    CourseContentTypes.VIDEO -> Icons.Rounded.PlayCircle
    CourseContentTypes.PDF -> Icons.Rounded.PictureAsPdf
    CourseContentTypes.IMAGE -> Icons.Rounded.Image
    "quiz" -> Icons.Rounded.Quiz
    "note" -> Icons.Rounded.TextSnippet
    else -> Icons.Rounded.Link
}
