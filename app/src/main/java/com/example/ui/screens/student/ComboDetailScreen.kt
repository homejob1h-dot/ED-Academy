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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BookItem
import com.example.data.ComboAccess
import com.example.data.ComboOffer
import com.example.data.ComboPurchase
import com.example.data.Course
import com.example.data.FeatureHelpers
import com.example.data.NoteItem
import com.example.data.PaymentMethod
import com.example.data.QuizItem
import com.example.ui.components.EdAsyncImage
import com.example.ui.components.EdBadge
import com.example.util.UrlUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComboDetailScreen(
    combo: ComboOffer,
    courses: List<Course>,
    notes: List<NoteItem>,
    quizzes: List<QuizItem>,
    books: List<BookItem>,
    paymentMethods: List<PaymentMethod>,
    comboAccess: ComboAccess?,
    comboPurchases: List<ComboPurchase>,
    busy: Boolean,
    isAdmin: Boolean,
    onBack: () -> Unit,
    onOpenCourse: (Course) -> Unit,
    onOpenNotes: () -> Unit,
    onOpenQuiz: (QuizItem) -> Unit,
    onOpenBook: (BookItem) -> Unit,
    onSubmitPurchase: (
        method: PaymentMethod,
        senderPhone: String,
        transactionId: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) -> Unit,
) {
    BackHandler(onBack = onBack)
    var showPayDialog by remember { mutableStateOf(false) }

    val isOwned = isAdmin || comboAccess?.status == "active"
    val myPurchases = remember(comboPurchases, combo.id) {
        comboPurchases.filter { it.comboId == combo.id }
    }
    val hasPending = myPurchases.any { it.status == "pending" }
    val latestRejected = myPurchases.firstOrNull { it.status == "rejected" }

    val includedCourses = remember(courses, combo.courseIds) {
        courses.filter { it.id in combo.courseIds }
    }
    val includedNotes = remember(notes, combo.noteIds) {
        notes.filter { it.id in combo.noteIds }
    }
    val includedQuizzes = remember(quizzes, combo.quizIds) {
        quizzes.filter { it.id in combo.quizIds }
    }
    val includedBooks = remember(books, combo.bookIds) {
        books.filter { it.id in combo.bookIds }
    }

    val badge = FeatureHelpers.resolveComboDiscountLabel(combo)
    val savings = FeatureHelpers.computeComboSavings(combo.originalPrice, combo.offerPrice)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Combo Offer", maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 3.dp,
                shadowElevation = 6.dp,
                color = MaterialTheme.colorScheme.surface,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "৳${UrlUtils.formatBdt(combo.offerPrice)}",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            if (combo.originalPrice > combo.offerPrice) {
                                Text(
                                    text = "৳${UrlUtils.formatBdt(combo.originalPrice)}",
                                    style = MaterialTheme.typography.bodyMedium.copy(textDecoration = TextDecoration.LineThrough),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (savings > 0.0) {
                            Text(
                                text = "আপনি সাশ্রয় করছেন ৳${UrlUtils.formatBdt(savings)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF176036),
                            )
                        }
                    }
                    when {
                        isOwned -> {
                            EdBadge("UNLOCKED", Color(0xFFE8F5EC), Color(0xFF1F7A46))
                        }
                        hasPending -> {
                            EdBadge("PENDING APPROVAL", Color(0xFFFFF4E0), Color(0xFF8A5400))
                        }
                        else -> {
                            Button(
                                onClick = { showPayDialog = true },
                                enabled = !busy && combo.status == "active",
                                modifier = Modifier.testTag("buy_combo_button"),
                            ) {
                                Text(if (combo.status == "active") "Buy Combo" else "Unavailable")
                            }
                        }
                    }
                }
            }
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
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f), RoundedCornerShape(18.dp)),
                ) {
                    if (combo.thumbnailUrl.isNotBlank()) {
                        EdAsyncImage(
                            imageUrl = combo.thumbnailUrl,
                            fallbackRes = R.drawable.img_course_cover,
                            contentDescription = combo.title,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Inventory2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.align(Alignment.Center).size(56.dp),
                        )
                    }
                    if (badge != null) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFFFF1744),
                            modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                        ) {
                            Text(
                                text = badge,
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }

            item {
                Text(combo.title, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
                if (combo.description.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = combo.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (isOwned) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFE8F5EC),
                        border = BorderStroke(1.dp, Color(0xFF9ACCB0)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CheckCircle, null, tint = Color(0xFF1F7A46))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "এই কম্বো প্যাকেজের সব Course, Note, MCQ ও Book আনলক করা হয়েছে!",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF176036),
                            )
                        }
                    }
                }
            } else if (hasPending) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFFFF4E0),
                        border = BorderStroke(1.dp, Color(0xFFE7C27D)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.HourglassTop, null, tint = Color(0xFF8A5400))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "আপনার পেমেন্ট রিকোয়েস্ট Admin যাচাইয়ের অপেক্ষায় রয়েছে। অনুমোদন হলেই সব কনটেন্ট আনলক হবে।",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF8A5400),
                            )
                        }
                    }
                }
            } else if (latestRejected != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "আগের পেমেন্টটি বাতিল হয়েছে। কারণ: ${latestRejected.rejectionReason.ifBlank { "Transaction ID verify করা যায়নি।" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }

            if (includedCourses.isNotEmpty()) {
                item { Text("Included Courses (${includedCourses.size})", style = MaterialTheme.typography.titleMedium) }
                items(includedCourses, key = { "cc_${it.id}" }) { course ->
                    IncludedItemRow(
                        title = course.title,
                        subtitle = course.instructor,
                        icon = Icons.Rounded.School,
                        unlocked = isOwned,
                        onClick = { onOpenCourse(course) },
                    )
                }
            }

            if (includedNotes.isNotEmpty()) {
                item { Text("Included Notes (${includedNotes.size})", style = MaterialTheme.typography.titleMedium) }
                items(includedNotes, key = { "cn_${it.id}" }) { note ->
                    IncludedItemRow(
                        title = note.title,
                        subtitle = note.subject.ifBlank { "Note" },
                        icon = Icons.Rounded.Description,
                        unlocked = isOwned,
                        onClick = { if (isOwned) onOpenNotes() },
                    )
                }
            }

            if (includedQuizzes.isNotEmpty()) {
                item { Text("Included MCQ / Quizzes (${includedQuizzes.size})", style = MaterialTheme.typography.titleMedium) }
                items(includedQuizzes, key = { "cq_${it.id}" }) { quiz ->
                    IncludedItemRow(
                        title = quiz.title,
                        subtitle = "${quiz.timeLimitMinutes} min · ${quiz.totalMarks} marks",
                        icon = Icons.Rounded.Quiz,
                        unlocked = isOwned,
                        onClick = { if (isOwned) onOpenQuiz(quiz) },
                    )
                }
            }

            if (includedBooks.isNotEmpty()) {
                item { Text("Included Books (${includedBooks.size})", style = MaterialTheme.typography.titleMedium) }
                items(includedBooks, key = { "cb_${it.id}" }) { book ->
                    IncludedItemRow(
                        title = book.title,
                        subtitle = book.author,
                        icon = Icons.Rounded.MenuBook,
                        unlocked = isOwned,
                        onClick = { if (isOwned) onOpenBook(book) },
                    )
                }
            }
        }
    }

    if (showPayDialog) {
        ComboPaymentDialog(
            combo = combo,
            methods = paymentMethods,
            busy = busy,
            onDismiss = { showPayDialog = false },
            onSubmit = { method, phone, trx, onError ->
                onSubmitPurchase(
                    method,
                    phone,
                    trx,
                    { showPayDialog = false },
                    onError,
                )
            },
        )
    }
}

@Composable
private fun IncludedItemRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    unlocked: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                if (subtitle.isNotBlank()) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Icon(
                imageVector = if (unlocked) Icons.Rounded.CheckCircle else Icons.Rounded.Lock,
                contentDescription = if (unlocked) "Unlocked" else "Locked",
                tint = if (unlocked) Color(0xFF1F7A46) else Color(0xFF8A5400),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun ComboPaymentDialog(
    combo: ComboOffer,
    methods: List<PaymentMethod>,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (PaymentMethod, String, String, (String) -> Unit) -> Unit,
) {
    var selectedMethod by remember(methods) { mutableStateOf(methods.firstOrNull()) }
    var senderPhone by remember { mutableStateOf("") }
    var trxId by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Purchase Combo") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "${combo.title}\nPayable: ৳${UrlUtils.formatBdt(combo.offerPrice)}",
                    style = MaterialTheme.typography.titleSmall,
                )
                if (methods.isEmpty()) {
                    Text(
                        "No payment methods configured yet. Please contact Admin.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else {
                    Text("Select Payment Method", style = MaterialTheme.typography.labelLarge)
                    methods.forEach { method ->
                        FilterChip(
                            selected = selectedMethod?.id == method.id,
                            onClick = { selectedMethod = method },
                            label = { Text("${method.name} · ${method.accountNumber}") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    selectedMethod?.let { m ->
                        if (m.instructions.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "${m.accountNumber} (${m.accountType})\n${m.instructions}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = senderPhone,
                        onValueChange = { senderPhone = it; errorMsg = null },
                        label = { Text("Sender Phone Number *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("combo_pay_phone"),
                    )
                    OutlinedTextField(
                        value = trxId,
                        onValueChange = { trxId = it; errorMsg = null },
                        label = { Text("Transaction ID (TrxID) *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("combo_pay_trx"),
                    )
                }
                errorMsg?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        confirmButton = {
            Button(
                onClick = {
                    val m = selectedMethod ?: run {
                        errorMsg = "Please select a payment method."
                        return@Button
                    }
                    onSubmit(m, senderPhone, trxId) { err -> errorMsg = err }
                },
                enabled = !busy && methods.isNotEmpty(),
                modifier = Modifier.testTag("combo_pay_submit"),
            ) { Text(if (busy) "Submitting..." else "Submit Payment") }
        },
    )
}
