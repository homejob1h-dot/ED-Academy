package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AccessControlHelpers
import com.example.data.Course

/**
 * Reusable searchable multi-course "Unlock Access Options" selector.
 * Supports OR-based access: purchasing/enrolling in ANY selected course unlocks the content.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MultiCourseAccessSelector(
    label: String,
    accessType: String,
    onAccessChange: (String) -> Unit,
    selectedCourseIds: List<String>,
    onSelectedCoursesChange: (List<String>) -> Unit,
    courses: List<Course>,
) {
    var searchQuery by remember { mutableStateOf("") }
    val cleanSelected = remember(selectedCourseIds) {
        AccessControlHelpers.mergeCourseIds("", selectedCourseIds)
    }
    val courseById = remember(courses) { courses.associateBy { it.id } }
    val filteredCourses = remember(courses, searchQuery) {
        val q = searchQuery.trim()
        if (q.isBlank()) courses
        else courses.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.category.contains(q, ignoreCase = true)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                label = { Text("Paid (Multi-Option Unlock)") },
            )
        }

        if (accessType == "paid") {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "Unlock Access Options (OR rule)",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        if (courses.isEmpty()) {
                            "Create a paid course/package first so students can purchase access."
                        } else {
                            "Select one or more courses/packages. Students unlock this content by enrolling in ANY selected option."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    if (cleanSelected.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            cleanSelected.forEach { cid ->
                                val c = courseById[cid]
                                val chipLabel = if (c != null) {
                                    "${c.title} (৳${c.price.toInt()})"
                                } else {
                                    cid
                                }
                                InputChip(
                                    selected = true,
                                    onClick = {
                                        onSelectedCoursesChange(cleanSelected.filterNot { it == cid })
                                    },
                                    label = { Text(chipLabel, style = MaterialTheme.typography.labelSmall) },
                                    trailingIcon = {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Remove option",
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                    modifier = Modifier.testTag("unlock_option_chip_$cid"),
                                )
                            }
                        }
                    } else {
                        Text(
                            "No unlock package selected (Admin Only until you select at least one option).",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    if (courses.isNotEmpty()) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search course or package...") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            filteredCourses.take(8).forEach { c ->
                                val isSelected = c.id in cleanSelected
                                Surface(
                                    onClick = {
                                        val next = if (isSelected) {
                                            cleanSelected.filterNot { it == c.id }
                                        } else {
                                            AccessControlHelpers.mergeCourseIds("", cleanSelected + c.id)
                                        }
                                        onSelectedCoursesChange(next)
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("toggle_unlock_course_${c.id}"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (isSelected) Icons.Rounded.Check else Icons.Rounded.Add,
                                            contentDescription = null,
                                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(c.title, style = MaterialTheme.typography.bodySmall)
                                            Text(
                                                "৳${c.price.toInt()} · ${c.category}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                            if (filteredCourses.isEmpty()) {
                                Text(
                                    "No matching courses found.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
