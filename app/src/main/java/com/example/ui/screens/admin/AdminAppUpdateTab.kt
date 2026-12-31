package com.example.ui.screens.admin

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import com.example.data.AppUpdateConfig
import com.example.data.StorageFolder
import com.example.data.UpdateVerification
import com.example.ui.components.EdAsyncImage
import com.example.ui.components.EdBadge
import com.example.util.UrlUtils
import com.example.viewmodel.AdminViewModel

@Composable
fun AdminAppUpdateTab(
    viewModel: AdminViewModel,
    config: AppUpdateConfig,
    verifications: List<UpdateVerification>,
    busy: Boolean,
) {
    val context = LocalContext.current

    var enabled by remember(config.campaignId, config.enabled) { mutableStateOf(config.enabled) }
    var title by remember(config.campaignId, config.title) { mutableStateOf(config.title) }
    var description by remember(config.campaignId, config.description) { mutableStateOf(config.description) }
    var buttonText by remember(config.campaignId, config.buttonText) {
        mutableStateOf(config.buttonText.ifBlank { "Update Now" })
    }
    var destinationUrl by remember(config.campaignId, config.destinationUrl) { mutableStateOf(config.destinationUrl) }
    var imageUrls by remember(config.campaignId, config.imageUrls) { mutableStateOf(config.imageUrls) }
    var imageUrlDraft by remember { mutableStateOf("") }
    var videoUrl by remember(config.campaignId, config.videoUrl) { mutableStateOf(config.videoUrl) }

    var verificationEnabled by remember(config.campaignId, config.verificationEnabled) {
        mutableStateOf(config.verificationEnabled)
    }
    var newCodeInput by remember { mutableStateOf("") }
    var forceNewCampaign by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val multiImagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris ->
        uris.forEach { uri ->
            viewModel.uploadFileToSupabase(
                context = context,
                uri = uri,
                folder = StorageFolder.APP_UPDATES,
                allowedTypes = viewModel.storageService.allowedImageMimeTypes,
            ) { uploadedUrl ->
                if (imageUrls.size < 10 && uploadedUrl !in imageUrls) {
                    imageUrls = imageUrls + uploadedUrl
                }
            }
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.uploadFileToSupabase(
                context = context,
                uri = uri,
                folder = StorageFolder.APP_UPDATES,
                allowedTypes = viewModel.storageService.allowedUpdateMediaMimeTypes,
            ) { uploadedUrl ->
                videoUrl = uploadedUrl
            }
        }
    }

    val currentCampaignVerifiedCount = remember(verifications, config.campaignId) {
        if (config.campaignId.isBlank()) 0
        else verifications.count { it.campaignId == config.campaignId && it.verified }
    }
    val totalHistoricalVerifications = remember(verifications) {
        verifications.count { it.verified }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("App Update Management", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EdBadge("Campaign: ${config.campaignId.ifBlank { "none" }}")
                EdBadge(
                    text = "Verified: $currentCampaignVerifiedCount",
                    containerColor = Color(0xFFE8F5EC),
                    contentColor = Color(0xFF1F7A46),
                )
                if (totalHistoricalVerifications > currentCampaignVerifiedCount) {
                    EdBadge("All Campaigns: $totalHistoricalVerifications")
                }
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
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Mandatory Update Notice",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                "When enabled, students see a full-screen blocking notice. Admins are never locked out.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = enabled,
                            onCheckedChange = { enabled = it },
                            modifier = Modifier.testTag("admin_update_enabled_switch"),
                        )
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it; validationError = null },
                        label = { Text("Notice Title") },
                        placeholder = { Text("e.g., নতুন ভার্সন আপডেট করুন") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_update_title_input"),
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it; validationError = null },
                        label = { Text("Description / Instructions") },
                        placeholder = { Text("Explain what is new and how students should update.") },
                        minLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_update_description_input"),
                    )
                    OutlinedTextField(
                        value = buttonText,
                        onValueChange = { buttonText = it },
                        label = { Text("Update Button Text") },
                        placeholder = { Text("Update Now") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = destinationUrl,
                        onValueChange = { destinationUrl = it; validationError = null },
                        label = { Text("Update Destination URL") },
                        placeholder = { Text("https://your-site.com/app-download") },
                        singleLine = true,
                        supportingText = {
                            Text("Must be a valid HTTP/HTTPS link configured by you (no hardcoded Play Store link).")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_update_url_input"),
                    )
                }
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
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        "Update Media (Images & Video)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                    OutlinedButton(
                        onClick = {
                            multiImagePicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !busy && imageUrls.size < 10,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.PermMedia, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Upload Multiple Images to Supabase (${imageUrls.size}/10)")
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = imageUrlDraft,
                            onValueChange = { imageUrlDraft = it },
                            label = { Text("Or Paste Image URL") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                val err = UrlUtils.validateImageUrl(imageUrlDraft, required = true)
                                if (err != null) {
                                    validationError = err
                                } else if (imageUrls.size < 10) {
                                    imageUrls = imageUrls + imageUrlDraft.trim()
                                    imageUrlDraft = ""
                                    validationError = null
                                }
                            },
                            enabled = imageUrlDraft.isNotBlank() && imageUrls.size < 10,
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add image URL")
                        }
                    }

                    if (imageUrls.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            itemsIndexed(imageUrls, key = { idx, url -> "${idx}_$url" }) { idx, url ->
                                Box(modifier = Modifier.size(width = 140.dp, height = 96.dp)) {
                                    EdAsyncImage(
                                        imageUrl = url,
                                        fallbackRes = R.drawable.ic_ed_academy_mark,
                                        contentDescription = "Update image ${idx + 1}",
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth().height(96.dp),
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.65f),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp),
                                    ) {
                                        IconButton(
                                            onClick = {
                                                val updated = imageUrls.toMutableList()
                                                updated.removeAt(idx)
                                                imageUrls = updated
                                            },
                                        ) {
                                            Icon(
                                                Icons.Rounded.Close,
                                                contentDescription = "Remove image",
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(
                        value = videoUrl,
                        onValueChange = { videoUrl = it; validationError = null },
                        label = { Text("Video URL (Optional — MP4 / YouTube / Drive)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(
                        onClick = {
                            videoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.VideoLibrary, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Upload Video to Supabase (Optional)")
                    }
                }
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
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Update Verification Code",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Require verification code to enter app")
                        Switch(
                            checked = verificationEnabled,
                            onCheckedChange = { verificationEnabled = it },
                            modifier = Modifier.testTag("admin_update_verification_switch"),
                        )
                    }
                    OutlinedTextField(
                        value = newCodeInput,
                        onValueChange = { newCodeInput = it; validationError = null },
                        label = { Text("New / Replacement Verification Code") },
                        placeholder = { Text("Leave blank to keep existing secret code") },
                        singleLine = true,
                        supportingText = {
                            Text(
                                "Stored ONLY as a salted SHA-256 hash inside Admin-only app_update_secrets. Entering a new code rotates the campaign so users must verify again."
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_update_code_input"),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Publish as New Campaign", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Generates a new Campaign ID; previous verifications stay saved for history.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = forceNewCampaign,
                            onCheckedChange = { forceNewCampaign = it },
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Verification confirms that a student entered the valid campaign code for their account. It does not technically attest the installed APK version.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }

        validationError?.let { err ->
            item {
                Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }

        item {
            Button(
                onClick = {
                    val destTrim = destinationUrl.trim()
                    val vidTrim = videoUrl.trim()
                    val codeTrim = newCodeInput.trim()
                    val urlErr = if (enabled || destTrim.isNotBlank()) {
                        UrlUtils.validateExternalUrl(destTrim, required = enabled)
                    } else null
                    val vidErr = if (vidTrim.isNotBlank()) {
                        UrlUtils.validateExternalUrl(vidTrim, required = false)
                    } else null
                    when {
                        enabled && title.isBlank() ->
                            validationError = "Please enter an update notice title before enabling."
                        urlErr != null ->
                            validationError = "Destination URL: $urlErr"
                        vidErr != null ->
                            validationError = "Video URL: $vidErr"
                        codeTrim.isNotEmpty() && codeTrim.length < 4 ->
                            validationError = "Verification code must be at least 4 characters."
                        else -> {
                            validationError = null
                            viewModel.saveAppUpdateConfig(
                                config = config.copy(
                                    enabled = enabled,
                                    title = title.trim(),
                                    description = description.trim(),
                                    buttonText = buttonText.trim().ifBlank { "Update Now" },
                                    destinationUrl = destTrim,
                                    imageUrls = imageUrls.filter { it.isNotBlank() }.take(10),
                                    videoUrl = vidTrim,
                                    verificationEnabled = verificationEnabled,
                                ),
                                newPlainCode = codeTrim.ifBlank { null },
                                forceNewCampaign = forceNewCampaign,
                                onSaved = {
                                    newCodeInput = ""
                                    forceNewCampaign = false
                                },
                            )
                        }
                    }
                },
                enabled = !busy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("admin_update_save_button"),
            ) {
                Icon(
                    imageVector = if (forceNewCampaign || newCodeInput.isNotBlank()) Icons.Rounded.SystemUpdate else Icons.Rounded.Save,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    when {
                        busy -> "Saving..."
                        forceNewCampaign || newCodeInput.isNotBlank() -> "Publish Update Campaign"
                        else -> "Save Update Notice"
                    }
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
