package com.example.ui.screens.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppConfig
import com.example.ui.components.EdBadge
import com.example.ui.components.KpiCard
import com.example.viewmodel.AdminViewModel

private enum class AdminSection(val label: String) {
    OVERVIEW("Overview"),
    HOME_BUILDER("Home Builder"),
    COURSES("Courses"),
    LIBRARY("Library"),
    NOTES_QUIZ("Notes & MCQ"),
    BUY_COURSE("Buy Course"),
    COMBO_OFFERS("Combo Offers"),
    PAYMENTS("Payments"),
    COUPONS("Coupons"),
    USERS_CERTS("Users & Certs"),
    USER_MANAGEMENT("User Management"),
    APP_UPDATE("App Update"),
    ALERTS_SETTINGS("Alerts & Config"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminShell(
    viewModel: AdminViewModel,
    currentAppConfig: AppConfig,
    onExitAdmin: () -> Unit,
) {
    BackHandler(onBack = onExitAdmin)
    val snackbarHostState = remember { SnackbarHostState() }
    var activeSection by remember { mutableStateOf(AdminSection.OVERVIEW) }
    var focusedPaymentRequestId by remember { mutableStateOf<String?>(null) }

    val users by viewModel.users.collectAsStateWithLifecycle()
    val courses by viewModel.courses.collectAsStateWithLifecycle()
    val books by viewModel.books.collectAsStateWithLifecycle()
    val noteSubjects by viewModel.noteSubjects.collectAsStateWithLifecycle()
    val noteChapters by viewModel.noteChapters.collectAsStateWithLifecycle()
    val noteSecrets by viewModel.noteSecrets.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val mcqSections by viewModel.mcqSections.collectAsStateWithLifecycle()
    val mcqDepartments by viewModel.mcqDepartments.collectAsStateWithLifecycle()
    val mcqSubjects by viewModel.mcqSubjects.collectAsStateWithLifecycle()
    val quizzes by viewModel.quizzes.collectAsStateWithLifecycle()
    val enrollments by viewModel.enrollments.collectAsStateWithLifecycle()
    val paymentRequests by viewModel.paymentRequests.collectAsStateWithLifecycle()
    val paymentMethods by viewModel.paymentMethods.collectAsStateWithLifecycle()
    val sections by viewModel.sections.collectAsStateWithLifecycle()
    val banners by viewModel.banners.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val certificates by viewModel.certificates.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val versions by viewModel.versions.collectAsStateWithLifecycle()
    val homeCustomization by viewModel.homeCustomization.collectAsStateWithLifecycle()
    val homeCustomizationDraft by viewModel.homeCustomizationDraft.collectAsStateWithLifecycle()
    val coupons by viewModel.coupons.collectAsStateWithLifecycle()
    val appUpdateConfig by viewModel.appUpdateConfig.collectAsStateWithLifecycle()
    val updateVerifications by viewModel.updateVerifications.collectAsStateWithLifecycle()
    val combos by viewModel.combos.collectAsStateWithLifecycle()
    val comboPurchases by viewModel.comboPurchases.collectAsStateWithLifecycle()
    val comboAccessList by viewModel.comboAccessList.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()

    LaunchedEffect(feedback) {
        feedback?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearFeedback()
        }
    }

    val pendingPayments = remember(paymentRequests) { paymentRequests.count { it.status == "pending" } }
    val pendingComboPurchases = remember(comboPurchases) { comboPurchases.count { it.status == "pending" } }
    val unreadAdminAlerts = remember(notifications) {
        notifications.count { it.targetUserId == "ADMIN" && !it.isReadByAdmin }
    }
    val totalRevenue = remember(paymentRequests) { paymentRequests.filter { it.status == "approved" }.sumOf { it.amount } }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Admin Dashboard", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = currentAppConfig.appName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onExitAdmin, modifier = Modifier.testTag("admin_exit_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to Student App")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { activeSection = AdminSection.ALERTS_SETTINGS },
                        modifier = Modifier.testTag("admin_notifications_bell"),
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadAdminAlerts > 0) {
                                    Badge { Text(unreadAdminAlerts.coerceAtMost(99).toString()) }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Notifications,
                                contentDescription = "Admin Notifications",
                            )
                        }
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
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(AdminSection.entries) { section ->
                    FilterChip(
                        selected = activeSection == section,
                        onClick = { activeSection = section },
                        label = {
                            val badge = when {
                                section == AdminSection.BUY_COURSE && pendingPayments > 0 -> " ($pendingPayments)"
                                section == AdminSection.COMBO_OFFERS && pendingComboPurchases > 0 -> " ($pendingComboPurchases)"
                                section == AdminSection.PAYMENTS && pendingPayments > 0 -> " ($pendingPayments)"
                                section == AdminSection.ALERTS_SETTINGS && unreadAdminAlerts > 0 -> " ($unreadAdminAlerts)"
                                else -> ""
                            }
                            Text("${section.label}$badge")
                        },
                        modifier = Modifier.testTag("admin_tab_${section.name.lowercase()}"),
                    )
                }
            }

            when (activeSection) {
                AdminSection.OVERVIEW -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (viewModel.storageService.isConfigured) Color(0xFFE8F5EC) else Color(0xFFFFF4E0),
                            border = BorderStroke(
                                1.dp,
                                if (viewModel.storageService.isConfigured) Color(0xFF9ACCB0) else Color(0xFFE7C27D),
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (viewModel.storageService.isConfigured) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                                    contentDescription = null,
                                    tint = if (viewModel.storageService.isConfigured) Color(0xFF1F7A46) else Color(0xFF8A5400),
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = if (viewModel.storageService.isConfigured) "Supabase Storage Ready" else "Supabase Key Pending",
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = if (viewModel.storageService.isConfigured) {
                                            "Connected to bucket edu-library."
                                        } else {
                                            "Set SUPABASE_PUBLISHABLE_KEY in AI Studio Secrets to enable direct PDF & image uploads."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            KpiCard("Students", users.size.toString(), Icons.Rounded.Group, modifier = Modifier.weight(1f))
                            KpiCard("Courses", courses.size.toString(), Icons.Rounded.School, modifier = Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            KpiCard("Books", books.size.toString(), Icons.Rounded.MenuBook, modifier = Modifier.weight(1f))
                            KpiCard("Enrollments", enrollments.size.toString(), Icons.Rounded.CheckCircle, modifier = Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            KpiCard("Revenue", "৳${totalRevenue.toInt()}", Icons.Rounded.AccountBalanceWallet, Color(0xFF1F7A46), Modifier.weight(1f))
                            KpiCard("Pending Pay", pendingPayments.toString(), Icons.Rounded.Payments, Color(0xFFC27B1A), Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            KpiCard("Notes", notes.size.toString(), Icons.Rounded.Description, modifier = Modifier.weight(1f))
                            KpiCard("MCQ", quizzes.size.toString(), Icons.Rounded.Quiz, modifier = Modifier.weight(1f))
                        }
                    }
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Quick Workspace Setup", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Populate default app branding, homepage sections, 8 library categories, and manual payment methods (bKash, Nagad, Rocket, Upay, Bank Transfer) into Firestore.",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Button(
                                    onClick = viewModel::initializeDefaults,
                                    enabled = !busy,
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Icon(Icons.Rounded.RocketLaunch, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Initialize Default Structure")
                                }
                            }
                        }
                    }
                }

                AdminSection.HOME_BUILDER -> AdminHomeBuilderTab(
                    viewModel = viewModel,
                    sections = sections,
                    banners = banners,
                    versions = versions,
                    homeCustomization = homeCustomization,
                    homeCustomizationDraft = homeCustomizationDraft,
                    busy = busy,
                )

                AdminSection.COURSES -> AdminCoursesTab(
                    viewModel = viewModel,
                    courses = courses,
                    categories = categories,
                    sections = sections,
                    busy = busy,
                )

                AdminSection.LIBRARY -> AdminLibraryTab(
                    viewModel = viewModel,
                    books = books,
                    categories = categories,
                    busy = busy,
                )

                AdminSection.NOTES_QUIZ -> AdminNotesAndQuizTab(
                    viewModel = viewModel,
                    categories = categories,
                    noteSubjects = noteSubjects,
                    noteChapters = noteChapters,
                    notes = notes,
                    noteSecrets = noteSecrets,
                    mcqSections = mcqSections,
                    mcqDepartments = mcqDepartments,
                    mcqSubjects = mcqSubjects,
                    quizzes = quizzes,
                    courses = courses,
                    busy = busy,
                )

                AdminSection.BUY_COURSE -> AdminBuyCourseTab(
                    viewModel = viewModel,
                    paymentRequests = paymentRequests,
                    users = users,
                    courses = courses,
                    busy = busy,
                )

                AdminSection.COMBO_OFFERS -> AdminComboOffersTab(
                    viewModel = viewModel,
                    combos = combos,
                    comboPurchases = comboPurchases,
                    comboAccessList = comboAccessList,
                    courses = courses,
                    notes = notes,
                    quizzes = quizzes,
                    books = books,
                    busy = busy,
                )

                AdminSection.PAYMENTS -> AdminPaymentsTab(
                    viewModel = viewModel,
                    paymentRequests = paymentRequests,
                    paymentMethods = paymentMethods,
                    busy = busy,
                    focusedPaymentRequestId = focusedPaymentRequestId,
                    onClearFocusedPaymentRequest = { focusedPaymentRequestId = null },
                )

                AdminSection.COUPONS -> AdminCouponsTab(
                    viewModel = viewModel,
                    coupons = coupons,
                    busy = busy,
                )

                AdminSection.USERS_CERTS -> AdminUsersAndCertsTab(
                    viewModel = viewModel,
                    users = users,
                    courses = courses,
                    certificates = certificates,
                    appName = currentAppConfig.appName,
                )

                AdminSection.USER_MANAGEMENT -> AdminUserManagementTab(
                    users = users,
                    courses = courses,
                    enrollments = enrollments,
                    paymentRequests = paymentRequests,
                    verifications = updateVerifications,
                    currentCampaignId = appUpdateConfig.campaignId,
                )

                AdminSection.APP_UPDATE -> AdminAppUpdateTab(
                    viewModel = viewModel,
                    config = appUpdateConfig,
                    verifications = updateVerifications,
                    busy = busy,
                )

                AdminSection.ALERTS_SETTINGS -> AdminAlertsAndSettingsTab(
                    viewModel = viewModel,
                    currentConfig = currentAppConfig,
                    notifications = notifications,
                    users = users,
                    busy = busy,
                    onOpenPaymentRequest = { reqId ->
                        focusedPaymentRequestId = reqId
                        activeSection = AdminSection.PAYMENTS
                    },
                )
            }
        }
    }
}

@Composable
private fun AdminUsersAndCertsTab(
    viewModel: AdminViewModel,
    users: List<com.example.data.UserProfile>,
    courses: List<com.example.data.Course>,
    certificates: List<com.example.data.CertificateItem>,
    appName: String,
) {
    var search by remember { mutableStateOf("") }
    var certSearch by remember { mutableStateOf("") }
    var certUser by remember { mutableStateOf<com.example.data.UserProfile?>(null) }
    var certCourse by remember { mutableStateOf<com.example.data.Course?>(null) }
    var signature by remember { mutableStateOf("Director, $appName") }

    val filteredUsers = remember(users, search) {
        if (search.isBlank()) users else users.filter {
            it.fullName.contains(search, true) || it.email.contains(search, true)
        }
    }
    val filteredCerts = remember(certificates, certSearch) {
        if (certSearch.isBlank()) certificates else certificates.filter {
            it.certificateCode.contains(certSearch, true) || it.studentName.contains(certSearch, true)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Students (${users.size})", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search student name or email...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        items(filteredUsers, key = { it.userId }) { user ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(user.fullName, style = MaterialTheme.typography.titleSmall)
                        Text(user.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        EdBadge(if (user.active) "Active" else "Deactivated")
                    }
                    Switch(
                        checked = user.active,
                        onCheckedChange = { viewModel.setUserActive(user.userId, it) },
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(8.dp))
            Text("Issue Certificate", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Select Student:", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(users, key = { "cu_${it.userId}" }) { u ->
                            FilterChip(
                                selected = certUser?.userId == u.userId,
                                onClick = { certUser = u },
                                label = { Text(u.fullName) },
                            )
                        }
                    }
                    Text("Select Course:", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(courses, key = { "cc_${it.id}" }) { c ->
                            FilterChip(
                                selected = certCourse?.id == c.id,
                                onClick = { certCourse = c },
                                label = { Text(c.title) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = signature,
                        onValueChange = { signature = it },
                        label = { Text("Authorized Signature Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            val u = certUser ?: return@Button
                            val c = certCourse ?: return@Button
                            viewModel.issueCertificate(u.userId, u.fullName, c.id, c.title, signature)
                        },
                        enabled = certUser != null && certCourse != null,
                    ) { Text("Issue Verified Certificate") }
                }
            }
        }

        item {
            Text("Certificates (${certificates.size})", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = certSearch,
                onValueChange = { certSearch = it },
                placeholder = { Text("Search certificate ID or student...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        items(filteredCerts, key = { it.id }) { cert ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${cert.studentName} · ${cert.certificateCode}", style = MaterialTheme.typography.titleSmall)
                        Text("${cert.courseName} · ${cert.completionDate}", style = MaterialTheme.typography.bodySmall)
                        EdBadge(cert.status.uppercase())
                    }
                    FilterChip(
                        selected = cert.status == "active",
                        onClick = {
                            viewModel.setCertificateStatus(cert.id, if (cert.status == "active") "revoked" else "active")
                        },
                        label = { Text(if (cert.status == "active") "Revoke" else "Approve") },
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminAlertsAndSettingsTab(
    viewModel: AdminViewModel,
    currentConfig: AppConfig,
    notifications: List<com.example.data.NotificationItem>,
    users: List<com.example.data.UserProfile>,
    busy: Boolean,
    onOpenPaymentRequest: (String) -> Unit,
) {
    val adminPaymentAlerts = remember(notifications) {
        notifications.filter { it.targetUserId == "ADMIN" }
    }
    val generalNotifications = remember(notifications) {
        notifications.filter { it.targetUserId != "ADMIN" }
    }
    var notifTitle by remember { mutableStateOf("") }
    var notifBody by remember { mutableStateOf("") }
    var notifCat by remember { mutableStateOf("announcement") }
    var targetUid by remember { mutableStateOf("") }

    var appName by remember(currentConfig) { mutableStateOf(currentConfig.appName) }
    var logoUrl by remember(currentConfig) { mutableStateOf(currentConfig.logoUrl) }
    var welcomeTitle by remember(currentConfig) { mutableStateOf(currentConfig.welcomeTitle) }
    var welcomeSubtitle by remember(currentConfig) { mutableStateOf(currentConfig.welcomeSubtitle) }
    var headerText by remember(currentConfig) { mutableStateOf(currentConfig.headerText) }
    var primaryHex by remember(currentConfig) { mutableStateOf(currentConfig.primaryColorHex) }
    var secondaryHex by remember(currentConfig) { mutableStateOf(currentConfig.secondaryColorHex) }
    var bgHex by remember(currentConfig) { mutableStateOf(currentConfig.backgroundColorHex) }
    var supportEmail by remember(currentConfig) { mutableStateOf(currentConfig.supportEmail) }
    var supportPhone by remember(currentConfig) { mutableStateOf(currentConfig.supportPhone) }
    var website by remember(currentConfig) { mutableStateOf(currentConfig.website) }
    var privacy by remember(currentConfig) { mutableStateOf(currentConfig.privacyPolicy) }
    var terms by remember(currentConfig) { mutableStateOf(currentConfig.termsConditions) }
    var about by remember(currentConfig) { mutableStateOf(currentConfig.aboutUs) }
    var slideAuto by remember(currentConfig) { mutableStateOf(currentConfig.bannerAutoSlide) }
    var slideSecs by remember(currentConfig) { mutableStateOf(currentConfig.bannerSlideSeconds.toString()) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (adminPaymentAlerts.isNotEmpty()) {
            item {
                Text(
                    "Enrollment & Payment Alerts (${adminPaymentAlerts.count { !it.isReadByAdmin }} unread)",
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            items(adminPaymentAlerts, key = { "adm_${it.id}" }) { n ->
                val statusLabel = n.requestStatus.ifBlank { "pending" }.uppercase()
                val dateLabel = remember(n.createdAt) { com.example.util.UrlUtils.formatDateTime(n.createdAt) }
                Surface(
                    onClick = {
                        if (!n.isReadByAdmin) viewModel.markAdminNotificationRead(n.id)
                        if (n.paymentRequestId.isNotBlank()) {
                            onOpenPaymentRequest(n.paymentRequestId)
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = if (n.isReadByAdmin) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(
                        1.dp,
                        if (n.isReadByAdmin) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_payment_alert_${n.paymentRequestId.ifBlank { n.id }}"),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(n.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            EdBadge(
                                text = statusLabel,
                                containerColor = when (statusLabel) {
                                    "APPROVED" -> Color(0xFFE8F5EC)
                                    "REJECTED" -> MaterialTheme.colorScheme.errorContainer
                                    else -> Color(0xFFFFF4E0)
                                },
                                contentColor = when (statusLabel) {
                                    "APPROVED" -> Color(0xFF1F7A46)
                                    "REJECTED" -> MaterialTheme.colorScheme.onErrorContainer
                                    else -> Color(0xFF8A5400)
                                },
                            )
                        }
                        Text(n.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = dateLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "Tap to open request",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            Text("Send Notification", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(notifTitle, { notifTitle = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(notifBody, { notifBody = it }, label = { Text("Message") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("announcement", "course", "payment", "exam").forEach { cat ->
                            FilterChip(selected = notifCat == cat, onClick = { notifCat = cat }, label = { Text(cat.replaceFirstChar { it.uppercase() }) })
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(selected = targetUid.isBlank(), onClick = { targetUid = "" }, label = { Text("All Students") })
                        }
                        items(users.take(10), key = { "nt_${it.userId}" }) { u ->
                            FilterChip(selected = targetUid == u.userId, onClick = { targetUid = u.userId }, label = { Text(u.fullName) })
                        }
                    }
                    Button(
                        onClick = {
                            viewModel.sendNotification(notifTitle, notifBody, notifCat, targetUid)
                            notifTitle = ""
                            notifBody = ""
                        },
                        enabled = !busy && notifTitle.isNotBlank() && notifBody.isNotBlank(),
                    ) {
                        Icon(Icons.Rounded.Campaign, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Send Notification")
                    }
                }
            }
        }

        items(generalNotifications.take(6), key = { it.id }) { n ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(n.title, style = MaterialTheme.typography.titleSmall)
                        Text(n.body, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                    }
                    IconButton(onClick = { viewModel.deleteNotification(n.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, "Delete notification", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(8.dp))
            Text("Dynamic Branding & App Settings", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(appName, { appName = it }, label = { Text("App Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(headerText, { headerText = it }, label = { Text("Header Subtitle") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(logoUrl, { logoUrl = it }, label = { Text("Logo Image URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(welcomeTitle, { welcomeTitle = it }, label = { Text("Welcome Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(welcomeSubtitle, { welcomeSubtitle = it }, label = { Text("Welcome Subtitle") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(primaryHex, { primaryHex = it }, label = { Text("Primary Hex") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(secondaryHex, { secondaryHex = it }, label = { Text("Secondary Hex") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(bgHex, { bgHex = it }, label = { Text("Background Hex") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Auto-slide banners")
                        Switch(checked = slideAuto, onCheckedChange = { slideAuto = it })
                    }
                    OutlinedTextField(slideSecs, { slideSecs = it }, label = { Text("Slide duration (seconds)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(supportEmail, { supportEmail = it }, label = { Text("Support Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(supportPhone, { supportPhone = it }, label = { Text("Support Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(website, { website = it }, label = { Text("Website URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(about, { about = it }, label = { Text("About Us") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(privacy, { privacy = it }, label = { Text("Privacy Policy") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(terms, { terms = it }, label = { Text("Terms & Conditions") }, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            viewModel.saveAppConfig(
                                currentConfig.copy(
                                    appName = appName,
                                    headerText = headerText,
                                    logoUrl = logoUrl,
                                    welcomeTitle = welcomeTitle,
                                    welcomeSubtitle = welcomeSubtitle,
                                    primaryColorHex = primaryHex,
                                    secondaryColorHex = secondaryHex,
                                    backgroundColorHex = bgHex,
                                    bannerAutoSlide = slideAuto,
                                    bannerSlideSeconds = slideSecs.toLongOrNull()?.coerceIn(2L, 30L) ?: 5L,
                                    supportEmail = supportEmail,
                                    supportPhone = supportPhone,
                                    website = website,
                                    aboutUs = about,
                                    privacyPolicy = privacy,
                                    termsConditions = terms,
                                )
                            )
                        },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Publish Branding & Settings Live") }
                }
            }
        }
    }
}
