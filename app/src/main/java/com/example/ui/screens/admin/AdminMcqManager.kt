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
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.foundation.clickable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.BulkMcqSource
import com.example.data.Course
import com.example.data.McqDepartment
import com.example.data.McqSection
import com.example.data.McqSubject
import com.example.data.QuizItem
import com.example.data.QuizQuestion
import com.example.ui.components.EdBadge
import com.example.viewmodel.AdminViewModel

@Composable
fun AdminMcqManager(
    viewModel: AdminViewModel,
    sections: List<McqSection>,
    departments: List<McqDepartment>,
    subjects: List<McqSubject>,
    quizzes: List<QuizItem>,
    courses: List<Course>,
    busy: Boolean,
) {
    val paidCourses = remember(courses) { courses.filter { !it.freeCourse } }
    val bulkState by viewModel.bulkMcq.state.collectAsStateWithLifecycle()
    var subTab by remember { mutableStateOf("chapters") } // "sections", "departments", "subjects", "chapters"

    // Section form
    var secName by remember { mutableStateOf("") }
    var secDesc by remember { mutableStateOf("") }
    var editingSec by remember { mutableStateOf<McqSection?>(null) }
    var deletingSec by remember { mutableStateOf<McqSection?>(null) }

    // Department form
    var selectedDeptSecId by remember { mutableStateOf<String?>(null) }
    var deptName by remember { mutableStateOf("") }
    var deptDesc by remember { mutableStateOf("") }
    var editingDept by remember { mutableStateOf<McqDepartment?>(null) }
    var deletingDept by remember { mutableStateOf<McqDepartment?>(null) }
    var assigningDept by remember { mutableStateOf<McqDepartment?>(null) }

    // Subject form
    var selectedSecId by remember { mutableStateOf<String?>(null) }
    var subName by remember { mutableStateOf("") }
    var subDesc by remember { mutableStateOf("") }
    var subDepartmentIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var allAccess by remember { mutableStateOf("free") }
    var allCourseIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var editingSub by remember { mutableStateOf<McqSubject?>(null) }
    var deletingSub by remember { mutableStateOf<McqSubject?>(null) }

    // Chapter (QuizItem) form
    var chTitle by remember { mutableStateOf("") }
    var chSubjectLegacy by remember { mutableStateOf("") }
    var chSecId by remember { mutableStateOf("") }
    var chSubId by remember { mutableStateOf("") }
    var chMarks by remember { mutableStateOf("10") }
    var chTime by remember { mutableStateOf("10") }
    var chPass by remember { mutableStateOf("4") }
    var chAccess by remember { mutableStateOf("free") }
    var chCourseIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var editingQuiz by remember { mutableStateOf<QuizItem?>(null) }
    var deletingQuiz by remember { mutableStateOf<QuizItem?>(null) }
    var manageQuestionsQuiz by remember { mutableStateOf<QuizItem?>(null) }

    val activeSection = remember(sections, selectedSecId) {
        sections.firstOrNull { it.id == selectedSecId } ?: sections.firstOrNull()
    }
    val activeDeptSection = remember(sections, selectedDeptSecId) {
        sections.firstOrNull { it.id == selectedDeptSecId } ?: sections.firstOrNull()
    }
    val subjectsForForm = remember(subjects, chSecId) {
        subjects.filter { it.sectionId == chSecId }.sortedBy { it.orderIndex }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = subTab == "chapters" && bulkState.activeSource == null,
                        onClick = {
                            viewModel.bulkMcq.closeSource()
                            subTab = "chapters"
                        },
                        label = { Text("Chapters & Questions (${quizzes.size})") },
                        modifier = Modifier.testTag("admin_mcq_subtab_chapters"),
                    )
                }
                item {
                    FilterChip(
                        selected = subTab == "subjects" && bulkState.activeSource == null,
                        onClick = {
                            viewModel.bulkMcq.closeSource()
                            subTab = "subjects"
                        },
                        label = { Text("Subjects (${subjects.size})") },
                        modifier = Modifier.testTag("admin_mcq_subtab_subjects"),
                    )
                }
                item {
                    FilterChip(
                        selected = subTab == "departments" && bulkState.activeSource == null,
                        onClick = {
                            viewModel.bulkMcq.closeSource()
                            subTab = "departments"
                        },
                        label = { Text("Departments (${departments.size})") },
                        modifier = Modifier.testTag("admin_mcq_subtab_departments"),
                    )
                }
                item {
                    FilterChip(
                        selected = subTab == "sections" && bulkState.activeSource == null,
                        onClick = {
                            viewModel.bulkMcq.closeSource()
                            subTab = "sections"
                        },
                        label = { Text("Sections (${sections.size})") },
                        modifier = Modifier.testTag("admin_mcq_subtab_sections"),
                    )
                }
            }
        }

        if (bulkState.activeSource != null) {
            item {
                AdminBulkMcqPanel(
                    controller = viewModel.bulkMcq,
                    subjects = subjects,
                    quizzes = quizzes,
                    onBack = { viewModel.bulkMcq.closeSource() },
                )
            }
        } else {

        if (subTab == "chapters") {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("MCQ Creation Methods", style = MaterialTheme.typography.titleMedium)
                            if (bulkState.drafts.isNotEmpty()) {
                                EdBadge("${bulkState.drafts.size} in review")
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = true,
                                    onClick = {
                                        quizzes.firstOrNull()?.let { manageQuestionsQuiz = it }
                                    },
                                    leadingIcon = { Icon(Icons.Rounded.Edit, null, Modifier.size(16.dp)) },
                                    label = { Text("1. Create Single MCQ") },
                                    modifier = Modifier.testTag("mcq_method_single"),
                                )
                            }
                            item {
                                FilterChip(
                                    selected = false,
                                    onClick = { viewModel.bulkMcq.openSource(BulkMcqSource.IMAGES) },
                                    leadingIcon = { Icon(Icons.Rounded.Image, null, Modifier.size(16.dp)) },
                                    label = { Text("2. Upload Images") },
                                    modifier = Modifier.testTag("mcq_method_images"),
                                )
                            }
                            item {
                                FilterChip(
                                    selected = false,
                                    onClick = { viewModel.bulkMcq.openSource(BulkMcqSource.PDF) },
                                    leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, null, Modifier.size(16.dp)) },
                                    label = { Text("3. Upload PDF") },
                                    modifier = Modifier.testTag("mcq_method_pdf"),
                                )
                            }
                            item {
                                FilterChip(
                                    selected = false,
                                    onClick = { viewModel.bulkMcq.openSource(BulkMcqSource.EXCEL) },
                                    leadingIcon = { Icon(Icons.Rounded.TableChart, null, Modifier.size(16.dp)) },
                                    label = { Text("4. Upload Excel") },
                                    modifier = Modifier.testTag("mcq_method_excel"),
                                )
                            }
                            item {
                                FilterChip(
                                    selected = false,
                                    onClick = { viewModel.bulkMcq.openSource(BulkMcqSource.PASTE) },
                                    leadingIcon = { Icon(Icons.Rounded.ContentPaste, null, Modifier.size(16.dp)) },
                                    label = { Text("5. Paste Multiple Questions") },
                                    modifier = Modifier.testTag("mcq_method_paste"),
                                )
                            }
                        }
                    }
                }
            }
        }

        if (subTab == "sections") {
            item {
                Text("MCQ Sections", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(secName, { secName = it }, label = { Text("Section Name") }, placeholder = { Text("e.g., SSC, HSC, Admission, Job") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(secDesc, { secDesc = it }, label = { Text("Description (Optional)") }, modifier = Modifier.fillMaxWidth())
                        Button(
                            onClick = {
                                viewModel.saveMcqSection(
                                    McqSection(
                                        name = secName.trim(),
                                        description = secDesc.trim(),
                                        orderIndex = sections.size.toLong(),
                                        active = true,
                                        status = "published",
                                    ),
                                    onSuccess = { secName = ""; secDesc = "" },
                                )
                            },
                            enabled = !busy && secName.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Add MCQ Section") }
                    }
                }
            }
            items(sections, key = { it.id }) { s ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(s.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${if (s.status == "draft") "Draft" else "Published"} · ${if (s.active) "Enabled" else "Disabled"} · #${s.orderIndex}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { viewModel.saveMcqSection(s.copy(orderIndex = (s.orderIndex - 1L).coerceAtLeast(0L))) }) {
                            Icon(Icons.Rounded.ArrowUpward, "Move up")
                        }
                        IconButton(onClick = { viewModel.saveMcqSection(s.copy(orderIndex = s.orderIndex + 1L)) }) {
                            Icon(Icons.Rounded.ArrowDownward, "Move down")
                        }
                        IconButton(onClick = { viewModel.saveMcqSection(s.copy(status = if (s.status == "draft") "published" else "draft")) }) {
                            Icon(if (s.status == "draft") Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, "Toggle publish")
                        }
                        IconButton(onClick = { editingSec = s }) { Icon(Icons.Rounded.Edit, "Edit section") }
                        IconButton(onClick = { deletingSec = s }) { Icon(Icons.Rounded.DeleteOutline, "Delete section", tint = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }

        if (subTab == "departments") {
            if (sections.isEmpty()) {
                item {
                    Text(
                        "Create an MCQ Education Level (Section) first, then create departments under it.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                item {
                    Text("MCQ Departments", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(4.dp))
                    Text("Education Level", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(sections, key = { "dsel_${it.id}" }) { sec ->
                            FilterChip(
                                selected = activeDeptSection?.id == sec.id,
                                onClick = { selectedDeptSecId = sec.id },
                                label = { Text(sec.name) },
                                modifier = Modifier.testTag("admin_mcq_dept_section_${sec.id}"),
                            )
                        }
                    }
                }
                val sec = activeDeptSection
                if (sec != null) {
                    val secDepartments = departments.filter { it.sectionId == sec.id }.sortedBy { it.orderIndex }
                    val secSubjects = subjects.filter { it.sectionId == sec.id }.sortedBy { it.orderIndex }
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Add Department to ${sec.name}", style = MaterialTheme.typography.titleSmall)
                                OutlinedTextField(
                                    value = deptName,
                                    onValueChange = { deptName = it },
                                    label = { Text("Department Name") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_mcq_dept_name_input"),
                                )
                                OutlinedTextField(
                                    value = deptDesc,
                                    onValueChange = { deptDesc = it },
                                    label = { Text("Description (Optional)") },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_mcq_dept_desc_input"),
                                )
                                Button(
                                    onClick = {
                                        viewModel.saveMcqDepartment(
                                            McqDepartment(
                                                sectionId = sec.id,
                                                name = deptName.trim(),
                                                description = deptDesc.trim(),
                                                orderIndex = secDepartments.size.toLong(),
                                                active = true,
                                                status = "published",
                                            ),
                                            onSuccess = { deptName = ""; deptDesc = "" },
                                        )
                                    },
                                    enabled = !busy && deptName.isNotBlank(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_mcq_dept_add_button"),
                                ) { Text("Add Department") }
                            }
                        }
                    }
                    if (secDepartments.isEmpty()) {
                        item {
                            Text(
                                "No departments configured for ${sec.name}. Students currently see all subjects directly.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    items(secDepartments, key = { it.id }) { dept ->
                        val assignedCount = secSubjects.count { dept.id in it.effectiveDepartmentIds() }
                        val idx = secDepartments.indexOfFirst { it.id == dept.id }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_mcq_dept_card_${dept.id}"),
                        ) {
                            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(dept.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${if (dept.status == "draft") "Draft" else "Published"} · ${if (dept.active) "Active" else "Inactive"} · $assignedCount subject(s)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                TextButton(
                                    onClick = { assigningDept = dept },
                                    modifier = Modifier.testTag("admin_mcq_dept_assign_${dept.id}"),
                                ) { Text("Subjects") }
                                IconButton(
                                    onClick = {
                                        if (idx > 0) {
                                            val reordered = secDepartments.toMutableList()
                                            val moved = reordered.removeAt(idx)
                                            reordered.add(idx - 1, moved)
                                            viewModel.reorderMcqDepartments(reordered.map { it.id })
                                        }
                                    },
                                    enabled = idx > 0 && !busy,
                                ) {
                                    Icon(Icons.Rounded.ArrowUpward, "Move department up")
                                }
                                IconButton(
                                    onClick = {
                                        if (idx in 0 until secDepartments.lastIndex) {
                                            val reordered = secDepartments.toMutableList()
                                            val moved = reordered.removeAt(idx)
                                            reordered.add(idx + 1, moved)
                                            viewModel.reorderMcqDepartments(reordered.map { it.id })
                                        }
                                    },
                                    enabled = idx in 0 until secDepartments.lastIndex && !busy,
                                ) {
                                    Icon(Icons.Rounded.ArrowDownward, "Move department down")
                                }
                                IconButton(
                                    onClick = {
                                        viewModel.saveMcqDepartment(
                                            dept.copy(active = !dept.active),
                                        )
                                    },
                                ) {
                                    Icon(
                                        if (dept.active) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                        if (dept.active) "Deactivate department" else "Activate department",
                                    )
                                }
                                IconButton(onClick = { editingDept = dept }) {
                                    Icon(Icons.Rounded.Edit, "Edit department")
                                }
                                IconButton(onClick = { deletingDept = dept }) {
                                    Icon(Icons.Rounded.DeleteOutline, "Delete department", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (subTab == "subjects") {
            if (sections.isEmpty()) {
                item {
                    Text(
                        "Create an MCQ Section first (e.g., HSC or SSC) in the Sections tab, then add subjects underneath it.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                item {
                    Text("Parent Section", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(sections, key = { "msel_${it.id}" }) { sec ->
                            FilterChip(
                                selected = activeSection?.id == sec.id,
                                onClick = {
                                    selectedSecId = sec.id
                                    subDepartmentIds = emptyList()
                                },
                                label = { Text(sec.name) },
                            )
                        }
                    }
                }
                val sec = activeSection
                if (sec != null) {
                    val secSubjects = subjects.filter { it.sectionId == sec.id }.sortedBy { it.orderIndex }
                    val secActiveDepts = departments
                        .filter { it.sectionId == sec.id && it.active && it.status == "published" }
                        .sortedBy { it.orderIndex }
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Add Subject to ${sec.name}", style = MaterialTheme.typography.titleSmall)
                                OutlinedTextField(subName, { subName = it }, label = { Text("Subject Name") }, placeholder = { Text("e.g., Bangla, English, ICT") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(subDesc, { subDesc = it }, label = { Text("Description (Optional)") }, modifier = Modifier.fillMaxWidth())
                                if (secActiveDepts.isNotEmpty()) {
                                    McqDepartmentMultiSelector(
                                        departments = secActiveDepts,
                                        selectedIds = subDepartmentIds,
                                        onSelectionChange = { subDepartmentIds = it },
                                    )
                                }
                                MultiCourseAccessSelector(
                                    label = "All Chapters Practice Access",
                                    accessType = allAccess,
                                    onAccessChange = { allAccess = it },
                                    selectedCourseIds = allCourseIds,
                                    onSelectedCoursesChange = { allCourseIds = it },
                                    courses = paidCourses,
                                )
                                Button(
                                    onClick = {
                                        val ids = if (allAccess == "paid") allCourseIds else emptyList()
                                        val validDeptIds = subDepartmentIds.filter { dId -> secActiveDepts.any { it.id == dId } }
                                        viewModel.saveMcqSubject(
                                            McqSubject(
                                                sectionId = sec.id,
                                                departmentId = validDeptIds.firstOrNull().orEmpty(),
                                                departmentIds = validDeptIds,
                                                name = subName.trim(),
                                                description = subDesc.trim(),
                                                orderIndex = secSubjects.size.toLong(),
                                                active = true,
                                                status = "published",
                                                allChaptersAccessType = allAccess,
                                                allChaptersCourseId = ids.firstOrNull().orEmpty(),
                                                allChaptersCourseIds = ids,
                                            ),
                                            onSuccess = {
                                                subName = ""
                                                subDesc = ""
                                                subDepartmentIds = emptyList()
                                            },
                                        )
                                    },
                                    enabled = !busy && subName.isNotBlank(),
                                    modifier = Modifier.fillMaxWidth(),
                                ) { Text("Add Subject") }
                            }
                        }
                    }
                    items(secSubjects, key = { it.id }) { subj ->
                        val assignedDeptNames = subj.effectiveDepartmentIds()
                            .mapNotNull { id -> departments.firstOrNull { it.id == id }?.name }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(subj.name, style = MaterialTheme.typography.titleSmall)
                                    val deptSummary = if (assignedDeptNames.isNotEmpty()) {
                                        assignedDeptNames.joinToString(", ")
                                    } else {
                                        "No department"
                                    }
                                    Text(
                                        "$deptSummary · All Chapters: ${if (subj.allChaptersAccessType == "paid") "PAID" else "FREE"} · ${if (subj.status == "draft") "Draft" else "Published"} · #${subj.orderIndex}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { viewModel.saveMcqSubject(subj.copy(orderIndex = (subj.orderIndex - 1L).coerceAtLeast(0L))) }) {
                                    Icon(Icons.Rounded.ArrowUpward, "Move up")
                                }
                                IconButton(onClick = { viewModel.saveMcqSubject(subj.copy(orderIndex = subj.orderIndex + 1L)) }) {
                                    Icon(Icons.Rounded.ArrowDownward, "Move down")
                                }
                                IconButton(onClick = { editingSub = subj }) { Icon(Icons.Rounded.Edit, "Edit subject") }
                                IconButton(onClick = { deletingSub = subj }) { Icon(Icons.Rounded.DeleteOutline, "Delete subject", tint = MaterialTheme.colorScheme.error) }
                            }
                        }
                    }
                }
            }
        }

        if (subTab == "chapters") {
            item {
                Text("Create MCQ Chapter", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (sections.isNotEmpty()) {
                            Text("Section", style = MaterialTheme.typography.labelLarge)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item { FilterChip(selected = chSecId.isBlank(), onClick = { chSecId = ""; chSubId = "" }, label = { Text("General") }) }
                                items(sections, key = { "cs_${it.id}" }) { sec ->
                                    FilterChip(selected = chSecId == sec.id, onClick = { chSecId = sec.id; chSubId = "" }, label = { Text(sec.name) })
                                }
                            }
                        }
                        if (subjectsForForm.isNotEmpty()) {
                            Text("Subject", style = MaterialTheme.typography.labelLarge)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item { FilterChip(selected = chSubId.isBlank(), onClick = { chSubId = "" }, label = { Text("None") }) }
                                items(subjectsForForm, key = { "csub_${it.id}" }) { subj ->
                                    FilterChip(selected = chSubId == subj.id, onClick = { chSubId = subj.id }, label = { Text(subj.name) })
                                }
                            }
                        }
                        OutlinedTextField(chTitle, { chTitle = it }, label = { Text("Chapter Title") }, placeholder = { Text("e.g., Chapter 1") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        if (chSubId.isBlank()) {
                            OutlinedTextField(chSubjectLegacy, { chSubjectLegacy = it }, label = { Text("Subject Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(chMarks, { chMarks = it }, label = { Text("Marks") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(chTime, { chTime = it }, label = { Text("Minutes") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(chPass, { chPass = it }, label = { Text("Pass") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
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
                                val selectedSubj = subjects.firstOrNull { it.id == chSubId }
                                val ids = if (chAccess == "paid") chCourseIds else emptyList()
                                viewModel.saveQuiz(
                                    QuizItem(
                                        title = chTitle.trim(),
                                        subject = selectedSubj?.name ?: chSubjectLegacy.trim().ifBlank { "General" },
                                        chapter = chTitle.trim(),
                                        sectionId = chSecId,
                                        subjectId = chSubId,
                                        orderIndex = quizzes.size.toLong(),
                                        accessType = chAccess,
                                        linkedCourseId = ids.firstOrNull().orEmpty(),
                                        linkedCourseIds = ids,
                                        totalMarks = chMarks.toLongOrNull() ?: 10L,
                                        timeLimitMinutes = chTime.toLongOrNull() ?: 10L,
                                        passMarks = chPass.toLongOrNull() ?: 4L,
                                        status = "published",
                                    ),
                                    onCreated = { chTitle = ""; chSubjectLegacy = "" },
                                )
                            },
                            enabled = !busy && chTitle.isNotBlank() && (chSubId.isNotBlank() || chSubjectLegacy.isNotBlank()),
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Add MCQ Chapter") }
                    }
                }
            }

            items(quizzes, key = { it.id }) { q ->
                val secLabel = sections.firstOrNull { it.id == q.sectionId }?.name.orEmpty()
                val subjLabel = subjects.firstOrNull { it.id == q.subjectId }?.name ?: q.subject
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (q.accessType == "paid") Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            contentDescription = null,
                            tint = if (q.accessType == "paid") Color(0xFF8A5400) else Color(0xFF1F7A46),
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(q.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f, fill = false))
                                EdBadge(
                                    text = if (q.accessType == "paid") "PAID" else "FREE",
                                    containerColor = if (q.accessType == "paid") Color(0xFFFFF4E0) else Color(0xFFE8F5EC),
                                    contentColor = if (q.accessType == "paid") Color(0xFF8A5400) else Color(0xFF1F7A46),
                                )
                            }
                            Text(
                                listOf(secLabel, subjLabel, "${q.timeLimitMinutes} min", "${q.totalMarks} marks")
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { manageQuestionsQuiz = q }) { Text("Questions") }
                        IconButton(onClick = { editingQuiz = q }) { Icon(Icons.Rounded.Edit, "Edit chapter") }
                        IconButton(onClick = { deletingQuiz = q }) { Icon(Icons.Rounded.DeleteOutline, "Delete chapter", tint = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
        } // end else (bulkState.activeSource == null)
    }

    // Dialogs
    editingSec?.let { s ->
        var name by remember(s.id) { mutableStateOf(s.name) }
        var desc by remember(s.id) { mutableStateOf(s.description) }
        var active by remember(s.id) { mutableStateOf(s.active) }
        var pub by remember(s.id) { mutableStateOf(s.status != "draft") }
        AlertDialog(
            onDismissRequest = { editingSec = null },
            title = { Text("Edit MCQ Section") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Section Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(desc, { desc = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text("Enabled"); Switch(active, { active = it }) }
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text("Published"); Switch(pub, { pub = it }) }
                }
            },
            dismissButton = { TextButton(onClick = { editingSec = null }) { Text("Cancel") } },
            confirmButton = {
                Button(onClick = { viewModel.saveMcqSection(s.copy(name = name.trim(), description = desc.trim(), active = active, status = if (pub) "published" else "draft")) { editingSec = null } }, enabled = name.isNotBlank()) { Text("Save") }
            },
        )
    }

    deletingSec?.let { s ->
        ConfirmDeleteDialog("Delete Section?", "Remove \"${s.name}\"? Existing MCQ questions stay safe.", { deletingSec = null }) {
            viewModel.deleteMcqSection(s.id); deletingSec = null
        }
    }

    editingDept?.let { dept ->
        var name by remember(dept.id) { mutableStateOf(dept.name) }
        var desc by remember(dept.id) { mutableStateOf(dept.description) }
        var active by remember(dept.id) { mutableStateOf(dept.active) }
        var pub by remember(dept.id) { mutableStateOf(dept.status != "draft") }
        AlertDialog(
            onDismissRequest = { editingDept = null },
            title = { Text("Edit Department") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Department Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(desc, { desc = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text("Active"); Switch(active, { active = it }) }
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text("Published"); Switch(pub, { pub = it }) }
                }
            },
            dismissButton = { TextButton(onClick = { editingDept = null }) { Text("Cancel") } },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveMcqDepartment(
                            dept.copy(
                                name = name.trim(),
                                description = desc.trim(),
                                active = active,
                                status = if (pub) "published" else "draft",
                            ),
                        ) { editingDept = null }
                    },
                    enabled = !busy && name.isNotBlank(),
                ) { Text("Save") }
            },
        )
    }

    deletingDept?.let { dept ->
        ConfirmDeleteDialog(
            title = "Delete Department?",
            body = "Remove \"${dept.name}\"? Existing subjects, chapters, and MCQ questions will NOT be deleted.",
            onDismiss = { deletingDept = null },
        ) {
            viewModel.deleteMcqDepartment(dept.id, dept.sectionId)
            deletingDept = null
        }
    }

    assigningDept?.let { dept ->
        val secSubjects = remember(subjects, dept.sectionId) {
            subjects.filter { it.sectionId == dept.sectionId }.sortedBy { it.orderIndex }
        }
        var selectedIds by remember(dept.id) {
            mutableStateOf(
                secSubjects
                    .filter { dept.id in it.effectiveDepartmentIds() }
                    .map { it.id }
                    .toSet(),
            )
        }
        AlertDialog(
            onDismissRequest = { assigningDept = null },
            title = { Text("Subjects in ${dept.name}") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (secSubjects.isEmpty()) {
                        Text("No subjects exist in this education level yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        Text(
                            "Select subjects for this department. A subject can belong to multiple departments.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(4.dp))
                        secSubjects.forEach { subj ->
                            val checked = subj.id in selectedIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedIds = if (checked) selectedIds - subj.id else selectedIds + subj.id
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        selectedIds = if (isChecked) selectedIds + subj.id else selectedIds - subj.id
                                    },
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(subj.name, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            },
            dismissButton = { TextButton(onClick = { assigningDept = null }) { Text("Cancel") } },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.assignSubjectsToDepartment(
                            departmentId = dept.id,
                            sectionId = dept.sectionId,
                            selectedSubjectIds = selectedIds,
                        ) { assigningDept = null }
                    },
                    enabled = !busy,
                    modifier = Modifier.testTag("admin_mcq_dept_assign_save"),
                ) { Text("Save") }
            },
        )
    }

    editingSub?.let { subj ->
        var name by remember(subj.id) { mutableStateOf(subj.name) }
        var desc by remember(subj.id) { mutableStateOf(subj.description) }
        var active by remember(subj.id) { mutableStateOf(subj.active) }
        var pub by remember(subj.id) { mutableStateOf(subj.status != "draft") }
        var allAcc by remember(subj.id) { mutableStateOf(subj.allChaptersAccessType) }
        var allCids by remember(subj.id) { mutableStateOf(subj.effectiveAllChaptersCourseIds()) }
        var deptIds by remember(subj.id) { mutableStateOf(subj.effectiveDepartmentIds()) }
        val sectionDepts = remember(departments, subj.sectionId) {
            departments
                .filter { it.sectionId == subj.sectionId && it.active && it.status == "published" }
                .sortedBy { it.orderIndex }
        }
        AlertDialog(
            onDismissRequest = { editingSub = null },
            title = { Text("Edit MCQ Subject") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Subject Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(desc, { desc = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                    if (sectionDepts.isNotEmpty()) {
                        McqDepartmentMultiSelector(
                            departments = sectionDepts,
                            selectedIds = deptIds,
                            onSelectionChange = { deptIds = it },
                        )
                    }
                    MultiCourseAccessSelector("All Chapters Practice Access", allAcc, { allAcc = it }, allCids, { allCids = it }, paidCourses)
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text("Enabled"); Switch(active, { active = it }) }
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text("Published"); Switch(pub, { pub = it }) }
                }
            },
            dismissButton = { TextButton(onClick = { editingSub = null }) { Text("Cancel") } },
            confirmButton = {
                Button(onClick = {
                    val ids = if (allAcc == "paid") allCids else emptyList()
                    val cleanDeptIds = deptIds.distinct().take(30)
                    viewModel.saveMcqSubject(
                        subj.copy(
                            name = name.trim(),
                            description = desc.trim(),
                            departmentId = cleanDeptIds.firstOrNull().orEmpty(),
                            departmentIds = cleanDeptIds,
                            active = active,
                            status = if (pub) "published" else "draft",
                            allChaptersAccessType = allAcc,
                            allChaptersCourseId = ids.firstOrNull().orEmpty(),
                            allChaptersCourseIds = ids,
                        ),
                    ) { editingSub = null }
                }, enabled = name.isNotBlank()) { Text("Save") }
            },
        )
    }

    deletingSub?.let { subj ->
        ConfirmDeleteDialog("Delete Subject?", "Remove \"${subj.name}\"? Existing chapters stay safe.", { deletingSub = null }) {
            viewModel.deleteMcqSubject(subj.id); deletingSub = null
        }
    }

    editingQuiz?.let { q ->
        var title by remember(q.id) { mutableStateOf(q.title) }
        var marks by remember(q.id) { mutableStateOf(q.totalMarks.toString()) }
        var time by remember(q.id) { mutableStateOf(q.timeLimitMinutes.toString()) }
        var pass by remember(q.id) { mutableStateOf(q.passMarks.toString()) }
        var acc by remember(q.id) { mutableStateOf(q.accessType) }
        var cids by remember(q.id) { mutableStateOf(q.effectiveCourseIds()) }
        var pub by remember(q.id) { mutableStateOf(q.status != "draft") }
        AlertDialog(
            onDismissRequest = { editingQuiz = null },
            title = { Text("Edit MCQ Chapter") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Chapter Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(marks, { marks = it }, label = { Text("Marks") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(time, { time = it }, label = { Text("Min") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(pass, { pass = it }, label = { Text("Pass") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    MultiCourseAccessSelector("Chapter Access", acc, { acc = it }, cids, { cids = it }, paidCourses)
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text("Published"); Switch(pub, { pub = it }) }
                }
            },
            dismissButton = { TextButton(onClick = { editingQuiz = null }) { Text("Cancel") } },
            confirmButton = {
                Button(onClick = {
                    val ids = if (acc == "paid") cids else emptyList()
                    viewModel.saveQuiz(
                        q.copy(
                            title = title.trim(),
                            chapter = title.trim(),
                            totalMarks = marks.toLongOrNull() ?: q.totalMarks,
                            timeLimitMinutes = time.toLongOrNull() ?: q.timeLimitMinutes,
                            passMarks = pass.toLongOrNull() ?: q.passMarks,
                            accessType = acc,
                            linkedCourseId = ids.firstOrNull().orEmpty(),
                            linkedCourseIds = ids,
                            status = if (pub) "published" else "draft",
                        ),
                        onCreated = { editingQuiz = null },
                    )
                }, enabled = !busy && title.isNotBlank()) { Text("Save") }
            },
        )
    }

    deletingQuiz?.let { q ->
        ConfirmDeleteDialog("Delete MCQ Chapter?", "Delete \"${q.title}\" and all its questions?", { deletingQuiz = null }) {
            viewModel.deleteQuiz(q.id); deletingQuiz = null
        }
    }

    manageQuestionsQuiz?.let { quiz ->
        val isPaid = quiz.accessType == "paid"
        val publicQuestions by remember(quiz.id) { viewModel.observeQuizQuestionsForAdmin(quiz.id) }
            .collectAsStateWithLifecycle(initialValue = emptyList())
        val secretQuestions by remember(quiz.id) { viewModel.observeQuizQuestionSecretsForAdmin(quiz.id) }
            .collectAsStateWithLifecycle(initialValue = emptyList())
        val combined = if (isPaid) secretQuestions else publicQuestions

        var qText by remember { mutableStateOf("") }
        var optA by remember { mutableStateOf("") }
        var optB by remember { mutableStateOf("") }
        var optC by remember { mutableStateOf("") }
        var optD by remember { mutableStateOf("") }
        var correctIdx by remember { mutableStateOf(0) }
        var explanation by remember { mutableStateOf("") }
        var marks by remember { mutableStateOf("1") }
        var editingQ by remember { mutableStateOf<QuizQuestion?>(null) }

        AlertDialog(
            onDismissRequest = { manageQuestionsQuiz = null },
            title = { Text("MCQ: ${quiz.title} (${combined.size})") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    EdBadge(if (isPaid) "Protected Paid Chapter" else "Free Chapter")
                    OutlinedTextField(qText, { qText = it }, label = { Text("Question") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(optA, { optA = it }, label = { Text("Option A") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(optB, { optB = it }, label = { Text("Option B") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(optC, { optC = it }, label = { Text("Option C") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(optD, { optD = it }, label = { Text("Option D") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("A", "B", "C", "D").forEachIndexed { idx, lbl ->
                            FilterChip(selected = correctIdx == idx, onClick = { correctIdx = idx }, label = { Text("Ans $lbl") })
                        }
                    }
                    OutlinedTextField(marks, { marks = it }, label = { Text("Marks") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(explanation, { explanation = it }, label = { Text("Explanation") }, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            val targetEdit = editingQ
                            if (targetEdit != null) {
                                viewModel.updateQuizQuestion(
                                    targetEdit.copy(
                                        questionText = qText,
                                        options = listOf(optA, optB, optC, optD),
                                        correctIndex = correctIdx.toLong(),
                                        explanation = explanation,
                                        marks = marks.toLongOrNull() ?: 1L,
                                    ),
                                    isSecret = isPaid,
                                    onSuccess = {
                                        editingQ = null
                                        qText = ""; optA = ""; optB = ""; optC = ""; optD = ""; explanation = ""; marks = "1"
                                    },
                                )
                            } else {
                                viewModel.addQuizQuestion(
                                    QuizQuestion(
                                        quizId = quiz.id,
                                        questionText = qText,
                                        options = listOf(optA, optB, optC, optD),
                                        correctIndex = correctIdx.toLong(),
                                        explanation = explanation,
                                        marks = marks.toLongOrNull() ?: 1L,
                                        orderIndex = combined.size.toLong(),
                                    ),
                                    isPaidChapter = isPaid,
                                    linkedCourseId = quiz.linkedCourseId,
                                    linkedCourseIds = quiz.effectiveCourseIds(),
                                )
                                qText = ""; optA = ""; optB = ""; optC = ""; optD = ""; explanation = ""; marks = "1"
                            }
                        },
                        enabled = !busy && qText.isNotBlank() && optA.isNotBlank() && optB.isNotBlank() && optC.isNotBlank() && optD.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (editingQ != null) "Update Question" else "Add Question") }

                    if (combined.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text("Existing Questions", style = MaterialTheme.typography.labelLarge)
                        combined.forEachIndexed { idx, item ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("${idx + 1}. ${item.questionText}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                    IconButton(onClick = {
                                        editingQ = item
                                        qText = item.questionText
                                        optA = item.options.getOrElse(0) { "" }
                                        optB = item.options.getOrElse(1) { "" }
                                        optC = item.options.getOrElse(2) { "" }
                                        optD = item.options.getOrElse(3) { "" }
                                        correctIdx = item.correctIndex.toInt().coerceIn(0, 3)
                                        explanation = item.explanation
                                        marks = item.marks.toString()
                                    }) { Icon(Icons.Rounded.Edit, "Edit question", Modifier.size(18.dp)) }
                                    IconButton(onClick = { viewModel.deleteQuizQuestion(item.id, isPaid) }) {
                                        Icon(Icons.Rounded.DeleteOutline, "Delete question", Modifier.size(18.dp), MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { manageQuestionsQuiz = null }) { Text("Done") } },
        )
    }
}

@Composable
private fun McqDepartmentMultiSelector(
    departments: List<McqDepartment>,
    selectedIds: List<String>,
    onSelectionChange: (List<String>) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Select Department", style = MaterialTheme.typography.labelLarge)
        Text(
            "Choose one or more departments (optional).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        departments.forEach { dept ->
            val checked = dept.id in selectedIds
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onSelectionChange(
                            if (checked) selectedIds.filterNot { it == dept.id }
                            else (selectedIds + dept.id).distinct(),
                        )
                    }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = { isChecked ->
                        onSelectionChange(
                            if (isChecked) (selectedIds + dept.id).distinct()
                            else selectedIds.filterNot { it == dept.id },
                        )
                    },
                    modifier = Modifier.testTag("admin_mcq_subject_dept_checkbox_${dept.id}"),
                )
                Spacer(Modifier.width(4.dp))
                Text(dept.name, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
