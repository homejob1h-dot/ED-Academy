package com.example.ui.screens.admin

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Pending
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AdminUserManagementFilters
import com.example.data.AdminUserRow
import com.example.data.Course
import com.example.data.Enrollment
import com.example.data.PaymentRequest
import com.example.data.UpdateVerification
import com.example.data.UserEnrollmentPaymentFilter
import com.example.data.UserProfile
import com.example.data.UserUpdateFilter
import com.example.ui.components.EdBadge
import com.example.util.UrlUtils

@Composable
fun AdminUserManagementTab(
    users: List<UserProfile>,
    courses: List<Course>,
    enrollments: List<Enrollment>,
    paymentRequests: List<PaymentRequest>,
    verifications: List<UpdateVerification>,
    currentCampaignId: String,
) {
    var searchQuery by remember { mutableStateOf("") }
    var updateFilter by remember { mutableStateOf(UserUpdateFilter.ALL) }
    var selectedCourseId by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf(UserEnrollmentPaymentFilter.ALL) }
    var selectedUserRow by remember { mutableStateOf<AdminUserRow?>(null) }

    val allRows = remember(users, enrollments, paymentRequests, verifications, currentCampaignId) {
        AdminUserManagementFilters.buildRows(
            users = users,
            enrollments = enrollments,
            paymentRequests = paymentRequests,
            verifications = verifications,
            currentCampaignId = currentCampaignId,
        )
    }

    val filteredRows = remember(allRows, searchQuery, updateFilter, selectedCourseId, statusFilter) {
        AdminUserManagementFilters.filterRows(
            rows = allRows,
            query = searchQuery,
            updateFilter = updateFilter,
            selectedCourseId = selectedCourseId,
            statusFilter = statusFilter,
        )
    }

    val activeDetail = selectedUserRow?.let { sel ->
        allRows.firstOrNull { it.user.userId == sel.user.userId } ?: sel
    }
    if (activeDetail != null) {
        AdminUserDetailView(
            row = activeDetail,
            courses = courses,
            onBack = { selectedUserRow = null },
        )
        return
    }

    val verifiedCount = remember(allRows) { allRows.count { it.isUpdateVerified } }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text("User Management", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EdBadge("Total: ${allRows.size}")
                EdBadge(
                    text = "Updated: $verifiedCount",
                    containerColor = Color(0xFFE8F5EC),
                    contentColor = Color(0xFF1F7A46),
                )
                EdBadge(
                    text = "Not Verified: ${allRows.size - verifiedCount}",
                    containerColor = Color(0xFFFFF4E0),
                    contentColor = Color(0xFF8A5400),
                )
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search name, email, phone, or UID...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_user_mgmt_search"),
            )
        }

        item {
            Text("Update Status", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(UserUpdateFilter.entries) { filter ->
                    FilterChip(
                        selected = updateFilter == filter,
                        onClick = { updateFilter = filter },
                        label = { Text(filter.label) },
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text("Enrollment / Payment Status", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(UserEnrollmentPaymentFilter.entries) { filter ->
                    FilterChip(
                        selected = statusFilter == filter,
                        onClick = { statusFilter = filter },
                        label = { Text(filter.label) },
                    )
                }
            }
            if (courses.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text("Course Filter", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = selectedCourseId.isBlank(),
                            onClick = { selectedCourseId = "" },
                            label = { Text("All Courses") },
                        )
                    }
                    items(courses, key = { "umc_${it.id}" }) { c ->
                        FilterChip(
                            selected = selectedCourseId == c.id,
                            onClick = { selectedCourseId = c.id },
                            label = { Text(c.title) },
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "Showing ${filteredRows.size} of ${allRows.size} users",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (filteredRows.isEmpty()) {
            item {
                Text(
                    text = "No matching users found.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        items(filteredRows, key = { it.user.userId }) { row ->
            val createdLabel = remember(row.user.createdAt) {
                row.user.createdAt?.let { UrlUtils.formatDateTime(it) } ?: "Not recorded"
            }
            val verifiedDateLabel = remember(row.latestVerification) {
                row.latestVerification?.verifiedAt?.let { UrlUtils.formatDateTime(it) }
            }
            Surface(
                onClick = { selectedUserRow = row },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_user_mgmt_row_${row.user.userId}"),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = row.user.fullName.ifBlank { "Unnamed User" },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.weight(1f),
                        )
                        EdBadge(
                            text = if (row.isUpdateVerified) "Verified / Updated" else "Not Verified",
                            containerColor = if (row.isUpdateVerified) Color(0xFFE8F5EC) else Color(0xFFFFF4E0),
                            contentColor = if (row.isUpdateVerified) Color(0xFF1F7A46) else Color(0xFF8A5400),
                        )
                    }
                    Text(
                        text = row.user.email.ifBlank { "No email" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (row.user.phone.isNotBlank()) {
                        Text(
                            text = "Phone: ${row.user.phone}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = "Active Courses: ${row.enrolledCount} · Joined: $createdLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (verifiedDateLabel != null) {
                        Text(
                            text = "Latest Verification: $verifiedDateLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (row.isUpdateVerified) Color(0xFF1F7A46) else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminUserDetailView(
    row: AdminUserRow,
    courses: List<Course>,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val courseTitles = remember(courses) { courses.associate { it.id to it.title } }
    val createdLabel = row.user.createdAt?.let { UrlUtils.formatDateTime(it) } ?: "Not recorded"
    val latestVerifDate = row.latestVerification?.verifiedAt?.let { UrlUtils.formatDateTime(it) } ?: "Not verified"

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to User List")
                }
                Spacer(Modifier.width(4.dp))
                Text("User Profile Details", style = MaterialTheme.typography.titleLarge)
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
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    DetailRow("1. Name", row.user.fullName.ifBlank { "Not provided" })
                    DetailRow("2. Email", row.user.email.ifBlank { "Not provided" })
                    DetailRow("3. Phone", row.user.phone.ifBlank { "Not available" })
                    DetailRow("4. Firebase UID", row.user.userId)
                    DetailRow("5. Account Created", createdLabel)
                    DetailRow("6. Active Purchased / Enrolled Courses", row.enrolledCount.toString())
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (row.isUpdateVerified) Icons.Rounded.CheckCircle else Icons.Rounded.Pending,
                            contentDescription = null,
                            tint = if (row.isUpdateVerified) Color(0xFF1F7A46) else Color(0xFF8A5400),
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (row.isUpdateVerified) {
                                "10. Update Status: Verified / Updated"
                            } else {
                                "10. Update Status: Not Verified / Not Updated"
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        )
                    }
                    DetailRow(
                        "11. Latest Verification Date",
                        buildString {
                            append(latestVerifDate)
                            row.latestVerification?.campaignId?.takeIf { it.isNotBlank() }?.let {
                                append(" (Campaign: $it)")
                            }
                        },
                    )
                }
            }
        }

        item {
            Text(
                "7 & 9. Enrolled Courses & Status (${row.enrollments.size})",
                style = MaterialTheme.typography.titleMedium,
            )
        }
        if (row.enrollments.isEmpty()) {
            item {
                Text(
                    "No enrollments recorded for this user.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(row.enrollments, key = { "eu_${it.id}_${it.courseId}" }) { e ->
                val title = e.courseTitle.ifBlank { courseTitles[e.courseId] ?: e.courseId }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Course ID: ${e.courseId} · Progress: ${e.progressPercent}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        EdBadge(
                            text = e.status.uppercase(),
                            containerColor = if (e.status == "active") Color(0xFFE8F5EC) else Color(0xFFFFF4E0),
                            contentColor = if (e.status == "active") Color(0xFF1F7A46) else Color(0xFF8A5400),
                        )
                    }
                }
            }
        }

        item {
            Text(
                "8. Payment Requests & Status (${row.paymentRequests.size})",
                style = MaterialTheme.typography.titleMedium,
            )
        }
        if (row.paymentRequests.isEmpty()) {
            item {
                Text(
                    "No payment requests submitted by this user.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(row.paymentRequests, key = { "pu_${it.id}" }) { p ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(p.courseTitle, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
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
                        Text(
                            text = "${p.methodName} · ৳${UrlUtils.formatBdt(p.amount)} BDT · TrxID: ${p.transactionId}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        if (p.couponCode.isNotBlank()) {
                            Text(
                                text = "Coupon: ${p.couponCode} (−৳${UrlUtils.formatBdt(p.discountAmount)} BDT)",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF1F7A46),
                            )
                        }
                        Text(
                            text = "Submitted: ${UrlUtils.formatDateTime(p.createdAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
        )
    }
}
