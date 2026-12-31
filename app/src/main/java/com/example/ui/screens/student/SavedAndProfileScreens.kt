package com.example.ui.screens.student

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppConfig
import com.example.data.CertificateItem
import com.example.data.DownloadRecord
import com.example.data.Enrollment
import com.example.data.PaymentRequest
import com.example.data.SavedItem
import com.example.data.ThemeMode
import com.example.data.UserProfile
import com.example.ui.components.EdAsyncImage
import com.example.ui.components.EdBadge
import com.example.ui.components.EdEmptyState
import com.example.util.PdfCertificateGenerator
import kotlinx.coroutines.launch

@Composable
fun SavedItemsScreen(
    savedItems: List<SavedItem>,
    onRemove: (SavedItem) -> Unit,
    onOpenSaved: (SavedItem) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text("Saved Items", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "Your bookmarked courses, PDF books & notes",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (savedItems.isEmpty()) {
            EdEmptyState(
                title = "Nothing saved yet",
                description = "Tap the bookmark icon on any course, book, or note to keep it handy here.",
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(savedItems, key = { it.id }) { item ->
                    Surface(
                        onClick = { onOpenSaved(item) },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            EdAsyncImage(
                                imageUrl = item.imageUrl,
                                fallbackRes = if (item.itemType == "course") R.drawable.img_course_cover else R.drawable.img_library_books,
                                contentDescription = item.title,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(62.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                EdBadge(item.itemType.uppercase())
                                Spacer(Modifier.height(4.dp))
                                Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                if (item.subtitle.isNotBlank()) {
                                    Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                }
                            }
                            IconButton(onClick = { onRemove(item) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove saved item", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileScreen(
    profile: UserProfile?,
    fallbackName: String,
    fallbackEmail: String,
    appConfig: AppConfig,
    enrollments: List<Enrollment>,
    paymentRequests: List<PaymentRequest>,
    certificates: List<CertificateItem>,
    downloads: List<DownloadRecord>,
    themeMode: ThemeMode,
    isAdmin: Boolean,
    busy: Boolean,
    onChangeTheme: (ThemeMode) -> Unit,
    onUpdateProfile: (String, String, Uri?, String) -> Unit,
    onOpenAdminDashboard: () -> Unit,
    onCertificateResult: (String) -> Unit,
    onLogout: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showEditDialog by remember { mutableStateOf(false) }
    var legalDialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    var certToExport by remember { mutableStateOf<CertificateItem?>(null) }

    val certSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
    ) { destUri ->
        val cert = certToExport ?: return@rememberLauncherForActivityResult
        if (destUri != null) {
            scope.launch {
                PdfCertificateGenerator.writeCertificatePdf(context, destUri, cert, appConfig.appName)
                    .onSuccess { onCertificateResult("Certificate PDF saved!") }
                    .onFailure { onCertificateResult(it.localizedMessage ?: "Failed to export certificate.") }
            }
        }
        certToExport = null
    }

    val name = profile?.fullName.orEmpty().ifBlank { fallbackName }
    val email = profile?.email.orEmpty().ifBlank { fallbackEmail }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    EdAsyncImage(
                        imageUrl = profile?.photoUrl,
                        fallbackRes = R.drawable.ic_ed_academy_mark,
                        contentDescription = name,
                        shape = CircleShape,
                        modifier = Modifier.size(64.dp),
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(name, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                        Text(email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (!profile?.phone.isNullOrBlank()) {
                            Text(profile!!.phone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(4.dp))
                        EdBadge(if (isAdmin) "Verified Admin" else "Student")
                    }
                    IconButton(onClick = { showEditDialog = true }, modifier = Modifier.testTag("edit_profile_button")) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit profile", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        if (isAdmin) {
            item {
                Button(
                    onClick = onOpenAdminDashboard,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("open_admin_dashboard_button"),
                ) {
                    Icon(Icons.Rounded.AdminPanelSettings, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Open Admin Dashboard")
                }
            }
        }

        // Theme Mode Settings
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.DarkMode, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Appearance", style = MaterialTheme.typography.titleMedium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = themeMode == mode,
                                onClick = { onChangeTheme(mode) },
                                label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) },
                            )
                        }
                    }
                }
            }
        }

        // Summary Counts
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                ProfileStatBox("Enrolled", enrollments.count { it.status == "active" }.toString(), Modifier.weight(1f))
                ProfileStatBox("Certificates", certificates.size.toString(), Modifier.weight(1f))
                ProfileStatBox("Downloads", downloads.size.toString(), Modifier.weight(1f))
            }
        }

        // Certificates
        if (certificates.isNotEmpty()) {
            item { Text("My Certificates", style = MaterialTheme.typography.titleLarge) }
            items(certificates, key = { it.id }) { cert ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.WorkspacePremium, null, tint = Color(0xFFB8974A), modifier = Modifier.size(34.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cert.courseName, style = MaterialTheme.typography.titleSmall)
                            Text("ID: ${cert.certificateCode} · ${cert.completionDate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(
                            onClick = {
                                certToExport = cert
                                certSaveLauncher.launch("certificate_${cert.certificateCode}.pdf")
                            },
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = "Download certificate PDF", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }

        // Payment History
        if (paymentRequests.isNotEmpty()) {
            item { Text("Payment Requests", style = MaterialTheme.typography.titleLarge) }
            items(paymentRequests, key = { it.id }) { req ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(req.courseTitle, style = MaterialTheme.typography.titleSmall)
                            Text("${req.methodName} · ৳${req.amount.toInt()} · Trx: ${req.transactionId}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (req.status == "rejected" && req.rejectionReason.isNotBlank()) {
                                Text("Reason: ${req.rejectionReason}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                        }
                        EdBadge(
                            text = req.status.uppercase(),
                            containerColor = when (req.status) {
                                "approved" -> Color(0xFFE3F5EA)
                                "rejected" -> Color(0xFFFFEBEB)
                                else -> Color(0xFFFFF4E0)
                            },
                            contentColor = when (req.status) {
                                "approved" -> Color(0xFF1F7A46)
                                "rejected" -> Color(0xFFC63D3D)
                                else -> Color(0xFF8A5400)
                            },
                        )
                    }
                }
            }
        }

        // Legal & Support
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = { legalDialog = "About Us" to appConfig.aboutUs },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.SupportAgent, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("About & Contact (${appConfig.supportEmail})")
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        TextButton(onClick = { legalDialog = "Privacy Policy" to appConfig.privacyPolicy }) {
                            Icon(Icons.Rounded.Policy, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Privacy Policy")
                        }
                        TextButton(onClick = { legalDialog = "Terms & Conditions" to appConfig.termsConditions }) {
                            Text("Terms")
                        }
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onLogout,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("logout_button"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Sign Out")
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showEditDialog) {
        var editName by remember { mutableStateOf(name) }
        var editPhone by remember { mutableStateOf(profile?.phone.orEmpty()) }
        var photoUri by remember { mutableStateOf<Uri?>(null) }
        val photoPicker = rememberLauncherForActivityResult(
            ActivityResultContracts.PickVisualMedia()
        ) { photoUri = it }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text("Full Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = editPhone,
                        onValueChange = { editPhone = it },
                        label = { Text("Phone Number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (photoUri != null) "New Photo Selected" else "Choose Profile Picture")
                    }
                }
            },
            dismissButton = { TextButton(onClick = { showEditDialog = false }) { Text("Cancel") } },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateProfile(editName, editPhone, photoUri, profile?.photoUrl.orEmpty())
                        showEditDialog = false
                    },
                    enabled = !busy && editName.isNotBlank(),
                ) { Text("Save") }
            },
        )
    }

    legalDialog?.let { (title, body) ->
        AlertDialog(
            onDismissRequest = { legalDialog = null },
            title = { Text(title) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(body.ifBlank { "No details configured yet." }, style = MaterialTheme.typography.bodyMedium)
                    if (title == "About Us" && appConfig.contactUs.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(appConfig.contactUs, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { legalDialog = null }) { Text("Close") } },
        )
    }
}

@Composable
private fun ProfileStatBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
