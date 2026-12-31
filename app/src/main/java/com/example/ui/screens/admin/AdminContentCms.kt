package com.example.ui.screens.admin

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BookItem
import com.example.data.BookPermissions
import com.example.data.CategoryItem
import com.example.data.Course
import com.example.data.CourseCardHelpers
import com.example.data.DEFAULT_LIBRARY_CATEGORIES
import com.example.data.FeatureHelpers
import com.example.data.HomepageSection
import com.example.data.McqDepartment
import com.example.data.McqSection
import com.example.data.McqSubject
import com.example.data.NoteChapter
import com.example.data.NoteItem
import com.example.data.NoteSubject
import com.example.data.QuizItem
import com.example.data.SectionTypes
import com.example.data.StorageFolder
import com.example.ui.components.CourseCoverPreview
import com.example.ui.components.EdBadge
import com.example.util.UrlUtils
import com.example.viewmodel.AdminViewModel

@Composable
fun AdminCoursesTab(
    viewModel: AdminViewModel,
    courses: List<Course>,
    categories: List<CategoryItem>,
    sections: List<HomepageSection> = emptyList(),
    busy: Boolean,
) {
    val context = LocalContext.current
    val allHomeSections = remember(sections) {
        sections.sortedBy { it.orderIndex }
    }
    var title by remember { mutableStateOf("") }
    var instructor by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(categories.firstOrNull()?.name ?: "ICT") }
    var coverUrl by remember { mutableStateOf("") }
    var coverUrlError by remember { mutableStateOf<String?>(null) }
    var price by remember { mutableStateOf("0") }
    var originalPrice by remember { mutableStateOf("") }
    var offerPrice by remember { mutableStateOf("") }
    var discountText by remember { mutableStateOf("") }
    var baseStudents by remember { mutableStateOf("") }
    var reviewCount by remember { mutableStateOf("") }
    var freeCourse by remember { mutableStateOf(true) }
    var featured by remember { mutableStateOf(false) }
    var homepageSectionIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var courseIncludes by remember { mutableStateOf<List<String>>(emptyList()) }
    var managingCourse by remember { mutableStateOf<Course?>(null) }
    var editingCourse by remember { mutableStateOf<Course?>(null) }

    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            viewModel.uploadFileToSupabase(context, uri, StorageFolder.COURSE_COVERS) { url ->
                coverUrl = url
                coverUrlError = null
            }
        }
    }

    val activeManaged = managingCourse
    if (activeManaged != null) {
        AdminCourseContentManager(
            course = courses.firstOrNull { it.id == activeManaged.id } ?: activeManaged,
            viewModel = viewModel,
            busy = busy,
            onBack = { managingCourse = null },
        )
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Create Course", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Course Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(instructor, { instructor = it }, label = { Text("Instructor Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(category, { category = it }, label = { Text("Category") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(desc, { desc = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Free Course")
                        Switch(checked = freeCourse, onCheckedChange = { freeCourse = it })
                    }
                    if (!freeCourse) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(price, { price = it }, label = { Text("Checkout Price (৳)") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(originalPrice, { originalPrice = it }, label = { Text("Original Price (৳)") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        OutlinedTextField(
                            value = offerPrice,
                            onValueChange = { offerPrice = it },
                            label = { Text("Offer Price (৳, Optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    OutlinedTextField(
                        value = discountText,
                        onValueChange = { discountText = it },
                        label = { Text("Discount Badge Text (Manual, Opt)") },
                        placeholder = { Text("e.g., ৩৩% ছাড়, বিশেষ ছাড়, ঈদ অফার") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = baseStudents,
                            onValueChange = { baseStudents = it },
                            label = { Text("Base Students (Opt)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = reviewCount,
                            onValueChange = { reviewCount = it },
                            label = { Text("Review Count (Opt)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    run {
                        val previewBadge = CourseCardHelpers.resolveDiscountBadgeText(
                            discountText = discountText,
                            originalPrice = if (freeCourse) 0.0 else (originalPrice.toDoubleOrNull() ?: 0.0),
                            offerPrice = if (freeCourse) 0.0 else (offerPrice.toDoubleOrNull() ?: 0.0),
                            fallbackPrice = if (freeCourse) 0.0 else (price.toDoubleOrNull() ?: 0.0),
                            isFree = freeCourse,
                        )
                        val previewStudents = CourseCardHelpers.formatBengaliStudentCount(
                            CourseCardHelpers.totalStudents(baseStudents.toLongOrNull() ?: 0L, 0L)
                        )
                        CourseCardDiscountPreviewRow(previewBadge, previewStudents)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Featured on Homepage")
                        Switch(checked = featured, onCheckedChange = { featured = it })
                    }
                    MultiHomeSectionSelector(
                        allSections = allHomeSections,
                        selectedIds = homepageSectionIds,
                        onSelectionChange = { homepageSectionIds = it },
                    )
                    OutlinedTextField(
                        value = coverUrl,
                        onValueChange = {
                            coverUrl = it
                            coverUrlError = if (it.isBlank()) null else UrlUtils.validateImageUrl(it, required = false)
                        },
                        label = { Text("Cover Image URL (Optional)") },
                        placeholder = { Text("https://example.com/cover.jpg") },
                        isError = coverUrlError != null,
                        supportingText = {
                            Text(
                                coverUrlError ?: "Paste a direct HTTP/HTTPS image URL. No file upload required."
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    CourseCoverPreview(imageUrl = coverUrl)
                    OutlinedButton(
                        onClick = { coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.UploadFile, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Upload Cover to Supabase (Optional)")
                    }
                    CourseIncludesEditor(
                        items = courseIncludes,
                        onItemsChange = { courseIncludes = it },
                    )
                    Button(
                        onClick = {
                            val cleanCover = coverUrl.trim()
                            val err = UrlUtils.validateImageUrl(cleanCover, required = false)
                            if (err != null) {
                                coverUrlError = err
                                return@Button
                            }
                            viewModel.saveCourse(
                                Course(
                                    title = title.trim(),
                                    instructor = instructor.trim(),
                                    category = category.trim(),
                                    description = desc.trim(),
                                    coverUrl = cleanCover,
                                    freeCourse = freeCourse,
                                    price = if (freeCourse) 0.0 else (price.toDoubleOrNull() ?: 0.0),
                                    originalPrice = if (freeCourse) 0.0 else (originalPrice.toDoubleOrNull() ?: 0.0),
                                    offer_price = if (freeCourse) 0.0 else (offerPrice.toDoubleOrNull() ?: 0.0),
                                    discount_text = discountText.trim(),
                                    base_students = baseStudents.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
                                    reviewCount = reviewCount.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
                                    featured = featured,
                                    homepageSectionId = homepageSectionIds.firstOrNull().orEmpty(),
                                    homepageSectionIds = homepageSectionIds,
                                    courseIncludes = FeatureHelpers.sanitizeCourseIncludes(courseIncludes),
                                    status = "published",
                                ),
                                onSuccess = {
                                    title = ""
                                    instructor = ""
                                    desc = ""
                                    coverUrl = ""
                                    coverUrlError = null
                                    originalPrice = ""
                                    offerPrice = ""
                                    discountText = ""
                                    baseStudents = ""
                                    reviewCount = ""
                                    homepageSectionIds = emptyList()
                                    courseIncludes = emptyList()
                                },
                            )
                        },
                        enabled = !busy && title.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (busy) "Saving..." else "Publish Course") }
                }
            }
        }

        item { Text("Existing Courses (${courses.size})", style = MaterialTheme.typography.titleLarge) }
        items(courses, key = { it.id }) { course ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(course.title, style = MaterialTheme.typography.titleSmall)
                        Text("${course.instructor} · ${if (course.freeCourse) "FREE" else "৳${course.price.toInt()}"}", style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(4.dp))
                        EdBadge(course.status.uppercase())
                    }
                    TextButton(onClick = { managingCourse = course }) { Text("Chapters") }
                    TextButton(onClick = { editingCourse = course }) { Text("Edit") }
                    IconButton(onClick = { viewModel.deleteCourse(course.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, "Delete course", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    editingCourse?.let { course ->
        var editTitle by remember(course.id) { mutableStateOf(course.title) }
        var editInstructor by remember(course.id) { mutableStateOf(course.instructor) }
        var editCategory by remember(course.id) { mutableStateOf(course.category) }
        var editDesc by remember(course.id) { mutableStateOf(course.description) }
        var editCoverUrl by remember(course.id) { mutableStateOf(course.coverUrl) }
        var editCoverErr by remember(course.id) { mutableStateOf<String?>(null) }
        var editFree by remember(course.id) { mutableStateOf(course.freeCourse) }
        var editPrice by remember(course.id) { mutableStateOf(course.price.toInt().toString()) }
        var editOriginalPrice by remember(course.id) { mutableStateOf(if (course.originalPrice > 0.0) course.originalPrice.toInt().toString() else "") }
        var editOfferPrice by remember(course.id) { mutableStateOf(if (course.offer_price > 0.0) course.offer_price.toInt().toString() else "") }
        var editDiscountText by remember(course.id) { mutableStateOf(course.discount_text) }
        var editBaseStudents by remember(course.id) { mutableStateOf(if (course.base_students > 0L) course.base_students.toString() else "0") }
        var editRating by remember(course.id) { mutableStateOf(if (course.rating > 0.0) course.rating.toString() else "") }
        var editReviewCount by remember(course.id) { mutableStateOf(if (course.reviewCount > 0L) course.reviewCount.toString() else "") }
        var editFeatured by remember(course.id) { mutableStateOf(course.featured) }
        var editPublished by remember(course.id) { mutableStateOf(course.status != "draft") }
        var editSectionIds by remember(course.id) { mutableStateOf(course.effectiveHomepageSectionIds()) }
        var editIncludes by remember(course.id) { mutableStateOf(course.courseIncludes) }

        AlertDialog(
            onDismissRequest = { editingCourse = null },
            title = { Text("Edit Course") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(editTitle, { editTitle = it }, label = { Text("Course Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(editInstructor, { editInstructor = it }, label = { Text("Instructor Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(editCategory, { editCategory = it }, label = { Text("Category") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(editDesc, { editDesc = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = editCoverUrl,
                        onValueChange = {
                            editCoverUrl = it
                            editCoverErr = if (it.isBlank()) null else UrlUtils.validateImageUrl(it, required = false)
                        },
                        label = { Text("Cover Image URL") },
                        placeholder = { Text("https://example.com/cover.jpg") },
                        isError = editCoverErr != null,
                        supportingText = editCoverErr?.let { err -> { Text(err) } },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    CourseCoverPreview(imageUrl = editCoverUrl)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Free Course")
                        Switch(checked = editFree, onCheckedChange = { editFree = it })
                    }
                    if (!editFree) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(editPrice, { editPrice = it }, label = { Text("Checkout Price (৳)") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(editOriginalPrice, { editOriginalPrice = it }, label = { Text("Original (৳)") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        OutlinedTextField(
                            value = editOfferPrice,
                            onValueChange = { editOfferPrice = it },
                            label = { Text("Offer Price (৳, Optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    OutlinedTextField(
                        value = editDiscountText,
                        onValueChange = { editDiscountText = it },
                        label = { Text("Discount Badge Text (Manual, Opt)") },
                        placeholder = { Text("e.g., ৩৩% ছাড়, বিশেষ ছাড়, ঈদ অফার") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = editBaseStudents,
                        onValueChange = { editBaseStudents = it },
                        label = { Text("Base Students (Admin Initial Count)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Real Enrolled Count: ${course.enrolled_count}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(
                            onClick = { viewModel.recalculateEnrolledCount(course.id) },
                            enabled = !busy,
                        ) { Text("Sync Count") }
                    }
                    run {
                        val previewBadge = CourseCardHelpers.resolveDiscountBadgeText(
                            discountText = editDiscountText,
                            originalPrice = if (editFree) 0.0 else (editOriginalPrice.toDoubleOrNull() ?: 0.0),
                            offerPrice = if (editFree) 0.0 else (editOfferPrice.toDoubleOrNull() ?: 0.0),
                            fallbackPrice = if (editFree) 0.0 else (editPrice.toDoubleOrNull() ?: 0.0),
                            isFree = editFree,
                        )
                        val previewStudents = CourseCardHelpers.formatBengaliStudentCount(
                            CourseCardHelpers.totalStudents(editBaseStudents.toLongOrNull() ?: 0L, course.enrolled_count)
                        )
                        CourseCardDiscountPreviewRow(previewBadge, previewStudents)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(editRating, { editRating = it }, label = { Text("Rating (0-5, Opt)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(editReviewCount, { editReviewCount = it }, label = { Text("Reviews (Opt)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Featured")
                        Switch(checked = editFeatured, onCheckedChange = { editFeatured = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Published")
                        Switch(checked = editPublished, onCheckedChange = { editPublished = it })
                    }
                    MultiHomeSectionSelector(
                        allSections = allHomeSections,
                        selectedIds = editSectionIds,
                        onSelectionChange = { editSectionIds = it },
                    )
                    CourseIncludesEditor(
                        items = editIncludes,
                        onItemsChange = { editIncludes = it },
                    )
                }
            },
            dismissButton = { TextButton(onClick = { editingCourse = null }) { Text("Cancel") } },
            confirmButton = {
                Button(
                    onClick = {
                        val cleanCover = editCoverUrl.trim()
                        val err = UrlUtils.validateImageUrl(cleanCover, required = false)
                        if (err != null) {
                            editCoverErr = err
                            return@Button
                        }
                        viewModel.saveCourse(
                            course.copy(
                                title = editTitle.trim(),
                                instructor = editInstructor.trim(),
                                category = editCategory.trim(),
                                description = editDesc.trim(),
                                coverUrl = cleanCover,
                                freeCourse = editFree,
                                price = if (editFree) 0.0 else (editPrice.toDoubleOrNull() ?: 0.0),
                                originalPrice = if (editFree) 0.0 else (editOriginalPrice.toDoubleOrNull() ?: 0.0),
                                offer_price = if (editFree) 0.0 else (editOfferPrice.toDoubleOrNull() ?: 0.0),
                                discount_text = editDiscountText.trim(),
                                base_students = editBaseStudents.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
                                rating = (editRating.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 5.0),
                                reviewCount = editReviewCount.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
                                featured = editFeatured,
                                homepageSectionId = editSectionIds.firstOrNull().orEmpty(),
                                homepageSectionIds = editSectionIds,
                                courseIncludes = FeatureHelpers.sanitizeCourseIncludes(editIncludes),
                                status = if (editPublished) "published" else "draft",
                            ),
                            onSuccess = { editingCourse = null },
                        )
                    },
                    enabled = !busy && editTitle.isNotBlank(),
                ) { Text(if (busy) "Saving..." else "Save") }
            },
        )
    }
}

@Composable
private fun MultiHomeSectionSelector(
    allSections: List<HomepageSection>,
    selectedIds: List<String>,
    onSelectionChange: (List<String>) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Home Page Section নির্বাচন করুন",
                style = MaterialTheme.typography.labelLarge,
            )
            if (selectedIds.isNotEmpty()) {
                EdBadge("${selectedIds.size} selected")
            }
        }
        Text(
            text = "একাধিক Section নির্বাচন করতে পারবেন — Course সব নির্বাচিত Section-এ দেখাবে।",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (allSections.isEmpty()) {
            Text(
                text = "Home Builder থেকে Section তৈরি করলে এখানে স্বয়ংক্রিয়ভাবে দেখাবে।",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    allSections.forEach { sec ->
                        val isSelected = sec.id in selectedIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val updated = if (isSelected) {
                                        selectedIds.filterNot { it == sec.id }
                                    } else {
                                        (selectedIds + sec.id).distinct()
                                    }
                                    onSelectionChange(updated)
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = isSelected,
                                onCheckedChange = { checked ->
                                    val updated = if (checked) {
                                        (selectedIds + sec.id).distinct()
                                    } else {
                                        selectedIds.filterNot { it == sec.id }
                                    }
                                    onSelectionChange(updated)
                                },
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = sec.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Text(
                                    text = buildString {
                                        append(sec.sectionType.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() })
                                        if (!sec.visible) append(" · Hidden")
                                        if (sec.status == "draft") append(" · Draft")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    if (selectedIds.isNotEmpty()) {
                        TextButton(
                            onClick = { onSelectionChange(emptyList()) },
                            modifier = Modifier.align(Alignment.End).padding(end = 8.dp),
                        ) {
                            Text("Clear all")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CourseCardDiscountPreviewRow(
    badgeText: String?,
    studentCountText: String,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Group,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = studentCountText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (badgeText != null) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFFFF1744),
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                }
            } else {
                Text(
                    text = "Badge hidden",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CourseIncludesEditor(
    items: List<String>,
    onItemsChange: (List<String>) -> Unit,
) {
    var draft by remember { mutableStateOf("") }
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var editText by remember { mutableStateOf("") }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "এই কোর্সে যা যা থাকছে (${items.size})",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            )
            Text(
                text = "Add Bengali or English highlights shown on Course Details before curriculum.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text("e.g., ৩০+ রেকর্ডেড ক্লাস ও PDF নোটস") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        val cleaned = draft.trim().take(200)
                        if (cleaned.isNotEmpty() && items.size < 50) {
                            onItemsChange(items + cleaned)
                            draft = ""
                        }
                    },
                    enabled = draft.isNotBlank() && items.size < 50,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add include item", modifier = Modifier.size(18.dp))
                }
            }
            items.forEachIndexed { index, itemText ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (editingIndex == index) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            OutlinedTextField(
                                value = editText,
                                onValueChange = { editText = it },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                TextButton(onClick = { editingIndex = null }) { Text("Cancel") }
                                Button(
                                    onClick = {
                                        val cleaned = editText.trim().take(200)
                                        if (cleaned.isNotEmpty()) {
                                            val updated = items.toMutableList()
                                            updated[index] = cleaned
                                            onItemsChange(updated)
                                        }
                                        editingIndex = null
                                    },
                                ) { Text("Save") }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${index + 1}. $itemText",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = {
                                    if (index > 0) {
                                        val updated = items.toMutableList()
                                        val prev = updated[index - 1]
                                        updated[index - 1] = updated[index]
                                        updated[index] = prev
                                        onItemsChange(updated)
                                    }
                                },
                                enabled = index > 0,
                            ) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(16.dp))
                            }
                            IconButton(
                                onClick = {
                                    if (index < items.lastIndex) {
                                        val updated = items.toMutableList()
                                        val next = updated[index + 1]
                                        updated[index + 1] = updated[index]
                                        updated[index] = next
                                        onItemsChange(updated)
                                    }
                                },
                                enabled = index < items.lastIndex,
                            ) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(16.dp))
                            }
                            IconButton(
                                onClick = {
                                    editingIndex = index
                                    editText = itemText
                                },
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit item", modifier = Modifier.size(16.dp))
                            }
                            IconButton(
                                onClick = {
                                    val updated = items.toMutableList()
                                    updated.removeAt(index)
                                    onItemsChange(updated)
                                },
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete item",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminLibraryTab(
    viewModel: AdminViewModel,
    books: List<BookItem>,
    categories: List<CategoryItem>,
    busy: Boolean,
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var author by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(categories.firstOrNull()?.name ?: DEFAULT_LIBRARY_CATEGORIES.first()) }
    var desc by remember { mutableStateOf("") }
    var pdfUrl by remember { mutableStateOf("") }
    var coverUrl by remember { mutableStateOf("") }
    var permission by remember { mutableStateOf(BookPermissions.READ_ONLY) }
    var bookPrice by remember { mutableStateOf("") }
    var bookOrigPrice by remember { mutableStateOf("") }
    var bookRating by remember { mutableStateOf("") }
    var bookReviews by remember { mutableStateOf("") }
    var editingBook by remember { mutableStateOf<BookItem?>(null) }
    var newCategory by remember { mutableStateOf("") }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            viewModel.uploadFileToSupabase(context, uri, StorageFolder.BOOKS) { url -> pdfUrl = url }
        }
    }
    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            viewModel.uploadFileToSupabase(context, uri, StorageFolder.BOOKS) { url -> coverUrl = url }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Add PDF Book", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Book Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(author, { author = it }, label = { Text("Author") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(category, { category = it }, label = { Text("Category") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(desc, { desc = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                    Text("Access & Download Permission", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(BookPermissions.all) { (key, label) ->
                            FilterChip(selected = permission == key, onClick = { permission = key }, label = { Text(label) })
                        }
                    }
                    OutlinedTextField(pdfUrl, { pdfUrl = it }, label = { Text("PDF URL (or upload below)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { pdfPicker.launch(arrayOf("application/pdf")) }, modifier = Modifier.weight(1f)) {
                            Text("Upload PDF")
                        }
                        OutlinedButton(onClick = { coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.weight(1f)) {
                            Text("Upload Cover")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(bookPrice, { bookPrice = it }, label = { Text("Price (৳, Opt)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(bookOrigPrice, { bookOrigPrice = it }, label = { Text("Original (Opt)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(bookRating, { bookRating = it }, label = { Text("Rating (0-5, Opt)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(bookReviews, { bookReviews = it }, label = { Text("Reviews (Opt)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Button(
                        onClick = {
                            viewModel.saveBook(
                                BookItem(
                                    title = title,
                                    author = author,
                                    category = category,
                                    description = desc,
                                    pdfUrl = pdfUrl,
                                    coverUrl = coverUrl,
                                    permission = permission,
                                    price = (bookPrice.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                                    originalPrice = (bookOrigPrice.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                                    rating = (bookRating.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 5.0),
                                    reviewCount = bookReviews.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
                                    status = "published",
                                )
                            )
                            title = ""
                            author = ""
                            desc = ""
                            pdfUrl = ""
                            coverUrl = ""
                            bookPrice = ""
                            bookOrigPrice = ""
                            bookRating = ""
                            bookReviews = ""
                        },
                        enabled = !busy && title.isNotBlank() && author.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Publish Book") }
                }
            }
        }

        item {
            Text("Library Books (${books.size})", style = MaterialTheme.typography.titleLarge)
        }
        items(books, key = { it.id }) { book ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(book.title, style = MaterialTheme.typography.titleSmall)
                        Text("${book.author} · ${book.category}", style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(4.dp))
                        EdBadge(BookPermissions.label(book.permission))
                    }
                    TextButton(onClick = { editingBook = book }) { Text("Edit") }
                    IconButton(onClick = { viewModel.deleteBook(book.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, "Delete book", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            Text("Manage Categories", style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(newCategory, { newCategory = it }, label = { Text("New Category") }, singleLine = true, modifier = Modifier.weight(1f))
                Button(
                    onClick = {
                        viewModel.saveCategory(CategoryItem(name = newCategory, scope = "both", orderIndex = categories.size.toLong()))
                        newCategory = ""
                    },
                    enabled = newCategory.isNotBlank(),
                ) { Icon(Icons.Rounded.Add, "Add category") }
            }
        }
        items(categories, key = { it.id }) { cat ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(cat.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    IconButton(onClick = { viewModel.deleteCategory(cat.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, "Delete category", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    editingBook?.let { book ->
        var bTitle by remember(book.id) { mutableStateOf(book.title) }
        var bAuthor by remember(book.id) { mutableStateOf(book.author) }
        var bCat by remember(book.id) { mutableStateOf(book.category) }
        var bDesc by remember(book.id) { mutableStateOf(book.description) }
        var bPrice by remember(book.id) { mutableStateOf(if (book.price > 0.0) book.price.toInt().toString() else "") }
        var bOrigPrice by remember(book.id) { mutableStateOf(if (book.originalPrice > 0.0) book.originalPrice.toInt().toString() else "") }
        var bRating by remember(book.id) { mutableStateOf(if (book.rating > 0.0) book.rating.toString() else "") }
        var bReviews by remember(book.id) { mutableStateOf(if (book.reviewCount > 0L) book.reviewCount.toString() else "") }

        AlertDialog(
            onDismissRequest = { editingBook = null },
            title = { Text("Edit Book Details") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(bTitle, { bTitle = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(bAuthor, { bAuthor = it }, label = { Text("Author") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(bCat, { bCat = it }, label = { Text("Category") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(bDesc, { bDesc = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(bPrice, { bPrice = it }, label = { Text("Price (৳)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(bOrigPrice, { bOrigPrice = it }, label = { Text("Original Price") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(bRating, { bRating = it }, label = { Text("Rating (0-5)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(bReviews, { bReviews = it }, label = { Text("Reviews") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
            },
            dismissButton = { TextButton(onClick = { editingBook = null }) { Text("Cancel") } },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveBook(
                            book.copy(
                                title = bTitle.trim(),
                                author = bAuthor.trim(),
                                category = bCat.trim(),
                                description = bDesc.trim(),
                                price = (bPrice.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                                originalPrice = (bOrigPrice.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                                rating = (bRating.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 5.0),
                                reviewCount = bReviews.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
                            )
                        )
                        editingBook = null
                    },
                    enabled = !busy && bTitle.isNotBlank() && bAuthor.isNotBlank(),
                ) { Text("Save") }
            },
        )
    }
}

@Composable
fun AdminNotesAndQuizTab(
    viewModel: AdminViewModel,
    categories: List<CategoryItem>,
    noteSubjects: List<NoteSubject>,
    noteChapters: List<NoteChapter>,
    notes: List<NoteItem>,
    noteSecrets: Map<String, String>,
    mcqSections: List<McqSection>,
    mcqDepartments: List<McqDepartment>,
    mcqSubjects: List<McqSubject>,
    quizzes: List<QuizItem>,
    courses: List<Course>,
    busy: Boolean,
) {
    var mode by remember { mutableStateOf("notes") }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = mode == "notes",
                onClick = { mode = "notes" },
                label = { Text("Notes (${notes.size})") },
            )
            FilterChip(
                selected = mode == "mcq",
                onClick = { mode = "mcq" },
                label = { Text("MCQ (${quizzes.size})") },
            )
        }
        if (mode == "notes") {
            AdminNotesManager(
                viewModel = viewModel,
                categories = categories,
                noteSubjects = noteSubjects,
                noteChapters = noteChapters,
                notes = notes,
                noteSecrets = noteSecrets,
                courses = courses,
                busy = busy,
            )
        } else {
            AdminMcqManager(
                viewModel = viewModel,
                sections = mcqSections,
                departments = mcqDepartments,
                subjects = mcqSubjects,
                quizzes = quizzes,
                courses = courses,
                busy = busy,
            )
        }
    }
}
