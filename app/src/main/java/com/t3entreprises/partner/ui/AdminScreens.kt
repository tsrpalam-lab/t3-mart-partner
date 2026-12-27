package com.t3entreprises.partner.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeliveryDining
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.t3entreprises.partner.data.DeliveryBoy
import com.t3entreprises.partner.data.MartGeo
import com.t3entreprises.partner.data.PartnerOrder
import com.t3entreprises.partner.data.PartnerStore
import com.t3entreprises.partner.data.ProductGroup
import com.t3entreprises.partner.data.ProductVariant
import com.t3entreprises.partner.studio.PhotoStudio
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.roundToInt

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

// ============================================================
// TAB 1: LIVE ORDERS
// ============================================================
@Composable
fun AdminOrdersTab(store: PartnerStore) {
    val context = LocalContext.current
    var filterTab by remember { mutableIntStateOf(0) } // 0 = Active, 1 = Past
    var assignTarget by remember { mutableStateOf(null as PartnerOrder?) }
    var cancelTarget by remember { mutableStateOf(null as PartnerOrder?) }
    var cancelReason by remember { mutableStateOf("") }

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
            FilterPill(
                label = "Active ($activeCount)",
                selected = filterTab == 0,
                onClick = { filterTab = 0 },
                modifier = Modifier.weight(1f)
            )
            FilterPill(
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
                    val distKm = MartGeo.distanceKm(
                        store.settings.centerLat,
                        store.settings.centerLng,
                        order.lat,
                        order.lng
                    )
                    AdminOrderCard(
                        order = order,
                        distanceKm = distKm,
                        onCall = {
                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${order.customerPhone}"))
                            context.startActivity(intent)
                        },
                        onMap = {
                            val uri = Uri.parse("geo:${order.lat},${order.lng}?q=${order.lat},${order.lng}(${Uri.encode(order.customerName)})")
                            val intent = Intent(Intent.ACTION_VIEW, uri)
                            context.startActivity(intent)
                        },
                        onConfirmUpi = {
                            store.confirmUpiPaid(order.id)
                            Toast.makeText(context, "UPI payment confirmed", Toast.LENGTH_SHORT).show()
                        },
                        onAssignClick = { assignTarget = order },
                        onMarkDelivered = {
                            store.markDeliveredByAdmin(order.id)
                            Toast.makeText(context, "Order marked Delivered", Toast.LENGTH_SHORT).show()
                        },
                        onCancelClick = {
                            cancelReason = ""
                            cancelTarget = order
                        }
                    )
                }
            }
        }
    }

    val orderForAssign = assignTarget
    if (orderForAssign != null) {
        val activeBoys = store.deliveryBoys.filter { it.active }
        AlertDialog(
            onDismissRequest = { assignTarget = null },
            containerColor = PartnerColors.CardWhite,
            title = {
                Text("Assign Delivery Boy", fontWeight = FontWeight.Bold, color = PartnerColors.TextDark)
            },
            text = {
                if (activeBoys.isEmpty()) {
                    Text(
                        "No active delivery boys found. Add one in the Delivery tab first.",
                        color = PartnerColors.TextMuted,
                        fontSize = 14.sp
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        activeBoys.forEach { boy ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, PartnerColors.Border, RoundedCornerShape(10.dp))
                                    .clickable {
                                        store.assignOrderToDeliveryBoy(orderForAssign.id, boy)
                                        Toast.makeText(context, "Assigned to ${boy.name}", Toast.LENGTH_SHORT).show()
                                        assignTarget = null
                                    }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.DeliveryDining,
                                    contentDescription = null,
                                    tint = PartnerColors.OceanDeep,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(boy.name, fontWeight = FontWeight.Bold, color = PartnerColors.TextDark)
                                    Text(boy.phone, fontSize = 12.sp, color = PartnerColors.TextMuted)
                                }
                                Text("Assign", color = PartnerColors.OceanDeep, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { assignTarget = null }) {
                    Text("Close", color = PartnerColors.OceanDeep)
                }
            }
        )
    }

    val orderForCancel = cancelTarget
    if (orderForCancel != null) {
        AlertDialog(
            onDismissRequest = { cancelTarget = null },
            containerColor = PartnerColors.CardWhite,
            title = { Text("Cancel Order", fontWeight = FontWeight.Bold, color = PartnerColors.Danger) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enter a short reason for the customer:", fontSize = 13.sp, color = PartnerColors.TextMuted)
                    OutlinedTextField(
                        value = cancelReason,
                        onValueChange = { cancelReason = it },
                        placeholder = { Text("e.g., Out of stock or outside zone") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val reason = cancelReason.trim().ifBlank { "Cancelled by store" }
                        store.cancelOrder(orderForCancel.id, reason)
                        Toast.makeText(context, "Order cancelled", Toast.LENGTH_SHORT).show()
                        cancelTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PartnerColors.Danger)
                ) {
                    Text("Cancel Order", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { cancelTarget = null }) {
                    Text("Back", color = PartnerColors.TextMuted)
                }
            }
        )
    }
}

@Composable
private fun AdminOrderCard(
    order: PartnerOrder,
    distanceKm: Double,
    onCall: () -> Unit,
    onMap: () -> Unit,
    onConfirmUpi: () -> Unit,
    onAssignClick: () -> Unit,
    onMarkDelivered: () -> Unit,
    onCancelClick: () -> Unit
) {
    val isDone = order.status == "DELIVERED" || order.status == "DECLINED"
    val (statusBg, statusFg) = when (order.status) {
        "UPI_SUBMITTED" -> PartnerColors.AmberLight to PartnerColors.Amber
        "PAID_UPI", "DELIVERED" -> PartnerColors.PaidBlueLight to PartnerColors.PaidBlue
        "DECLINED" -> PartnerColors.DangerLight to PartnerColors.Danger
        else -> PartnerColors.OceanLight to PartnerColors.OceanDeep
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = PartnerColors.CardWhite),
        border = BorderStroke(1.dp, PartnerColors.Border)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Order #${order.id.takeLast(6).uppercase()}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = PartnerColors.TextDark
                )
                PartnerStatusBadge(text = order.status.replace("_", " "), bg = statusBg, fg = statusFg)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(order.customerName, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = PartnerColors.TextDark)
                    Text(order.customerPhone, fontSize = 13.sp, color = PartnerColors.TextMuted)
                    Text("${order.addressLabel} (${"%.1f".format(distanceKm)} km)", fontSize = 12.sp, color = PartnerColors.TextSubtle)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onCall) {
                        Icon(Icons.Default.Call, contentDescription = "Call", tint = PartnerColors.OceanDeep)
                    }
                    IconButton(onClick = onMap) {
                        Icon(Icons.Default.LocationOn, contentDescription = "Map", tint = PartnerColors.OceanDeep)
                    }
                }
            }

            HorizontalDivider(color = PartnerColors.Border)

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                order.items.forEach { line ->
                    Text(
                        text = "• ${formatOrderItemLine(line)}",
                        fontSize = 13.sp,
                        color = PartnerColors.TextDark
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(PartnerColors.Canvas)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "Items ₹${order.itemTotal} + Delivery ₹${order.deliveryFee}",
                        fontSize = 12.sp,
                        color = PartnerColors.TextMuted
                    )
                    Text(
                        "Total: ₹${order.grandTotal}",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = PartnerColors.TextDark
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    val payLabel = if (order.paymentMethod.equals("UPI", ignoreCase = true)) {
                        if (order.status == "PAID_UPI") "PAID UPI" else "UPI PAYMENT"
                    } else {
                        "COD CASH"
                    }
                    PartnerStatusBadge(
                        text = payLabel,
                        bg = PartnerColors.OceanLight,
                        fg = PartnerColors.OceanDeep
                    )
                    if (order.utrRef.isNotBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text("UTR: ${order.utrRef}", fontSize = 11.sp, color = PartnerColors.TextMuted)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val boyText = if (order.assignedDeliveryName.isNotBlank()) {
                    "Delivery: ${order.assignedDeliveryName}"
                } else {
                    "Not assigned yet"
                }
                Text(boyText, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = PartnerColors.OceanDeep)

                if (order.deliveryCode.isNotBlank()) {
                    PartnerStatusBadge(
                        text = "CODE: ${order.deliveryCode}",
                        bg = PartnerColors.SkyBottom,
                        fg = PartnerColors.OceanDeep
                    )
                }
            }

            if (order.status == "DECLINED" && order.declineReason.isNotBlank()) {
                Text("Reason: ${order.declineReason}", fontSize = 12.sp, color = PartnerColors.Danger)
            }

            if (!isDone) {
                if (order.status == "UPI_SUBMITTED") {
                    Button(
                        onClick = onConfirmUpi,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = PartnerColors.YellowCta)
                    ) {
                        Text("Confirm UPI Payment Received", color = PartnerColors.TextDark, fontWeight = FontWeight.Bold)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onAssignClick,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = PartnerColors.OceanDeep)
                    ) {
                        Text(
                            if (order.assignedDeliveryName.isBlank()) "Assign Boy" else "Reassign",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    OutlinedButton(
                        onClick = onMarkDelivered,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, PartnerColors.OceanDeep)
                    ) {
                        Text("Delivered", color = PartnerColors.OceanDeep, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    IconButton(onClick = onCancelClick) {
                        Icon(Icons.Default.Close, contentDescription = "Cancel Order", tint = PartnerColors.Danger)
                    }
                }
            }
        }
    }
}

// ============================================================
// TAB 2: PRODUCTS (SHELF & VAULT + ADD / EDIT FORM)
// ============================================================
@Composable
fun AdminProductsTab(store: PartnerStore) {
    val context = LocalContext.current
    var showForm by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf(null as ProductGroup?) }
    var deleteTarget by remember { mutableStateOf(null as ProductGroup?) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }

    if (showForm) {
        ProductEditorScreen(
            existing = editingProduct,
            onCancel = {
                showForm = false
                editingProduct = null
            },
            onSave = { group ->
                store.saveProduct(group)
                Toast.makeText(context, "Product saved to cloud", Toast.LENGTH_SHORT).show()
                showForm = false
                editingProduct = null
            }
        )
        return
    }

    val categories = listOf("All") + PRESET_MART_CATEGORIES
    val filtered = store.products.filter { p ->
        val catOk = selectedCategory == "All" || p.category.equals(selectedCategory, ignoreCase = true)
        val q = searchQuery.trim().lowercase()
        val searchOk = q.isBlank() ||
            p.name.lowercase().contains(q) ||
            p.brand.lowercase().contains(q) ||
            p.category.lowercase().contains(q)
        catOk && searchOk
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PartnerColors.Canvas)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PartnerColors.CardWhite)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "Product Shelf & Vault",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = PartnerColors.TextDark
                    )
                    val liveCount = store.products.count { it.isLiveOnStore }
                    Text(
                        "$liveCount Live in Shop • ${store.products.size} Total",
                        fontSize = 12.sp,
                        color = PartnerColors.TextMuted
                    )
                }
                Button(
                    onClick = {
                        editingProduct = null
                        showForm = true
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = PartnerColors.YellowCta),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = PartnerColors.TextDark, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Product", color = PartnerColors.TextDark, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search product, brand, or category...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = PartnerColors.TextMuted) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories) { cat ->
                    val isSel = selectedCategory == cat
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (isSel) PartnerColors.OceanDeep else PartnerColors.Canvas)
                            .border(
                                1.dp,
                                if (isSel) PartnerColors.OceanDeep else PartnerColors.Border,
                                RoundedCornerShape(50)
                            )
                            .clickable { selectedCategory = cat }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CategoryLineIcon(
                            category = cat,
                            size = 16.dp,
                            tint = if (isSel) Color.White else PartnerColors.TextDark
                        )
                        Text(
                            text = cat,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSel) Color.White else PartnerColors.TextDark
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = PartnerColors.Border)

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "No products here yet. Tap + Add Product to list items.",
                    color = PartnerColors.TextMuted,
                    fontSize = 14.sp
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { prod ->
                    val firstVar = prod.variants.firstOrNull()
                    val photoData = firstVar?.photoPath.orEmpty()
                    val minPrice = prod.variants.minOfOrNull { it.price } ?: 0
                    val totalStock = prod.variants.sumOf { it.stock }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = PartnerColors.CardWhite),
                        border = BorderStroke(1.dp, PartnerColors.Border)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ProductPhotoBox(
                                    photoData = photoData,
                                    modifier = Modifier.size(68.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = prod.name,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = PartnerColors.TextDark,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${prod.brand.ifBlank { "T3 Mart" }} • ${prod.category} • ${prod.section}",
                                        fontSize = 12.sp,
                                        color = PartnerColors.TextMuted
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "₹$minPrice  •  ${prod.variants.size} pack(s)  •  Stock: $totalStock",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = PartnerColors.OceanDeep
                                    )
                                }
                            }

                            HorizontalDivider(color = PartnerColors.Border)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Switch(
                                        checked = prod.isLiveOnStore,
                                        onCheckedChange = { isLive ->
                                            store.toggleProductLive(prod.id, isLive)
                                        },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = PartnerColors.OceanDeep
                                        )
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (prod.isLiveOnStore) "Live in Shop" else "In Shelf",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (prod.isLiveOnStore) PartnerColors.OceanDeep else PartnerColors.TextMuted
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            editingProduct = prod
                                            showForm = true
                                        },
                                        shape = RoundedCornerShape(50),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        border = BorderStroke(1.dp, PartnerColors.OceanDeep)
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = null, tint = PartnerColors.OceanDeep, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Edit", color = PartnerColors.OceanDeep, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                    IconButton(onClick = { deleteTarget = prod }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = PartnerColors.Danger)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val toDelete = deleteTarget
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = PartnerColors.CardWhite,
            title = { Text("Delete Product?", fontWeight = FontWeight.Bold, color = PartnerColors.Danger) },
            text = { Text("Remove \"${toDelete.name}\" permanently from your shop and vault?", color = PartnerColors.TextMuted) },
            confirmButton = {
                Button(
                    onClick = {
                        store.deleteProduct(toDelete.id)
                        Toast.makeText(context, "Product deleted", Toast.LENGTH_SHORT).show()
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PartnerColors.Danger)
                ) {
                    Text("Delete", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("Cancel", color = PartnerColors.TextMuted)
                }
            }
        )
    }
}

private class EditableVariantState(
    val id: String,
    flavorName: String,
    packSize: String,
    price: String,
    stock: String,
    codAllowed: Boolean,
    photoData: String
) {
    var flavorName by mutableStateOf(flavorName)
    var packSize by mutableStateOf(packSize)
    var price by mutableStateOf(price)
    var stock by mutableStateOf(stock)
    var codAllowed by mutableStateOf(codAllowed)
    var photoData by mutableStateOf(photoData)
}

@Composable
private fun ProductEditorScreen(
    existing: ProductGroup?,
    onCancel: () -> Unit,
    onSave: (ProductGroup) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var brand by remember { mutableStateOf(existing?.brand.orEmpty()) }
    var section by remember { mutableStateOf(existing?.section ?: "REGULAR") }
    var category by remember { mutableStateOf(existing?.category ?: PRESET_MART_CATEGORIES.first()) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var isLive by remember { mutableStateOf(existing?.isLiveOnStore ?: true) }
    var busyVariantIndex by remember { mutableIntStateOf(-1) }
    var activePhotoIndex by remember { mutableIntStateOf(0) }

    val variants = remember {
        mutableStateListOf<EditableVariantState>().apply {
            if (existing != null && existing.variants.isNotEmpty()) {
                existing.variants.forEach { v ->
                    add(
                        EditableVariantState(
                            id = v.id,
                            flavorName = v.flavorName,
                            packSize = v.packSize,
                            price = v.price.toString(),
                            stock = v.stock.toString(),
                            codAllowed = v.codAllowed,
                            photoData = v.photoPath
                        )
                    )
                }
            } else {
                add(
                    EditableVariantState(
                        id = "v_${UUID.randomUUID().toString().take(8)}",
                        flavorName = "",
                        packSize = "",
                        price = "",
                        stock = "20",
                        codAllowed = true,
                        photoData = ""
                    )
                )
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null && activePhotoIndex in variants.indices) {
            val idx = activePhotoIndex
            busyVariantIndex = idx
            scope.launch {
                val res = PhotoStudio.processUri(context, uri)
                busyVariantIndex = -1
                if (res.success && res.photoData.isNotBlank()) {
                    variants[idx].photoData = res.photoData
                    Toast.makeText(context, "Photo cutout ready", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, res.message.ifBlank { "Photo failed" }, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bmp ->
        if (bmp != null && activePhotoIndex in variants.indices) {
            val idx = activePhotoIndex
            busyVariantIndex = idx
            scope.launch {
                val res = PhotoStudio.processBitmap(bmp)
                busyVariantIndex = -1
                if (res.success && res.photoData.isNotBlank()) {
                    variants[idx].photoData = res.photoData
                    Toast.makeText(context, "Photo cutout ready", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, res.message.ifBlank { "Photo failed" }, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PartnerColors.Canvas)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (existing == null) "Add New Product" else "Edit Price & Details",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = PartnerColors.TextDark
            )
            TextButton(onClick = onCancel) {
                Text("Back to Shelf", color = PartnerColors.OceanDeep, fontWeight = FontWeight.Bold)
            }
        }

        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = PartnerColors.CardWhite),
            border = BorderStroke(1.dp, PartnerColors.Border)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Product Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = brand,
                    onValueChange = { brand = it },
                    label = { Text("Brand (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Store Section", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = PartnerColors.TextDark)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterPill(
                        label = "Regular Mart",
                        selected = section == "REGULAR",
                        onClick = { section = "REGULAR" },
                        modifier = Modifier.weight(1f)
                    )
                    FilterPill(
                        label = "Wholesale",
                        selected = section == "WHOLESALE",
                        onClick = { section = "WHOLESALE" },
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("Category", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = PartnerColors.TextDark)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PRESET_MART_CATEGORIES) { cat ->
                        val isSel = category == cat
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (isSel) PartnerColors.OceanDeep else PartnerColors.Canvas)
                                .clickable { category = cat }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CategoryLineIcon(cat, 15.dp, if (isSel) Color.White else PartnerColors.TextDark)
                            Text(cat, fontSize = 12.sp, color = if (isSel) Color.White else PartnerColors.TextDark)
                        }
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Short Description (optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Show Live in Customer Shop", fontWeight = FontWeight.SemiBold, color = PartnerColors.TextDark)
                    Switch(
                        checked = isLive,
                        onCheckedChange = { isLive = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = PartnerColors.OceanDeep
                        )
                    )
                }
            }
        }

        variants.forEachIndexed { index, v ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = PartnerColors.CardWhite),
                border = BorderStroke(1.dp, PartnerColors.Border)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Pack / Variant ${index + 1}", fontWeight = FontWeight.Bold, color = PartnerColors.OceanDeep)
                        if (variants.size > 1) {
                            TextButton(onClick = { variants.removeAt(index) }) {
                                Text("Remove", color = PartnerColors.Danger, fontSize = 12.sp)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(82.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, PartnerColors.Border, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (busyVariantIndex == index) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(28.dp),
                                    color = PartnerColors.OceanDeep,
                                    strokeWidth = 3.dp
                                )
                            } else {
                                ProductPhotoBox(photoData = v.photoData, modifier = Modifier.fillMaxSize())
                            }
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        activePhotoIndex = index
                                        cameraLauncher.launch(null)
                                    },
                                    shape = RoundedCornerShape(50),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp), tint = PartnerColors.OceanDeep)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Camera", fontSize = 12.sp, color = PartnerColors.OceanDeep)
                                }
                                OutlinedButton(
                                    onClick = {
                                        activePhotoIndex = index
                                        galleryLauncher.launch("image/*")
                                    },
                                    shape = RoundedCornerShape(50),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp), tint = PartnerColors.OceanDeep)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Gallery", fontSize = 12.sp, color = PartnerColors.OceanDeep)
                                }
                            }
                            if (v.photoData.isNotBlank()) {
                                Text(
                                    text = "Remove photo",
                                    fontSize = 12.sp,
                                    color = PartnerColors.Danger,
                                    modifier = Modifier.clickable { v.photoData = "" }
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = v.packSize,
                            onValueChange = { v.packSize = it },
                            label = { Text("Pack Size (e.g. 1 kg)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = v.flavorName,
                            onValueChange = { v.flavorName = it },
                            label = { Text("Flavor / Type") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = v.price,
                            onValueChange = { v.price = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Price (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = v.stock,
                            onValueChange = { v.stock = it.filter { ch -> ch.isDigit() } },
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
                        Text("Allow Cash on Delivery (COD)", fontSize = 13.sp, color = PartnerColors.TextDark)
                        Switch(
                            checked = v.codAllowed,
                            onCheckedChange = { v.codAllowed = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = PartnerColors.OceanDeep
                            )
                        )
                    }
                }
            }
        }

        OutlinedButton(
            onClick = {
                variants.add(
                    EditableVariantState(
                        id = "v_${UUID.randomUUID().toString().take(8)}",
                        flavorName = "",
                        packSize = "",
                        price = "",
                        stock = "20",
                        codAllowed = true,
                        photoData = ""
                    )
                )
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, PartnerColors.OceanDeep)
        ) {
            Icon(Icons.Default.Add, contentDescription = null, tint = PartnerColors.OceanDeep)
            Spacer(Modifier.width(6.dp))
            Text("Add Another Pack / Flavor", color = PartnerColors.OceanDeep, fontWeight = FontWeight.Bold)
        }

        Button(
            onClick = {
                val cleanName = name.trim()
                if (cleanName.isBlank()) {
                    Toast.makeText(context, "Please enter a product name", Toast.LENGTH_SHORT).show()
                    return@Button
                }
                val builtVariants = variants.map { v ->
                    val priceNum = v.price.toIntOrNull() ?: 0
                    val stockNum = v.stock.toIntOrNull() ?: 0
                    ProductVariant(
                        id = v.id,
                        flavorName = v.flavorName.trim(),
                        packSize = v.packSize.trim().ifBlank { "1 unit" },
                        price = priceNum,
                        stock = stockNum,
                        codAllowed = v.codAllowed,
                        photoPath = v.photoData,
                        photoPaths = if (v.photoData.isNotBlank()) listOf(v.photoData) else emptyList(),
                        accentHex = "#0B4F71",
                        barcode = ""
                    )
                }
                if (builtVariants.any { it.price <= 0 }) {
                    Toast.makeText(context, "Please enter a valid price for every pack", Toast.LENGTH_SHORT).show()
                    return@Button
                }
                val group = ProductGroup(
                    id = existing?.id ?: "p_${UUID.randomUUID().toString().take(8)}",
                    name = cleanName,
                    brand = brand.trim(),
                    section = section,
                    category = category,
                    description = description.trim(),
                    isLiveOnStore = isLive,
                    variants = builtVariants
                )
                onSave(group)
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(containerColor = PartnerColors.YellowCta)
        ) {
            Text(
                text = if (existing == null) "Save & Publish Product" else "Save Changes",
                color = PartnerColors.TextDark,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
        }

        Spacer(Modifier.height(24.dp))
    }
}

// ============================================================
// TAB 3: DELIVERY BOYS
// ============================================================
@Composable
fun AdminDeliveryBoysTab(store: PartnerStore) {
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var removeTarget by remember { mutableStateOf(null as DeliveryBoy?) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(PartnerColors.Canvas),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = PartnerColors.CardWhite),
                border = BorderStroke(1.dp, PartnerColors.Border)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Add Delivery Boy", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = PartnerColors.TextDark)
                    Text(
                        "Create a phone + 4-digit PIN login for your delivery staff.",
                        fontSize = 12.sp,
                        color = PartnerColors.TextMuted
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Full Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it.filter { ch -> ch.isDigit() }.take(10) },
                            label = { Text("10-Digit Phone") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.weight(1.4f)
                        )
                        OutlinedTextField(
                            value = pin,
                            onValueChange = { pin = it.filter { ch -> ch.isDigit() }.take(4) },
                            label = { Text("4-Digit PIN") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Button(
                        onClick = {
                            val msg = store.addDeliveryBoy(name, phone, pin)
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            if (msg.contains("added", ignoreCase = true) || msg.contains("saved", ignoreCase = true) || msg.equals("OK", ignoreCase = true)) {
                                name = ""
                                phone = ""
                                pin = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = PartnerColors.YellowCta)
                    ) {
                        Text("Add Delivery Boy", color = PartnerColors.TextDark, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (store.deliveryBoys.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No delivery boys added yet.", color = PartnerColors.TextMuted, fontSize = 14.sp)
                }
            }
        } else {
            items(store.deliveryBoys, key = { it.phone }) { boy ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = PartnerColors.CardWhite),
                    border = BorderStroke(1.dp, PartnerColors.Border)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(boy.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = PartnerColors.TextDark)
                                PartnerStatusBadge(
                                    text = if (boy.active) "ACTIVE" else "PAUSED",
                                    bg = if (boy.active) PartnerColors.PaidBlueLight else PartnerColors.AmberLight,
                                    fg = if (boy.active) PartnerColors.PaidBlue else PartnerColors.Amber
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text("Phone: ${boy.phone}  •  PIN: ${boy.pin}", fontSize = 13.sp, color = PartnerColors.TextMuted)
                        }
                        Switch(
                            checked = boy.active,
                            onCheckedChange = { store.toggleDeliveryBoyActive(boy.phone, it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = PartnerColors.OceanDeep
                            )
                        )
                        IconButton(onClick = { removeTarget = boy }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove", tint = PartnerColors.Danger)
                        }
                    }
                }
            }
        }
    }

    val boyToRemove = removeTarget
    if (boyToRemove != null) {
        AlertDialog(
            onDismissRequest = { removeTarget = null },
            containerColor = PartnerColors.CardWhite,
            title = { Text("Remove Delivery Boy?", fontWeight = FontWeight.Bold, color = PartnerColors.Danger) },
            text = { Text("Remove ${boyToRemove.name} (${boyToRemove.phone})? They will no longer be able to sign in.", color = PartnerColors.TextMuted) },
            confirmButton = {
                Button(
                    onClick = {
                        store.removeDeliveryBoy(boyToRemove.phone)
                        Toast.makeText(context, "Removed ${boyToRemove.name}", Toast.LENGTH_SHORT).show()
                        removeTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PartnerColors.Danger)
                ) {
                    Text("Remove", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { removeTarget = null }) {
                    Text("Cancel", color = PartnerColors.TextMuted)
                }
            }
        )
    }
}

// ============================================================
// TAB 4: REACH & DISTANCE FEES (SHOP SETTINGS)
// ============================================================
@Composable
fun AdminSettingsTab(store: PartnerStore) {
    val context = LocalContext.current
    val current = store.settings

    var shopName by remember(current.shopName) { mutableStateOf(current.shopName) }
    var upiId by remember(current.upiId) { mutableStateOf(current.upiId) }
    var ratePerKmText by remember(current.feePerKm) { mutableStateOf(current.feePerKm.toString()) }
    var locationLabel by remember(current.storeLocationLabel) { mutableStateOf(current.storeLocationLabel) }
    var latText by remember(current.centerLat) { mutableStateOf("%.5f".format(current.centerLat)) }
    var lngText by remember(current.centerLng) { mutableStateOf("%.5f".format(current.centerLng)) }
    var radiusKm by remember(current.deliveryRadiusKm) { mutableStateOf(current.deliveryRadiusKm.toFloat().coerceIn(2f, 25f)) }

    val locPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val coords = readCurrentGpsLocation(context)
            if (coords != null) {
                latText = "%.5f".format(coords.first)
                lngText = "%.5f".format(coords.second)
                Toast.makeText(context, "Store GPS updated! Tap Save below.", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Turn on GPS and try again", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, "Location permission needed for GPS pin", Toast.LENGTH_SHORT).show()
        }
    }

    val liveRate = ratePerKmText.toIntOrNull()?.coerceAtLeast(1) ?: 20

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PartnerColors.Canvas)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = PartnerColors.CardWhite),
            border = BorderStroke(1.dp, PartnerColors.Border)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Shop Reach & Per-KM Delivery", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = PartnerColors.TextDark)
                Text(
                    "Distance is calculated from your store pin to each customer. Changes sync live.",
                    fontSize = 12.sp,
                    color = PartnerColors.TextMuted
                )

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
                    label = { Text("Direct UPI ID (0% fee)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = ratePerKmText,
                    onValueChange = { ratePerKmText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Delivery Charge per km (₹) — No GST") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(PartnerColors.OceanLight)
                        .padding(10.dp)
                ) {
                    Text(
                        text = "Auto Fee Preview:  ≤1 km: ₹$liveRate  •  2 km: ₹${liveRate * 2}  •  3 km: ₹${liveRate * 3}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = PartnerColors.OceanDeep
                    )
                }

                HorizontalDivider(color = PartnerColors.Border)

                Text("Store Starting Point (T3 Entreprises)", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = PartnerColors.TextDark)

                OutlinedTextField(
                    value = locationLabel,
                    onValueChange = { locationLabel = it },
                    label = { Text("Store Location Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = latText,
                        onValueChange = { latText = it },
                        label = { Text("Latitude") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = lngText,
                        onValueChange = { lngText = it },
                        label = { Text("Longitude") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.ACCESS_FINE_LOCATION
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                val coords = readCurrentGpsLocation(context)
                                if (coords != null) {
                                    latText = "%.5f".format(coords.first)
                                    lngText = "%.5f".format(coords.second)
                                    Toast.makeText(context, "Store GPS updated! Tap Save below.", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Turn on GPS and try again", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                locPermLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                            }
                        },
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, PartnerColors.OceanDeep),
                        modifier = Modifier.weight(1.3f)
                    ) {
                        Icon(Icons.Default.MyLocation, contentDescription = null, tint = PartnerColors.OceanDeep, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Use My GPS", color = PartnerColors.OceanDeep, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            val lat = latText.toDoubleOrNull() ?: current.centerLat
                            val lng = lngText.toDoubleOrNull() ?: current.centerLng
                            val uri = Uri.parse("geo:$lat,$lng?q=$lat,$lng(${Uri.encode(shopName)})")
                            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                        },
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, PartnerColors.Border),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = PartnerColors.TextDark, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Check Pin", color = PartnerColors.TextDark, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                }

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Max Delivery Radius", fontWeight = FontWeight.SemiBold, color = PartnerColors.TextDark)
                        Text("${radiusKm.roundToInt()} km", fontWeight = FontWeight.Bold, color = PartnerColors.OceanDeep)
                    }
                    Slider(
                        value = radiusKm,
                        onValueChange = { radiusKm = it },
                        valueRange = 2f..25f,
                        steps = 22,
                        colors = SliderDefaults.colors(
                            thumbColor = PartnerColors.OceanDeep,
                            activeTrackColor = PartnerColors.OceanDeep,
                            inactiveTrackColor = PartnerColors.SkyBottom
                        )
                    )
                }

                Button(
                    onClick = {
                        val lat = latText.toDoubleOrNull() ?: current.centerLat
                        val lng = lngText.toDoubleOrNull() ?: current.centerLng
                        val updated = current.copy(
                            shopName = shopName.trim().ifBlank { "T3 Entreprises Mart" },
                            upiId = upiId.trim().ifBlank { "t3entreprises@upi" },
                            deliveryFee = liveRate,
                            feePerKm = liveRate,
                            storeLocationLabel = locationLabel.trim().ifBlank { "T3 Entreprises Mart, Palin H.Q." },
                            centerLat = lat,
                            centerLng = lng,
                            deliveryRadiusKm = radiusKm.roundToInt().toDouble()
                        )
                        store.updateSettings(updated)
                        Toast.makeText(context, "Shop reach & ₹$liveRate/km fee saved!", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = PartnerColors.YellowCta)
                ) {
                    Text("Save Shop Settings", color = PartnerColors.TextDark, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) PartnerColors.OceanDeep else PartnerColors.Canvas)
            .border(
                1.dp,
                if (selected) PartnerColors.OceanDeep else PartnerColors.Border,
                RoundedCornerShape(50)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) Color.White else PartnerColors.TextDark
        )
    }
}
