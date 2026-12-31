package com.t3entreprises.partner.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import java.util.UUID
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object MartGeo {
    const val PALIN_HQ_LAT = 27.70389
    const val PALIN_HQ_LNG = 93.69101
    const val OLD_PALIN_LAT = 27.7417
    const val OLD_PALIN_LNG = 93.6029

    fun distanceKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLng / 2) * sin(dLng / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }

    fun calculateDeliveryFee(distanceKm: Double, ratePerKm: Int): Int {
        val safeRate = if (ratePerKm > 0) ratePerKm else 20
        val billedKm = ceil(distanceKm.coerceAtLeast(0.01)).toInt().coerceAtLeast(1)
        return billedKm * safeRate
    }
}

data class PartnerSession(
    val role: String, // "ADMIN"
    val name: String,
    val phone: String
)

data class AdminConfig(
    val name: String = "Owner",
    val phone: String = "",
    val pin: String = ""
)

data class DeliveryArea(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val fee: Int = 20,
    val active: Boolean = true
)

data class ShopSettings(
    val shopName: String = "T3 Entreprises Mart",
    val upiId: String = "t3entreprises@upi",
    val deliveryFee: Int = 20,
    val feePerKm: Int = 20,
    val storeLocationLabel: String = "T3 Entreprises Mart, Palin H.Q.",
    val centerLat: Double = MartGeo.PALIN_HQ_LAT,
    val centerLng: Double = MartGeo.PALIN_HQ_LNG,
    val deliveryRadiusKm: Double = 10.0,
    val customCategories: List<String> = emptyList(),
    val deliveryAreas: List<DeliveryArea> = emptyList()
)

data class ProductVariant(
    val id: String = "",
    val flavorName: String = "",
    val packSize: String = "",
    val price: Int = 0,
    val stock: Int = 0,
    val codAllowed: Boolean = true,
    val photoPath: String = "",
    val photoPaths: List<String> = emptyList(),
    val accentHex: String = "#0B4F71",
    val barcode: String = ""
)

data class ProductGroup(
    val id: String = "",
    val name: String = "",
    val brand: String = "",
    val section: String = "REGULAR", // "REGULAR" or "WHOLESALE"
    val category: String = "Staples & Rice",
    val description: String = "",
    val isLiveOnStore: Boolean = true,
    val variants: List<ProductVariant> = emptyList()
)

data class SaleLineItem(
    val productId: String = "",
    val productName: String = "",
    val category: String = "",
    val section: String = "", // "WHOLESALE", "REGULAR", or "" for auto-lookup
    val quantity: Int = 1,
    val unitPrice: Double = 0.0,
    val lineTotal: Double = 0.0
)

data class PartnerOrder(
    val id: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val addressLabel: String = "",
    val lat: Double = MartGeo.PALIN_HQ_LAT,
    val lng: Double = MartGeo.PALIN_HQ_LNG,
    val items: List<String> = emptyList(),
    val structuredItems: List<SaleLineItem> = emptyList(),
    val itemTotal: Int = 0,
    val deliveryFee: Int = 20,
    val grandTotal: Int = 0,
    val codEligible: Boolean = true,
    val paymentMethod: String = "COD",
    val status: String = "PENDING_APPROVAL",
    val declineReason: String = "",
    val utrRef: String = "",
    val createdAt: Long = 0L,
    val deliveryCode: String = "",
    val assignedDeliveryPhone: String = "",
    val assignedDeliveryName: String = ""
)

data class PosSaleRecord(
    val id: String = "",
    val timestampMillis: Long = 0L,
    val paymentMethod: String = "CASH",
    val totalAmount: Double = 0.0,
    val cashAmount: Double = 0.0,
    val upiAmount: Double = 0.0,
    val creditAmount: Double = 0.0,
    val customerName: String = "",
    val creditSettled: Boolean = false,
    val items: List<SaleLineItem> = emptyList()
)

data class DeliveryBoy(
    val id: String = "",
    val name: String = "",
    val phone: String = "",
    val pin: String = "",
    val active: Boolean = true,
    val createdAt: Long = 0L
)

class PartnerStore(context: Context) {
    private val prefs = context.getSharedPreferences("t3_partner_session", Context.MODE_PRIVATE)
    private val db = FirebaseFirestore.getInstance()

    var session by mutableStateOf(null as PartnerSession?)
        private set
    var adminConfig by mutableStateOf(null as AdminConfig?)
        private set
    var adminLoaded by mutableStateOf(false)
        private set
    var settings by mutableStateOf(ShopSettings())
        private set
    var products by mutableStateOf(emptyList<ProductGroup>())
        private set
    var orders by mutableStateOf(emptyList<PartnerOrder>())
        private set
    var posSales by mutableStateOf(emptyList<PosSaleRecord>())
        private set
    var deliveryBoys by mutableStateOf(emptyList<DeliveryBoy>())
        private set

    init {
        restoreSession()
        listenAdminConfig()
        listenSettings()
        listenProducts()
        listenOrders()
        listenPosSales()
        listenDeliveryBoys()
    }

    fun activePendingOrderCount(): Int {
        return orders.count {
            it.status != "DELIVERED" && it.status != "DECLINED"
        }
    }

    fun allCategories(presets: List<String>): List<String> {
        val seen = LinkedHashSet<String>()
        val result = mutableListOf<String>()
        val sources = presets + settings.customCategories + products.map { it.category }
        for (raw in sources) {
            val clean = raw.trim()
            if (clean.isBlank() || clean.equals("All", ignoreCase = true)) continue
            val key = clean.lowercase()
            if (seen.add(key)) {
                result.add(clean)
            }
        }
        return result
    }

    fun addCustomCategory(categoryName: String): String {
        val clean = categoryName.trim()
        if (clean.isBlank()) return "Enter a category name"
        if (clean.equals("All", ignoreCase = true)) return "\"All\" is reserved"
        val exists = settings.customCategories.any { it.equals(clean, ignoreCase = true) }
        if (!exists) {
            val updatedList = settings.customCategories + clean
            settings = settings.copy(customCategories = updatedList)
            db.collection("settings").document("shop")
                .set(hashMapOf("customCategories" to updatedList), SetOptions.merge())
        }
        return "Category \"$clean\" ready"
    }

    // ---- Named Delivery Areas (Palin, Sakti, Dui, etc.) ----
    private fun saveDeliveryAreasToCloud(list: List<DeliveryArea>) {
        settings = settings.copy(deliveryAreas = list)
        val areaMaps = list.map { a ->
            hashMapOf<String, Any>(
                "id" to a.id,
                "name" to a.name,
                "fee" to a.fee,
                "active" to a.active
            )
        }
        db.collection("settings").document("shop")
            .set(hashMapOf("deliveryAreas" to areaMaps), SetOptions.merge())
    }

    fun addOrUpdateDeliveryArea(name: String, fee: Int, existingId: String? = null): String {
        val clean = name.trim()
        if (clean.isBlank()) return "Enter an area name (e.g. Palin, Sakti, Dui)"
        val safeFee = fee.coerceAtLeast(0)
        val current = settings.deliveryAreas.toMutableList()
        val matchIdx = if (existingId != null) {
            current.indexOfFirst { it.id == existingId }
        } else {
            current.indexOfFirst { it.name.equals(clean, ignoreCase = true) }
        }
        if (matchIdx >= 0) {
            val old = current[matchIdx]
            current[matchIdx] = old.copy(name = clean, fee = safeFee)
            saveDeliveryAreasToCloud(current)
            return "Updated \"$clean\" (₹$safeFee)"
        } else {
            current.add(
                DeliveryArea(
                    id = "area_${UUID.randomUUID().toString().take(8)}",
                    name = clean,
                    fee = safeFee,
                    active = true
                )
            )
            saveDeliveryAreasToCloud(current)
            return "Added \"$clean\" (₹$safeFee)"
        }
    }

    fun toggleDeliveryArea(areaId: String, active: Boolean) {
        val updated = settings.deliveryAreas.map { a ->
            if (a.id == areaId) a.copy(active = active) else a
        }
        saveDeliveryAreasToCloud(updated)
    }

    fun removeDeliveryArea(areaId: String) {
        val updated = settings.deliveryAreas.filterNot { it.id == areaId }
        saveDeliveryAreasToCloud(updated)
    }

    // ---- Delete Test Sales / Daily Records ----
    fun deleteOrder(orderId: String) {
        orders = orders.filterNot { it.id == orderId }
        db.collection("orders").document(orderId).delete()
    }

    fun deletePosSale(saleId: String) {
        posSales = posSales.filterNot { it.id == saleId }
        db.collection("pos_sales").document(saleId).delete()
    }

    fun deleteDailyRecords(
        dayStartMillis: Long,
        dayEndMillis: Long,
        deleteOnline: Boolean,
        deleteCounter: Boolean
    ): Pair<Int, Int> {
        var deletedOnlineCount = 0
        var deletedCounterCount = 0

        if (deleteOnline) {
            val toDeleteOrders = orders.filter { it.createdAt in dayStartMillis..dayEndMillis }
            deletedOnlineCount = toDeleteOrders.size
            val ids = toDeleteOrders.map { it.id }.toSet()
            orders = orders.filterNot { it.id in ids }
            toDeleteOrders.forEach { o ->
                db.collection("orders").document(o.id).delete()
            }
        }

        if (deleteCounter) {
            val toDeleteSales = posSales.filter { it.timestampMillis in dayStartMillis..dayEndMillis }
            deletedCounterCount = toDeleteSales.size
            val ids = toDeleteSales.map { it.id }.toSet()
            posSales = posSales.filterNot { it.id in ids }
            toDeleteSales.forEach { s ->
                db.collection("pos_sales").document(s.id).delete()
            }
        }

        return deletedOnlineCount to deletedCounterCount
    }

    fun updateVariantStock(product: ProductGroup, variantId: String, newStock: Int) {
        val safeStock = newStock.coerceAtLeast(0)
        val updatedVariants = product.variants.map { v ->
            if (v.id == variantId) v.copy(stock = safeStock) else v
        }
        saveProduct(product.copy(variants = updatedVariants))
    }

    private fun restoreSession() {
        val role = prefs.getString("role", null) ?: return
        if (role != "ADMIN") {
            prefs.edit().clear().apply()
            return
        }
        val name = prefs.getString("name", "") ?: ""
        val phone = prefs.getString("phone", "") ?: ""
        if (phone.isNotBlank()) {
            session = PartnerSession(role = "ADMIN", name = name, phone = phone)
        }
    }

    private fun saveSession(s: PartnerSession) {
        session = s
        prefs.edit()
            .putString("role", s.role)
            .putString("name", s.name)
            .putString("phone", s.phone)
            .apply()
    }

    fun logout() {
        session = null
        prefs.edit().clear().apply()
    }

    private fun listenAdminConfig() {
        db.collection("partner_config").document("admin")
            .addSnapshotListener { snap, _ ->
                if (snap != null && snap.exists()) {
                    val phone = snap.getString("phone").orEmpty()
                    val pin = snap.getString("pin").orEmpty()
                    val name = snap.getString("name").orEmpty().ifBlank { "Admin" }
                    adminConfig = if (phone.isNotBlank() && pin.isNotBlank()) {
                        AdminConfig(name = name, phone = phone, pin = pin)
                    } else {
                        null
                    }
                } else {
                    adminConfig = null
                }
                adminLoaded = true
            }
    }

    private fun listenSettings() {
        db.collection("settings").document("shop")
            .addSnapshotListener { snap, _ ->
                if (snap != null && snap.exists()) {
                    val perKm = (snap.getLong("feePerKm") ?: 20L).toInt().coerceAtLeast(1)
                    val rawCats = snap.get("customCategories") as? List<*> ?: emptyList<Any>()
                    val customCats = rawCats.mapNotNull { it?.toString()?.trim() }.filter { it.isNotBlank() }

                    val rawAreas = snap.get("deliveryAreas") as? List<*> ?: emptyList<Any>()
                    val parsedAreas = rawAreas.mapNotNull { entry ->
                        val m = entry as? Map<*, *> ?: return@mapNotNull null
                        val areaName = m["name"]?.toString()?.trim().orEmpty()
                        if (areaName.isBlank()) return@mapNotNull null
                        DeliveryArea(
                            id = m["id"]?.toString().orEmpty().ifBlank { "area_${areaName.lowercase()}" },
                            name = areaName,
                            fee = (m["fee"] as? Number)?.toInt() ?: perKm,
                            active = m["active"] as? Boolean ?: true
                        )
                    }

                    settings = ShopSettings(
                        shopName = snap.getString("shopName").orEmpty().ifBlank { "T3 Entreprises Mart" },
                        upiId = snap.getString("upiId").orEmpty().ifBlank { "t3entreprises@upi" },
                        deliveryFee = perKm,
                        feePerKm = perKm,
                        storeLocationLabel = snap.getString("storeLocationLabel").orEmpty()
                            .ifBlank { "T3 Entreprises Mart, Palin H.Q." },
                        centerLat = snap.getDouble("centerLat") ?: MartGeo.PALIN_HQ_LAT,
                        centerLng = snap.getDouble("centerLng") ?: MartGeo.PALIN_HQ_LNG,
                        deliveryRadiusKm = snap.getDouble("deliveryRadiusKm") ?: 10.0,
                        customCategories = customCats,
                        deliveryAreas = parsedAreas
                    )
                }
            }
    }

    private fun listenProducts() {
        db.collection("products")
            .addSnapshotListener { snap, _ ->
                if (snap == null) return@addSnapshotListener
                val list = snap.documents.mapNotNull { doc ->
                    val rawVariants = doc.get("variants") as? List<*> ?: emptyList<Any>()
                    val parsedVariants = rawVariants.mapNotNull { item ->
                        val m = item as? Map<*, *> ?: return@mapNotNull null
                        val rawPaths = m["photoPaths"] as? List<*> ?: emptyList<Any>()
                        val paths = rawPaths.mapNotNull { it?.toString() }.filter { it.isNotBlank() }
                        val singlePhoto = m["photoPath"]?.toString().orEmpty().ifBlank { paths.firstOrNull().orEmpty() }
                        ProductVariant(
                            id = m["id"]?.toString().orEmpty(),
                            flavorName = m["flavorName"]?.toString().orEmpty(),
                            packSize = m["packSize"]?.toString().orEmpty(),
                            price = (m["price"] as? Number)?.toInt() ?: 0,
                            stock = (m["stock"] as? Number)?.toInt() ?: 0,
                            codAllowed = m["codAllowed"] as? Boolean ?: true,
                            photoPath = singlePhoto,
                            photoPaths = if (paths.isNotEmpty()) paths else if (singlePhoto.isNotBlank()) listOf(singlePhoto) else emptyList(),
                            accentHex = "#0B4F71",
                            barcode = m["barcode"]?.toString().orEmpty()
                        )
                    }
                    ProductGroup(
                        id = doc.getString("id").orEmpty().ifBlank { doc.id },
                        name = doc.getString("name").orEmpty(),
                        brand = doc.getString("brand").orEmpty(),
                        section = doc.getString("section").orEmpty().ifBlank { "REGULAR" },
                        category = doc.getString("category").orEmpty().ifBlank { "Staples & Rice" },
                        description = doc.getString("description").orEmpty(),
                        isLiveOnStore = doc.getBoolean("isLiveOnStore") ?: true,
                        variants = parsedVariants
                    )
                }.sortedBy { it.name.lowercase() }
                products = list
            }
    }

    private fun parseLegacyItemString(raw: String): SaleLineItem {
        val trimmed = raw.trim()
        val qtyRegex = Regex("""^(\d+)\s*[xX×]\s*(.+)$""")
        val qtyMatch = qtyRegex.find(trimmed)
        val qty = qtyMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 1
        var rest = qtyMatch?.groupValues?.getOrNull(2)?.trim() ?: trimmed

        val priceRegex = Regex("""[-–—]\s*₹\s*([0-9]+(?:\.[0-9]+)?)\s*$""")
        val priceMatch = priceRegex.find(rest)
        val lineTotal = priceMatch?.groupValues?.getOrNull(1)?.toDoubleOrNull() ?: 0.0
        if (priceMatch != null) {
            rest = rest.substring(0, priceMatch.range.first).trim()
        }

        val cleanName = rest.replace(Regex("""\s*\([^)]*\)\s*$"""), "").trim().ifBlank { rest }
        val unitPrice = if (qty > 0) lineTotal / qty else lineTotal
        return SaleLineItem(
            productName = cleanName,
            quantity = qty,
            unitPrice = unitPrice,
            lineTotal = lineTotal
        )
    }

    private fun listenOrders() {
        db.collection("orders")
            .addSnapshotListener { snap, _ ->
                if (snap == null) return@addSnapshotListener
                val list = snap.documents.map { doc ->
                    val rawItems = doc.get("items") as? List<*> ?: emptyList<Any>()
                    val formattedItems = mutableListOf<String>()
                    val structured = mutableListOf<SaleLineItem>()

                    for (entry in rawItems) {
                        when (entry) {
                            is String -> {
                                formattedItems.add(entry)
                                structured.add(parseLegacyItemString(entry))
                            }
                            is Map<*, *> -> {
                                val qty = (entry["qty"] as? Number)?.toInt()
                                    ?: (entry["quantity"] as? Number)?.toInt() ?: 1
                                val name = entry["productName"]?.toString()
                                    ?: entry["name"]?.toString()
                                    ?: entry["title"]?.toString() ?: "Item"
                                val pack = entry["packSize"]?.toString()
                                    ?: entry["variantLabel"]?.toString().orEmpty()
                                val unitPrice = (entry["unitPrice"] as? Number)?.toDouble()
                                    ?: (entry["price"] as? Number)?.toDouble() ?: 0.0
                                val lineTotal = (entry["lineTotal"] as? Number)?.toDouble()
                                    ?: (unitPrice * qty)
                                val packPart = if (pack.isNotBlank()) " ($pack)" else ""
                                val pricePart = if (lineTotal > 0.0) " - ₹${lineTotal.toInt()}" else ""
                                formattedItems.add("${qty}x $name$packPart$pricePart")

                                structured.add(
                                    SaleLineItem(
                                        productId = entry["productId"]?.toString().orEmpty(),
                                        productName = name,
                                        category = entry["category"]?.toString().orEmpty(),
                                        section = entry["section"]?.toString().orEmpty(),
                                        quantity = qty,
                                        unitPrice = unitPrice,
                                        lineTotal = lineTotal
                                    )
                                )
                            }
                            else -> {
                                val str = entry?.toString().orEmpty()
                                if (str.isNotBlank()) {
                                    formattedItems.add(str)
                                    structured.add(parseLegacyItemString(str))
                                }
                            }
                        }
                    }

                    PartnerOrder(
                        id = doc.getString("id").orEmpty().ifBlank { doc.id },
                        customerName = doc.getString("customerName").orEmpty().ifBlank { "Customer" },
                        customerPhone = doc.getString("customerPhone").orEmpty(),
                        addressLabel = doc.getString("addressLabel").orEmpty(),
                        lat = doc.getDouble("lat") ?: MartGeo.PALIN_HQ_LAT,
                        lng = doc.getDouble("lng") ?: MartGeo.PALIN_HQ_LNG,
                        items = formattedItems,
                        structuredItems = structured,
                        itemTotal = (doc.getLong("itemTotal") ?: 0L).toInt(),
                        deliveryFee = (doc.getLong("deliveryFee") ?: 20L).toInt(),
                        grandTotal = (doc.getLong("grandTotal") ?: 0L).toInt(),
                        codEligible = doc.getBoolean("codEligible") ?: true,
                        paymentMethod = doc.getString("paymentMethod").orEmpty().ifBlank { "COD" },
                        status = doc.getString("status").orEmpty().ifBlank { "PENDING_APPROVAL" },
                        declineReason = doc.getString("declineReason").orEmpty(),
                        utrRef = doc.getString("utrRef").orEmpty(),
                        createdAt = doc.getLong("createdAt") ?: 0L,
                        deliveryCode = doc.getString("deliveryCode").orEmpty(),
                        assignedDeliveryPhone = doc.getString("assignedDeliveryPhone").orEmpty(),
                        assignedDeliveryName = doc.getString("assignedDeliveryName").orEmpty()
                    )
                }.sortedByDescending { it.createdAt }
                orders = list
            }
    }

    private fun listenPosSales() {
        db.collection("pos_sales")
            .addSnapshotListener { snap, _ ->
                if (snap == null) return@addSnapshotListener
                val list = snap.documents.map { doc ->
                    val rawItems = doc.get("items") as? List<*> ?: emptyList<Any>()
                    val parsedItems = rawItems.mapNotNull { entry ->
                        val m = entry as? Map<*, *> ?: return@mapNotNull null
                        val qty = (m["quantity"] as? Number)?.toInt()
                            ?: (m["qty"] as? Number)?.toInt() ?: 1
                        val unit = (m["unitPrice"] as? Number)?.toDouble() ?: 0.0
                        val total = (m["lineTotal"] as? Number)?.toDouble() ?: (unit * qty)
                        SaleLineItem(
                            productId = m["productId"]?.toString().orEmpty(),
                            productName = m["productName"]?.toString().orEmpty().ifBlank { "Item" },
                            category = m["category"]?.toString().orEmpty(),
                            section = m["section"]?.toString().orEmpty().ifBlank { "WHOLESALE" },
                            quantity = qty,
                            unitPrice = unit,
                            lineTotal = total
                        )
                    }

                    val totalAmount = (doc.get("totalAmount") as? Number)?.toDouble() ?: 0.0
                    val paymentMethod = doc.getString("paymentMethod").orEmpty().ifBlank { "CASH" }
                    val rawCash = (doc.get("cashAmount") as? Number)?.toDouble() ?: 0.0
                    val rawUpi = (doc.get("upiAmount") as? Number)?.toDouble() ?: 0.0
                    val rawCredit = (doc.get("creditAmount") as? Number)?.toDouble() ?: 0.0
                    val hasBreakdown = rawCash > 0.0 || rawUpi > 0.0 || rawCredit > 0.0

                    val effCash = if (hasBreakdown) rawCash else if (paymentMethod.equals("CASH", true)) totalAmount else 0.0
                    val effUpi = if (hasBreakdown) rawUpi else if (paymentMethod.equals("UPI", true)) totalAmount else 0.0
                    val effCredit = if (hasBreakdown) rawCredit else 0.0

                    PosSaleRecord(
                        id = doc.getString("id").orEmpty().ifBlank { doc.id },
                        timestampMillis = (doc.get("timestampMillis") as? Number)?.toLong() ?: 0L,
                        paymentMethod = paymentMethod,
                        totalAmount = totalAmount,
                        cashAmount = effCash,
                        upiAmount = effUpi,
                        creditAmount = effCredit,
                        customerName = doc.getString("customerName").orEmpty(),
                        creditSettled = doc.getBoolean("creditSettled") ?: false,
                        items = parsedItems
                    )
                }.sortedByDescending { it.timestampMillis }
                posSales = list
            }
    }

    private fun listenDeliveryBoys() {
        db.collection("delivery_boys")
            .addSnapshotListener { snap, _ ->
                if (snap == null) return@addSnapshotListener
                deliveryBoys = snap.documents.map { doc ->
                    DeliveryBoy(
                        id = doc.getString("id").orEmpty().ifBlank { doc.id },
                        name = doc.getString("name").orEmpty(),
                        phone = doc.getString("phone").orEmpty().ifBlank { doc.id },
                        pin = doc.getString("pin").orEmpty(),
                        active = doc.getBoolean("active") ?: true,
                        createdAt = doc.getLong("createdAt") ?: 0L
                    )
                }.sortedBy { it.name.lowercase() }
            }
    }

    fun setupOrLoginAdmin(name: String, phone: String, pin: String): String {
        val cleanPhone = phone.filter { it.isDigit() }
        val cleanPin = pin.filter { it.isDigit() }
        if (cleanPhone.length != 10) return "Enter a valid 10-digit phone number"
        if (cleanPin.length != 4) return "Enter a 4-digit PIN"

        val existing = adminConfig
        if (existing == null) {
            val cleanName = name.trim().ifBlank { "Owner" }
            val data = hashMapOf<String, Any>(
                "name" to cleanName,
                "phone" to cleanPhone,
                "pin" to cleanPin
            )
            db.collection("partner_config").document("admin").set(data)
            adminConfig = AdminConfig(name = cleanName, phone = cleanPhone, pin = cleanPin)
            saveSession(PartnerSession(role = "ADMIN", name = cleanName, phone = cleanPhone))
            return "Admin account created"
        }

        if (existing.phone == cleanPhone && existing.pin == cleanPin) {
            saveSession(PartnerSession(role = "ADMIN", name = existing.name, phone = existing.phone))
            return "OK"
        }
        return "Wrong Admin phone or PIN"
    }

    fun loginDeliveryBoy(phone: String, pin: String): String {
        val cleanPhone = phone.filter { it.isDigit() }
        val cleanPin = pin.filter { it.isDigit() }
        if (cleanPhone.length != 10) return "Enter a valid 10-digit phone number"
        if (cleanPin.length != 4) return "Enter a 4-digit PIN"

        val match = deliveryBoys.firstOrNull { it.phone == cleanPhone && it.pin == cleanPin }
            ?: return "Wrong phone or PIN. Ask Store Admin to check."
        if (!match.active) return "Your delivery account is paused by Admin."

        saveSession(PartnerSession(role = "DELIVERY", name = match.name, phone = match.phone))
        return "OK"
    }

    fun saveProduct(group: ProductGroup) {
        val variantMaps = group.variants.map { v ->
            hashMapOf<String, Any>(
                "id" to v.id,
                "flavorName" to v.flavorName,
                "packSize" to v.packSize,
                "price" to v.price,
                "stock" to v.stock,
                "codAllowed" to v.codAllowed,
                "photoPath" to v.photoPath,
                "photoPaths" to v.photoPaths,
                "accentHex" to 0xFF0B4F71L,
                "barcode" to v.barcode
            )
        }
        val data = hashMapOf<String, Any>(
            "id" to group.id,
            "name" to group.name,
            "brand" to group.brand,
            "section" to group.section,
            "category" to group.category,
            "description" to group.description,
            "isLiveOnStore" to group.isLiveOnStore,
            "variants" to variantMaps
        )
        db.collection("products").document(group.id).set(data, SetOptions.merge())
    }

    fun toggleProductLive(productId: String, isLive: Boolean) {
        db.collection("products").document(productId)
            .update("isLiveOnStore", isLive)
    }

    fun deleteProduct(productId: String) {
        db.collection("products").document(productId).delete()
    }

    fun confirmUpiPaid(orderId: String) {
        db.collection("orders").document(orderId)
            .update("status", "PAID_UPI")
    }

    fun assignOrderToDeliveryBoy(orderId: String, boy: DeliveryBoy) {
        val updates = hashMapOf<String, Any>(
            "assignedDeliveryPhone" to boy.phone,
            "assignedDeliveryName" to boy.name
        )
        db.collection("orders").document(orderId).set(updates, SetOptions.merge())
    }

    fun cancelOrder(orderId: String, reason: String) {
        val updates = hashMapOf<String, Any>(
            "status" to "DECLINED",
            "declineReason" to reason
        )
        db.collection("orders").document(orderId).set(updates, SetOptions.merge())
    }

    fun markDeliveredByAdmin(orderId: String) {
        db.collection("orders").document(orderId)
            .update("status", "DELIVERED")
    }

    fun verifyDeliveryCodeAndComplete(order: PartnerOrder, enteredCode: String): String {
        val clean = enteredCode.filter { it.isDigit() }
        if (clean.length != 4) return "Enter the 4-digit code from the customer"
        if (order.deliveryCode.isNotBlank() && order.deliveryCode != clean) {
            return "Wrong delivery code. Ask customer to check My Orders."
        }
        db.collection("orders").document(order.id)
            .update("status", "DELIVERED")
        return "Delivery completed!"
    }

    fun addDeliveryBoy(name: String, phone: String, pin: String): String {
        val cleanName = name.trim()
        val cleanPhone = phone.filter { it.isDigit() }
        val cleanPin = pin.filter { it.isDigit() }
        if (cleanName.isBlank()) return "Enter delivery boy's name"
        if (cleanPhone.length != 10) return "Enter a valid 10-digit phone number"
        if (cleanPin.length != 4) return "Enter a 4-digit PIN"

        val data = hashMapOf<String, Any>(
            "id" to cleanPhone,
            "name" to cleanName,
            "phone" to cleanPhone,
            "pin" to cleanPin,
            "active" to true,
            "createdAt" to System.currentTimeMillis()
        )
        db.collection("delivery_boys").document(cleanPhone).set(data)
        return "Delivery boy added"
    }

    fun toggleDeliveryBoyActive(phone: String, active: Boolean) {
        db.collection("delivery_boys").document(phone)
            .update("active", active)
    }

    fun removeDeliveryBoy(phone: String) {
        db.collection("delivery_boys").document(phone).delete()
    }

    fun updateSettings(newSettings: ShopSettings) {
        val areaMaps = newSettings.deliveryAreas.map { a ->
            hashMapOf<String, Any>(
                "id" to a.id,
                "name" to a.name,
                "fee" to a.fee,
                "active" to a.active
            )
        }
        val data = hashMapOf<String, Any>(
            "shopName" to newSettings.shopName,
            "upiId" to newSettings.upiId,
            "deliveryFee" to newSettings.feePerKm,
            "feePerKm" to newSettings.feePerKm,
            "storeLocationLabel" to newSettings.storeLocationLabel,
            "centerLat" to newSettings.centerLat,
            "centerLng" to newSettings.centerLng,
            "deliveryRadiusKm" to newSettings.deliveryRadiusKm,
            "customCategories" to newSettings.customCategories,
            "deliveryAreas" to areaMaps
        )
        db.collection("settings").document("shop").set(data, SetOptions.merge())
    }
}
