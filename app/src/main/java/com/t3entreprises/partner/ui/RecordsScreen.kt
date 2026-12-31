package com.t3entreprises.partner.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.t3entreprises.partner.data.PartnerOrder
import com.t3entreprises.partner.data.PartnerStore
import com.t3entreprises.partner.data.PosSaleRecord
import com.t3entreprises.partner.data.ProductGroup
import com.t3entreprises.partner.data.SaleLineItem
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private const val RECORDS_DELETE_PIN = "1920"

private enum class TimeScope(val label: String) {
    TODAY("Today"),
    WEEK("This Week"),
    MONTH("This Month"),
    PICK_MONTH("Pick Month"),
    ALL("All Time")
}

private enum class SourceScope(val label: String) {
    ALL("All Combined"),
    ONLINE("Online Mart"),
    COUNTER("Counter")
}

private enum class SectionScope(val label: String) {
    WHOLESALE("Wholesale"),
    REGULAR("Regular"),
    ALL("All")
}

private enum class RankMetric(val label: String) {
    REVENUE("₹ Revenue"),
    QTY("Units Sold")
}

private data class EnrichedSaleItem(
    val timestampMillis: Long,
    val source: SourceScope,
    val productName: String,
    val category: String,
    val section: String, // "WHOLESALE" or "REGULAR"
    val quantity: Int,
    val revenue: Double
)

private data class ProductStat(
    val productName: String,
    val category: String,
    val section: String,
    val totalQty: Int,
    val totalRevenue: Double
)

private data class CategoryStat(
    val category: String,
    val totalQty: Int,
    val totalRevenue: Double,
    val products: List<ProductStat>
)

private data class MergedCreditCustomer(
    val customerName: String,
    val totalCredit: Double,
    val billCount: Int
)

private val AccentUpi = Color(0xFF1D4ED8)
private val AccentUpiBg = Color(0xFFDBEAFE)
private val AccentCash = Color(0xFF0B4F71)
private val AccentCashBg = Color(0xFFE0F2FE)
private val AccentCredit = Color(0xFFB45309)
private val AccentCreditBg = Color(0xFFFEF3C7)
private val BarSky = Color(0xFF38BDF8)

private fun formatRs(amount: Double): String {
    val rounded = amount.toLong().toDouble()
    return if (abs(amount - rounded) < 0.005) {
        "₹${amount.toLong()}"
    } else {
        String.format(Locale.US, "₹%.2f", amount)
    }
}

private fun monthShortNames(): List<String> =
    listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

private fun formatMonthYear(year: Int, monthZeroBased: Int): String {
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, monthZeroBased)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    return SimpleDateFormat("MMMM yyyy", Locale.US).format(cal.time)
}

private fun todayRangeMillis(): Pair<Long, Long> {
    val start = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val end = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
    }.timeInMillis
    return start to end
}

private fun isInTimeScope(
    timestampMillis: Long,
    scope: TimeScope,
    pickedYear: Int,
    pickedMonth: Int
): Boolean {
    if (scope == TimeScope.ALL) return true
    if (timestampMillis <= 0L) return false

    val now = Calendar.getInstance()
    val target = Calendar.getInstance().apply { timeInMillis = timestampMillis }

    return when (scope) {
        TimeScope.TODAY -> {
            now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)
        }
        TimeScope.WEEK -> {
            val startOfWeek = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                add(Calendar.DAY_OF_YEAR, -6)
            }
            timestampMillis >= startOfWeek.timeInMillis
        }
        TimeScope.MONTH -> {
            now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
                now.get(Calendar.MONTH) == target.get(Calendar.MONTH)
        }
        TimeScope.PICK_MONTH -> {
            target.get(Calendar.YEAR) == pickedYear &&
                target.get(Calendar.MONTH) == pickedMonth
        }
        TimeScope.ALL -> true
    }
}

@Composable
fun AdminRecordsTab(store: PartnerStore) {
    val context = LocalContext.current
    val nowCal = remember { Calendar.getInstance() }
    var timeScope by remember { mutableStateOf(TimeScope.TODAY) }
    var pickedYear by remember { mutableIntStateOf(nowCal.get(Calendar.YEAR)) }
    var pickedMonth by remember { mutableIntStateOf(nowCal.get(Calendar.MONTH)) }
    var chartYear by remember { mutableIntStateOf(nowCal.get(Calendar.YEAR)) }
    var sourceScope by remember { mutableStateOf(SourceScope.ALL) }
    var sectionScope by remember { mutableStateOf(SectionScope.WHOLESALE) }
    var rankMetric by remember { mutableStateOf(RankMetric.REVENUE) }
    var expandFullSheet by remember { mutableStateOf(false) }

    var drillCategory by remember { mutableStateOf<CategoryStat?>(null) }
    var drillProductName by remember { mutableStateOf<String?>(null) }
    var showDeleteRecordsDialog by remember { mutableStateOf(false) }

    // Back-swipe gesture closes open dialogs cleanly step-by-step
    BackHandler(enabled = showDeleteRecordsDialog || drillProductName != null || drillCategory != null) {
        when {
            showDeleteRecordsDialog -> showDeleteRecordsDialog = false
            drillProductName != null -> drillProductName = null
            drillCategory != null -> drillCategory = null
        }
    }

    val productById = remember(store.products) {
        store.products.associateBy { it.id }
    }
    val productByName = remember(store.products) {
        store.products.associateBy { it.name.trim().lowercase() }
    }

    fun resolveMeta(item: SaleLineItem, defaultSection: String): Pair<String, String> {
        val matched: ProductGroup? =
            productById[item.productId]
                ?: productByName[item.productName.trim().lowercase()]
        val section = when {
            item.section.equals("WHOLESALE", true) -> "WHOLESALE"
            item.section.equals("REGULAR", true) -> "REGULAR"
            matched != null -> matched.section.uppercase().ifBlank { defaultSection }
            else -> defaultSection
        }
        val category = item.category.ifBlank {
            matched?.category?.ifBlank { "General" } ?: "General"
        }
        return section to category
    }

    val validOrders = remember(store.orders) {
        store.orders.filter { !it.status.equals("DECLINED", ignoreCase = true) }
    }
    val allPosSales = store.posSales

    val allEnrichedItems = remember(validOrders, allPosSales, store.products) {
        val result = mutableListOf<EnrichedSaleItem>()
        for (order in validOrders) {
            for (item in order.structuredItems) {
                val (sec, cat) = resolveMeta(item, "REGULAR")
                result.add(
                    EnrichedSaleItem(
                        timestampMillis = order.createdAt,
                        source = SourceScope.ONLINE,
                        productName = item.productName.ifBlank { "Item" },
                        category = cat,
                        section = sec,
                        quantity = item.quantity.coerceAtLeast(1),
                        revenue = item.lineTotal.coerceAtLeast(0.0)
                    )
                )
            }
        }
        for (sale in allPosSales) {
            for (item in sale.items) {
                val (sec, cat) = resolveMeta(item, "WHOLESALE")
                result.add(
                    EnrichedSaleItem(
                        timestampMillis = sale.timestampMillis,
                        source = SourceScope.COUNTER,
                        productName = item.productName.ifBlank { "Item" },
                        category = cat,
                        section = sec,
                        quantity = item.quantity.coerceAtLeast(1),
                        revenue = item.lineTotal.coerceAtLeast(0.0)
                    )
                )
            }
        }
        result
    }

    val filteredOrders = remember(validOrders, timeScope, pickedYear, pickedMonth, sourceScope) {
        if (sourceScope == SourceScope.COUNTER) emptyList()
        else validOrders.filter { isInTimeScope(it.createdAt, timeScope, pickedYear, pickedMonth) }
    }
    val filteredPosSales = remember(allPosSales, timeScope, pickedYear, pickedMonth, sourceScope) {
        if (sourceScope == SourceScope.ONLINE) emptyList()
        else allPosSales.filter { isInTimeScope(it.timestampMillis, timeScope, pickedYear, pickedMonth) }
    }

    val onlineUpi = filteredOrders
        .filter { it.paymentMethod.contains("UPI", ignoreCase = true) }
        .sumOf { it.grandTotal.toDouble() }
    val onlineCash = filteredOrders
        .filter { !it.paymentMethod.contains("UPI", ignoreCase = true) }
        .sumOf { it.grandTotal.toDouble() }

    val counterUpi = filteredPosSales.sumOf { it.upiAmount }
    val counterCash = filteredPosSales.sumOf { it.cashAmount }
    val counterPendingCredit = filteredPosSales
        .filter { !it.creditSettled && it.creditAmount > 0.0 }
        .sumOf { it.creditAmount }

    val totalUpi = onlineUpi + counterUpi
    val totalCash = onlineCash + counterCash
    val totalCredit = counterPendingCredit
    val grandRevenue = filteredOrders.sumOf { it.grandTotal.toDouble() } +
        filteredPosSales.sumOf { it.totalAmount }

    val mergedCredits = remember(filteredPosSales) {
        filteredPosSales
            .filter { !it.creditSettled && it.creditAmount > 0.0 }
            .groupBy { it.customerName.trim().ifBlank { "Unnamed Customer" }.lowercase() }
            .values
            .map { group ->
                MergedCreditCustomer(
                    customerName = group.first().customerName.trim().ifBlank { "Unnamed Customer" },
                    totalCredit = group.sumOf { it.creditAmount },
                    billCount = group.size
                )
            }
            .sortedByDescending { it.totalCredit }
    }

    val mergedLedgerLines = remember(allEnrichedItems, timeScope, pickedYear, pickedMonth, sourceScope) {
        allEnrichedItems
            .filter { item ->
                isInTimeScope(item.timestampMillis, timeScope, pickedYear, pickedMonth) &&
                    (sourceScope == SourceScope.ALL || item.source == sourceScope)
            }
            .groupBy { it.productName.trim().lowercase() }
            .values
            .map { group ->
                val sample = group.first()
                ProductStat(
                    productName = sample.productName,
                    category = sample.category,
                    section = sample.section,
                    totalQty = group.sumOf { it.quantity },
                    totalRevenue = group.sumOf { it.revenue }
                )
            }
            .sortedByDescending { it.totalQty }
    }

    val scopedItems = remember(
        allEnrichedItems,
        timeScope,
        pickedYear,
        pickedMonth,
        sourceScope,
        sectionScope
    ) {
        allEnrichedItems.filter { item ->
            val matchTime = isInTimeScope(item.timestampMillis, timeScope, pickedYear, pickedMonth)
            val matchSource = sourceScope == SourceScope.ALL || item.source == sourceScope
            val matchSection = when (sectionScope) {
                SectionScope.ALL -> true
                SectionScope.WHOLESALE -> item.section.equals("WHOLESALE", true)
                SectionScope.REGULAR -> item.section.equals("REGULAR", true)
            }
            matchTime && matchSource && matchSection
        }
    }

    val top5Products = remember(scopedItems, rankMetric) {
        scopedItems
            .groupBy { it.productName.trim().lowercase() }
            .values
            .map { group ->
                val sample = group.first()
                ProductStat(
                    productName = sample.productName,
                    category = sample.category,
                    section = sample.section,
                    totalQty = group.sumOf { it.quantity },
                    totalRevenue = group.sumOf { it.revenue }
                )
            }
            .sortedByDescending {
                if (rankMetric == RankMetric.REVENUE) it.totalRevenue else it.totalQty.toDouble()
            }
            .take(5)
    }

    val categoryStats = remember(scopedItems, rankMetric) {
        scopedItems
            .groupBy { it.category.ifBlank { "General" } }
            .map { (catName, catItems) ->
                val productList = catItems
                    .groupBy { it.productName.trim().lowercase() }
                    .values
                    .map { pGroup ->
                        val sample = pGroup.first()
                        ProductStat(
                            productName = sample.productName,
                            category = catName,
                            section = sample.section,
                            totalQty = pGroup.sumOf { it.quantity },
                            totalRevenue = pGroup.sumOf { it.revenue }
                        )
                    }
                    .sortedByDescending {
                        if (rankMetric == RankMetric.REVENUE) it.totalRevenue else it.totalQty.toDouble()
                    }
                CategoryStat(
                    category = catName,
                    totalQty = catItems.sumOf { it.quantity },
                    totalRevenue = catItems.sumOf { it.revenue },
                    products = productList
                )
            }
            .sortedByDescending {
                if (rankMetric == RankMetric.REVENUE) it.totalRevenue else it.totalQty.toDouble()
            }
    }

    val monthlyTotals = remember(validOrders, allPosSales, chartYear, sourceScope) {
        val arr = DoubleArray(12) { 0.0 }
        val cal = Calendar.getInstance()
        if (sourceScope != SourceScope.COUNTER) {
            for (o in validOrders) {
                if (o.createdAt > 0L) {
                    cal.timeInMillis = o.createdAt
                    if (cal.get(Calendar.YEAR) == chartYear) {
                        arr[cal.get(Calendar.MONTH)] += o.grandTotal.toDouble()
                    }
                }
            }
        }
        if (sourceScope != SourceScope.ONLINE) {
            for (p in allPosSales) {
                if (p.timestampMillis > 0L) {
                    cal.timeInMillis = p.timestampMillis
                    if (cal.get(Calendar.YEAR) == chartYear) {
                        arr[cal.get(Calendar.MONTH)] += p.totalAmount
                    }
                }
            }
        }
        arr.toList()
    }

    val periodLabel = if (timeScope == TimeScope.PICK_MONTH) {
        formatMonthYear(pickedYear, pickedMonth)
    } else {
        timeScope.label
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(PartnerColors.Canvas),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Time Range Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TimeScope.entries) { scope ->
                    FilterChipPill(
                        label = scope.label,
                        selected = timeScope == scope,
                        onClick = { timeScope = scope }
                    )
                }
            }
        }

        if (timeScope == TimeScope.PICK_MONTH) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = PartnerColors.CardWhite),
                    border = BorderStroke(1.dp, PartnerColors.Border)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = {
                            if (pickedMonth == 0) {
                                pickedMonth = 11
                                pickedYear -= 1
                            } else {
                                pickedMonth -= 1
                            }
                        }) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = "Previous Month", tint = PartnerColors.OceanDeep)
                        }
                        Text(
                            text = formatMonthYear(pickedYear, pickedMonth),
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = PartnerColors.OceanDeep
                        )
                        IconButton(onClick = {
                            if (pickedMonth == 11) {
                                pickedMonth = 0
                                pickedYear += 1
                            } else {
                                pickedMonth += 1
                            }
                        }) {
                            Icon(Icons.Default.ChevronRight, contentDescription = "Next Month", tint = PartnerColors.OceanDeep)
                        }
                    }
                }
            }
        }

        // 2. Source Filter (All / Online Mart / Counter)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SourceScope.entries.forEach { src ->
                    FilterChipPill(
                        label = src.label,
                        selected = sourceScope == src,
                        onClick = { sourceScope = src },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 3. Total Sales & Payment Breakdown Hero Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = PartnerColors.OceanDeep)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column {
                            Text(
                                text = "TOTAL SALES (${periodLabel.uppercase()})",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = PartnerColors.SkyTop
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = formatRs(grandRevenue),
                                fontSize = 30.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.14f)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text(
                                    text = "${filteredOrders.size + filteredPosSales.size} Bills",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PartnerColors.YellowCta
                                )
                                Text(
                                    text = "Online ${filteredOrders.size} • Counter ${filteredPosSales.size}",
                                    fontSize = 10.sp,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PaymentSplitTile(
                            label = "UPI",
                            amount = formatRs(totalUpi),
                            accent = AccentUpi,
                            bg = AccentUpiBg,
                            modifier = Modifier.weight(1f)
                        )
                        PaymentSplitTile(
                            label = "Cash",
                            amount = formatRs(totalCash),
                            accent = AccentCash,
                            bg = AccentCashBg,
                            modifier = Modifier.weight(1f)
                        )
                        PaymentSplitTile(
                            label = "Credit",
                            amount = formatRs(totalCredit),
                            accent = AccentCredit,
                            bg = AccentCreditBg,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 4. AUTO-MERGED SALES SUMMARY SHEET (+ PIN-LOCKED DELETE BUTTON)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ReceiptLong,
                                contentDescription = "Sales Sheet",
                                tint = PartnerColors.OceanDeep,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "$periodLabel Sales Sheet",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = PartnerColors.TextDark
                                )
                                Text(
                                    text = "Same products auto-added (${mergedLedgerLines.size} items)",
                                    fontSize = 11.sp,
                                    color = PartnerColors.TextMuted
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (mergedLedgerLines.size > 10) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = PartnerColors.OceanLight,
                                    modifier = Modifier.clickable { expandFullSheet = !expandFullSheet }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (expandFullSheet) "Less" else "All ${mergedLedgerLines.size}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = PartnerColors.OceanDeep
                                        )
                                        Icon(
                                            imageVector = if (expandFullSheet) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = null,
                                            tint = PartnerColors.OceanDeep,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }

                            // Password-protected Delete Button
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = PartnerColors.DangerLight,
                                border = BorderStroke(1.dp, PartnerColors.Danger.copy(alpha = 0.35f)),
                                modifier = Modifier.clickable { showDeleteRecordsDialog = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete test records",
                                        tint = PartnerColors.Danger,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Delete",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PartnerColors.Danger
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = PartnerColors.Border)

                    if (mergedLedgerLines.isEmpty()) {
                        Text(
                            text = "No items sold in this period yet.",
                            fontSize = 13.sp,
                            color = PartnerColors.TextMuted,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "PRODUCT",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = PartnerColors.TextMuted,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "QTY",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = PartnerColors.TextMuted,
                                modifier = Modifier.width(56.dp),
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "AMOUNT",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = PartnerColors.TextMuted,
                                modifier = Modifier.width(78.dp),
                                textAlign = TextAlign.End
                            )
                        }

                        val shownLines = if (expandFullSheet) mergedLedgerLines else mergedLedgerLines.take(10)
                        shownLines.forEachIndexed { idx, line ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (idx % 2 == 0) PartnerColors.Canvas.copy(alpha = 0.65f) else Color.Transparent)
                                    .clickable { drillProductName = line.productName }
                                    .padding(horizontal = 8.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = line.productName,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PartnerColors.TextDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "×${line.totalQty}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = PartnerColors.OceanDeep,
                                    modifier = Modifier.width(56.dp),
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = formatRs(line.totalRevenue),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PartnerColors.TextDark,
                                    modifier = Modifier.width(78.dp),
                                    textAlign = TextAlign.End
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = PartnerColors.Border)

                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        LedgerTotalRow("UPI Received", formatRs(totalUpi), AccentUpi)
                        LedgerTotalRow("Cash Received", formatRs(totalCash), AccentCash)
                        LedgerTotalRow("Credit (Udhaar)", formatRs(totalCredit), AccentCredit)
                        HorizontalDivider(color = PartnerColors.Border.copy(alpha = 0.6f))
                        LedgerTotalRow("Grand Total", formatRs(grandRevenue), PartnerColors.OceanDeep, boldLabel = true)
                    }

                    if (mergedCredits.isNotEmpty()) {
                        HorizontalDivider(color = PartnerColors.Border)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(AccentCreditBg)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "CREDITS (UDHAAR) — ${mergedCredits.size} CUSTOMER${if (mergedCredits.size == 1) "" else "S"}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = AccentCredit
                            )
                            mergedCredits.forEach { c ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (c.billCount > 1) "${c.customerName} (${c.billCount} bills)" else c.customerName,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = PartnerColors.TextDark,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = formatRs(c.totalCredit),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = AccentCredit
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Wholesale vs Regular Switch + Metric Toggle
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = PartnerColors.CardWhite),
                border = BorderStroke(1.dp, PartnerColors.Border)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SectionScope.entries.forEach { sec ->
                            FilterChipPill(
                                label = sec.label,
                                selected = sectionScope == sec,
                                onClick = { sectionScope = sec },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Rank bars by:",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PartnerColors.TextMuted
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            RankMetric.entries.forEach { m ->
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (rankMetric == m) PartnerColors.YellowCta else PartnerColors.Canvas,
                                    border = BorderStroke(
                                        1.dp,
                                        if (rankMetric == m) PartnerColors.OceanDeep else PartnerColors.Border
                                    ),
                                    modifier = Modifier.clickable { rankMetric = m }
                                ) {
                                    Text(
                                        text = m.label,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PartnerColors.TextDark,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. TOP 5 MOST-SOLD PRODUCTS
        item {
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
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(PartnerColors.YellowCta),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.EmojiEvents,
                                contentDescription = "Top 5",
                                tint = PartnerColors.OceanDeep,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Top 5 Most-Sold Products (${sectionScope.label})",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = PartnerColors.TextDark
                            )
                            Text(
                                text = "Across all categories • Tap any product for monthly trend",
                                fontSize = 11.sp,
                                color = PartnerColors.TextMuted
                            )
                        }
                    }

                    if (top5Products.isEmpty()) {
                        Text(
                            text = "No sales recorded in this period yet.",
                            fontSize = 13.sp,
                            color = PartnerColors.TextMuted,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        val maxVal = top5Products.maxOf {
                            if (rankMetric == RankMetric.REVENUE) it.totalRevenue else it.totalQty.toDouble()
                        }.coerceAtLeast(1.0)

                        top5Products.forEachIndexed { idx, prod ->
                            val value = if (rankMetric == RankMetric.REVENUE) prod.totalRevenue else prod.totalQty.toDouble()
                            val fraction = (value / maxVal).toFloat().coerceIn(0.06f, 1f)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { drillProductName = prod.productName }
                                    .padding(vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "#${idx + 1}  ${prod.productName}",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PartnerColors.TextDark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "${prod.totalQty} sold • ${formatRs(prod.totalRevenue)}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PartnerColors.OceanDeep
                                    )
                                }
                                Text(text = prod.category, fontSize = 10.sp, color = PartnerColors.TextMuted)
                                HorizontalBarTrack(
                                    fraction = fraction,
                                    barColor = if (idx == 0) PartnerColors.OceanDeep else BarSky
                                )
                            }
                        }
                    }
                }
            }
        }

        // 7. CATEGORY BAR DIAGRAM
        item {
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
                        Icon(
                            imageVector = Icons.Default.BarChart,
                            contentDescription = "Categories",
                            tint = PartnerColors.OceanDeep,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = "Category Sales Breakdown (${sectionScope.label})",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = PartnerColors.TextDark
                            )
                            Text(
                                text = "Tap any category bar to see top-selling products inside",
                                fontSize = 11.sp,
                                color = PartnerColors.TextMuted
                            )
                        }
                    }

                    if (categoryStats.isEmpty()) {
                        Text(
                            text = "No category sales in this period yet.",
                            fontSize = 13.sp,
                            color = PartnerColors.TextMuted,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        val maxCatVal = categoryStats.maxOf {
                            if (rankMetric == RankMetric.REVENUE) it.totalRevenue else it.totalQty.toDouble()
                        }.coerceAtLeast(1.0)

                        categoryStats.forEachIndexed { idx, cat ->
                            val value = if (rankMetric == RankMetric.REVENUE) cat.totalRevenue else cat.totalQty.toDouble()
                            val fraction = (value / maxCatVal).toFloat().coerceIn(0.06f, 1f)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(PartnerColors.Canvas.copy(alpha = 0.65f))
                                    .clickable { drillCategory = cat }
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${cat.category} (${cat.products.size} items)",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PartnerColors.TextDark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${cat.totalQty} qty • ${formatRs(cat.totalRevenue)}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = PartnerColors.OceanDeep
                                    )
                                }
                                HorizontalBarTrack(
                                    fraction = fraction,
                                    barColor = if (idx == 0) PartnerColors.OceanDeep else Color(0xFF0284C7)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 8. 12-MONTH SALES TREND BAR CHART
        item {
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
                        Column {
                            Text(
                                text = "Monthly Sales Trend",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = PartnerColors.TextDark
                            )
                            Text(
                                text = "${sourceScope.label} • Revenue by month",
                                fontSize = 11.sp,
                                color = PartnerColors.TextMuted
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { chartYear -= 1 }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Default.ChevronLeft, contentDescription = "Prev Year", tint = PartnerColors.OceanDeep)
                            }
                            Text(
                                text = "$chartYear",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = PartnerColors.OceanDeep
                            )
                            IconButton(onClick = { chartYear += 1 }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Default.ChevronRight, contentDescription = "Next Year", tint = PartnerColors.OceanDeep)
                            }
                        }
                    }

                    MonthlyVerticalBarChart(
                        values = monthlyTotals,
                        valueFormatter = { formatRs(it) },
                        onMonthTap = { mIdx ->
                            pickedYear = chartYear
                            pickedMonth = mIdx
                            timeScope = TimeScope.PICK_MONTH
                        }
                    )
                    Text(
                        text = "Tip: Tap any month bar to jump straight to that month's Sales Sheet, Top 5 & Categories.",
                        fontSize = 11.sp,
                        color = PartnerColors.TextMuted
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showDeleteRecordsDialog) {
        DeleteRecordsPinDialog(
            filteredOrders = filteredOrders,
            filteredPosSales = filteredPosSales,
            onDismiss = { showDeleteRecordsDialog = false },
            onDeleteTodayBulk = { delOnline, delCounter ->
                val (start, end) = todayRangeMillis()
                val (onCnt, ctCnt) = store.deleteDailyRecords(start, end, delOnline, delCounter)
                Toast.makeText(
                    context,
                    "Deleted $onCnt online & $ctCnt counter test records from Today.",
                    Toast.LENGTH_LONG
                ).show()
                showDeleteRecordsDialog = false
            },
            onDeleteSingleOrder = { order ->
                store.deleteOrder(order.id)
                Toast.makeText(context, "Deleted order for ${order.customerName}", Toast.LENGTH_SHORT).show()
            },
            onDeleteSinglePosSale = { sale ->
                store.deletePosSale(sale.id)
                Toast.makeText(context, "Deleted counter bill (${formatRs(sale.totalAmount)})", Toast.LENGTH_SHORT).show()
            }
        )
    }

    drillCategory?.let { cat ->
        CategoryProductsDialog(
            categoryStat = cat,
            rankMetric = rankMetric,
            onDismiss = { drillCategory = null },
            onSelectProduct = { prodName -> drillProductName = prodName }
        )
    }

    drillProductName?.let { pName ->
        ProductMonthlyTrendDialog(
            productName = pName,
            allItems = allEnrichedItems,
            initialYear = chartYear,
            onDismiss = { drillProductName = null }
        )
    }
}

@Composable
private fun DeleteRecordsPinDialog(
    filteredOrders: List<PartnerOrder>,
    filteredPosSales: List<PosSaleRecord>,
    onDismiss: () -> Unit,
    onDeleteTodayBulk: (Boolean, Boolean) -> Unit,
    onDeleteSingleOrder: (PartnerOrder) -> Unit,
    onDeleteSinglePosSale: (PosSaleRecord) -> Unit
) {
    var unlocked by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf("") }

    var deleteMode by remember { mutableIntStateOf(0) } // 0 = Today's Data, 1 = One Bill
    var deleteOnline by remember { mutableStateOf(true) }
    var deleteCounter by remember { mutableStateOf(true) }

    val timeFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (unlocked) Icons.Default.Delete else Icons.Default.Lock,
                    contentDescription = null,
                    tint = PartnerColors.Danger
                )
                Text(
                    text = if (unlocked) "Delete Test Records" else "Enter Delete Password",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp
                )
            }
        },
        text = {
            if (!unlocked) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter your 4-digit delete password to unlock record deletion.",
                        fontSize = 13.sp,
                        color = PartnerColors.TextMuted
                    )
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { raw ->
                            pinInput = raw.filter { it.isDigit() }.take(4)
                            pinError = ""
                        },
                        label = { Text("Password (4 digits)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        isError = pinError.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (pinError.isNotBlank()) {
                        Text(text = pinError, fontSize = 12.sp, color = PartnerColors.Danger, fontWeight = FontWeight.SemiBold)
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChipPill(
                            label = "Today's Data",
                            selected = deleteMode == 0,
                            onClick = { deleteMode = 0 },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChipPill(
                            label = "Single Bill",
                            selected = deleteMode == 1,
                            onClick = { deleteMode = 1 },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (deleteMode == 0) {
                        val (start, end) = remember { todayRangeMillis() }
                        val todayOnlineCount = filteredOrders.count { it.createdAt in start..end }
                        val todayCounterCount = filteredPosSales.count { it.timestampMillis in start..end }

                        Text(
                            text = "This permanently removes Today's selected records from Firebase.",
                            fontSize = 12.sp,
                            color = PartnerColors.TextMuted
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { deleteOnline = !deleteOnline }
                        ) {
                            Checkbox(
                                checked = deleteOnline,
                                onCheckedChange = { deleteOnline = it },
                                colors = CheckboxDefaults.colors(checkedColor = PartnerColors.Danger)
                            )
                            Text("Online Mart Orders ($todayOnlineCount today)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { deleteCounter = !deleteCounter }
                        ) {
                            Checkbox(
                                checked = deleteCounter,
                                onCheckedChange = { deleteCounter = it },
                                colors = CheckboxDefaults.colors(checkedColor = PartnerColors.Danger)
                            )
                            Text("Counter Sales ($todayCounterCount today)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        if (filteredOrders.isEmpty() && filteredPosSales.isEmpty()) {
                            Text(
                                text = "No bills found in this filter.",
                                fontSize = 13.sp,
                                color = PartnerColors.TextMuted
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 260.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(filteredOrders, key = { "o_${it.id}" }) { o ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(PartnerColors.Canvas)
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Online • ${o.customerName}",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "₹${o.grandTotal} • ${if (o.createdAt > 0) timeFmt.format(Date(o.createdAt)) else ""}",
                                                fontSize = 11.sp,
                                                color = PartnerColors.TextMuted
                                            )
                                        }
                                        IconButton(onClick = { onDeleteSingleOrder(o) }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete order", tint = PartnerColors.Danger, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                                items(filteredPosSales, key = { "p_${it.id}" }) { s ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(PartnerColors.Canvas)
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Counter • ${s.customerName.ifBlank { s.paymentMethod }}",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${formatRs(s.totalAmount)} • ${if (s.timestampMillis > 0) timeFmt.format(Date(s.timestampMillis)) else ""}",
                                                fontSize = 11.sp,
                                                color = PartnerColors.TextMuted
                                            )
                                        }
                                        IconButton(onClick = { onDeleteSinglePosSale(s) }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete sale", tint = PartnerColors.Danger, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (!unlocked) {
                Button(
                    onClick = {
                        if (pinInput == RECORDS_DELETE_PIN) {
                            unlocked = true
                            pinError = ""
                        } else {
                            pinError = "Wrong password. Try again."
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PartnerColors.OceanDeep)
                ) {
                    Text("Unlock", color = Color.White, fontWeight = FontWeight.Bold)
                }
            } else if (deleteMode == 0) {
                Button(
                    onClick = { onDeleteTodayBulk(deleteOnline, deleteCounter) },
                    enabled = deleteOnline || deleteCounter,
                    colors = ButtonDefaults.buttonColors(containerColor = PartnerColors.Danger)
                ) {
                    Text("Delete Today", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (unlocked && deleteMode == 1) "Done" else "Cancel")
            }
        }
    )
}

@Composable
private fun LedgerTotalRow(
    label: String,
    value: String,
    valueColor: Color,
    boldLabel: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = if (boldLabel) 14.sp else 13.sp,
            fontWeight = if (boldLabel) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = if (boldLabel) PartnerColors.TextDark else PartnerColors.TextMuted
        )
        Text(
            text = value,
            fontSize = if (boldLabel) 15.sp else 13.sp,
            fontWeight = FontWeight.ExtraBold,
            color = valueColor
        )
    }
}

@Composable
private fun FilterChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) PartnerColors.OceanDeep else PartnerColors.CardWhite)
            .border(
                1.dp,
                if (selected) PartnerColors.OceanDeep else PartnerColors.Border,
                RoundedCornerShape(50)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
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

@Composable
private fun PaymentSplitTile(
    label: String,
    amount: String,
    accent: Color,
    bg: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = accent
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = amount,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            color = PartnerColors.TextDark,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HorizontalBarTrack(
    fraction: Float,
    barColor: Color
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(9.dp)
            .clip(RoundedCornerShape(50))
            .background(PartnerColors.OceanLight)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction.coerceIn(0.05f, 1f))
                .fillMaxHeight()
                .clip(RoundedCornerShape(50))
                .background(barColor)
        )
    }
}

@Composable
private fun MonthlyVerticalBarChart(
    values: List<Double>,
    valueFormatter: (Double) -> String,
    onMonthTap: ((Int) -> Unit)? = null
) {
    val months = remember { monthShortNames() }
    val maxVal = (values.maxOrNull() ?: 0.0).coerceAtLeast(1.0)
    var selectedIdx by remember(values) {
        mutableIntStateOf(values.indices.maxByOrNull { values[it] } ?: 0)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (values.any { it > 0.0 }) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = PartnerColors.OceanLight,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${months[selectedIdx]} Total",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = PartnerColors.OceanDeep
                    )
                    Text(
                        text = valueFormatter(values[selectedIdx]),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PartnerColors.OceanDeep
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(145.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            values.forEachIndexed { idx, v ->
                val heightRatio = if (v <= 0.0) 0.03f else (v / maxVal).toFloat().coerceIn(0.08f, 1f)
                val isSelected = idx == selectedIdx && v > 0.0
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            selectedIdx = idx
                            onMonthTap?.invoke(idx)
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.76f)
                                .fillMaxHeight(heightRatio)
                                .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                .background(
                                    when {
                                        v <= 0.0 -> PartnerColors.Border
                                        isSelected -> PartnerColors.OceanDeep
                                        else -> BarSky
                                    }
                                )
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = months[idx].take(1),
                        fontSize = 10.sp,
                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                        color = if (isSelected) PartnerColors.OceanDeep else PartnerColors.TextMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryProductsDialog(
    categoryStat: CategoryStat,
    rankMetric: RankMetric,
    onDismiss: () -> Unit,
    onSelectProduct: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(categoryStat.products, query) {
        if (query.isBlank()) categoryStat.products
        else categoryStat.products.filter { it.productName.contains(query.trim(), ignoreCase = true) }
    }
    val maxVal = filtered.maxOfOrNull {
        if (rankMetric == RankMetric.REVENUE) it.totalRevenue else it.totalQty.toDouble()
    }?.coerceAtLeast(1.0) ?: 1.0

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 600.dp),
            shape = RoundedCornerShape(20.dp),
            color = PartnerColors.CardWhite
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = categoryStat.category,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = PartnerColors.OceanDeep
                        )
                        Text(
                            text = "${categoryStat.totalQty} units • ${formatRs(categoryStat.totalRevenue)} • Tap item for monthly chart",
                            fontSize = 11.sp,
                            color = PartnerColors.TextMuted
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = PartnerColors.TextDark)
                    }
                }

                if (categoryStat.products.size > 6) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search product in ${categoryStat.category}...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                HorizontalDivider(color = PartnerColors.Border)

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    itemsIndexed(filtered) { idx, prod ->
                        val v = if (rankMetric == RankMetric.REVENUE) prod.totalRevenue else prod.totalQty.toDouble()
                        val fraction = (v / maxVal).toFloat().coerceIn(0.06f, 1f)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(PartnerColors.Canvas)
                                .clickable { onSelectProduct(prod.productName) }
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "#${idx + 1} ${prod.productName}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PartnerColors.TextDark,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${prod.totalQty} sold • ${formatRs(prod.totalRevenue)}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PartnerColors.OceanDeep
                                )
                            }
                            HorizontalBarTrack(
                                fraction = fraction,
                                barColor = if (idx == 0) PartnerColors.OceanDeep else BarSky
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProductMonthlyTrendDialog(
    productName: String,
    allItems: List<EnrichedSaleItem>,
    initialYear: Int,
    onDismiss: () -> Unit
) {
    var year by remember { mutableIntStateOf(initialYear) }
    val monthlyQty = remember(allItems, productName, year) {
        val arr = DoubleArray(12) { 0.0 }
        val cal = Calendar.getInstance()
        for (item in allItems) {
            if (item.productName.equals(productName, ignoreCase = true) && item.timestampMillis > 0L) {
                cal.timeInMillis = item.timestampMillis
                if (cal.get(Calendar.YEAR) == year) {
                    arr[cal.get(Calendar.MONTH)] += item.quantity.toDouble()
                }
            }
        }
        arr.toList()
    }
    val totalYearQty = monthlyQty.sum().toInt()

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = PartnerColors.CardWhite
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = productName,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = PartnerColors.OceanDeep,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$totalYearQty units sold in $year",
                            fontSize = 12.sp,
                            color = PartnerColors.TextMuted
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { year -= 1 }) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = "Prev Year", tint = PartnerColors.OceanDeep)
                    }
                    Text(
                        text = "$year",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PartnerColors.OceanDeep
                    )
                    IconButton(onClick = { year += 1 }) {
                        Icon(Icons.Default.ChevronRight, contentDescription = "Next Year", tint = PartnerColors.OceanDeep)
                    }
                }

                MonthlyVerticalBarChart(
                    values = monthlyQty,
                    valueFormatter = { "${it.toInt()} units sold" }
                )
            }
        }
    }
}
