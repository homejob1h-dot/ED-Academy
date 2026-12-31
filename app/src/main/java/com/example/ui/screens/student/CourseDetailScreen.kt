package com.example.ui.screens.student

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.TextSnippet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.BookItem
import com.example.data.CouponItem
import com.example.data.Course
import com.example.data.CourseContentTypes
import com.example.data.CourseLesson
import com.example.data.Enrollment
import com.example.data.FeatureHelpers
import com.example.data.PaymentMethod
import com.example.data.PaymentRequest
import com.example.ui.components.EdAsyncImage
import com.example.ui.components.EdBadge
import com.example.util.UrlUtils
import com.example.viewmodel.StudentViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseDetailScreen(
    course: Course,
    viewModel: StudentViewModel,
    enrollment: Enrollment?,
    paymentRequests: List<PaymentRequest>,
    paymentMethods: List<PaymentMethod>,
    isSaved: Boolean,
    isAdmin: Boolean,
    onBack: () -> Unit,
    onOpenPdfBook: (BookItem) -> Unit,
    onOpenQuizzes: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val chapters by remember(course.id) { viewModel.observeChapters(course.id) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val lessons by remember(course.id) { viewModel.observeLessons(course.id) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val busy by viewModel.busy.collectAsStateWithLifecycle()

    val isEnrolled = isAdmin || enrollment?.status == "active"
    val pendingPayment = paymentRequests.firstOrNull { it.courseId == course.id && it.status == "pending" }
    val rejectedPayment = paymentRequests.firstOrNull { it.courseId == course.id && it.status == "rejected" }
    val protectedUrls by if (isEnrolled) {
        remember(course.id) { viewModel.observeLessonSecrets(course.id) }
            .collectAsStateWithLifecycle(initialValue = emptyMap())
    } else {
        remember { mutableStateOf(emptyMap()) }
    }

    var showPaymentDialog by remember { mutableStateOf(false) }
    var activeNoteLesson by remember { mutableStateOf<CourseLesson?>(null) }

    val publishedChapters = remember(chapters) {
        chapters.filter { it.status != "draft" }.sortedBy { it.orderIndex }
    }
    val draftChapterIds = remember(chapters) {
        chapters.filter { it.status == "draft" }.map { it.id }.toSet()
    }
    val allChapterIds = remember(chapters) { chapters.map { it.id }.toSet() }
    val visibleLessons = remember(lessons, draftChapterIds) {
        lessons.filter { it.status != "draft" && it.chapterId !in draftChapterIds }
            .sortedBy { it.orderIndex }
    }
    val lessonsByChapter = remember(visibleLessons) { visibleLessons.groupBy { it.chapterId } }
    val orphanLessons = remember(visibleLessons, allChapterIds) {
        visibleLessons.filter { it.chapterId !in allChapterIds }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Course Details") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("course_detail_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            viewModel.toggleSave(
                                itemType = "course",
                                refId = course.id,
                                title = course.title,
                                subtitle = course.instructor,
                                imageUrl = course.coverUrl,
                            )
                        },
                    ) {
                        Icon(
                            imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = "Save course",
                            tint = MaterialTheme.colorScheme.primary,
                        )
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                EdAsyncImage(
                    imageUrl = course.coverUrl,
                    fallbackRes = R.drawable.img_course_cover,
                    contentDescription = course.title,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp),
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EdBadge(course.category.ifBlank { "Course" })
                        EdBadge(
                            text = if (course.freeCourse) "FREE" else "৳${UrlUtils.formatBdt(course.price)}",
                            containerColor = if (course.freeCourse) MaterialTheme.colorScheme.primaryContainer else Color(0xFF18211C),
                            contentColor = if (course.freeCourse) MaterialTheme.colorScheme.primary else Color.White,
                        )
                    }
                    Text(course.title, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "Instructor: ${course.instructor}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (course.description.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = course.description,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }

            item {
                if (isEnrolled && enrollment != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Enrolled · ${enrollment.progressPercent}% complete",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { (enrollment.progressPercent / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                            )
                        }
                    }
                } else if (pendingPayment != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFFFFF4E0),
                        border = BorderStroke(1.dp, Color(0xFFE7C27D)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Payment Pending Verification",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color(0xFF8A5400),
                            )
                            Text(
                                text = buildString {
                                    append("TrxID: ${pendingPayment.transactionId}")
                                    if (pendingPayment.senderPhone.isNotBlank()) {
                                        append(" · From: ${pendingPayment.senderPhone}")
                                    }
                                    append(" (${pendingPayment.methodName}, ৳${UrlUtils.formatBdt(pendingPayment.amount)} BDT). Paid content unlocks once verified by an admin.")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF6B4204),
                            )
                        }
                    }
                } else if (course.freeCourse) {
                    Button(
                        onClick = { viewModel.enrollFreeCourse(course) },
                        enabled = !busy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("enroll_free_button"),
                    ) {
                        Text("Enroll Free Now")
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (rejectedPayment != null) {
                            Text(
                                text = "Previous payment rejected: ${rejectedPayment.rejectionReason.ifBlank { "Please resubmit valid payment details." }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        Button(
                            onClick = { showPaymentDialog = true },
                            enabled = !busy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("submit_payment_open_button"),
                        ) {
                            Icon(Icons.Rounded.Payments, null, Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Buy Course · Pay ৳${UrlUtils.formatBdt(course.price)}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                }
            }

            if (course.courseIncludes.any { it.isNotBlank() }) {
                item(key = "course_includes_section") {
                    val cleanIncludes = remember(course.courseIncludes) {
                        course.courseIncludes.map { it.trim() }.filter { it.isNotEmpty() }
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("course_includes_section"),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "এই কোর্সে যা যা থাকছে",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            cleanIncludes.forEachIndexed { idx, includeItem ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("course_include_item_$idx"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = Color(0xFF1E7F47),
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = includeItem,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Course Curriculum (${visibleLessons.size} items)",
                    style = MaterialTheme.typography.titleLarge,
                )
            }

            if (publishedChapters.isEmpty() && orphanLessons.isEmpty()) {
                item {
                    Text(
                        text = "No published chapters or content yet. Check back soon as the instructor publishes content.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                publishedChapters.forEach { chapter ->
                    val chapterItems = lessonsByChapter[chapter.id] ?: emptyList()
                    item(key = "ch_header_${chapter.id}") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                        ) {
                            Text(
                                text = chapter.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "${chapterItems.size} items",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (chapterItems.isEmpty()) {
                        item(key = "ch_empty_${chapter.id}") {
                            Text(
                                text = "No published content in this chapter yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        items(chapterItems, key = { it.id }) { lesson ->
                            val unlocked = isEnrolled || lesson.previewFree
                            val resolvedUrl = if (unlocked) {
                                protectedUrls[lesson.id]?.takeIf { it.isNotBlank() } ?: lesson.contentUrl
                            } else {
                                ""
                            }
                            StudentCourseContentCard(
                                lesson = lesson,
                                unlocked = unlocked,
                                accessibleUrl = resolvedUrl,
                                isEnrolled = isEnrolled && enrollment != null,
                                completed = enrollment?.completedLessonIds?.contains(lesson.id) == true,
                                onToggleComplete = {
                                    if (enrollment != null) {
                                        viewModel.toggleLessonComplete(enrollment, lesson.id, visibleLessons.size)
                                    }
                                },
                                onClick = {
                                    if (!unlocked) {
                                        val msg = if (course.freeCourse) {
                                            "এই ক্লাসটি দেখতে কোর্সটিতে এনরোল করুন।"
                                        } else {
                                            "এই ক্লাসটি দেখতে কোর্সটি কিনে এনরোল করুন।"
                                        }
                                        viewModel.showFeedback(msg)
                                    } else if (resolvedUrl.isNotBlank()) {
                                        UrlUtils.openExternalUrl(context, resolvedUrl)
                                            .onFailure { err ->
                                                viewModel.showFeedback(
                                                    err.message ?: "Unable to open this link. Access may be restricted by the hosting platform."
                                                )
                                            }
                                    } else when (lesson.lessonType) {
                                        "quiz" -> onOpenQuizzes()
                                        "note" -> activeNoteLesson = lesson
                                        else -> if (lesson.bodyText.isNotBlank()) {
                                            activeNoteLesson = lesson
                                        } else {
                                            viewModel.showFeedback("No link is available for this content item yet.")
                                        }
                                    }
                                },
                            )
                        }
                    }
                }

                if (orphanLessons.isNotEmpty()) {
                    item(key = "ch_header_legacy") {
                        Text(
                            text = if (publishedChapters.isEmpty()) "Lessons" else "Additional Lessons",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    items(orphanLessons, key = { it.id }) { lesson ->
                        val unlocked = isEnrolled || lesson.previewFree
                        val resolvedUrl = if (unlocked) {
                            protectedUrls[lesson.id]?.takeIf { it.isNotBlank() } ?: lesson.contentUrl
                        } else {
                            ""
                        }
                        StudentCourseContentCard(
                            lesson = lesson,
                            unlocked = unlocked,
                            accessibleUrl = resolvedUrl,
                            isEnrolled = isEnrolled && enrollment != null,
                            completed = enrollment?.completedLessonIds?.contains(lesson.id) == true,
                            onToggleComplete = {
                                if (enrollment != null) {
                                    viewModel.toggleLessonComplete(enrollment, lesson.id, visibleLessons.size)
                                }
                            },
                            onClick = {
                                if (!unlocked) {
                                    val msg = if (course.freeCourse) {
                                        "এই ক্লাসটি দেখতে কোর্সটিতে এনরোল করুন।"
                                    } else {
                                        "এই ক্লাসটি দেখতে কোর্সটি কিনে এনরোল করুন।"
                                    }
                                    viewModel.showFeedback(msg)
                                } else if (resolvedUrl.isNotBlank()) {
                                    UrlUtils.openExternalUrl(context, resolvedUrl)
                                        .onFailure { err ->
                                            viewModel.showFeedback(
                                                err.message ?: "Unable to open this link. Access may be restricted by the hosting platform."
                                            )
                                        }
                                } else when (lesson.lessonType) {
                                    "quiz" -> onOpenQuizzes()
                                    "note" -> activeNoteLesson = lesson
                                    else -> if (lesson.bodyText.isNotBlank()) {
                                        activeNoteLesson = lesson
                                    } else {
                                        viewModel.showFeedback("No link is available for this content item yet.")
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    if (showPaymentDialog) {
        PaymentRequestDialog(
            course = course,
            methods = paymentMethods,
            busy = busy,
            onDismiss = { showPaymentDialog = false },
            onValidateCoupon = { rawCode, onSuccess, onError ->
                viewModel.validateCoupon(rawCode, course, onSuccess, onError)
            },
            onSubmit = { method, senderPhone, trxId, couponCode, onSuccess, onError ->
                viewModel.submitPaymentRequest(
                    course = course,
                    method = method,
                    senderPhone = senderPhone,
                    transactionId = trxId,
                    couponCode = couponCode,
                    onSuccess = onSuccess,
                    onError = onError,
                )
            },
        )
    }

    activeNoteLesson?.let { lesson ->
        AlertDialog(
            onDismissRequest = { activeNoteLesson = null },
            title = { Text(lesson.title) },
            text = {
                Text(
                    lesson.bodyText.ifBlank { "No text content provided for this lesson." },
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(onClick = { activeNoteLesson = null }) { Text("Close") }
            },
        )
    }
}

@Composable
private fun PaymentRequestDialog(
    course: Course,
    methods: List<PaymentMethod>,
    busy: Boolean,
    onDismiss: () -> Unit,
    onValidateCoupon: (
        rawCode: String,
        onSuccess: (CouponItem) -> Unit,
        onError: (String) -> Unit,
    ) -> Unit,
    onSubmit: (
        method: PaymentMethod,
        senderPhone: String,
        trxId: String,
        couponCode: String?,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) -> Unit,
) {
    val context = LocalContext.current
    var selectedMethod by remember(methods) { mutableStateOf(methods.firstOrNull()) }
    var senderPhone by remember { mutableStateOf("") }
    var trxId by remember { mutableStateOf("") }
    var couponInput by remember { mutableStateOf("") }
    var appliedCoupon by remember { mutableStateOf<CouponItem?>(null) }
    var couponError by remember { mutableStateOf<String?>(null) }
    var phoneError by remember { mutableStateOf<String?>(null) }
    var trxError by remember { mutableStateOf<String?>(null) }
    var submitError by remember { mutableStateOf<String?>(null) }
    var copiedMessage by remember { mutableStateOf<String?>(null) }
    var submittedSuccess by remember { mutableStateOf(false) }

    val discountAmount = appliedCoupon?.discountAmount ?: 0.0
    val finalPayable = remember(course.price, discountAmount) {
        FeatureHelpers.computeFinalPayable(course.price, discountAmount)
    }
    val formattedOriginal = remember(course.price) { UrlUtils.formatBdt(course.price) }
    val formattedDiscount = remember(discountAmount) { UrlUtils.formatBdt(discountAmount) }
    val formattedPrice = remember(finalPayable) { UrlUtils.formatBdt(finalPayable) }

    if (submittedSuccess) {
        val m = selectedMethod
        AlertDialog(
            onDismissRequest = onDismiss,
            title = null,
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Payment submitted successfully",
                        tint = Color(0xFF1F7A46),
                        modifier = Modifier.size(64.dp),
                    )
                    Text(
                        text = "Payment Submitted Successfully",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF1F7A46),
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "Your payment request is waiting for Admin verification. Paid course content will unlock automatically once approved.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text("Course: ${course.title}", style = MaterialTheme.typography.bodySmall)
                            if (appliedCoupon != null) {
                                Text("Original Price: ৳$formattedOriginal BDT", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "Coupon (${appliedCoupon!!.code}): -৳$formattedDiscount BDT",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF1F7A46),
                                )
                            }
                            Text("Amount: ৳$formattedPrice BDT", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
                            if (m != null) {
                                Text("Method: ${m.name} (${m.accountType})", style = MaterialTheme.typography.bodySmall)
                            }
                            Text("Sender Phone: ${senderPhone.trim()}", style = MaterialTheme.typography.bodySmall)
                            Text("Transaction ID: ${trxId.trim()}", style = MaterialTheme.typography.bodySmall)
                            Text("Status: Pending Verification", style = MaterialTheme.typography.labelSmall, color = Color(0xFF8A5400))
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("payment_success_done_button"),
                ) {
                    Text("Done")
                }
            },
        )
        return
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Buy Course") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Read-only prominent payable amount sourced strictly from the course price & backend-validated coupon.
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp, horizontal = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "Final Payable Amount (BDT)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = "৳$formattedPrice",
                            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("payment_payable_amount"),
                        )
                        if (appliedCoupon != null) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Original: ৳$formattedOriginal  ·  Discount (${appliedCoupon!!.code}): -৳$formattedDiscount",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF1E7F47),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("payment_coupon_breakdown"),
                            )
                        }
                        Text(
                            text = course.title,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                // Coupon / Promo Code Section
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("Coupon / Promo Code", style = MaterialTheme.typography.labelLarge)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            OutlinedTextField(
                                value = couponInput,
                                onValueChange = {
                                    couponInput = it
                                    if (couponError != null) couponError = null
                                    if (appliedCoupon != null && FeatureHelpers.normalizeCouponCode(it) != appliedCoupon?.code) {
                                        appliedCoupon = null
                                    }
                                },
                                placeholder = { Text("Enter coupon code") },
                                singleLine = true,
                                enabled = !busy,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("payment_coupon_input"),
                            )
                            if (appliedCoupon != null) {
                                OutlinedButton(
                                    onClick = {
                                        appliedCoupon = null
                                        couponInput = ""
                                        couponError = null
                                    },
                                    enabled = !busy,
                                    modifier = Modifier.testTag("payment_coupon_remove_button"),
                                ) { Text("Remove") }
                            } else {
                                Button(
                                    onClick = {
                                        couponError = null
                                        submitError = null
                                        onValidateCoupon(
                                            couponInput,
                                            { validCoupon ->
                                                appliedCoupon = validCoupon
                                                couponInput = validCoupon.code
                                                couponError = null
                                            },
                                            { errMsg ->
                                                appliedCoupon = null
                                                couponError = errMsg
                                            },
                                        )
                                    },
                                    enabled = !busy && couponInput.isNotBlank(),
                                    modifier = Modifier.testTag("payment_coupon_apply_button"),
                                ) { Text("Apply") }
                            }
                        }
                        if (couponError != null) {
                            Text(
                                text = couponError!!,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.testTag("payment_coupon_error"),
                            )
                        } else if (appliedCoupon != null) {
                            Text(
                                text = "Coupon ${appliedCoupon!!.code} applied! You save ৳$formattedDiscount.",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF1E7F47),
                            )
                        }
                    }
                }

                if (methods.isEmpty()) {
                    Text(
                        "No payment methods are active yet. Please ask the administrator to configure payment methods.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else {
                    Text("Select Payment Method", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(methods, key = { it.id }) { m ->
                            FilterChip(
                                selected = selectedMethod?.id == m.id,
                                onClick = {
                                    selectedMethod = m
                                    copiedMessage = null
                                },
                                leadingIcon = {
                                    if (UrlUtils.isHttpUrl(m.logoUrl)) {
                                        EdAsyncImage(
                                            imageUrl = m.logoUrl,
                                            fallbackRes = R.drawable.ic_ed_academy_mark,
                                            contentDescription = m.name,
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.AccountBalanceWallet,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                },
                                label = { Text(m.name) },
                                modifier = Modifier.testTag("payment_method_chip_${m.id}"),
                            )
                        }
                    }

                    selectedMethod?.let { m ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (UrlUtils.isHttpUrl(m.logoUrl)) {
                                        EdAsyncImage(
                                            imageUrl = m.logoUrl,
                                            fallbackRes = R.drawable.ic_ed_academy_mark,
                                            contentDescription = m.name,
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.size(28.dp),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.AccountBalanceWallet,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                    Text(
                                        text = m.name,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    )
                                    if (m.accountType.isNotBlank()) {
                                        EdBadge(text = m.accountType)
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Account Number",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = m.accountNumber,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            clipboard.setPrimaryClip(
                                                ClipData.newPlainText("Payment Account Number", m.accountNumber)
                                            )
                                            copiedMessage = "Account number copied"
                                        },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("copy_payment_number_button"),
                                    ) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy account number", modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Copy")
                                    }
                                }
                                copiedMessage?.let { msg ->
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF1F7A46),
                                    )
                                }
                                if (m.instructions.isNotBlank()) {
                                    Text(
                                        text = m.instructions,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = senderPhone,
                        onValueChange = {
                            senderPhone = it
                            if (phoneError != null) phoneError = null
                            if (submitError != null) submitError = null
                        },
                        label = { Text("Sender's Phone Number") },
                        placeholder = { Text("e.g., 017XXXXXXXX") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        isError = phoneError != null,
                        supportingText = phoneError?.let { err -> { Text(err) } },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("payment_sender_phone_input"),
                    )

                    OutlinedTextField(
                        value = trxId,
                        onValueChange = {
                            trxId = it
                            if (trxError != null) trxError = null
                            if (submitError != null) submitError = null
                        },
                        label = { Text("Transaction ID (TrxID)") },
                        placeholder = { Text("Enter Transaction ID") },
                        isError = trxError != null,
                        supportingText = trxError?.let { err -> { Text(err) } },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("payment_trx_id_input"),
                    )

                    submitError?.let { err ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancel") }
        },
        confirmButton = {
            Button(
                onClick = {
                    val m = selectedMethod ?: return@Button
                    val pErr = UrlUtils.validateSenderPhone(senderPhone)
                    val tErr = if (trxId.trim().length < 3) "Please enter a valid Transaction ID." else null
                    phoneError = pErr
                    trxError = tErr
                    if (pErr != null || tErr != null) return@Button
                    submitError = null
                    onSubmit(
                        m,
                        senderPhone.trim(),
                        trxId.trim(),
                        appliedCoupon?.code,
                        { submittedSuccess = true },
                        { errMsg -> submitError = errMsg },
                    )
                },
                enabled = !busy && selectedMethod != null,
                modifier = Modifier.testTag("submit_payment_button"),
            ) {
                Text(if (busy) "Submitting..." else "Submit")
            }
        },
    )
}

@Composable
private fun StudentCourseContentCard(
    lesson: CourseLesson,
    unlocked: Boolean,
    accessibleUrl: String,
    isEnrolled: Boolean,
    completed: Boolean,
    onToggleComplete: () -> Unit,
    onClick: () -> Unit,
) {
    val platform = remember(accessibleUrl) {
        if (unlocked && accessibleUrl.isNotBlank()) UrlUtils.detectPlatformLabel(accessibleUrl) else ""
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = when {
                    !unlocked -> Icons.Rounded.Lock
                    lesson.lessonType == CourseContentTypes.VIDEO -> Icons.Rounded.PlayCircle
                    lesson.lessonType == CourseContentTypes.PDF -> Icons.Rounded.PictureAsPdf
                    lesson.lessonType == CourseContentTypes.IMAGE -> Icons.Rounded.Image
                    lesson.lessonType == CourseContentTypes.LINK -> Icons.Rounded.Link
                    lesson.lessonType == "quiz" -> Icons.Rounded.Quiz
                    else -> Icons.Rounded.TextSnippet
                },
                contentDescription = if (!unlocked) "Locked content" else null,
                tint = if (unlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(26.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(lesson.title, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (lesson.previewFree) {
                        EdBadge(
                            text = "FREE",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.primary,
                        )
                    } else if (!unlocked) {
                        EdBadge(
                            text = "LOCKED",
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = buildString {
                            append(CourseContentTypes.label(lesson.lessonType))
                            if (platform.isNotBlank()) append(" · $platform")
                            if (lesson.durationMinutes > 0) append(" · ${lesson.durationMinutes} min")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (lesson.bodyText.isNotBlank()) {
                    Text(
                        text = lesson.bodyText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                    )
                }
            }
            if (unlocked && accessibleUrl.isNotBlank()) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = "Opens external link",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .size(18.dp),
                )
            }
            if (isEnrolled) {
                IconButton(onClick = onToggleComplete) {
                    Icon(
                        imageVector = if (completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = if (completed) "Mark incomplete" else "Mark complete",
                        tint = if (completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    )
                }
            }
        }
    }
}
