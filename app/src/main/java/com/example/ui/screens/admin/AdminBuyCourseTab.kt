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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Course
import com.example.data.PaymentRequest
import com.example.data.UserProfile
import com.example.ui.components.EdAsyncImage
import com.example.ui.components.EdBadge
import com.example.util.UrlUtils
import com.example.viewmodel.AdminViewModel

private enum class BuyCourseStatusFilter(val statusKey: String, val label: String) {
    PENDING("pending", "Pending"),
    APPROVED("approved", "Approved"),
    REJECTED("rejected", "Rejected"),
}

@Composable
fun AdminBuyCourseTab(
    viewModel: AdminViewModel,
    paymentRequests: List<PaymentRequest>,
    users: List<UserProfile>,
    courses: List<Course>,
    busy: Boolean,
) {
    val context = LocalContext.current
    var selectedFilter by remember { mutableStateOf(BuyCourseStatusFilter.PENDING) }
    var detailTarget by remember { mutableStateOf<PaymentRequest?>(null) }
    var rejectTarget by remember { mutableStateOf<PaymentRequest?>(null) }
    var rejectReason by remember { mutableStateOf("") }

    val usersById = remember(users) { users.associateBy { it.userId } }
    val coursesById = remember(courses) { courses.associateBy { it.id } }

    val pendingCount = remember(paymentRequests) { paymentRequests.count { it.status == "pending" } }
    val approvedCount = remember(paymentRequests) { paymentRequests.count { it.status == "approved" } }
    val rejectedCount = remember(paymentRequests) { paymentRequests.count { it.status == "rejected" } }

    val filteredRequests = remember(paymentRequests, selectedFilter) {
        paymentRequests.filter { it.status.equals(selectedFilter.statusKey, ignoreCase = true) }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.ReceiptLong,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(8.dp))
                Text("Buy Course", style = MaterialTheme.typography.titleLarge)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Review and approve or reject paid course purchase requests submitted by students.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                BuyCourseSummaryCard(
                    label = "Pending",
                    count = pendingCount,
                    containerColor = Color(0xFFFFF4E0),
                    contentColor = Color(0xFF8A5400),
                    modifier = Modifier.weight(1f),
                )
                BuyCourseSummaryCard(
                    label = "Approved",
                    count = approvedCount,
                    containerColor = Color(0xFFE8F5EC),
                    contentColor = Color(0xFF1F7A46),
                    modifier = Modifier.weight(1f),
                )
                BuyCourseSummaryCard(
                    label = "Rejected",
                    count = rejectedCount,
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(BuyCourseStatusFilter.entries) { filter ->
                    val count = when (filter) {
                        BuyCourseStatusFilter.PENDING -> pendingCount
                        BuyCourseStatusFilter.APPROVED -> approvedCount
                        BuyCourseStatusFilter.REJECTED -> rejectedCount
                    }
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text("${filter.label} ($count)") },
                        modifier = Modifier.testTag("buy_course_filter_${filter.statusKey}"),
                    )
                }
            }
        }

        if (filteredRequests.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "No ${selectedFilter.label.lowercase()} course purchase requests found.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        } else {
            items(filteredRequests, key = { it.id }) { req ->
                val user = usersById[req.userId]
                val course = coursesById[req.courseId]
                val studentName = req.studentName.ifBlank { user?.fullName.orEmpty() }.ifBlank { "Student" }
                val studentEmail = req.studentEmail.ifBlank { user?.email.orEmpty() }
                val studentPhone = user?.phone.orEmpty()
                val courseTitle = req.courseTitle.ifBlank { course?.title.orEmpty() }.ifBlank { req.courseId }
                val coursePrice = resolveCoursePrice(req, course)
                val dateLabel = remember(req.createdAt) { UrlUtils.formatDateTime(req.createdAt) }
                val hasCoupon = req.couponCode.isNotBlank() || req.discountAmount > 0.0
                val hasProof = UrlUtils.isHttpUrl(req.proofUrl)

                Surface(
                    onClick = { detailTarget = req },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = if (req.status == "pending") 1.5.dp else 1.dp,
                        color = if (req.status == "pending") {
                            Color(0xFFE7C27D)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("buy_course_request_${req.id}"),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = courseTitle,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            BuyCourseStatusBadge(req.status)
                        }

                        Text(
                            text = "Course ID: ${req.courseId}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Text(
                            text = "Student: $studentName",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        )
                        if (studentEmail.isNotBlank()) {
                            Text(
                                text = "Email: $studentEmail",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (studentPhone.isNotBlank()) {
                            Text(
                                text = "Phone: $studentPhone",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = "UID: ${req.userId}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Course Price: ৳${UrlUtils.formatBdt(coursePrice)}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text(
                                text = "Payable: ৳${UrlUtils.formatBdt(req.amount)} BDT",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (hasCoupon) {
                            Text(
                                text = buildString {
                                    append("Coupon: ")
                                    append(req.couponCode.ifBlank { "Applied" })
                                    append(" (−৳${UrlUtils.formatBdt(req.discountAmount)} BDT)")
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color(0xFF1F7A46),
                            )
                        }

                        Text(
                            text = "Method: ${req.methodName} · TrxID: ${req.transactionId}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        )
                        if (req.senderPhone.isNotBlank()) {
                            Text(
                                text = "Sender Number: ${req.senderPhone}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = "Requested: $dateLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        if (hasProof) {
                            EdAsyncImage(
                                imageUrl = req.proofUrl,
                                fallbackRes = R.drawable.ic_ed_academy_mark,
                                contentDescription = "Payment proof screenshot",
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp),
                            )
                        }

                        if (req.status == "rejected" && req.rejectionReason.isNotBlank()) {
                            Text(
                                text = "Rejection Reason: ${req.rejectionReason}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }

                        if (req.status == "pending") {
                            Spacer(Modifier.height(2.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { viewModel.approvePayment(req) },
                                    enabled = !busy,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F7A46)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("buy_course_approve_${req.id}"),
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Approve")
                                }
                                OutlinedButton(
                                    onClick = {
                                        rejectTarget = req
                                        rejectReason = ""
                                    },
                                    enabled = !busy,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("buy_course_reject_${req.id}"),
                                ) {
                                    Icon(Icons.Rounded.Close, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Reject", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    detailTarget?.let { req ->
        val user = usersById[req.userId]
        val course = coursesById[req.courseId]
        val studentName = req.studentName.ifBlank { user?.fullName.orEmpty() }.ifBlank { "Student" }
        val studentEmail = req.studentEmail.ifBlank { user?.email.orEmpty() }.ifBlank { "Not provided" }
        val studentPhone = user?.phone.orEmpty().ifBlank { "Not provided" }
        val courseTitle = req.courseTitle.ifBlank { course?.title.orEmpty() }.ifBlank { req.courseId }
        val coursePrice = resolveCoursePrice(req, course)
        val dateLabel = remember(req.createdAt) { UrlUtils.formatDateTime(req.createdAt) }
        val hasCoupon = req.couponCode.isNotBlank() || req.discountAmount > 0.0
        val hasProof = UrlUtils.isHttpUrl(req.proofUrl)

        AlertDialog(
            onDismissRequest = { detailTarget = null },
            title = { Text("Course Purchase Details") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    BuyCourseStatusBadge(req.status)
                    Spacer(Modifier.height(2.dp))
                    BuyCourseDetailRow("Student Name", studentName)
                    BuyCourseDetailRow("Student Email", studentEmail)
                    BuyCourseDetailRow("Student Phone", studentPhone)
                    BuyCourseDetailRow("Firebase UID", req.userId)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    BuyCourseDetailRow("Course Name", courseTitle)
                    BuyCourseDetailRow("Course ID", req.courseId)
                    BuyCourseDetailRow("Course Price", "৳${UrlUtils.formatBdt(coursePrice)} BDT")
                    if (hasCoupon) {
                        BuyCourseDetailRow(
                            "Coupon Discount",
                            "${req.couponCode.ifBlank { "Applied" }} (−৳${UrlUtils.formatBdt(req.discountAmount)} BDT)",
                        )
                    }
                    BuyCourseDetailRow("Final Payable Amount", "৳${UrlUtils.formatBdt(req.amount)} BDT")
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    BuyCourseDetailRow("Payment Method", req.methodName.ifBlank { "Not provided" })
                    BuyCourseDetailRow("Sender Number", req.senderPhone.ifBlank { "Not provided" })
                    BuyCourseDetailRow("Transaction ID", req.transactionId.ifBlank { "Not provided" })
                    BuyCourseDetailRow("Request Date & Time", dateLabel)
                    if (hasProof) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Payment Proof",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        EdAsyncImage(
                            imageUrl = req.proofUrl,
                            fallbackRes = R.drawable.ic_ed_academy_mark,
                            contentDescription = "Uploaded payment proof",
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp),
                        )
                        OutlinedButton(
                            onClick = { UrlUtils.openExternalUrl(context, req.proofUrl) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.OpenInNew, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open Proof Image")
                        }
                    } else {
                        BuyCourseDetailRow("Payment Proof", "Not provided")
                    }
                    if (req.status == "rejected" && req.rejectionReason.isNotBlank()) {
                        BuyCourseDetailRow("Rejection Reason", req.rejectionReason)
                    }
                }
            },
            dismissButton = {
                if (req.status == "pending") {
                    TextButton(
                        onClick = {
                            rejectTarget = req
                            rejectReason = ""
                            detailTarget = null
                        },
                    ) { Text("Reject", color = MaterialTheme.colorScheme.error) }
                } else {
                    TextButton(onClick = { detailTarget = null }) { Text("Close") }
                }
            },
            confirmButton = {
                if (req.status == "pending") {
                    Button(
                        onClick = {
                            viewModel.approvePayment(req)
                            detailTarget = null
                        },
                        enabled = !busy,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F7A46)),
                    ) { Text("Approve") }
                }
            },
        )
    }

    rejectTarget?.let { req ->
        AlertDialog(
            onDismissRequest = { rejectTarget = null },
            title = { Text("Reject Course Purchase") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Rejecting this request for ${req.courseTitle} will NOT grant course access. The request history will be preserved.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = rejectReason,
                        onValueChange = { rejectReason = it },
                        label = { Text("Rejection Reason (Optional)") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            dismissButton = { TextButton(onClick = { rejectTarget = null }) { Text("Cancel") } },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.rejectPayment(req, rejectReason)
                        rejectTarget = null
                    },
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Confirm Reject") }
            },
        )
    }
}

private fun resolveCoursePrice(req: PaymentRequest, course: Course?): Double = when {
    req.originalAmount > 0.0 -> req.originalAmount
    req.couponCode.isNotBlank() || req.discountAmount > 0.0 -> req.amount + req.discountAmount
    course != null && course.price > 0.0 -> course.price
    else -> req.amount
}

@Composable
private fun BuyCourseSummaryCard(
    label: String,
    count: Int,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = contentColor,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
            )
        }
    }
}

@Composable
private fun BuyCourseStatusBadge(status: String) {
    EdBadge(
        text = status.uppercase(),
        containerColor = when (status) {
            "approved" -> Color(0xFFE8F5EC)
            "rejected" -> MaterialTheme.colorScheme.errorContainer
            else -> Color(0xFFFFF4E0)
        },
        contentColor = when (status) {
            "approved" -> Color(0xFF1F7A46)
            "rejected" -> MaterialTheme.colorScheme.onErrorContainer
            else -> Color(0xFF8A5400)
        },
    )
}

@Composable
private fun BuyCourseDetailRow(label: String, value: String) {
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
