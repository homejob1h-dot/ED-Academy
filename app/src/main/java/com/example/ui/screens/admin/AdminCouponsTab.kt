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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.CouponItem
import com.example.data.FeatureHelpers
import com.example.ui.components.EdBadge
import com.example.util.UrlUtils
import com.example.viewmodel.AdminViewModel
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdminCouponsTab(
    viewModel: AdminViewModel,
    coupons: List<CouponItem>,
    busy: Boolean,
) {
    var code by remember { mutableStateOf("") }
    var discount by remember { mutableStateOf("") }
    var maxUses by remember { mutableStateOf("50") }
    var description by remember { mutableStateOf("") }
    var expiryDateText by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }

    var editingCoupon by remember { mutableStateOf<CouponItem?>(null) }
    var deleteTarget by remember { mutableStateOf<CouponItem?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Coupon Management", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Create fixed-BDT promo codes with strict usage limits. Historical payment records are preserved if a coupon is deleted.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Create New Coupon", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    OutlinedTextField(
                        value = code,
                        onValueChange = {
                            code = it.uppercase(Locale.US)
                            formError = null
                        },
                        label = { Text("Coupon Code (e.g., SAVE200, EID500)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_coupon_code_input"),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = discount,
                            onValueChange = { discount = it; formError = null },
                            label = { Text("Fixed Discount (৳ BDT)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_coupon_discount_input"),
                        )
                        OutlinedTextField(
                            value = maxUses,
                            onValueChange = { maxUses = it; formError = null },
                            label = { Text("Max Users") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_coupon_max_uses_input"),
                        )
                    }
                    OutlinedTextField(
                        value = expiryDateText,
                        onValueChange = { expiryDateText = it; formError = null },
                        label = { Text("Expiry Date (Optional, YYYY-MM-DD)") },
                        placeholder = { Text("2026-12-31") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Description / Note (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    formError?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Button(
                        onClick = {
                            val normalized = FeatureHelpers.normalizeCouponCode(code)
                            val discVal = discount.toDoubleOrNull() ?: 0.0
                            val maxVal = maxUses.toLongOrNull() ?: 0L
                            val expiry = parseOptionalEndOfDay(expiryDateText)
                            when {
                                !FeatureHelpers.isValidCouponCode(normalized) ->
                                    formError = "Use 3–32 letters, numbers, '-' or '_'."
                                coupons.any { it.code.equals(normalized, ignoreCase = true) } ->
                                    formError = "Coupon '$normalized' already exists."
                                discVal <= 0.0 ->
                                    formError = "Discount amount must be greater than 0 BDT."
                                maxVal <= 0L ->
                                    formError = "Max users must be at least 1."
                                expiryDateText.isNotBlank() && expiry == null ->
                                    formError = "Enter expiry date as YYYY-MM-DD (e.g., 2026-12-31)."
                                else -> {
                                    viewModel.saveCoupon(
                                        CouponItem(
                                            id = normalized,
                                            code = normalized,
                                            discountAmount = discVal,
                                            maxUses = maxVal,
                                            usedCount = 0L,
                                            active = true,
                                            description = description.trim(),
                                            expiresAt = expiry,
                                        ),
                                        isNew = true,
                                        onSuccess = {
                                            code = ""
                                            discount = ""
                                            maxUses = "50"
                                            description = ""
                                            expiryDateText = ""
                                            formError = null
                                        },
                                    )
                                }
                            }
                        },
                        enabled = !busy && code.isNotBlank() && discount.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_coupon_create_button"),
                    ) {
                        Icon(Icons.Rounded.ConfirmationNumber, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (busy) "Saving..." else "Create Coupon")
                    }
                }
            }
        }

        item {
            Text("Existing Coupons (${coupons.size})", style = MaterialTheme.typography.titleLarge)
        }
        if (coupons.isEmpty()) {
            item {
                Text(
                    text = "No coupons created yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(coupons, key = { it.code.ifBlank { it.id } }) { coupon ->
            val remaining = FeatureHelpers.couponRemainingUses(coupon)
            val isExpired = coupon.expiresAt?.toDate()?.time?.let { it <= System.currentTimeMillis() } == true
            val isFull = coupon.usedCount >= coupon.maxUses
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_coupon_card_${coupon.code}"),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Text(
                                text = coupon.code,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            )
                            Spacer(Modifier.width(8.dp))
                            EdBadge(
                                text = when {
                                    !coupon.active -> "INACTIVE"
                                    isExpired -> "EXPIRED"
                                    isFull -> "LIMIT REACHED"
                                    else -> "ACTIVE"
                                },
                                containerColor = when {
                                    !coupon.active || isExpired || isFull -> MaterialTheme.colorScheme.errorContainer
                                    else -> Color(0xFFE8F5EC)
                                },
                                contentColor = when {
                                    !coupon.active || isExpired || isFull -> MaterialTheme.colorScheme.onErrorContainer
                                    else -> Color(0xFF1F7A46)
                                },
                            )
                        }
                        Switch(
                            checked = coupon.active,
                            onCheckedChange = { viewModel.setCouponActive(coupon.code, it) },
                        )
                    }
                    Text(
                        text = "Discount: ৳${UrlUtils.formatBdt(coupon.discountAmount)} BDT · Used: ${coupon.usedCount} / ${coupon.maxUses} · Remaining: $remaining",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    )
                    if (coupon.description.isNotBlank()) {
                        Text(
                            text = coupon.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    coupon.expiresAt?.let { ts ->
                        Text(
                            text = "Expires: ${UrlUtils.formatDateTime(ts)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isExpired) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        TextButton(onClick = { editingCoupon = coupon }) {
                            Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Edit")
                        }
                        IconButton(onClick = { deleteTarget = coupon }) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete coupon",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }
    }

    editingCoupon?.let { coupon ->
        var editDiscount by remember(coupon.code) { mutableStateOf(UrlUtils.formatBdt(coupon.discountAmount)) }
        var editMaxUses by remember(coupon.code) { mutableStateOf(coupon.maxUses.toString()) }
        var editDesc by remember(coupon.code) { mutableStateOf(coupon.description) }
        var editActive by remember(coupon.code) { mutableStateOf(coupon.active) }
        var editExpiry by remember(coupon.code) {
            mutableStateOf(
                coupon.expiresAt?.toDate()?.let {
                    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(it)
                }.orEmpty()
            )
        }
        var editErr by remember(coupon.code) { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { editingCoupon = null },
            title = { Text("Edit Coupon: ${coupon.code}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "Used count: ${coupon.usedCount} (preserved automatically)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = editDiscount,
                        onValueChange = { editDiscount = it; editErr = null },
                        label = { Text("Fixed Discount (৳ BDT)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = editMaxUses,
                        onValueChange = { editMaxUses = it; editErr = null },
                        label = { Text("Max Users (>= ${coupon.usedCount.coerceAtLeast(1L)})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = editExpiry,
                        onValueChange = { editExpiry = it; editErr = null },
                        label = { Text("Expiry Date (YYYY-MM-DD, Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = editDesc,
                        onValueChange = { editDesc = it },
                        label = { Text("Description (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Active")
                        Switch(checked = editActive, onCheckedChange = { editActive = it })
                    }
                    editErr?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            dismissButton = { TextButton(onClick = { editingCoupon = null }) { Text("Cancel") } },
            confirmButton = {
                Button(
                    onClick = {
                        val discVal = editDiscount.toDoubleOrNull() ?: 0.0
                        val maxVal = editMaxUses.toLongOrNull() ?: 0L
                        val expiry = parseOptionalEndOfDay(editExpiry)
                        when {
                            discVal <= 0.0 -> editErr = "Discount must be greater than 0."
                            maxVal < coupon.usedCount.coerceAtLeast(1L) ->
                                editErr = "Max users cannot be lower than current used count (${coupon.usedCount})."
                            editExpiry.isNotBlank() && expiry == null ->
                                editErr = "Use format YYYY-MM-DD."
                            else -> {
                                viewModel.saveCoupon(
                                    coupon.copy(
                                        discountAmount = discVal,
                                        maxUses = maxVal,
                                        description = editDesc.trim(),
                                        active = editActive,
                                        expiresAt = expiry,
                                    ),
                                    isNew = false,
                                    onSuccess = { editingCoupon = null },
                                )
                            }
                        }
                    },
                    enabled = !busy,
                ) { Text("Save") }
            },
        )
    }

    deleteTarget?.let { coupon ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete Coupon ${coupon.code}?") },
            text = {
                Text("Students will no longer be able to apply this coupon. All historical payment records that used ${coupon.code} will remain safely preserved.")
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteCoupon(coupon.code)
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Delete") }
            },
        )
    }
}

private fun parseOptionalEndOfDay(raw: String): Timestamp? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    if (!Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(trimmed)) return null
    return runCatching {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply { isLenient = false }
        val date: Date = sdf.parse("$trimmed 23:59:59") ?: return null
        Timestamp(date)
    }.getOrNull()
}
