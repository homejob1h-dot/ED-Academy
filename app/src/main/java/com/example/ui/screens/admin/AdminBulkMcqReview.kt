package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Publish
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BulkMcqDraft
import com.example.data.BulkPublishResult
import com.example.data.BulkPublishTarget
import com.example.data.McqSubject
import com.example.data.QuizItem
import com.example.ui.components.EdBadge

@Composable
fun AdminBulkMcqReviewSection(
    drafts: List<BulkMcqDraft>,
    subjects: List<McqSubject>,
    quizzes: List<QuizItem>,
    publishing: Boolean,
    lastPublishResult: BulkPublishResult?,
    onDismissPublishResult: () -> Unit,
    onTargetQuizChanged: (QuizItem?) -> Unit,
    onAddManualDraft: (BulkMcqDraft) -> Unit,
    onUpdateDraft: (BulkMcqDraft) -> Unit,
    onDeleteDraft: (String) -> Unit,
    onToggleSelected: (String) -> Unit,
    onSetAllSelected: (Boolean) -> Unit,
    onClearAllDrafts: () -> Unit,
    onPublish: (target: BulkPublishTarget, selectedOnly: Boolean, skipDuplicates: Boolean) -> Unit,
) {
    var selectedSubjectId by remember { mutableStateOf("") }
    var selectedQuizId by remember { mutableStateOf("") }
    var topicText by remember { mutableStateOf("") }
    var classText by remember { mutableStateOf("") }
    var difficultyText by remember { mutableStateOf("") }
    var skipDuplicates by remember { mutableStateOf(true) }
    var filterMode by remember { mutableStateOf("all") } // all, review, duplicates, selected
    var editingDraft by remember { mutableStateOf<BulkMcqDraft?>(null) }
    var showAddMissingDialog by remember { mutableStateOf(false) }

    val availableQuizzes = remember(quizzes, selectedSubjectId) {
        if (selectedSubjectId.isBlank()) quizzes else quizzes.filter { it.subjectId == selectedSubjectId }
    }
    val selectedQuiz = remember(availableQuizzes, selectedQuizId, quizzes) {
        availableQuizzes.firstOrNull { it.id == selectedQuizId }
            ?: quizzes.firstOrNull { it.id == selectedQuizId }
    }

    LaunchedEffect(selectedQuiz?.id) {
        onTargetQuizChanged(selectedQuiz)
    }

    val totalCount = drafts.size
    val reviewRequiredCount = remember(drafts) { drafts.count { !it.isValidForPublish } }
    val duplicateCount = remember(drafts) { drafts.count { it.isDuplicate } }
    val readyAllCount = remember(drafts, skipDuplicates) {
        drafts.count { !it.published && it.isValidForPublish && (!skipDuplicates || !it.isDuplicateInChapter) }
    }
    val selectedCount = remember(drafts) { drafts.count { !it.published && it.selected } }
    val readySelectedCount = remember(drafts, skipDuplicates) {
        drafts.count { !it.published && it.selected && it.isValidForPublish && (!skipDuplicates || !it.isDuplicateInChapter) }
    }

    val filteredDrafts = remember(drafts, filterMode) {
        when (filterMode) {
            "review" -> drafts.filter { !it.isValidForPublish || it.sourceNote.isNotBlank() || it.publishError.isNotBlank() }
            "duplicates" -> drafts.filter { it.isDuplicate }
            "selected" -> drafts.filter { it.selected }
            else -> drafts
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Last publish result banner
        lastPublishResult?.let { res ->
            val hasFailures = res.failedCount > 0
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (hasFailures) Color(0xFFFFF4E0) else Color(0xFFE8F5EC),
                border = BorderStroke(1.dp, if (hasFailures) Color(0xFFD99A2B) else Color(0xFF21834B)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        if (hasFailures) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = if (hasFailures) Color(0xFF8A5400) else Color(0xFF1F7A46),
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (hasFailures) "Partial Publish Summary" else "Publish Complete",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (hasFailures) Color(0xFF8A5400) else Color(0xFF1F7A46),
                        )
                        Text(res.summaryMessage, style = MaterialTheme.typography.bodySmall)
                        if (hasFailures) {
                            Text(
                                "Saved questions were removed from the draft queue. Failed items remain below so you can retry without losing work.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    TextButton(onClick = onDismissPublishResult) { Text("OK") }
                }
            }
        }

        // Review Summary Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Review & Publish Queue", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Check every question before saving to Firestore.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    EdBadge("$totalCount detected")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatMiniChip("Ready", "$readyAllCount", Color(0xFFE8F5EC), Color(0xFF1F7A46), Modifier.weight(1f))
                    StatMiniChip("Review", "$reviewRequiredCount", Color(0xFFFFF4E0), Color(0xFF8A5400), Modifier.weight(1f))
                    StatMiniChip("Dupes", "$duplicateCount", Color(0xFFFDECEC), Color(0xFFB3261E), Modifier.weight(1f))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { showAddMissingDialog = true },
                        modifier = Modifier.weight(1f).testTag("bulk_add_missing_btn"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Missing")
                    }
                    TextButton(
                        onClick = onClearAllDrafts,
                        enabled = !publishing && drafts.isNotEmpty(),
                    ) {
                        Text("Clear Queue", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        // Destination Chapter & Metadata Selector
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Publishing Destination", style = MaterialTheme.typography.titleSmall)

                if (subjects.isNotEmpty()) {
                    Text("Subject Filter", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = selectedSubjectId.isBlank(),
                                onClick = { selectedSubjectId = "" },
                                label = { Text("All Subjects") },
                            )
                        }
                        items(subjects, key = { "bsubj_${it.id}" }) { subj ->
                            FilterChip(
                                selected = selectedSubjectId == subj.id,
                                onClick = {
                                    selectedSubjectId = subj.id
                                    if (selectedQuiz?.subjectId != subj.id) selectedQuizId = ""
                                },
                                label = { Text(subj.name) },
                            )
                        }
                    }
                }

                Text("Target Chapter (Existing QuizItem)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (availableQuizzes.isEmpty()) {
                    Text(
                        "No MCQ chapters found for this subject. Create a chapter first in Chapters & Questions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(availableQuizzes, key = { "bquiz_${it.id}" }) { q ->
                            val accessTag = if (q.accessType == "paid") " [PAID]" else " [FREE]"
                            FilterChip(
                                selected = selectedQuizId == q.id,
                                onClick = { selectedQuizId = q.id },
                                label = { Text("${q.title}$accessTag") },
                                modifier = Modifier.testTag("bulk_target_quiz_${q.id}"),
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = topicText,
                        onValueChange = { topicText = it },
                        label = { Text("Topic (Optional)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = classText,
                        onValueChange = { classText = it },
                        label = { Text("Class (Optional)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }

                Text("Difficulty (Optional)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("", "Easy", "Medium", "Hard")) { level ->
                        FilterChip(
                            selected = difficultyText == level,
                            onClick = { difficultyText = level },
                            label = { Text(level.ifBlank { "Unspecified" }) },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Skip duplicate questions", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Prevents inserting questions already present in the target chapter.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = skipDuplicates, onCheckedChange = { skipDuplicates = it })
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            val quiz = selectedQuiz ?: return@Button
                            onPublish(
                                BulkPublishTarget(quiz, topicText, classText, difficultyText),
                                false,
                                skipDuplicates,
                            )
                        },
                        enabled = !publishing && selectedQuiz != null && readyAllCount > 0,
                        modifier = Modifier.weight(1f).testTag("bulk_publish_all_btn"),
                    ) {
                        if (publishing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            Icon(Icons.Rounded.Publish, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(4.dp))
                        Text("Publish All ($readyAllCount)")
                    }
                    OutlinedButton(
                        onClick = {
                            val quiz = selectedQuiz ?: return@OutlinedButton
                            onPublish(
                                BulkPublishTarget(quiz, topicText, classText, difficultyText),
                                true,
                                skipDuplicates,
                            )
                        },
                        enabled = !publishing && selectedQuiz != null && readySelectedCount > 0,
                        modifier = Modifier.weight(1f).testTag("bulk_publish_selected_btn"),
                    ) {
                        Text("Selected ($readySelectedCount)")
                    }
                }
                if (selectedQuiz == null && drafts.isNotEmpty()) {
                    Text(
                        "Select a Target Chapter above to enable publishing.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (reviewRequiredCount > 0) {
                    Text(
                        "$reviewRequiredCount question${if (reviewRequiredCount == 1) "" else "s"} marked \"Review Required\" will NOT be auto-published until fixed.",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF8A5400),
                    )
                }
            }
        }

        // Filter & Selection Row
        if (drafts.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                item {
                    FilterChip(selected = filterMode == "all", onClick = { filterMode = "all" }, label = { Text("All ($totalCount)") })
                }
                item {
                    FilterChip(selected = filterMode == "review", onClick = { filterMode = "review" }, label = { Text("Review Required ($reviewRequiredCount)") })
                }
                item {
                    FilterChip(selected = filterMode == "duplicates", onClick = { filterMode = "duplicates" }, label = { Text("Duplicates ($duplicateCount)") })
                }
                item {
                    FilterChip(selected = filterMode == "selected", onClick = { filterMode = "selected" }, label = { Text("Selected ($selectedCount)") })
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Showing ${filteredDrafts.size} of $totalCount",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row {
                    TextButton(onClick = { onSetAllSelected(true) }) { Text("Select All") }
                    TextButton(onClick = { onSetAllSelected(false) }) { Text("None") }
                }
            }

            filteredDrafts.forEachIndexed { idx, draft ->
                BulkMcqDraftCard(
                    displayIndex = idx + 1,
                    draft = draft,
                    onToggleSelected = { onToggleSelected(draft.id) },
                    onQuickSelectAnswer = { newIdx -> onUpdateDraft(draft.copy(correctIndex = newIdx)) },
                    onEdit = { editingDraft = draft },
                    onDelete = { onDeleteDraft(draft.id) },
                )
            }
        }
    }

    editingDraft?.let { target ->
        BulkMcqEditDialog(
            initial = target,
            title = "Edit MCQ #${target.questionNumber.ifBlank { "?" }}",
            onDismiss = { editingDraft = null },
            onSave = { updated ->
                onUpdateDraft(updated)
                editingDraft = null
            },
        )
    }

    if (showAddMissingDialog) {
        BulkMcqEditDialog(
            initial = BulkMcqDraft(
                questionNumber = (drafts.size + 1).toString(),
                sourceLabel = "Manual Addition",
            ),
            title = "Add Missing Question",
            onDismiss = { showAddMissingDialog = false },
            onSave = { created ->
                onAddManualDraft(created)
                showAddMissingDialog = false
            },
        )
    }
}

@Composable
private fun StatMiniChip(
    label: String,
    value: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = fg)
            Text(label, style = MaterialTheme.typography.labelSmall, color = fg)
        }
    }
}

@Composable
private fun BulkMcqDraftCard(
    displayIndex: Int,
    draft: BulkMcqDraft,
    onToggleSelected: () -> Unit,
    onQuickSelectAnswer: (Int?) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val isReady = draft.isValidForPublish && !draft.isDuplicate
    val borderColor = when {
        draft.publishError.isNotBlank() -> MaterialTheme.colorScheme.error
        !draft.isValidForPublish -> Color(0xFFD99A2B)
        draft.isDuplicate -> Color(0xFFB3261E)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth().testTag("bulk_draft_card_$displayIndex"),
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = draft.selected,
                    onCheckedChange = { onToggleSelected() },
                )
                Column(Modifier.weight(1f)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Q${draft.questionNumber.ifBlank { displayIndex.toString() }}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        EdBadge(
                            text = when {
                                draft.publishError.isNotBlank() -> "Failed"
                                !draft.isValidForPublish -> "Review Required"
                                draft.isDuplicate -> "Duplicate"
                                else -> "Ready"
                            },
                            containerColor = when {
                                draft.publishError.isNotBlank() || draft.isDuplicate -> Color(0xFFFDECEC)
                                !draft.isValidForPublish -> Color(0xFFFFF4E0)
                                else -> Color(0xFFE8F5EC)
                            },
                            contentColor = when {
                                draft.publishError.isNotBlank() || draft.isDuplicate -> Color(0xFFB3261E)
                                !draft.isValidForPublish -> Color(0xFF8A5400)
                                else -> Color(0xFF1F7A46)
                            },
                        )
                    }
                    if (draft.sourceLabel.isNotBlank()) {
                        Text(
                            draft.sourceLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit question")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete question", tint = MaterialTheme.colorScheme.error)
                }
            }

            if (draft.reviewReasons.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (draft.publishError.isNotBlank()) Color(0xFFFDECEC) else Color(0xFFFFF8E8),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (draft.publishError.isNotBlank()) Icons.Rounded.ErrorOutline else Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = if (draft.publishError.isNotBlank()) Color(0xFFB3261E) else Color(0xFF8A5400),
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            draft.reviewReasons.joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (draft.publishError.isNotBlank()) Color(0xFFB3261E) else Color(0xFF8A5400),
                        )
                    }
                }
            }

            Text(
                draft.questionText.ifBlank { "(Empty question text — tap Edit)" },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )

            val labels = listOf("A", "B", "C", "D")
            val vals = listOf(draft.optionA, draft.optionB, draft.optionC, draft.optionD)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                vals.forEachIndexed { i, txt ->
                    val isCorrect = draft.correctIndex == i
                    Text(
                        "${labels[i]}) ${txt.ifBlank { "— missing —" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = when {
                            isCorrect -> Color(0xFF1F7A46)
                            txt.isBlank() -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        fontWeight = if (isCorrect) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                item {
                    Text(
                        "Ans:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(listOf(0, 1, 2, 3)) { idx ->
                    FilterChip(
                        selected = draft.correctIndex == idx,
                        onClick = { onQuickSelectAnswer(idx) },
                        label = { Text(labels[idx]) },
                    )
                }
                item {
                    FilterChip(
                        selected = draft.correctIndex == null,
                        onClick = { onQuickSelectAnswer(null) },
                        label = { Text("Unset") },
                    )
                }
            }

            if (draft.explanation.isNotBlank()) {
                Text(
                    "Explanation: ${draft.explanation}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (isReady) {
                // Keep subtle spacing clean
            }
        }
    }
}

@Composable
private fun BulkMcqEditDialog(
    initial: BulkMcqDraft,
    title: String,
    onDismiss: () -> Unit,
    onSave: (BulkMcqDraft) -> Unit,
) {
    var qText by remember(initial.id) { mutableStateOf(initial.questionText) }
    var optA by remember(initial.id) { mutableStateOf(initial.optionA) }
    var optB by remember(initial.id) { mutableStateOf(initial.optionB) }
    var optC by remember(initial.id) { mutableStateOf(initial.optionC) }
    var optD by remember(initial.id) { mutableStateOf(initial.optionD) }
    var correctIdx by remember(initial.id) { mutableStateOf(initial.correctIndex) }
    var explanation by remember(initial.id) { mutableStateOf(initial.explanation) }
    var marks by remember(initial.id) { mutableStateOf(initial.marks.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(qText, { qText = it }, label = { Text("Question") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(optA, { optA = it }, label = { Text("Option A") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(optB, { optB = it }, label = { Text("Option B") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(optC, { optC = it }, label = { Text("Option C") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(optD, { optD = it }, label = { Text("Option D") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Correct Answer", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(0, 1, 2, 3)) { idx ->
                        val lbl = listOf("A", "B", "C", "D")[idx]
                        FilterChip(
                            selected = correctIdx == idx,
                            onClick = { correctIdx = idx },
                            label = { Text("Ans $lbl") },
                        )
                    }
                    item {
                        FilterChip(
                            selected = correctIdx == null,
                            onClick = { correctIdx = null },
                            label = { Text("Review Req.") },
                        )
                    }
                }
                OutlinedTextField(marks, { marks = it }, label = { Text("Marks") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(explanation, { explanation = it }, label = { Text("Explanation (Optional)") }, modifier = Modifier.fillMaxWidth())
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            questionText = qText.trim(),
                            optionA = optA.trim(),
                            optionB = optB.trim(),
                            optionC = optC.trim(),
                            optionD = optD.trim(),
                            correctIndex = correctIdx,
                            explanation = explanation.trim(),
                            marks = (marks.toLongOrNull() ?: 1L).coerceIn(1L, 100L),
                            sourceNote = "",
                        ),
                    )
                },
            ) {
                Text("Save Draft")
            }
        },
    )
}
