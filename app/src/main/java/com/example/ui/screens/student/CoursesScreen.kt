package com.example.ui.screens.student

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.PlayLesson
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Course
import com.example.data.CourseCardHelpers
import com.example.data.Enrollment
import com.example.data.HomepageSection
import com.example.data.SavedItem
import com.example.ui.components.EdAsyncImage
import com.example.ui.components.EdBadge
import com.example.ui.components.EdEmptyState
import com.example.util.UrlUtils

@Composable
fun CoursesScreen(
    courses: List<Course>,
    enrollments: List<Enrollment>,
    savedItems: List<SavedItem>,
    onOpenCourse: (Course) -> Unit,
    onToggleSave: (Course) -> Unit,
) {
    val tabs = listOf("All Courses", "Free Courses", "Paid Courses", "My Courses")
    var selectedTab by remember { mutableIntStateOf(0) }

    val enrolledIds = remember(enrollments) {
        enrollments.filter { it.status == "active" }.map { it.courseId }.toSet()
    }
    val enrollmentMap = remember(enrollments) {
        enrollments.associateBy { it.courseId }
    }
    val savedCourseIds = remember(savedItems) {
        savedItems.filter { it.itemType == "course" }.map { it.refId }.toSet()
    }

    val filtered = remember(courses, selectedTab, enrolledIds) {
        when (selectedTab) {
            1 -> courses.filter { it.freeCourse }
            2 -> courses.filter { !it.freeCourse }
            3 -> courses.filter { it.id in enrolledIds }
            else -> courses
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                text = "Courses",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Structured video, PDF, note & MCQ programs",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(tabs.size) { index ->
                FilterChip(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    label = { Text(tabs[index]) },
                    modifier = Modifier.testTag("course_filter_$index"),
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        if (filtered.isEmpty()) {
            EdEmptyState(
                title = if (selectedTab == 3) "No enrolled courses yet" else "No courses available",
                description = if (selectedTab == 3) {
                    "Enroll in a free course or complete verified payment for a paid course to start learning."
                } else {
                    "Published courses added from the Admin Dashboard will appear here automatically."
                },
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(filtered, key = { it.id }) { course ->
                    val enrollment = enrollmentMap[course.id]
                    val saved = course.id in savedCourseIds
                    Surface(
                        onClick = { onOpenCourse(course) },
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("course_card_${course.id}"),
                    ) {
                        Column {
                            Box {
                                EdAsyncImage(
                                    imageUrl = course.coverUrl,
                                    fallbackRes = R.drawable.img_course_cover,
                                    contentDescription = course.title,
                                    shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(152.dp),
                                )
                                EdBadge(
                                    text = if (course.freeCourse) "FREE" else "৳${course.price.toInt()} · PAID",
                                    containerColor = if (course.freeCourse) Color(0xFF1F7A46) else Color(0xFF18211C),
                                    contentColor = Color.White,
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(10.dp),
                                )
                                IconButton(
                                    onClick = { onToggleSave(course) },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color.White.copy(alpha = 0.90f),
                                    ) {
                                        Icon(
                                            imageVector = if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                            contentDescription = if (saved) "Remove saved course" else "Save course",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .padding(6.dp)
                                                .size(20.dp),
                                        )
                                    }
                                }
                            }
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = course.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = course.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "By ${course.instructor}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.Group,
                                            contentDescription = "Students",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = CourseCardHelpers.formatBengaliStudentCount(course),
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.testTag("course_student_count_${course.id}"),
                                        )
                                    }
                                    if (course.rating > 0.0) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Rounded.Star, null, Modifier.size(16.dp), Color(0xFFB8974A))
                                            Spacer(Modifier.width(3.dp))
                                            Text("%.1f".format(course.rating), style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                    if (enrollment?.status == "active") {
                                        EdBadge("Enrolled · ${enrollment.progressPercent}%")
                                    }
                                }
                                if (enrollment?.status == "active") {
                                    Spacer(Modifier.height(10.dp))
                                    LinearProgressIndicator(
                                        progress = { (enrollment.progressPercent / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(4.dp)),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AcademicSectionCoursesScreen(
    section: HomepageSection,
    courses: List<Course>,
    enrollments: List<Enrollment>,
    savedItems: List<SavedItem>,
    onBack: () -> Unit,
    onOpenCourse: (Course) -> Unit,
    onToggleSave: (Course) -> Unit,
) {
    BackHandler(onBack = onBack)
    val sectionCourses = remember(courses, section.id) {
        com.example.data.FeatureHelpers.coursesForSection(courses, section.id)
    }
    val enrollmentMap = remember(enrollments) { enrollments.associateBy { it.courseId } }
    val savedCourseIds = remember(savedItems) {
        savedItems.filter { it.itemType == "course" }.map { it.refId }.toSet()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(section.title, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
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
            if (section.description.isNotBlank()) {
                Text(
                    text = section.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            if (sectionCourses.isEmpty()) {
                EdEmptyState(
                    title = "No courses assigned yet",
                    description = "Published courses assigned to ${section.title} will appear here.",
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(sectionCourses, key = { it.id }) { course ->
                        val enrollment = enrollmentMap[course.id]
                        val saved = course.id in savedCourseIds
                        val isHsc = CourseCardHelpers.isHscCourse(course.category, section.title)
                        if (isHsc) {
                            val badgeText = CourseCardHelpers.resolveDiscountBadgeText(course)
                            val offerPrice = CourseCardHelpers.effectiveOfferPrice(course)
                            val showStrike = !course.freeCourse && course.originalPrice > offerPrice && course.originalPrice > 0.0
                            val studentCountText = CourseCardHelpers.formatBengaliStudentCount(course)

                            Surface(
                                onClick = { onOpenCourse(course) },
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("section_hsc_course_card_${course.id}"),
                            ) {
                                Column {
                                    Box {
                                        EdAsyncImage(
                                            imageUrl = course.coverUrl,
                                            fallbackRes = R.drawable.img_course_cover,
                                            contentDescription = course.title,
                                            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(152.dp),
                                        )
                                        if (badgeText != null) {
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = Color(0xFFFF1744),
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(10.dp)
                                                    .testTag("section_hsc_discount_badge_${course.id}"),
                                            ) {
                                                Text(
                                                    text = badgeText,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                )
                                            }
                                        }
                                    }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalAlignment = Alignment.Start,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = course.title,
                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        if (course.category.isNotBlank()) {
                                            Text(
                                                text = course.category,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth(),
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
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            if (enrollment?.status == "active") {
                                                EdBadge("Enrolled · ${enrollment.progressPercent}%")
                                            }
                                        }
                                        Spacer(Modifier.height(2.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Text(
                                                    text = if (course.freeCourse && offerPrice <= 0.0) "FREE" else "৳${UrlUtils.formatBdt(offerPrice)}",
                                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = Color(0xFF1E7F47),
                                                )
                                                if (showStrike) {
                                                    Text(
                                                        text = "৳${UrlUtils.formatBdt(course.originalPrice)}",
                                                        style = MaterialTheme.typography.bodySmall.copy(
                                                            textDecoration = TextDecoration.LineThrough,
                                                        ),
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                            IconButton(onClick = { onToggleSave(course) }) {
                                                Icon(
                                                    imageVector = if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                                    contentDescription = if (saved) "Remove saved course" else "Save course",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                        Surface(
                            onClick = { onOpenCourse(course) },
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("section_course_card_${course.id}"),
                        ) {
                            Column {
                                Box {
                                    EdAsyncImage(
                                        imageUrl = course.coverUrl,
                                        fallbackRes = R.drawable.img_course_cover,
                                        contentDescription = course.title,
                                        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(152.dp),
                                    )
                                    EdBadge(
                                        text = if (course.freeCourse) "FREE" else "৳${course.price.toInt()} · PAID",
                                        containerColor = if (course.freeCourse) Color(0xFF1F7A46) else Color(0xFF18211C),
                                        contentColor = Color.White,
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(10.dp),
                                    )
                                    IconButton(
                                        onClick = { onToggleSave(course) },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp),
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = Color.White.copy(alpha = 0.90f),
                                        ) {
                                            Icon(
                                                imageVector = if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                                contentDescription = if (saved) "Remove saved course" else "Save course",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier
                                                    .padding(6.dp)
                                                    .size(20.dp),
                                            )
                                        }
                                    }
                                }
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = course.category,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = course.title,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "By ${course.instructor}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Rounded.Group,
                                                contentDescription = "Students",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = CourseCardHelpers.formatBengaliStudentCount(course),
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.testTag("section_course_student_count_${course.id}"),
                                            )
                                        }
                                        if (course.rating > 0.0) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Rounded.Star, null, Modifier.size(16.dp), Color(0xFFB8974A))
                                                Spacer(Modifier.width(3.dp))
                                                Text("%.1f".format(course.rating), style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                        if (enrollment?.status == "active") {
                                            EdBadge("Enrolled · ${enrollment.progressPercent}%")
                                        }
                                    }
                                }
                            }
                        }
                        }
                    }
                }
            }
        }
    }
}
