package com.t3entreprises.partner.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.t3entreprises.partner.data.DeliveryArea
import com.t3entreprises.partner.data.PartnerOrder
import com.t3entreprises.partner.data.PartnerStore
import com.t3entreprises.partner.data.ProductGroup
import com.t3entreprises.partner.data.ProductVariant
import com.t3entreprises.partner.studio.GeminiProductHelper
import com.t3entreprises.partner.studio.PhotoStudio
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private const val MAX_PHOTOS_PER_VARIANT = 5
private val StudioIceGray = Color(0xFFEAF1F6)

private fun photoSlotLabel(index: Int): String = when (index) {
    0 -> "Front"
    1 -> "Back"
    2 -> "Label"
    3 -> "Side"
    else -> "Extra"
}

internal fun formatOrderItemLine(raw: Any?): String {
    if (raw == null) return "Item"
    if (raw is String) return raw
    if (raw is Map<*, *>) {
        val qty = raw["qty"] ?: raw["quantity"] ?: 1
        val name = raw["productName"] ?: raw["name"] ?: raw["title"] ?: "Item"
        val pack = raw["packSize"] ?: raw["variantLabel"] ?: ""
        val price = raw["lineTotal"] ?: raw["price"]
        val packPart = if (pack.toString().isNotBlank()) " ($pack)" else ""
        val pricePart = if (price != null) " - ₹$price" else ""
        return "${qty}x $name$packPart$pricePart"
    }
    val text = raw.toString()
    val qtyMatch = Regex("(?:qty|quantity)=(\\d+)").find(text)?.groupValues?.getOrNull(1)
    val nameMatch = Regex("(?:productName|name|title)=([^,)]+)").find(text)?.groupValues?.getOrNull(1)
    val packMatch = Regex("(?:packSize|variantLabel)=([^,)]+)").find(text)?.groupValues?.getOrNull(1)
    val priceMatch = Regex("(?:lineTotal|price)=(\\d+)").find(text)?.groupValues?.getOrNull(1)
    if (nameMatch != null) {
        val q = qtyMatch ?: "1"
        val p = if (!packMatch.isNullOrBlank()) " ($packMatch)" else ""
        val pr = if (!priceMatch.isNullOrBlank()) " - ₹$priceMatch" else ""
        return "${q}x $nameMatch$p$pr"
    }
    return text
}

@SuppressLint("MissingPermission")
private fun readCurrentGpsLocation(context: Context): Pair<Double, Double>? {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val providers = listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
        LocationManager.PASSIVE_PROVIDER
    )
    var bestLat: Double? = null
    var bestLng: Double? = null
    var bestAcc = Float.MAX_VALUE
    for (p in providers) {
        val loc = try {
            lm.getLastKnownLocation(p)
        } catch (_: Exception) {
            null
        }
        if (loc != null && loc.accuracy < bestAcc) {
            bestAcc = loc.accuracy
            bestLat = loc.latitude
            bestLng = loc.longitude
        }
    }
    return if (bestLat != null && bestLng != null) bestLat to bestLng else null
}

@Composable
private fun AdminFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) PartnerColors.OceanDeep else PartnerColors.Canvas)
            .border(
                1.dp,
                if (selected) PartnerColors.OceanDeep else PartnerColors.Border,
                RoundedCornerShape(10.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) Color.White else PartnerColors.TextDark,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ============================================================
// TAB 1: LIVE ORDERS
// ============================================================
@Composable
fun AdminOrdersTab(store: PartnerStore) {
    val context = LocalContext.current
    var filterTab by remember { mutableIntStateOf(0) } // 0 = Active, 1 = Past
    var cancelTarget by remember { mutableStateOf(null as PartnerOrder?) }
    var cancelReason by remember { mutableStateOf("") }

    // Back swipe from Past returns to Active orders first
    BackHandler(enabled = filterTab != 0) {
        filterTab = 0
    }

    val filtered = store.orders.filter { o ->
        val done = o.status == "DELIVERED" || o.status == "DECLINED"
        if (filterTab == 0) !done else done
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PartnerColors.Canvas)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PartnerColors.CardWhite)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val activeCount = store.orders.count { it.status != "DELIVERED" && it.status != "DECLINED" }
            val doneCount = store.orders.size - activeCount
            AdminFilterPill(
                label = "Active ($activeCount)",
                selected = filterTab == 0,
                onClick = { filterTab = 0 },
                modifier = Modifier.weight(1f)
            )
            AdminFilterPill(
                label = "Past ($doneCount)",
                selected = filterTab == 1,
                onClick = { filterTab = 1 },
                modifier = Modifier.weight(1f)
            )
        }
        HorizontalDivider(color = PartnerColors.Border)

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (filterTab == 0) "No active orders right now." else "No past orders yet.",
                    color = PartnerColors.TextMuted,
                    fontSize = 14.sp
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filtered, key = { it.id }) { order ->
                    AdminOrderCard(
                        order = order,
                        onCall = {
                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${order.customerPhone}"))
                            context.startActivity(intent)
                        },
                        onMap = {
                            val uri = Uri.parse(
                                "geo:${order.lat},${order.lng}?q=${order.lat},${order.lng}(${Uri.encode(order.customerName)})"
                            )
                            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                        },
                        onConfirmUpi = {
                            store.confirmUpiPaid(order.id)
                            Toast.makeText(context, "UPI payment confirmed", Toast.LENGTH_SHORT).show()
                        },
                        onMarkDelivered = {
                            store.markDeliveredByAdmin(order.id)
                            Toast.makeText(context, "Order marked delivered", Toast.LENGTH_SHORT).show()
                        },
                        onCancel = {
                            cancelTarget = order
                            cancelReason = ""
                        }
                    )
                }
            }
        }
    }

    cancelTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { cancelTarget = null },
            title = { Text("Cancel Order?", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Order for ${target.customerName} (₹${target.grandTotal})",
                        fontSize = 13.sp,
                        color = PartnerColors.TextMuted
                    )
                    OutlinedTextField(
                        value = cancelReason,
                        onValueChange = { cancelReason = it },
                        label = { Text("Reason (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        store.cancelOrder(target.id, cancelReason.trim().ifBlank { "Cancelled by Store" })
                        cancelTarget = null
                        Toast.makeText(context, "Order cancelled", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PartnerColors.Danger)
                ) {
                    Text("Cancel Order", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { cancelTarget = null }) {
                    Text("Keep")
                }
            }
        )
    }
}

@Composable
private fun AdminOrderCard(
    order: PartnerOrder,
    onCall: () -> Unit,
    onMap: () -> Unit,
    onConfirmUpi: () -> Unit,
    onMarkDelivered: () -> Unit,
    onCancel: () -> Unit
) {
    val timeText = remember(order.createdAt) {
        if (order.createdAt > 0L) {
            SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(order.createdAt))
        } else ""
    }
    val (statusLabel, statusBg, statusFg) = when (order.status) {
        "DELIVERED" -> Triple("DELIVERED", PartnerColors.PaidBlueLight, PartnerColors.PaidBlue)
        "DECLINED" -> Triple("CANCELLED", PartnerColors.DangerLight, PartnerColors.Danger)
        "PAID_UPI" -> Triple("UPI PAID", PartnerColors.PaidBlueLight, PartnerColors.PaidBlue)
        else -> Triple("NEW ORDER", PartnerColors.AmberLight, PartnerColors.Amber)
    }
    val isActive = order.status != "DELIVERED" && order.status != "DECLINED"

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = PartnerColors.CardWhite),
        border = BorderStroke(1.dp, PartnerColors.Border)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = order.customerName,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = PartnerColors.TextDark
                    )
                    if (timeText.isNotBlank()) {
                        Text(text = timeText, fontSize = 11.sp, color = PartnerColors.TextSubtle)
                    }
                }
                PartnerStatusBadge(statusLabel, statusBg, statusFg)
            }

            if (order.addressLabel.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocationOn,
                        contentDescription = null,
                        tint = PartnerColors.OceanDeep,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = order.addressLabel,
                        fontSize = 12.sp,
                        color = PartnerColors.TextMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(color = PartnerColors.Border)

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                order.items.forEach { raw ->
                    Text(
                        text = "• ${formatOrderItemLine(raw)}",
                        fontSize = 13.sp,
                        color = PartnerColors.TextDark
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${order.paymentMethod}${if (order.utrRef.isNotBlank()) " • UTR: ${order.utrRef}" else ""}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = PartnerColors.OceanDeep
                )
                Text(
                    text = "₹${order.grandTotal}",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = PartnerColors.TextDark
                )
            }

            if (order.deliveryCode.isNotBlank() && isActive) {
                Text(
                    text = "Delivery Code: ${order.deliveryCode}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = PartnerColors.Amber
                )
            }

            if (order.status == "DECLINED" && order.declineReason.isNotBlank()) {
                Text(
                    text = "Reason: ${order.declineReason}",
                    fontSize = 12.sp,
                    color = PartnerColors.Danger
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCall,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Call", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onMap,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Map", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            if (isActive) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (order.paymentMethod.equals("UPI", ignoreCase = true) && order.status != "PAID_UPI") {
                        Button(
                            onClick = onConfirmUpi,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PartnerColors.PaidBlue)
                        ) {
                            Text("Confirm UPI", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                    Button(
                        onClick = onMarkDelivered,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PartnerColors.OceanDeep)
                    ) {
                        Text("Delivered", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    OutlinedButton(
                        onClick = onCancel,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, PartnerColors.Danger),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = PartnerColors.Danger),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text("Cancel", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// ============================================================
// TAB 2: ADD PRODUCT (MULTI-PHOTO) + CATEGORY SHELF
// ============================================================
private data class EditableVariantRow(
    val id: String = UUID.randomUUID().toString(),
    val flavorName: String = "",
    val packSize: String = "",
    val priceText: String = "",
    val stockText: String = "10",
    val codAllowed: Boolean = true,
    val photoPaths: List<String> = emptyList(),
    val barcode: String = ""
) {
    val mainPhoto: String
        get() = photoPaths.firstOrNull().orEmpty()
}

private data class QuickStockTarget(
    val product: ProductGroup,
    val variant: ProductVariant
)

@Composable
fun AdminProductsTab(store: PartnerStore) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // View mode: false = Clean Add/Edit Product Form, true = Dedicated Category Shelf
    var showShelf by remember { mutableStateOf(false) }
    var selectedShelfCategory by remember { mutableStateOf<String?>(null) }

    // Back swipe steps cleanly: Category Products -> Shelf Grid -> Add Form
    BackHandler(enabled = showShelf || selectedShelfCategory != null) {
        if (selectedShelfCategory != null) {
            selectedShelfCategory = null
        } else {
            showShelf = false
        }
    }

    // Add / Edit form state
    var editingProductId by remember { mutableStateOf<String?>(null) }
    var section by remember { mutableStateOf("REGULAR") } // "REGULAR" or "WHOLESALE"
    var productName by remember { mutableStateOf("") }
    var brandName by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var isLiveOnStore by remember { mutableStateOf(true) }

    val allCategories = store.allCategories(PRESET_MART_CATEGORIES)
    var selectedCategory by remember {
        mutableStateOf(allCategories.firstOrNull() ?: "Staples & Rice")
    }
    if (allCategories.isNotEmpty() && selectedCategory !in allCategories) {
        selectedCategory = allCategories.first()
    }

    val variantRows = remember { mutableStateListOf(EditableVariantRow()) }

    // Photo & AI processing state
    var activePhotoVariantIndex by remember { mutableIntStateOf(0) }
    var processingPhoto by remember { mutableStateOf(false) }
    var analyzingAi by remember { mutableStateOf(false) }

    // Create category dialog
    var showCreateCategoryDialog by remember { mutableStateOf(false) }
    var newCategoryInput by remember { mutableStateOf("") }

    fun resetForm() {
        editingProductId = null
        section = "REGULAR"
        productName = ""
        brandName = ""
        description = ""
        isLiveOnStore = true
        selectedCategory = store.allCategories(PRESET_MART_CATEGORIES).firstOrNull() ?: "Staples & Rice"
        variantRows.clear()
        variantRows.add(EditableVariantRow())
    }

    fun loadProductForEdit(group: ProductGroup) {
        editingProductId = group.id
        section = if (group.section.equals("WHOLESALE", ignoreCase = true)) "WHOLESALE" else "REGULAR"
        productName = group.name
        brandName = group.brand
        selectedCategory = group.category.ifBlank {
            store.allCategories(PRESET_MART_CATEGORIES).firstOrNull() ?: "Staples & Rice"
        }
        description = group.description
        isLiveOnStore = group.isLiveOnStore
        variantRows.clear()
        if (group.variants.isEmpty()) {
            variantRows.add(EditableVariantRow())
        } else {
            group.variants.forEach { v ->
                val photos = v.photoPaths
                    .filter { it.isNotBlank() }
                    .ifEmpty { if (v.photoPath.isNotBlank()) listOf(v.photoPath) else emptyList() }
                    .take(MAX_PHOTOS_PER_VARIANT)
                variantRows.add(
                    EditableVariantRow(
                        id = v.id.ifBlank { UUID.randomUUID().toString() },
                        flavorName = v.flavorName,
                        packSize = v.packSize,
                        priceText = if (v.price > 0) v.price.toString() else "",
                        stockText = v.stock.toString(),
                        codAllowed = v.codAllowed,
                        photoPaths = photos,
                        barcode = v.barcode
                    )
                )
            }
        }
        showShelf = false
    }

    fun appendPhotoToVariant(variantIdx: Int, photoData: String) {
        val idx = variantIdx.coerceIn(0, (variantRows.size - 1).coerceAtLeast(0))
        if (variantRows.isEmpty()) return
        val current = variantRows[idx]
        if (current.photoPaths.size >= MAX_PHOTOS_PER_VARIANT) {
            Toast.makeText(context, "Max $MAX_PHOTOS_PER_VARIANT photos reached. Remove one first.", Toast.LENGTH_SHORT).show()
            return
        }
        val nextSlot = photoSlotLabel(current.photoPaths.size)
        variantRows[idx] = current.copy(photoPaths = current.photoPaths + photoData)
        Toast.makeText(context, "$nextSlot photo added (${current.photoPaths.size + 1}/$MAX_PHOTOS_PER_VARIANT)!", Toast.LENGTH_SHORT).show()
    }

    // Gallery picker -> ML Kit Studio ice-gray cutout
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        processingPhoto = true
        scope.launch {
            val res = PhotoStudio.processUri(context, uri)
            processingPhoto = false
            if (res.success && res.photoData.isNotBlank()) {
                appendPhotoToVariant(activePhotoVariantIndex, res.photoData)
            } else {
                Toast.makeText(context, res.message.ifBlank { "Could not process photo" }, Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Camera preview -> ML Kit Studio ice-gray cutout
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bmp ->
        if (bmp == null) return@rememberLauncherForActivityResult
        processingPhoto = true
        scope.launch {
            val res = PhotoStudio.processBitmap(bmp)
            processingPhoto = false
            if (res.success && res.photoData.isNotBlank()) {
                appendPhotoToVariant(activePhotoVariantIndex, res.photoData)
            } else {
                Toast.makeText(context, res.message.ifBlank { "Could not process photo" }, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            cameraLauncher.launch(null)
        } else {
            Toast.makeText(context, "Camera permission is needed to take a product photo.", Toast.LENGTH_SHORT).show()
        }
    }

    fun triggerCameraForVariant(idx: Int) {
        val currentCount = variantRows.getOrNull(idx)?.photoPaths?.size ?: 0
        if (currentCount >= MAX_PHOTOS_PER_VARIANT) {
            Toast.makeText(context, "Max $MAX_PHOTOS_PER_VARIANT photos per product. Remove one to add another.", Toast.LENGTH_SHORT).show()
            return
        }
        activePhotoVariantIndex = idx
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            cameraLauncher.launch(null)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun triggerGalleryForVariant(idx: Int) {
        val currentCount = variantRows.getOrNull(idx)?.photoPaths?.size ?: 0
        if (currentCount >= MAX_PHOTOS_PER_VARIANT) {
            Toast.makeText(context, "Max $MAX_PHOTOS_PER_VARIANT photos per product. Remove one to add another.", Toast.LENGTH_SHORT).show()
            return
        }
        activePhotoVariantIndex = idx
        galleryLauncher.launch("image/*")
    }

    fun openOnlinePicSearch() {
        val base = listOf(brandName.trim(), productName.trim()).filter { it.isNotBlank() }.joinToString(" ")
        val suffix = if (section == "WHOLESALE") "carton wholesale pack" else "product white background"
        val query = if (base.isNotBlank()) "$base $suffix" else "indian grocery $suffix"
        val url = "https://www.google.com/search?tbm=isch&q=${Uri.encode(query)}"
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            Toast.makeText(context, "No browser found to search images.", Toast.LENGTH_SHORT).show()
        }
    }

    fun runAiAutoFill() {
        val firstPhoto = variantRows.firstOrNull { it.mainPhoto.isNotBlank() }?.mainPhoto.orEmpty()
        if (firstPhoto.isBlank()) {
            Toast.makeText(context, "Take or pick a Front photo first.", Toast.LENGTH_SHORT).show()
            return
        }
        analyzingAi = true
        scope.launch {
            val suggestion = GeminiProductHelper.analyzeProductPhoto(
                context = context,
                photoDataUri = firstPhoto,
                section = section,
                availableCategories = store.allCategories(PRESET_MART_CATEGORIES)
            )
            analyzingAi = false
            if (suggestion.success) {
                if (suggestion.name.isNotBlank()) productName = suggestion.name
                if (suggestion.brand.isNotBlank()) brandName = suggestion.brand
                if (suggestion.description.isNotBlank()) description = suggestion.description
                if (suggestion.category.isNotBlank()) {
                    val cats = store.allCategories(PRESET_MART_CATEGORIES)
                    val matched = cats.firstOrNull { it.equals(suggestion.category, ignoreCase = true) }
                    if (matched != null) {
                        selectedCategory = matched
                    }
                }
                if (suggestion.packSize.isNotBlank() && variantRows.isNotEmpty() && variantRows[0].packSize.isBlank()) {
                    variantRows[0] = variantRows[0].copy(packSize = suggestion.packSize)
                }
                Toast.makeText(context, "Auto-filled details from photo!", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, suggestion.errorMessage, Toast.LENGTH_LONG).show()
            }
        }
    }

    if (showShelf) {
        ProductShelfScreen(
            store = store,
            selectedCategory = selectedShelfCategory,
            onSelectCategory = { selectedShelfCategory = it },
            onBackToAdd = {
                selectedShelfCategory = null
                showShelf = false
            },
            onCreateCategoryClick = {
                newCategoryInput = ""
                showCreateCategoryDialog = true
            },
            onEditProduct = { product ->
                loadProductForEdit(product)
            }
        )
    } else {
        // CLEAN ADD / EDIT PRODUCT SCREEN + SHELF BUTTON AT BOTTOM
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PartnerColors.Canvas)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (editingProductId == null) "Add New Product" else "Edit Product",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = PartnerColors.TextDark
                        )
                        Text(
                            text = if (editingProductId == null) {
                                "Add Front, Back & Label photos, auto-fill details, and save"
                            } else {
                                "Updating existing Shelf product"
                            },
                            fontSize = 12.sp,
                            color = PartnerColors.TextMuted
                        )
                    }
                    if (editingProductId != null) {
                        TextButton(onClick = { resetForm() }) {
                            Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Cancel", color = PartnerColors.Danger, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // REGULAR vs WHOLESALE TOGGLE
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = PartnerColors.CardWhite),
                    border = BorderStroke(1.dp, PartnerColors.Border)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Listing Type",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = PartnerColors.TextMuted
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AdminFilterPill(
                                label = "Regular (Retail)",
                                selected = section == "REGULAR",
                                onClick = { section = "REGULAR" },
                                modifier = Modifier.weight(1f)
                            )
                            AdminFilterPill(
                                label = "Wholesale (Bulk)",
                                selected = section == "WHOLESALE",
                                onClick = { section = "WHOLESALE" },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // MULTI-PHOTO STUDIO (SOFT ICE-GRAY #EAF1F6)
                val primaryPhotos = variantRows.firstOrNull()?.photoPaths.orEmpty()
                val nextSlotName = photoSlotLabel(primaryPhotos.size)

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = PartnerColors.CardWhite),
                    border = BorderStroke(1.dp, PartnerColors.Border)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = if (section == "WHOLESALE") {
                                        "Wholesale Photos (${primaryPhotos.size}/$MAX_PHOTOS_PER_VARIANT)"
                                    } else {
                                        "Product Photos (${primaryPhotos.size}/$MAX_PHOTOS_PER_VARIANT)"
                                    },
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PartnerColors.TextDark
                                )
                                Text(
                                    text = "Soft studio gray backdrop — tap any pic to set as Front.",
                                    fontSize = 11.sp,
                                    color = PartnerColors.TextMuted
                                )
                            }
                            if (processingPhoto) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = PartnerColors.OceanDeep,
                                    strokeWidth = 2.5.dp
                                )
                            }
                        }

                        if (primaryPhotos.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                itemsIndexed(primaryPhotos) { photoIdx, photoData ->
                                    val isMain = photoIdx == 0
                                    Box(
                                        modifier = Modifier
                                            .size(86.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(StudioIceGray)
                                            .border(
                                                width = if (isMain) 2.dp else 1.dp,
                                                color = if (isMain) PartnerColors.OceanDeep else PartnerColors.Border,
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .clickable {
                                                if (!isMain && variantRows.isNotEmpty()) {
                                                    val list = variantRows[0].photoPaths.toMutableList()
                                                    val picked = list.removeAt(photoIdx)
                                                    list.add(0, picked)
                                                    variantRows[0] = variantRows[0].copy(photoPaths = list)
                                                    Toast.makeText(context, "Moved to Front (Main) photo", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                    ) {
                                        ProductPhotoBox(photoData, Modifier.fillMaxSize())

                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(PartnerColors.Danger)
                                                .clickable {
                                                    if (variantRows.isNotEmpty()) {
                                                        val list = variantRows[0].photoPaths.toMutableList()
                                                        list.removeAt(photoIdx)
                                                        variantRows[0] = variantRows[0].copy(photoPaths = list)
                                                    }
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = "Remove photo",
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }

                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .fillMaxWidth()
                                                .background(
                                                    if (isMain) PartnerColors.OceanDeep.copy(alpha = 0.88f)
                                                    else Color.Black.copy(alpha = 0.62f)
                                                )
                                                .padding(vertical = 2.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = photoSlotLabel(photoIdx),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(78.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(StudioIceGray)
                                    .border(1.dp, PartnerColors.Border, RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No photos yet — tap Camera or Gallery to add Front pic",
                                    fontSize = 12.sp,
                                    color = PartnerColors.TextMuted
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { triggerCameraForVariant(0) },
                                enabled = !processingPhoto && primaryPhotos.size < MAX_PHOTOS_PER_VARIANT,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PartnerColors.OceanDeep),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = if (primaryPhotos.size < MAX_PHOTOS_PER_VARIANT) "+ $nextSlotName Cam" else "Max 5 Pics",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                            OutlinedButton(
                                onClick = { triggerGalleryForVariant(0) },
                                enabled = !processingPhoto && primaryPhotos.size < MAX_PHOTOS_PER_VARIANT,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = if (primaryPhotos.size < MAX_PHOTOS_PER_VARIANT) "+ $nextSlotName Gallery" else "Max 5 Pics",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { runAiAutoFill() },
                                enabled = !analyzingAi && !processingPhoto,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PartnerColors.PaidBlue),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp)
                            ) {
                                if (analyzingAi) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = if (analyzingAi) "Reading..." else "Auto-Fill Details",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                            OutlinedButton(
                                onClick = { openOnlinePicSearch() },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp)
                            ) {
                                Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = "Find Online Pic",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // PRODUCT INFO + CATEGORY PICKER
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = PartnerColors.CardWhite),
                    border = BorderStroke(1.dp, PartnerColors.Border)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = productName,
                            onValueChange = { productName = it },
                            label = { Text("Product Name *") },
                            placeholder = { Text("e.g. Basmati Rice / Maggi Noodles") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = brandName,
                            onValueChange = { brandName = it },
                            label = { Text("Brand (optional)") },
                            placeholder = { Text("e.g. India Gate, Nestle") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Category",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = PartnerColors.TextMuted
                            )
                            TextButton(
                                onClick = {
                                    newCategoryInput = ""
                                    showCreateCategoryDialog = true
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(2.dp))
                                Text(
                                    text = "New Category",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PartnerColors.OceanDeep
                                )
                            }
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(allCategories) { cat ->
                                val isSelected = selectedCategory == cat
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSelected) PartnerColors.OceanDeep else PartnerColors.Canvas)
                                        .border(
                                            1.dp,
                                            if (isSelected) PartnerColors.OceanDeep else PartnerColors.Border,
                                            RoundedCornerShape(10.dp)
                                        )
                                        .clickable { selectedCategory = cat }
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    CategoryLineIcon(
                                        cat,
                                        16.dp,
                                        if (isSelected) Color.White else PartnerColors.OceanDeep
                                    )
                                    Text(
                                        text = cat,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isSelected) Color.White else PartnerColors.TextDark
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it },
                            label = { Text("Description") },
                            placeholder = { Text("Short product description (or tap Auto-Fill above)") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Show Live on Customer Store",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PartnerColors.TextDark
                                )
                                Text(
                                    text = if (isLiveOnStore) "Customers can order this right away" else "Saved privately in your Shelf",
                                    fontSize = 11.sp,
                                    color = PartnerColors.TextMuted
                                )
                            }
                            Switch(
                                checked = isLiveOnStore,
                                onCheckedChange = { isLiveOnStore = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = PartnerColors.OceanDeep
                                )
                            )
                        }
                    }
                }

                // VARIANTS
                variantRows.forEachIndexed { index, row ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = PartnerColors.CardWhite),
                        border = BorderStroke(1.dp, PartnerColors.Border)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (variantRows.size == 1) "Pack, Price & Stock" else "Variant #${index + 1}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PartnerColors.OceanDeep
                                )
                                if (variantRows.size > 1) {
                                    IconButton(
                                        onClick = { variantRows.removeAt(index) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Delete,
                                            contentDescription = "Remove variant",
                                            tint = PartnerColors.Danger,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = row.packSize,
                                    onValueChange = { variantRows[index] = row.copy(packSize = it) },
                                    label = { Text("Pack Size *") },
                                    placeholder = { Text(if (section == "WHOLESALE") "e.g. 24x300ml" else "e.g. 1 kg") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = row.flavorName,
                                    onValueChange = { variantRows[index] = row.copy(flavorName = it) },
                                    label = { Text("Flavor / Type") },
                                    placeholder = { Text("Optional") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = row.priceText,
                                    onValueChange = { v ->
                                        variantRows[index] = row.copy(priceText = v.filter { it.isDigit() })
                                    },
                                    label = { Text("Price (₹) *") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = row.stockText,
                                    onValueChange = { v ->
                                        variantRows[index] = row.copy(stockText = v.filter { it.isDigit() })
                                    },
                                    label = { Text("Stock Qty") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Cash on Delivery (COD) allowed",
                                    fontSize = 12.sp,
                                    color = PartnerColors.TextMuted
                                )
                                Switch(
                                    checked = row.codAllowed,
                                    onCheckedChange = { variantRows[index] = row.copy(codAllowed = it) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = PartnerColors.OceanDeep
                                    )
                                )
                            }

                            if (index > 0) {
                                val varPhotos = row.photoPaths
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(StudioIceGray)
                                                .border(1.dp, PartnerColors.Border, RoundedCornerShape(8.dp))
                                        ) {
                                            ProductPhotoBox(
                                                row.mainPhoto.ifBlank { primaryPhotos.firstOrNull().orEmpty() },
                                                Modifier.fillMaxSize()
                                            )
                                        }
                                        Text(
                                            text = "${varPhotos.size}/$MAX_PHOTOS_PER_VARIANT pics",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = PartnerColors.TextMuted
                                        )
                                        OutlinedButton(
                                            onClick = { triggerCameraForVariant(index) },
                                            enabled = !processingPhoto && varPhotos.size < MAX_PHOTOS_PER_VARIANT,
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text("+ Cam", fontSize = 11.sp)
                                        }
                                        OutlinedButton(
                                            onClick = { triggerGalleryForVariant(index) },
                                            enabled = !processingPhoto && varPhotos.size < MAX_PHOTOS_PER_VARIANT,
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text("+ Gallery", fontSize = 11.sp)
                                        }
                                    }
                                    if (varPhotos.isNotEmpty()) {
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            itemsIndexed(varPhotos) { pIdx, pData ->
                                                Box(
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(StudioIceGray)
                                                        .border(1.dp, PartnerColors.Border, RoundedCornerShape(8.dp))
                                                ) {
                                                    ProductPhotoBox(pData, Modifier.fillMaxSize())
                                                    Box(
                                                        modifier = Modifier
                                                            .align(Alignment.TopEnd)
                                                            .padding(2.dp)
                                                            .size(16.dp)
                                                            .clip(CircleShape)
                                                            .background(PartnerColors.Danger)
                                                            .clickable {
                                                                val updated = row.photoPaths.toMutableList()
                                                                updated.removeAt(pIdx)
                                                                variantRows[index] = row.copy(photoPaths = updated)
                                                            },
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            Icons.Filled.Close,
                                                            contentDescription = "Remove",
                                                            tint = Color.White,
                                                            modifier = Modifier.size(11.dp)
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
                }

                OutlinedButton(
                    onClick = {
                        variantRows.add(
                            EditableVariantRow(
                                photoPaths = variantRows.firstOrNull()?.photoPaths.orEmpty()
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Another Pack / Variant", fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        val cleanName = productName.trim()
                        if (cleanName.isBlank()) {
                            Toast.makeText(context, "Enter a product name", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val fallbackPhotos = variantRows.firstOrNull { it.photoPaths.isNotEmpty() }?.photoPaths.orEmpty()
                        val builtVariants = variantRows.mapNotNull { r ->
                            val price = r.priceText.toIntOrNull() ?: 0
                            if (price <= 0) return@mapNotNull null
                            val photos = r.photoPaths.filter { it.isNotBlank() }.ifEmpty { fallbackPhotos }
                            val main = photos.firstOrNull().orEmpty()
                            ProductVariant(
                                id = r.id.ifBlank { UUID.randomUUID().toString() },
                                flavorName = r.flavorName.trim(),
                                packSize = r.packSize.trim().ifBlank { "1 unit" },
                                price = price,
                                stock = (r.stockText.toIntOrNull() ?: 0).coerceAtLeast(0),
                                codAllowed = r.codAllowed,
                                photoPath = main,
                                photoPaths = photos,
                                accentHex = "#0B4F71",
                                barcode = r.barcode.trim()
                            )
                        }
                        if (builtVariants.isEmpty()) {
                            Toast.makeText(context, "Enter a valid price (₹) for at least one pack", Toast.LENGTH_SHORT).show()
                            return@Button
                        }

                        val group = ProductGroup(
                            id = editingProductId ?: "prod_${UUID.randomUUID().toString().take(8)}",
                            name = cleanName,
                            brand = brandName.trim(),
                            section = section,
                            category = selectedCategory,
                            description = description.trim(),
                            isLiveOnStore = isLiveOnStore,
                            variants = builtVariants
                        )
                        store.saveProduct(group)
                        Toast.makeText(
                            context,
                            if (editingProductId == null) "Saved to $selectedCategory shelf!" else "Product updated!",
                            Toast.LENGTH_SHORT
                        ).show()
                        resetForm()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PartnerColors.YellowCta)
                ) {
                    Text(
                        text = if (editingProductId == null) "Save Product to Shelf" else "Save Changes",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PartnerColors.TextDark
                    )
                }

                Spacer(Modifier.height(78.dp))
            }

            // BOTTOM SHELF BAR
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                shape = RoundedCornerShape(16.dp),
                color = PartnerColors.OceanDeep,
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            selectedShelfCategory = null
                            showShelf = true
                        }
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Inventory2,
                                contentDescription = "Product Shelf",
                                tint = PartnerColors.YellowCta,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Open Product Shelf",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = "${store.products.size} products across ${allCategories.size} categories",
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.82f)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(PartnerColors.YellowCta)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Shelf (${store.products.size})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = PartnerColors.TextDark
                        )
                    }
                }
            }
        }
    }

    if (showCreateCategoryDialog) {
        AlertDialog(
            onDismissRequest = { showCreateCategoryDialog = false },
            title = { Text("Create New Category", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = newCategoryInput,
                    onValueChange = { newCategoryInput = it },
                    label = { Text("Category Name") },
                    placeholder = { Text("e.g. Cold Drinks, Pooja Items") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = newCategoryInput.trim()
                        val msg = store.addCustomCategory(clean)
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        if (clean.isNotBlank() && !clean.equals("All", ignoreCase = true)) {
                            selectedCategory = clean
                            showCreateCategoryDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PartnerColors.OceanDeep)
                ) {
                    Text("Create", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateCategoryDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

// ============================================================
// DEDICATED CATEGORY SHELF SCREEN (NO "ALL" CATEGORY)
// ============================================================
@Composable
private fun ProductShelfScreen(
    store: PartnerStore,
    selectedCategory: String?,
    onSelectCategory: (String?) -> Unit,
    onBackToAdd: () -> Unit,
    onCreateCategoryClick: () -> Unit,
    onEditProduct: (ProductGroup) -> Unit
) {
    val context = LocalContext.current
    var sectionFilter by remember { mutableStateOf("BOTH") }
    var searchQuery by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<ProductGroup?>(null) }
    var stockTarget by remember { mutableStateOf<QuickStockTarget?>(null) }

    val categories = store.allCategories(PRESET_MART_CATEGORIES)
    val sectionMatchedProducts = store.products.filter { p ->
        when (sectionFilter) {
            "REGULAR" -> !p.section.equals("WHOLESALE", ignoreCase = true)
            "WHOLESALE" -> p.section.equals("WHOLESALE", ignoreCase = true)
            else -> true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PartnerColors.Canvas)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PartnerColors.CardWhite)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                IconButton(
                    onClick = {
                        if (selectedCategory != null) onSelectCategory(null) else onBackToAdd()
                    }
                ) {
                    Icon(
                        imageVector = Icons.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = PartnerColors.OceanDeep
                    )
                }
                Column {
                    Text(
                        text = selectedCategory ?: "Product Shelf",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PartnerColors.TextDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (selectedCategory == null) {
                            "Tap a category folder to view or edit products"
                        } else {
                            "Tap stock to restock fast, or Edit to change details"
                        },
                        fontSize = 11.sp,
                        color = PartnerColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (selectedCategory == null) {
                Button(
                    onClick = onCreateCategoryClick,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PartnerColors.OceanDeep),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Category", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PartnerColors.CardWhite)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdminFilterPill("Both Types", sectionFilter == "BOTH", { sectionFilter = "BOTH" }, Modifier.weight(1f))
                AdminFilterPill("Regular", sectionFilter == "REGULAR", { sectionFilter = "REGULAR" }, Modifier.weight(1f))
                AdminFilterPill("Wholesale", sectionFilter == "WHOLESALE", { sectionFilter = "WHOLESALE" }, Modifier.weight(1f))
            }
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        if (selectedCategory == null) "Search categories or products..." else "Search inside $selectedCategory...",
                        fontSize = 13.sp
                    )
                },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
        }
        HorizontalDivider(color = PartnerColors.Border)

        val q = searchQuery.trim().lowercase()

        if (selectedCategory == null) {
            val filteredCategories = categories.filter { cat ->
                if (q.isBlank()) true
                else {
                    cat.lowercase().contains(q) ||
                        sectionMatchedProducts.any { p ->
                            p.category.equals(cat, ignoreCase = true) &&
                                (p.name.lowercase().contains(q) || p.brand.lowercase().contains(q))
                        }
                }
            }

            if (filteredCategories.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No matching categories found.", color = PartnerColors.TextMuted, fontSize = 14.sp)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredCategories, key = { it }) { cat ->
                        val catProducts = sectionMatchedProducts.filter { it.category.equals(cat, ignoreCase = true) }
                        val liveCount = catProducts.count { it.isLiveOnStore }
                        val outOfStockCount = catProducts.count { p ->
                            p.variants.isNotEmpty() && p.variants.all { it.stock <= 0 }
                        }

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectCategory(cat) },
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = PartnerColors.CardWhite),
                            border = BorderStroke(1.dp, PartnerColors.Border)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(StudioIceGray),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CategoryLineIcon(cat, 22.dp, PartnerColors.OceanDeep)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(PartnerColors.Canvas)
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "${catProducts.size}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = PartnerColors.OceanDeep
                                        )
                                    }
                                }

                                Text(
                                    text = cat,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PartnerColors.TextDark,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Text(
                                    text = if (catProducts.isEmpty()) "Empty shelf"
                                    else "$liveCount live${if (outOfStockCount > 0) " • $outOfStockCount out" else ""}",
                                    fontSize = 11.sp,
                                    color = if (outOfStockCount > 0) PartnerColors.Danger else PartnerColors.TextMuted
                                )
                            }
                        }
                    }
                }
            }
        } else {
            val catItems = sectionMatchedProducts.filter { p ->
                p.category.equals(selectedCategory, ignoreCase = true) &&
                    (q.isBlank() || p.name.lowercase().contains(q) || p.brand.lowercase().contains(q))
            }

            if (catItems.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "No products in $selectedCategory yet.",
                            color = PartnerColors.TextMuted,
                            fontSize = 14.sp
                        )
                        Button(
                            onClick = onBackToAdd,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PartnerColors.OceanDeep)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Product", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(catItems, key = { it.id }) { product ->
                        ShelfProductCard(
                            product = product,
                            onEdit = { onEditProduct(product) },
                            onToggleLive = { newLive -> store.toggleProductLive(product.id, newLive) },
                            onDelete = { deleteTarget = product },
                            onQuickDeltaStock = { variant, delta ->
                                store.updateVariantStock(product, variant.id, variant.stock + delta)
                            },
                            onOpenStockEditor = { variant ->
                                stockTarget = QuickStockTarget(product, variant)
                            }
                        )
                    }
                }
            }
        }
    }

    stockTarget?.let { target ->
        QuickStockDialog(
            product = target.product,
            variant = target.variant,
            onDismiss = { stockTarget = null },
            onConfirmNewStock = { finalStock ->
                store.updateVariantStock(target.product, target.variant.id, finalStock)
                Toast.makeText(
                    context,
                    "${target.product.name} stock updated to $finalStock",
                    Toast.LENGTH_SHORT
                ).show()
                stockTarget = null
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete Product?", fontWeight = FontWeight.Bold) },
            text = { Text("Remove \"${target.name}\" from your Shelf and Customer Store?") },
            confirmButton = {
                Button(
                    onClick = {
                        store.deleteProduct(target.id)
                        Toast.makeText(context, "Product deleted", Toast.LENGTH_SHORT).show()
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PartnerColors.Danger)
                ) {
                    Text("Delete", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ShelfProductCard(
    product: ProductGroup,
    onEdit: () -> Unit,
    onToggleLive: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onQuickDeltaStock: (ProductVariant, Int) -> Unit,
    onOpenStockEditor: (ProductVariant) -> Unit
) {
    val firstVar = product.variants.firstOrNull()
    val thumb = firstVar?.photoPaths?.firstOrNull { it.isNotBlank() }
        ?: product.variants.firstOrNull { it.photoPath.isNotBlank() }?.photoPath.orEmpty()
    val photoCount = firstVar?.photoPaths?.count { it.isNotBlank() }
        ?.coerceAtLeast(if (thumb.isNotBlank()) 1 else 0) ?: 0
    val isWholesale = product.section.equals("WHOLESALE", ignoreCase = true)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = PartnerColors.CardWhite),
        border = BorderStroke(1.dp, PartnerColors.Border)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onEdit() },
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(StudioIceGray)
                        .border(1.dp, PartnerColors.Border, RoundedCornerShape(10.dp))
                ) {
                    ProductPhotoBox(thumb, Modifier.fillMaxSize())
                    if (photoCount > 1) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(3.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(PartnerColors.OceanDeep.copy(alpha = 0.88f))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "$photoCount pics",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = product.name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = PartnerColors.TextDark,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (product.brand.isNotBlank()) {
                        Text(text = product.brand, fontSize = 12.sp, color = PartnerColors.TextMuted)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PartnerStatusBadge(
                            if (isWholesale) "WHOLESALE" else "REGULAR",
                            if (isWholesale) PartnerColors.AmberLight else PartnerColors.OceanLight,
                            if (isWholesale) PartnerColors.Amber else PartnerColors.OceanDeep
                        )
                        PartnerStatusBadge(
                            if (product.isLiveOnStore) "LIVE" else "HIDDEN",
                            if (product.isLiveOnStore) PartnerColors.PaidBlueLight else PartnerColors.Canvas,
                            if (product.isLiveOnStore) PartnerColors.PaidBlue else PartnerColors.TextMuted
                        )
                    }
                }

                Switch(
                    checked = product.isLiveOnStore,
                    onCheckedChange = onToggleLive,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = PartnerColors.OceanDeep
                    )
                )
            }

            if (product.variants.isNotEmpty()) {
                HorizontalDivider(color = PartnerColors.Border)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    product.variants.forEach { v ->
                        val label = listOf(v.packSize, v.flavorName)
                            .filter { it.isNotBlank() }
                            .joinToString(" • ")
                            .ifBlank { "Standard" }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PartnerColors.TextDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "₹${v.price}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = PartnerColors.OceanDeep
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(PartnerColors.Canvas)
                                        .border(1.dp, PartnerColors.Border, CircleShape)
                                        .clickable { onQuickDeltaStock(v, -1) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.Remove, contentDescription = "Decrease stock", tint = PartnerColors.TextDark, modifier = Modifier.size(16.dp))
                                }

                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (v.stock <= 0) PartnerColors.DangerLight else PartnerColors.OceanLight)
                                        .border(
                                            1.dp,
                                            if (v.stock <= 0) PartnerColors.Danger else PartnerColors.OceanDeep.copy(alpha = 0.35f),
                                            RoundedCornerShape(8.dp)
                                        )
                                        .clickable { onOpenStockEditor(v) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Stock: ${v.stock}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (v.stock <= 0) PartnerColors.Danger else PartnerColors.OceanDeep
                                    )
                                    Icon(
                                        Icons.Filled.Edit,
                                        contentDescription = "Edit stock",
                                        tint = if (v.stock <= 0) PartnerColors.Danger else PartnerColors.OceanDeep,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(PartnerColors.OceanDeep)
                                        .clickable { onQuickDeltaStock(v, +1) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = "Increase stock", tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(vertical = 7.dp)
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Edit Product", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onDelete,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, PartnerColors.Danger),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = PartnerColors.Danger),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete", modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun QuickStockDialog(
    product: ProductGroup,
    variant: ProductVariant,
    onDismiss: () -> Unit,
    onConfirmNewStock: (Int) -> Unit
) {
    var mode by remember { mutableIntStateOf(0) }
    var inputText by remember { mutableStateOf("") }

    val typed = inputText.toIntOrNull()
    val previewStock = when {
        typed == null -> variant.stock
        mode == 0 -> (variant.stock + typed).coerceAtLeast(0)
        else -> typed.coerceAtLeast(0)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Update Stock", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                Text(
                    text = "${product.name} (${variant.packSize.ifBlank { "Standard" }})",
                    fontSize = 12.sp,
                    color = PartnerColors.TextMuted
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Current stock: ${variant.stock}",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = PartnerColors.OceanDeep
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AdminFilterPill("Add Stock (+)", mode == 0, { mode = 0; inputText = "" }, Modifier.weight(1f))
                    AdminFilterPill("Set Exact (=)", mode == 1, { mode = 1; inputText = variant.stock.toString() }, Modifier.weight(1f))
                }
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { raw -> inputText = raw.filter { it.isDigit() } },
                    label = { Text(if (mode == 0) "New Cartons / Units Arrived" else "Exact New Stock Total") },
                    placeholder = { Text(if (mode == 0) "e.g. 100" else "e.g. 102") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(StudioIceGray)
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Text(
                        text = if (mode == 0 && typed != null) "${variant.stock} + $typed = $previewStock in stock"
                        else "Final stock will be: $previewStock",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = PartnerColors.OceanDeep
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmNewStock(previewStock) },
                enabled = typed != null,
                colors = ButtonDefaults.buttonColors(containerColor = PartnerColors.OceanDeep)
            ) {
                Text("Save Stock", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

// ============================================================
// TAB 4: REDESIGNED REACH TAB (PROFILE + NAMED AREAS + SHOP + AI KEY)
// ============================================================
@Composable
fun AdminSettingsTab(
    store: PartnerStore,
    onLogout: () -> Unit = { store.logout() }
) {
    val context = LocalContext.current
    val s = store.settings
    val session = store.session

    var shopName by remember(s.shopName) { mutableStateOf(s.shopName) }
    var upiId by remember(s.upiId) { mutableStateOf(s.upiId) }
    var feePerKmText by remember(s.feePerKm) { mutableStateOf(s.feePerKm.toString()) }
    var locationLabel by remember(s.storeLocationLabel) { mutableStateOf(s.storeLocationLabel) }
    var centerLat by remember(s.centerLat) { mutableDoubleStateOf(s.centerLat) }
    var centerLng by remember(s.centerLng) { mutableDoubleStateOf(s.centerLng) }

    // Delivery area dialog
    var showAreaDialog by remember { mutableStateOf(false) }
    var editingArea by remember { mutableStateOf<DeliveryArea?>(null) }
    var areaNameInput by remember { mutableStateOf("") }
    var areaFeeInput by remember { mutableStateOf("20") }

    // Sign out confirmation dialog
    var showLogoutDialog by remember { mutableStateOf(false) }

    // Compact Gemini AI key card
    var geminiKey by remember { mutableStateOf(GeminiProductHelper.getApiKey(context)) }
    var showKeyText by remember { mutableStateOf(false) }
    var expandAiCard by remember { mutableStateOf(geminiKey.isBlank()) }

    val locPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            val pos = readCurrentGpsLocation(context)
            if (pos != null) {
                centerLat = pos.first
                centerLng = pos.second
                Toast.makeText(context, "GPS updated! Tap Save Shop Details.", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Turn on GPS and try again.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val ownerName = session?.name?.ifBlank { "Store Owner" } ?: "Store Owner"
    val ownerPhone = session?.phone.orEmpty()
    val initials = ownerName
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifBlank { "T3" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PartnerColors.Canvas)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. OWNER PROFILE HERO CARD + SIGN OUT
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.linearGradient(
                        listOf(PartnerColors.OceanDeep, Color(0xFF15698F))
                    )
                )
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.18f))
                            .border(2.dp, PartnerColors.YellowCta, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initials,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = ownerName,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (ownerPhone.isNotBlank()) {
                            Text(
                                text = "+91 $ownerPhone",
                                fontSize = 13.sp,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                        Text(
                            text = "Owner • ${s.shopName}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PartnerColors.YellowCta
                        )
                    }
                }

                // Quick store stats strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.12f))
                        .padding(vertical = 10.dp, horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        Text("${store.products.size}", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        Text("Products", fontSize = 11.sp, color = Color.White.copy(alpha = 0.8f))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        Text("${s.deliveryAreas.count { it.active }}", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        Text("Live Areas", fontSize = 11.sp, color = Color.White.copy(alpha = 0.8f))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        Text("${store.activePendingOrderCount()}", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = PartnerColors.YellowCta)
                        Text("Pending", fontSize = 11.sp, color = Color.White.copy(alpha = 0.8f))
                    }
                }

                OutlinedButton(
                    onClick = { showLogoutDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                ) {
                    Icon(Icons.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sign Out", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // 2. NAMED DELIVERY AREAS CARD (PALIN, SAKTI, DUI...)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = PartnerColors.CardWhite),
            border = BorderStroke(1.dp, PartnerColors.Border)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Delivery Areas",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = PartnerColors.TextDark
                        )
                        Text(
                            text = "Customers can order only from areas turned ON below.",
                            fontSize = 11.sp,
                            color = PartnerColors.TextMuted
                        )
                    }
                    Button(
                        onClick = {
                            editingArea = null
                            areaNameInput = ""
                            areaFeeInput = "20"
                            showAreaDialog = true
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PartnerColors.OceanDeep),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Add Area", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }

                if (s.deliveryAreas.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(StudioIceGray)
                            .padding(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No areas added yet. Tap + Add Area (e.g. Palin, Sakti, Dui).",
                            fontSize = 12.sp,
                            color = PartnerColors.TextMuted
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        s.deliveryAreas.forEach { area ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (area.active) StudioIceGray else PartnerColors.Canvas)
                                    .border(1.dp, PartnerColors.Border, RoundedCornerShape(12.dp))
                                    .clickable {
                                        editingArea = area
                                        areaNameInput = area.name
                                        areaFeeInput = area.fee.toString()
                                        showAreaDialog = true
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LocationOn,
                                        contentDescription = null,
                                        tint = if (area.active) PartnerColors.OceanDeep else PartnerColors.TextSubtle,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text(
                                            text = area.name,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (area.active) PartnerColors.TextDark else PartnerColors.TextMuted
                                        )
                                        Text(
                                            text = "Delivery Fee: ₹${area.fee}${if (!area.active) " • Paused" else ""}",
                                            fontSize = 11.sp,
                                            color = PartnerColors.TextMuted
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Switch(
                                        checked = area.active,
                                        onCheckedChange = { store.toggleDeliveryArea(area.id, it) },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = PartnerColors.OceanDeep
                                        )
                                    )
                                    IconButton(
                                        onClick = {
                                            store.removeDeliveryArea(area.id)
                                            Toast.makeText(context, "Removed ${area.name}", Toast.LENGTH_SHORT).show()
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = "Remove area",
                                            tint = PartnerColors.Danger,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. SHOP & PAYMENT DETAILS CARD
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = PartnerColors.CardWhite),
            border = BorderStroke(1.dp, PartnerColors.Border)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Storefront, contentDescription = null, tint = PartnerColors.OceanDeep, modifier = Modifier.size(20.dp))
                    Text(
                        text = "Shop & Payment Details",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PartnerColors.TextDark
                    )
                }

                OutlinedTextField(
                    value = shopName,
                    onValueChange = { shopName = it },
                    label = { Text("Shop Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = upiId,
                    onValueChange = { upiId = it },
                    label = { Text("Store UPI ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = feePerKmText,
                    onValueChange = { feePerKmText = it.filter { c -> c.isDigit() } },
                    label = { Text("Fallback Fee (₹ per km)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = locationLabel,
                    onValueChange = { locationLabel = it },
                    label = { Text("Store Address Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "GPS: ${"%.5f".format(centerLat)}, ${"%.5f".format(centerLng)}",
                        fontSize = 12.sp,
                        color = PartnerColors.TextMuted
                    )
                    OutlinedButton(
                        onClick = {
                            val fine = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.ACCESS_FINE_LOCATION
                            ) == PackageManager.PERMISSION_GRANTED
                            if (fine) {
                                val pos = readCurrentGpsLocation(context)
                                if (pos != null) {
                                    centerLat = pos.first
                                    centerLng = pos.second
                                    Toast.makeText(context, "GPS updated!", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Turn on GPS and try again.", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                locPermLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Use My GPS", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Button(
                    onClick = {
                        val rate = (feePerKmText.toIntOrNull() ?: 20).coerceAtLeast(1)
                        store.updateSettings(
                            s.copy(
                                shopName = shopName.trim().ifBlank { "T3 Entreprises Mart" },
                                upiId = upiId.trim().ifBlank { "t3entreprises@upi" },
                                deliveryFee = rate,
                                feePerKm = rate,
                                storeLocationLabel = locationLabel.trim().ifBlank { "T3 Entreprises Mart, Palin H.Q." },
                                centerLat = centerLat,
                                centerLng = centerLng
                            )
                        )
                        Toast.makeText(context, "Shop details saved!", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PartnerColors.YellowCta)
                ) {
                    Text(
                        text = "Save Shop Details",
                        fontWeight = FontWeight.ExtraBold,
                        color = PartnerColors.TextDark
                    )
                }
            }
        }

        // 4. COMPACT FREE GEMINI AI AUTO-FILL KEY CARD
        val keyIsSet = geminiKey.trim().isNotBlank()
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = PartnerColors.CardWhite),
            border = BorderStroke(1.dp, PartnerColors.Border)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expandAiCard = !expandAiCard },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = PartnerColors.PaidBlue, modifier = Modifier.size(20.dp))
                        Column {
                            Text(
                                text = "Free AI Auto-Fill Key",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = PartnerColors.TextDark
                            )
                            Text(
                                text = if (keyIsSet) "Connected on this phone" else "Tap to add free Google AI Studio key",
                                fontSize = 11.sp,
                                color = PartnerColors.TextMuted
                            )
                        }
                    }
                    PartnerStatusBadge(
                        if (keyIsSet) "SAVED" else "NOT SET",
                        if (keyIsSet) PartnerColors.PaidBlueLight else PartnerColors.AmberLight,
                        if (keyIsSet) PartnerColors.PaidBlue else PartnerColors.Amber
                    )
                }

                if (expandAiCard) {
                    OutlinedTextField(
                        value = geminiKey,
                        onValueChange = { geminiKey = it },
                        label = { Text("Google AI Studio API Key") },
                        placeholder = { Text("AIza...") },
                        leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            IconButton(onClick = { showKeyText = !showKeyText }) {
                                Icon(
                                    imageVector = if (showKeyText) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = "Toggle key visibility"
                                )
                            }
                        },
                        visualTransformation = if (showKeyText) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                GeminiProductHelper.saveApiKey(context, geminiKey)
                                Toast.makeText(
                                    context,
                                    if (geminiKey.trim().isNotBlank()) "AI key saved on this phone!" else "AI key cleared",
                                    Toast.LENGTH_SHORT
                                ).show()
                                if (geminiKey.trim().isNotBlank()) expandAiCard = false
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PartnerColors.OceanDeep)
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save Key", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                        OutlinedButton(
                            onClick = {
                                try {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey"))
                                    )
                                } catch (_: Exception) {
                                    Toast.makeText(context, "Open aistudio.google.com/apikey in browser", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Get Free Key", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }

    // ADD / EDIT DELIVERY AREA DIALOG
    if (showAreaDialog) {
        AlertDialog(
            onDismissRequest = { showAreaDialog = false },
            title = {
                Text(
                    if (editingArea == null) "Add Delivery Area" else "Edit Delivery Area",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = areaNameInput,
                        onValueChange = { areaNameInput = it },
                        label = { Text("Area / Village / Town Name") },
                        placeholder = { Text("e.g. Palin, Sakti, Dui") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = areaFeeInput,
                        onValueChange = { areaFeeInput = it.filter { c -> c.isDigit() } },
                        label = { Text("Delivery Fee (₹)") },
                        placeholder = { Text("e.g. 20, 40, 50") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val fee = (areaFeeInput.toIntOrNull() ?: 20).coerceAtLeast(0)
                        val msg = store.addOrUpdateDeliveryArea(
                            name = areaNameInput,
                            fee = fee,
                            existingId = editingArea?.id
                        )
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        if (areaNameInput.trim().isNotBlank()) showAreaDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PartnerColors.OceanDeep)
                ) {
                    Text("Save Area", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAreaDialog = false }) { Text("Cancel") }
            }
        )
    }

    // SIGN OUT CONFIRMATION DIALOG
    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Sign Out?", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to sign out of ${s.shopName}?") },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        onLogout()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PartnerColors.Danger)
                ) {
                    Text("Sign Out", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) { Text("Cancel") }
            }
        )
    }
}
