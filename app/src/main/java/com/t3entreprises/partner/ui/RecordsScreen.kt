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
import androidx.compose.material.icons.filled.CalendarMonth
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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

private data class CreditEntry(
    val customerName: String,
    val amount: Double,
    val timestampMillis: Long,
    val settled: Boolean
)

private data class DaySummary(
    val dayStartMillis: Long,
    val dayOfMonth: Int,
    val totalSales: Double,
    val billCount: Int,
    val isToday: Boolean
)

private data class MonthTopSeller(
    val year: Int,
    val monthZeroBased: Int,
    val monthLabel: String,
    val topProductName: String,
    val topQty: Int,
    val topRevenue: Double,
    val monthTotalRevenue: Double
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

private fun dayRangeMillis(anchorMillis: Long): Pair<Long, Long> {
    val start = Calendar.getInstance().apply {
        timeInMillis = anchorMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val end = Calendar.getInstance().apply {
        timeInMillis = anchorMillis
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
    }.timeInMillis
    return start to end
}

private fun startOfDayMillis(millis: Long = System.currentTimeMillis()): Long =
    dayRangeMillis(millis).first

private fun shiftDays(anchorMillis: Long, deltaDays: Int): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = anchorMillis
        add(Calendar.DAY_OF_YEAR, deltaDays)
    }
    return startOfDayMillis(cal.timeInMillis)
}

private fun isSameDay(aMillis: Long, bMillis: Long): Boolean {
    if (aMillis <= 0L || bMillis <= 0L) return false
    val a = Calendar.getInstance().apply { timeInMillis = aMillis }
    val b = Calendar.getInstance().apply { timeInMillis = bMillis }
    return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
        a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
}

private fun formatDayLabel(dayMillis: Long): String {
    val todayStart = startOfDayMillis()
    val yesterdayStart = shiftDays(todayStart, -1)
    val sdf = SimpleDateFormat("EEE, dd MMM yyyy", Locale.US)
    return when {
        isSameDay(dayMillis, todayStart) -> "Today (${SimpleDateFormat("dd MMM", Locale.US).format(Date(dayMillis))})"
        isSameDay(dayMillis, yesterdayStart) -> "Yesterday (${SimpleDateFormat("dd MMM", Locale.US).format(Date(dayMillis))})"
        else -> sdf.format(Date(dayMillis))
    }
}

private fun formatShortDayTitle(dayMillis: Long): String {
    val todayStart = startOfDayMillis()
    val yesterdayStart = shiftDays(todayStart, -1)
    return when {
        isSameDay(dayMillis, todayStart) -> "Today"
        isSameDay(dayMillis, yesterdayStart) -> "Yesterday"
        else -> SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(dayMillis))
    }
}

private fun isInMonth(timestampMillis: Long, year: Int, monthZeroBased: Int): Boolean {
    if (timestampMillis <= 0L) return false
    val cal = Calendar.getInstance().apply { timeInMillis = timestampMillis }
    return cal.get(Calendar.YEAR) == year && cal.get(Calendar.MONTH) == monthZeroBased
}

@Composable
fun AdminRecordsTab(store: PartnerStore) {
    val context = LocalContext.current
    val nowCal = remember { Calendar.getInstance() }
    val todayStart = remember { startOfDayMillis() }

    var timeScope by remember { mutableStateOf(TimeScope.TODAY) }
    var pickedYear by remember { mutableIntStateOf(nowCal.get(Calendar.YEAR)) }
    var pickedMonth by remember { mutableIntStateOf(nowCal.get(Calendar.MONTH)) }
    var chartYear by remember { mutableIntStateOf(nowCal.get(Calendar.YEAR)) }
    var sourceScope by remember { mutableStateOf(SourceScope.ALL) }
    var sectionScope by remember { mutableStateOf(SectionScope.WHOLESALE) }
    var rankMetric by remember { mutableStateOf(RankMetric.REVENUE) }
    var expandFullSheet by remember { mutableStateOf(false) }

    // Non-null when user taps a day inside This Week or Pick Month
    var selectedDayMillis by remember { mutableStateOf<Long?>(null) }

    var drillCategory by remember { mutableStateOf<CategoryStat?>(null) }
    var drillProductName by remember { mutableStateOf<String?>(null) }
    var showDeleteRecordsDialog by remember { mutableStateOf(false) }
    var creditSearchQuery by remember { mutableStateOf("") }

    // Back-swipe gesture closes popups first, then exits day-detail back to Week/Month
    BackHandler(
        enabled = showDeleteRecordsDialog ||
            drillProductName != null ||
            drillCategory != null ||
            selectedDayMillis != null
    ) {
        when {
            showDeleteRecordsDialog -> showDeleteRecordsDialog = false
            drillProductName != null -> drillProductName = null
            drillCategory != null -> drillCategory = null
            selectedDayMillis != null -> {
                selectedDayMillis = null
                expandFullSheet = false
            }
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

    // Active single-day view? (Either Today tab, or a day tapped from Week / Pick Month)
    val isSingleDayView = timeScope == TimeScope.TODAY || selectedDayMillis != null
    val activeDayMillis = if (timeScope == TimeScope.TODAY) todayStart else (selectedDayMillis ?: todayStart)

    fun matchesCurrentTime(timestampMillis: Long): Boolean {
        return when {
            isSingleDayView -> isSameDay(timestampMillis, activeDayMillis)
            timeScope == TimeScope.PICK_MONTH -> isInMonth(timestampMillis, pickedYear, pickedMonth)
            timeScope == TimeScope.ALL -> true
            else -> true
        }
    }

    val filteredOrders = remember(validOrders, timeScope, selectedDayMillis, pickedYear, pickedMonth, sourceScope) {
        if (sourceScope == SourceScope.COUNTER) emptyList()
        else validOrders.filter { matchesCurrentTime(it.createdAt) }
    }
    val filteredPosSales = remember(allPosSales, timeScope, selectedDayMillis, pickedYear, pickedMonth, sourceScope) {
        if (sourceScope == SourceScope.ONLINE) emptyList()
        else allPosSales.filter { matchesCurrentTime(it.timestampMillis) }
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

    val allTimeCreditEntries = remember(allPosSales, sourceScope) {
        if (sourceScope == SourceScope.ONLINE) emptyList()
        else allPosSales
            .filter { it.creditAmount > 0.0 }
            .map { sale ->
                CreditEntry(
                    customerName = sale.customerName.trim().ifBlank { "Unnamed Customer" },
                    amount = sale.creditAmount,
                    timestampMillis = sale.timestampMillis,
                    settled = sale.creditSettled
                )
            }
            .sortedByDescending { it.timestampMillis }
    }

    val mergedLedgerLines = remember(allEnrichedItems, timeScope, selectedDayMillis, pickedYear, pickedMonth, sourceScope) {
        allEnrichedItems
            .filter { item ->
                matchesCurrentTime(item.timestampMillis) &&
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
        selectedDayMillis,
        pickedYear,
        pickedMonth,
        sourceScope,
        sectionScope
    ) {
        allEnrichedItems.filter { item ->
            val matchTime = matchesCurrentTime(item.timestampMillis)
            val matchSource = sourceScope == SourceScope.ALL || item.source == sourceScope
            val matchSection = when (sectionScope) {
                SectionScope.ALL -> true
                SectionScope.WHOLESALE -> item.section.equals("WHOLESALE", true)
                SectionScope.REGULAR -> item.section.equals("REGULAR", true)
            }
            matchTime && matchSource && matchSection
        }
    }

    val rankedProducts = remember(scopedItems, rankMetric) {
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

    // Current week (Monday .. Sunday)
    val weekDaysSummary = remember(validOrders, allPosSales, sourceScope, todayStart) {
        val cal = Calendar.getInstance().apply {
            timeInMillis = todayStart
            val dow = get(Calendar.DAY_OF_WEEK)
            val offsetFromMonday = if (dow == Calendar.SUNDAY) -6 else (Calendar.MONDAY - dow)
            add(Calendar.DAY_OF_YEAR, offsetFromMonday)
        }
        (0..6).map { idx ->
            val dayStart = startOfDayMillis(cal.timeInMillis)
            val dayOrders = if (sourceScope == SourceScope.COUNTER) emptyList()
            else validOrders.filter { isSameDay(it.createdAt, dayStart) }
            val dayPos = if (sourceScope == SourceScope.ONLINE) emptyList()
            else allPosSales.filter { isSameDay(it.timestampMillis, dayStart) }
            val total = dayOrders.sumOf { it.grandTotal.toDouble() } + dayPos.sumOf { it.totalAmount }
            val res = DaySummary(
                dayStartMillis = dayStart,
                dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
                totalSales = total,
                billCount = dayOrders.size + dayPos.size,
                isToday = isSameDay(dayStart, todayStart)
            )
            cal.add(Calendar.DAY_OF_YEAR, 1)
            res
        }
    }

    // Month calendar days (day 1 .. maxDay)
    val monthDaySummaries = remember(validOrders, allPosSales, sourceScope, pickedYear, pickedMonth, todayStart) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, pickedYear)
            set(Calendar.MONTH, pickedMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val firstDayOfWeekOffset = cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY // 0 = Sun .. 6 = Sat
        val list = (1..maxDay).map { day ->
            cal.set(Calendar.DAY_OF_MONTH, day)
            val dStart = startOfDayMillis(cal.timeInMillis)
            val dayOrders = if (sourceScope == SourceScope.COUNTER) emptyList()
            else validOrders.filter { isSameDay(it.createdAt, dStart) }
            val dayPos = if (sourceScope == SourceScope.ONLINE) emptyList()
            else allPosSales.filter { isSameDay(it.timestampMillis, dStart) }
            val total = dayOrders.sumOf { it.grandTotal.toDouble() } + dayPos.sumOf { it.totalAmount }
            DaySummary(
                dayStartMillis = dStart,
                dayOfMonth = day,
                totalSales = total,
                billCount = dayOrders.size + dayPos.size,
                isToday = isSameDay(dStart, todayStart)
            )
        }
        firstDayOfWeekOffset to list
    }

    // What sold most each month (for All Time)
    val topSellerByMonth = remember(allEnrichedItems, validOrders, allPosSales, sourceScope) {
        val cal = Calendar.getInstance()
        val monthRevenueMap = mutableMapOf<Pair<Int, Int>, Double>()
        if (sourceScope != SourceScope.COUNTER) {
            for (o in validOrders) {
                if (o.createdAt > 0L) {
                    cal.timeInMillis = o.createdAt
                    val key = cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH)
                    monthRevenueMap[key] = (monthRevenueMap[key] ?: 0.0) + o.grandTotal.toDouble()
                }
            }
        }
        if (sourceScope != SourceScope.ONLINE) {
            for (p in allPosSales) {
                if (p.timestampMillis > 0L) {
                    cal.timeInMillis = p.timestampMillis
                    val key = cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH)
                    monthRevenueMap[key] = (monthRevenueMap[key] ?: 0.0) + p.totalAmount
                }
            }
        }

        val itemsByMonth = allEnrichedItems
            .filter { (sourceScope == SourceScope.ALL || it.source == sourceScope) && it.timestampMillis > 0L }
            .groupBy { item ->
                cal.timeInMillis = item.timestampMillis
                cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH)
            }

        itemsByMonth.entries
            .sortedWith(compareByDescending, List<EnrichedSaleItem>>> { it.key.first }.thenByDescending { it.key.second })
            .map { (key, items) ->
                val winner = items
                    .groupBy { it.productName.trim().lowercase() }
                    .values
                    .map { group ->
                        Triple(
                            group.first().productName,
                            group.sumOf { it.quantity },
                            group.sumOf { it.revenue }
                        )
                    }
                    .maxWithOrNull(compareBy<Triple<String, Int, Double>> { it.second }.thenBy { it.third })
                MonthTopSeller(
                    year = key.first,
                    monthZeroBased = key.second,
                    monthLabel = formatMonthYear(key.first, key.second),
                    topProductName = winner?.first ?: "-",
                    topQty = winner?.second ?: 0,
                    topRevenue = winner?.third ?: 0.0,
                    monthTotalRevenue = monthRevenueMap[key] ?: 0.0
                )
            }
    }

    val periodLabel = when {
        isSingleDayView -> formatShortDayTitle(activeDayMillis)
        timeScope == TimeScope.PICK_MONTH -> formatMonthYear(pickedYear, pickedMonth)
        else -> timeScope.label
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(PartnerColors.Canvas),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. 4 Clean Time Range Tabs
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TimeScope.entries) { scope ->
                    FilterChipPill(
                        label = scope.label,
                        selected = timeScope == scope,
                        onClick = {
                            timeScope = scope
                            selectedDayMillis = null
                            expandFullSheet = false
                        }
                    )
                }
            }
        }

        // 2. Source Filter (All Combined / Online Mart / Counter)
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

        // Back bar when inspecting a day tapped inside This Week or Pick Month
        if (selectedDayMillis != null && timeScope != TimeScope.TODAY) {
            item {
                val backLabel = if (timeScope == TimeScope.WEEK) "Back to This Week" else "Back to ${formatMonthYear(pickedYear, pickedMonth)}"
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = PartnerColors.OceanLight,
                    border = BorderStroke(1.dp, PartnerColors.OceanDeep.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            selectedDayMillis = null
                            expandFullSheet = false
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ChevronLeft,
                                contentDescription = backLabel,
                                tint = PartnerColors.OceanDeep,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = backLabel,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = PartnerColors.OceanDeep
                            )
                        }
                        Text(
                            text = formatDayLabel(activeDayMillis),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PartnerColors.TextMuted
                        )
                    }
                }
            }
        }

        // ============================================================
        // VIEW A: CLEAN SINGLE-DAY VIEW (Today or tapped day)
        // ============================================================
        if (isSingleDayView) {
            item {
                TotalSalesHeroCard(
                    title = "TOTAL SALES (${periodLabel.uppercase()})",
                    grandRevenue = grandRevenue,
                    totalBills = filteredOrders.size + filteredPosSales.size,
                    onlineBills = filteredOrders.size,
                    counterBills = filteredPosSales.size,
                    totalUpi = totalUpi,
                    totalCash = totalCash,
                    totalCredit = totalCredit
                )
            }

            item {
                SalesSheetCard(
                    sheetTitle = "$periodLabel Sales Sheet",
                    mergedLedgerLines = mergedLedgerLines,
                    expandFullSheet = expandFullSheet,
                    onToggleExpand = { expandFullSheet = !expandFullSheet },
                    onDeleteClick = { showDeleteRecordsDialog = true },
                    onProductTap = { drillProductName = it },
                    totalUpi = totalUpi,
                    totalCash = totalCash,
                    totalCredit = totalCredit,
                    grandRevenue = grandRevenue,
                    mergedCredits = mergedCredits
                )
            }

            item {
                SectionAndMetricToggleCard(
                    sectionScope = sectionScope,
                    onSectionChange = { sectionScope = it },
                    rankMetric = rankMetric,
                    onMetricChange = { rankMetric = it }
                )
            }

            item {
                ProductsSoldBarGraphCard(
                    title = "Products Sold ($periodLabel • ${sectionScope.label})",
                    subtitle = "Tap any product bar for its monthly trend",
                    products = rankedProducts,
                    rankMetric = rankMetric,
                    onProductTap = { drillProductName = it }
                )
            }
        }

        // ============================================================
        // VIEW B: THIS WEEK (All 7 Days — tap any day for Today view)
        // ============================================================
        if (timeScope == TimeScope.WEEK && selectedDayMillis == null) {
            item {
                val weekTotal = weekDaysSummary.sumOf { it.totalSales }
                val weekBills = weekDaysSummary.sumOf { it.billCount }
                val dayFmt = remember { SimpleDateFormat("EEEE", Locale.US) }
                val dateFmt = remember { SimpleDateFormat("dd MMM", Locale.US) }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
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
                            Column {
                                Text(
                                    text = "This Week (Mon – Sun)",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = PartnerColors.OceanDeep
                                )
                                Text(
                                    text = "Tap any day to open that day's sheet & graph",
                                    fontSize = 11.sp,
                                    color = PartnerColors.TextMuted
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = PartnerColors.OceanLight
                            ) {
                                Text(
                                    text = "${formatRs(weekTotal)} • $weekBills",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = PartnerColors.OceanDeep,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = PartnerColors.Border)

                        weekDaysSummary.forEach { day ->
                            val hasSales = day.totalSales > 0.0 || day.billCount > 0
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        when {
                                            day.isToday -> PartnerColors.OceanLight
                                            hasSales -> PartnerColors.Canvas
                                            else -> Color.Transparent
                                        }
                                    )
                                    .border(
                                        1.dp,
                                        if (day.isToday) PartnerColors.OceanDeep.copy(alpha = 0.35f) else PartnerColors.Border.copy(alpha = 0.6f),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable {
                                        selectedDayMillis = day.dayStartMillis
                                        expandFullSheet = false
                                    }
                                    .padding(horizontal = 12.dp, vertical = 11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (day.isToday) PartnerColors.OceanDeep
                                                else if (hasSales) BarSky.copy(alpha = 0.3f)
                                                else PartnerColors.Border.copy(alpha = 0.5f)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${day.dayOfMonth}",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (day.isToday) Color.White else PartnerColors.OceanDeep
                                        )
                                    }
                                    Column {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = dayFmt.format(Date(day.dayStartMillis)),
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = PartnerColors.TextDark
                                            )
                                            if (day.isToday) {
                                                Surface(
                                                    shape = RoundedCornerShape(50),
                                                    color = PartnerColors.YellowCta
                                                ) {
                                                    Text(
                                                        text = "TODAY",
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = PartnerColors.OceanDeep,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = "${dateFmt.format(Date(day.dayStartMillis))} • ${day.billCount} bill${if (day.billCount == 1) "" else "s"}",
                                            fontSize = 11.sp,
                                            color = PartnerColors.TextMuted
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = formatRs(day.totalSales),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (hasSales) PartnerColors.OceanDeep else PartnerColors.TextMuted
                                    )
                                    Icon(
                                        imageVector = Icons.Default.ChevronRight,
                                        contentDescription = "Open day",
                                        tint = PartnerColors.TextMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // ============================================================
        // VIEW C: PICK MONTH (Calendar Sheet + Month Total + Top 5+)
        // ============================================================
        if (timeScope == TimeScope.PICK_MONTH && selectedDayMillis == null) {
            item {
                val (leadingBlanks, dayList) = monthDaySummaries
                MonthCalendarSheetCard(
                    monthTitle = formatMonthYear(pickedYear, pickedMonth),
                    leadingBlanks = leadingBlanks,
                    days = dayList,
                    onPrevMonth = {
                        if (pickedMonth == 0) {
                            pickedMonth = 11
                            pickedYear -= 1
                        } else {
                            pickedMonth -= 1
                        }
                    },
                    onNextMonth = {
                        if (pickedMonth == 11) {
                            pickedMonth = 0
                            pickedYear += 1
                        } else {
                            pickedMonth += 1
                        }
                    },
                    onDayTap = { dayMillis ->
                        selectedDayMillis = dayMillis
                        expandFullSheet = false
                    }
                )
            }

            item {
                TotalSalesHeroCard(
                    title = "TOTAL SALES (${formatMonthYear(pickedYear, pickedMonth).uppercase()})",
                    grandRevenue = grandRevenue,
                    totalBills = filteredOrders.size + filteredPosSales.size,
                    onlineBills = filteredOrders.size,
                    counterBills = filteredPosSales.size,
                    totalUpi = totalUpi,
                    totalCash = totalCash,
                    totalCredit = totalCredit
                )
            }

            item {
                SectionAndMetricToggleCard(
                    sectionScope = sectionScope,
                    onSectionChange = { sectionScope = it },
                    rankMetric = rankMetric,
                    onMetricChange = { rankMetric = it }
                )
            }

            item {
                TopProductsCard(
                    title = "Most Sold Items (${sectionScope.label})",
                    subtitle = "${formatMonthYear(pickedYear, pickedMonth)} • Top items • Tap for monthly trend",
                    products = rankedProducts.take(10),
                    rankMetric = rankMetric,
                    onProductTap = { drillProductName = it }
                )
            }
        }

        // ============================================================
        // VIEW D: ALL TIME (Super Detailed)
        // ============================================================
        if (timeScope == TimeScope.ALL && selectedDayMillis == null) {
            item {
                TotalSalesHeroCard(
                    title = "ALL-TIME TOTAL SALES",
                    grandRevenue = grandRevenue,
                    totalBills = filteredOrders.size + filteredPosSales.size,
                    onlineBills = filteredOrders.size,
                    counterBills = filteredPosSales.size,
                    totalUpi = totalUpi,
                    totalCash = totalCash,
                    totalCredit = totalCredit
                )
            }

            // Credit (Udhaar) Ledger: Name + Amount + Day & Time
            item {
                CreditLedgerCard(
                    entries = allTimeCreditEntries,
                    searchQuery = creditSearchQuery,
                    onSearchChange = { creditSearchQuery = it },
                    onDeleteClick = { showDeleteRecordsDialog = true }
                )
            }

            // Sales Amount Bar Graph (12 Months)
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
                                    text = "Sales Amount Bar Graph",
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
                                selectedDayMillis = null
                            }
                        )
                        Text(
                            text = "Tip: Tap any month bar to open that month's Calendar Sheet & Top Sellers.",
                            fontSize = 11.sp,
                            color = PartnerColors.TextMuted
                        )
                    }
                }
            }

            item {
                SectionAndMetricToggleCard(
                    sectionScope = sectionScope,
                    onSectionChange = { sectionScope = it },
                    rankMetric = rankMetric,
                    onMetricChange = { rankMetric = it }
                )
            }

            // All-Time Best Selling Items
            item {
                TopProductsCard(
                    title = "All-Time Best Selling Items (${sectionScope.label})",
                    subtitle = "Across all categories • Tap any product for monthly trend",
                    products = rankedProducts.take(10),
                    rankMetric = rankMetric,
                    onProductTap = { drillProductName = it }
                )
            }

            // Category Sales Breakdown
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
                                text = "No category sales recorded yet.",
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

            // What Got Sold Most In Each Month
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
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = "Monthly Top Sellers",
                                tint = PartnerColors.OceanDeep,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(
                                    text = "Most Sold Item Each Month",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = PartnerColors.TextDark
                                )
                                Text(
                                    text = "Top #1 seller per month • Tap to open that month",
                                    fontSize = 11.sp,
                                    color = PartnerColors.TextMuted
                                )
                            }
                        }

                        if (topSellerByMonth.isEmpty()) {
                            Text(
                                text = "No monthly sales data yet.",
                                fontSize = 13.sp,
                                color = PartnerColors.TextMuted,
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                        } else {
                            topSellerByMonth.forEach { m ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(PartnerColors.Canvas)
                                        .clickable {
                                            pickedYear = m.year
                                            pickedMonth = m.monthZeroBased
                                            timeScope = TimeScope.PICK_MONTH
                                            selectedDayMillis = null
                                        }
                                        .padding(11.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = m.monthLabel,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = PartnerColors.OceanDeep
                                        )
                                        Text(
                                            text = m.topProductName,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = PartnerColors.TextDark,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${m.topQty} units sold • ${formatRs(m.topRevenue)}",
                                            fontSize = 11.sp,
                                            color = PartnerColors.TextMuted
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = formatRs(m.monthTotalRevenue),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = PartnerColors.OceanDeep
                                        )
                                        Text(
                                            text = "Month total",
                                            fontSize = 10.sp,
                                            color = PartnerColors.TextMuted
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showDeleteRecordsDialog) {
        DeleteRecordsPinDialog(
            initialDayMillis = activeDayMillis,
            allOrders = validOrders,
            allPosSales = allPosSales,
            onDismiss = { showDeleteRecordsDialog = false },
            onDeleteDayBulk = { targetDayMillis, delOnline, delCounter ->
                val (start, end) = dayRangeMillis(targetDayMillis)
                val (onCnt, ctCnt) = store.deleteDailyRecords(start, end, delOnline, delCounter)
                Toast.makeText(
                    context,
                    "Deleted $onCnt online & $ctCnt counter records from ${formatShortDayTitle(targetDayMillis)}.",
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
private fun TotalSalesHeroCard(
    title: String,
    grandRevenue: Double,
    totalBills: Int,
    onlineBills: Int,
    counterBills: Int,
    totalUpi: Double,
    totalCash: Double,
    totalCredit: Double
) {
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
                        text = title,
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
                            text = "$totalBills Bills",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = PartnerColors.YellowCta
                        )
                        Text(
                            text = "Online $onlineBills • Counter $counterBills",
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

@Composable
private fun SalesSheetCard(
    sheetTitle: String,
    mergedLedgerLines: List<ProductStat>,
    expandFullSheet: Boolean,
    onToggleExpand: () -> Unit,
    onDeleteClick: () -> Unit,
    onProductTap: (String) -> Unit,
    totalUpi: Double,
    totalCash: Double,
    totalCredit: Double,
    grandRevenue: Double,
    mergedCredits: List<MergedCreditCustomer>
) {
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
                            text = sheetTitle,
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
                            modifier = Modifier.clickable(onClick = onToggleExpand)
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

                    // Password-protected Delete Button (1920)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = PartnerColors.DangerLight,
                        border = BorderStroke(1.dp, PartnerColors.Danger.copy(alpha = 0.35f)),
                        modifier = Modifier.clickable(onClick = onDeleteClick)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Delete records",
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
                    text = "No items sold on this day yet.",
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
                            .clickable { onProductTap(line.productName) }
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

@Composable
private fun SectionAndMetricToggleCard(
    sectionScope: SectionScope,
    onSectionChange: (SectionScope) -> Unit,
    rankMetric: RankMetric,
    onMetricChange: (RankMetric) -> Unit
) {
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
                        onClick = { onSectionChange(sec) },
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
                            modifier = Modifier.clickable { onMetricChange(m) }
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

@Composable
private fun ProductsSoldBarGraphCard(
    title: String,
    subtitle: String,
    products: List<ProductStat>,
    rankMetric: RankMetric,
    onProductTap: (String) -> Unit
) {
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
                    contentDescription = "Products Sold Bar Graph",
                    tint = PartnerColors.OceanDeep,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PartnerColors.TextDark
                    )
                    Text(
                        text = subtitle,
                        fontSize = 11.sp,
                        color = PartnerColors.TextMuted
                    )
                }
            }

            if (products.isEmpty()) {
                Text(
                    text = "No products sold in this filter yet.",
                    fontSize = 13.sp,
                    color = PartnerColors.TextMuted,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                val maxVal = products.maxOf {
                    if (rankMetric == RankMetric.REVENUE) it.totalRevenue else it.totalQty.toDouble()
                }.coerceAtLeast(1.0)

                products.forEachIndexed { idx, prod ->
                    val value = if (rankMetric == RankMetric.REVENUE) prod.totalRevenue else prod.totalQty.toDouble()
                    val fraction = (value / maxVal).toFloat().coerceIn(0.06f, 1f)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onProductTap(prod.productName) }
                            .padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = prod.productName,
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
                                fontWeight = FontWeight.ExtraBold,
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

@Composable
private fun TopProductsCard(
    title: String,
    subtitle: String,
    products: List<ProductStat>,
    rankMetric: RankMetric,
    onProductTap: (String) -> Unit
) {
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
                        contentDescription = "Top Products",
                        tint = PartnerColors.OceanDeep,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column {
                    Text(
                        text = title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PartnerColors.TextDark
                    )
                    Text(
                        text = subtitle,
                        fontSize = 11.sp,
                        color = PartnerColors.TextMuted
                    )
                }
            }

            if (products.isEmpty()) {
                Text(
                    text = "No sales recorded in this period yet.",
                    fontSize = 13.sp,
                    color = PartnerColors.TextMuted,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                val maxVal = products.maxOf {
                    if (rankMetric == RankMetric.REVENUE) it.totalRevenue else it.totalQty.toDouble()
                }.coerceAtLeast(1.0)

                products.forEachIndexed { idx, prod ->
                    val value = if (rankMetric == RankMetric.REVENUE) prod.totalRevenue else prod.totalQty.toDouble()
                    val fraction = (value / maxVal).toFloat().coerceIn(0.06f, 1f)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onProductTap(prod.productName) }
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

@Composable
private fun MonthCalendarSheetCard(
    monthTitle: String,
    leadingBlanks: Int,
    days: List<DaySummary>,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onDayTap: (Long) -> Unit
) {
    val weekHeaders = listOf("S", "M", "T", "W", "T", "F", "S")
    val cells: List<DaySummary?> = List(leadingBlanks) { null } + days
    val rows = cells.chunked(7)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = PartnerColors.CardWhite),
        border = BorderStroke(1.dp, PartnerColors.Border)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onPrevMonth) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = "Previous Month", tint = PartnerColors.OceanDeep)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = monthTitle,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        color = PartnerColors.OceanDeep
                    )
                    Text(
                        text = "Tap any date to open that day's sheet & graph",
                        fontSize = 10.sp,
                        color = PartnerColors.TextMuted
                    )
                }
                IconButton(onClick = onNextMonth) {
                    Icon(Icons.Default.ChevronRight, contentDescription = "Next Month", tint = PartnerColors.OceanDeep)
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                weekHeaders.forEach { d ->
                    Text(
                        text = d,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = PartnerColors.TextMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            rows.forEach { week ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (i in 0 until 7) {
                        val day = week.getOrNull(i)
                        if (day == null) {
                            Spacer(modifier = Modifier.weight(1f).height(46.dp))
                        } else {
                            val hasSales = day.totalSales > 0.0 || day.billCount > 0
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        when {
                                            day.isToday -> PartnerColors.OceanDeep
                                            hasSales -> PartnerColors.OceanLight
                                            else -> PartnerColors.Canvas.copy(alpha = 0.55f)
                                        }
                                    )
                                    .border(
                                        width = if (day.isToday || hasSales) 1.dp else 0.dp,
                                        color = when {
                                            day.isToday -> PartnerColors.YellowCta
                                            hasSales -> PartnerColors.OceanDeep.copy(alpha = 0.35f)
                                            else -> Color.Transparent
                                        },
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable { onDayTap(day.dayStartMillis) },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = "${day.dayOfMonth}",
                                        fontSize = 12.sp,
                                        fontWeight = if (hasSales || day.isToday) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = if (day.isToday) Color.White else PartnerColors.TextDark
                                    )
                                    if (hasSales) {
                                        Text(
                                            text = if (day.totalSales >= 1000) "₹${(day.totalSales / 1000).toInt()}k" else "₹${day.totalSales.toInt()}",
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (day.isToday) PartnerColors.YellowCta else PartnerColors.OceanDeep,
                                            maxLines = 1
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

@Composable
private fun CreditLedgerCard(
    entries: List<CreditEntry>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onDeleteClick: () -> Unit
) {
    val dateTimeFmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }
    val pendingTotal = remember(entries) { entries.filter { !it.settled }.sumOf { it.amount } }
    val filtered = remember(entries, searchQuery) {
        if (searchQuery.isBlank()) entries
        else entries.filter { it.customerName.contains(searchQuery.trim(), ignoreCase = true) }
    }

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
                        text = "Credit (Udhaar) Ledger",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PartnerColors.TextDark
                    )
                    Text(
                        text = "Pending: ${formatRs(pendingTotal)} • ${entries.size} total credit bills",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AccentCredit
                    )
                }

                // Password-protected Delete Button (1920)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = PartnerColors.DangerLight,
                    border = BorderStroke(1.dp, PartnerColors.Danger.copy(alpha = 0.35f)),
                    modifier = Modifier.clickable(onClick = onDeleteClick)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete records",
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

            if (entries.size > 5) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Search customer name...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (filtered.isEmpty()) {
                Text(
                    text = "No credit (Udhaar) bills found.",
                    fontSize = 13.sp,
                    color = PartnerColors.TextMuted,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    filtered.forEach { e ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (e.settled) PartnerColors.Canvas else AccentCreditBg.copy(alpha = 0.7f))
                                .padding(horizontal = 11.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = e.customerName,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = PartnerColors.TextDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (e.timestampMillis > 0L) dateTimeFmt.format(Date(e.timestampMillis)) else "Date unavailable",
                                    fontSize = 11.sp,
                                    color = PartnerColors.TextMuted
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = formatRs(e.amount),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (e.settled) PartnerColors.OceanDeep else AccentCredit
                                )
                                Text(
                                    text = if (e.settled) "PAID" else "UNPAID",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (e.settled) PartnerColors.OceanDeep else AccentCredit
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeleteRecordsPinDialog(
    initialDayMillis: Long,
    allOrders: List<PartnerOrder>,
    allPosSales: List<PosSaleRecord>,
    onDismiss: () -> Unit,
    onDeleteDayBulk: (Long, Boolean, Boolean) -> Unit,
    onDeleteSingleOrder: (PartnerOrder) -> Unit,
    onDeleteSinglePosSale: (PosSaleRecord) -> Unit
) {
    var unlocked by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf("") }

    var deleteMode by remember { mutableIntStateOf(0) } // 0 = Whole Day, 1 = Single Bill
    var targetDayMillis by remember { mutableLongStateOf(startOfDayMillis(initialDayMillis)) }
    var singleBillAllDates by remember { mutableStateOf(false) }

    var deleteOnline by remember { mutableStateOf(true) }
    var deleteCounter by remember { mutableStateOf(true) }

    val timeFmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }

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
                            label = "Whole Day",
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

                    // Shared Day Picker (for Whole Day, or Single Bill -> This Day)
                    if (deleteMode == 0 || !singleBillAllDates) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = PartnerColors.OceanLight,
                            border = BorderStroke(1.dp, PartnerColors.OceanDeep.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { targetDayMillis = shiftDays(targetDayMillis, -1) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Default.ChevronLeft, contentDescription = "Previous Day", tint = PartnerColors.OceanDeep)
                                }
                                Text(
                                    text = formatDayLabel(targetDayMillis),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = PartnerColors.OceanDeep
                                )
                                IconButton(
                                    onClick = { targetDayMillis = shiftDays(targetDayMillis, 1) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Default.ChevronRight, contentDescription = "Next Day", tint = PartnerColors.OceanDeep)
                                }
                            }
                        }
                    }

                    if (deleteMode == 0) {
                        val (start, end) = dayRangeMillis(targetDayMillis)
                        val dayOnlineCount = allOrders.count { it.createdAt in start..end }
                        val dayCounterCount = allPosSales.count { it.timestampMillis in start..end }

                        Text(
                            text = "Permanently deletes selected records from ${formatShortDayTitle(targetDayMillis)} in Firebase.",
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
                            Text("Online Mart Orders ($dayOnlineCount on this day)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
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
                            Text("Counter Sales ($dayCounterCount on this day)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChipPill(
                                label = "This Day",
                                selected = !singleBillAllDates,
                                onClick = { singleBillAllDates = false },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChipPill(
                                label = "All Dates",
                                selected = singleBillAllDates,
                                onClick = { singleBillAllDates = true },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        val (start, end) = dayRangeMillis(targetDayMillis)
                        val shownOrders = if (singleBillAllDates) {
                            allOrders.sortedByDescending { it.createdAt }
                        } else {
                            allOrders.filter { it.createdAt in start..end }.sortedByDescending { it.createdAt }
                        }
                        val shownPos = if (singleBillAllDates) {
                            allPosSales.sortedByDescending { it.timestampMillis }
                        } else {
                            allPosSales.filter { it.timestampMillis in start..end }.sortedByDescending { it.timestampMillis }
                        }

                        if (shownOrders.isEmpty() && shownPos.isEmpty()) {
                            Text(
                                text = if (singleBillAllDates) "No bills found." else "No bills on ${formatShortDayTitle(targetDayMillis)}. Use ‹ › or tap All Dates.",
                                fontSize = 12.sp,
                                color = PartnerColors.TextMuted
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 260.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(shownOrders, key = { "o_${it.id}" }) { o ->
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
                                items(shownPos, key = { "p_${it.id}" }) { s ->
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
                    onClick = { onDeleteDayBulk(targetDayMillis, deleteOnline, deleteCounter) },
                    enabled = deleteOnline || deleteCounter,
                    colors = ButtonDefaults.buttonColors(containerColor = PartnerColors.Danger)
                ) {
                    Text("Delete Day", color = Color.White, fontWeight = FontWeight.Bold)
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
