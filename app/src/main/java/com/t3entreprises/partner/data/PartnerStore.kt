package com.t3entreprises.partner.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.util.UUID
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class PartnerRole { ADMIN, DELIVERY }
enum class MartSection { REGULAR, WHOLESALE }
enum class OrderStatus { PENDING_APPROVAL, APPROVED, CONFIRMED, UPI_SUBMITTED, PAID_UPI, DELIVERED, DECLINED }

data class PartnerSession(
    val role: PartnerRole,
    val name: String,
    val phone: String
)

data class AdminConfig(
    val name: String,
    val phone: String,
    val pin: String
)

data class DeliveryBoy(
    val id: String,
    val name: String,
    val phone: String,
    val pin: String,
    val active: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

data class ProductVariant(
    val id: String,
    val flavorName: String,
    val packSize: String,
    val price: Int,
    val stock: Int,
    val codAllowed: Boolean,
    val photoPath: String = "",
    val photoPaths: List<String> = emptyList(),
    val accentHex: Long = 0xFF0B4F71,
    val barcode: String = ""
) {
    fun allPhotos(): List<String> {
        val list = photoPaths.filter { it.isNotBlank() }
        if (list.isNotEmpty()) return list
        return if (photoPath.isNotBlank()) listOf(photoPath) else emptyList()
    }

    fun primaryPhoto(): String = allPhotos().firstOrNull() ?: ""
}

data class ProductGroup(
    val id: String,
    val name: String,
    val brand: String,
    val section: MartSection,
    val category: String,
    val description: String,
    val variants: List<ProductVariant>,
    val isLiveOnStore: Boolean = true
)

data class OrderItem(
    val productId: String,
    val productName: String,
    val variantId: String,
    val flavorName: String,
    val packSize: String,
    val unitPrice: Int,
    val codAllowed: Boolean,
    val quantity: Int,
    val photoPath: String = "",
    val brand: String = "",
    val accentHex: Long = 0xFF0B4F71
)

data class PartnerOrder(
    val id: String,
    val customerName: String,
    val customerPhone: String,
    val addressLabel: String,
    val lat: Double,
    val lng: Double,
    val items: List<OrderItem>,
    val itemTotal: Int,
    val deliveryFee: Int,
    val grandTotal: Int,
    val codEligible: Boolean,
    val paymentMethod: String,
    val status: OrderStatus,
    val declineReason: String = "",
    val utrRef: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val deliveryCode: String = "",
    val assignedDeliveryPhone: String = "",
    val assignedDeliveryName: String = ""
)

data class ShopSettings(
    val shopName: String = "T3 Entreprises Mart",
    val upiId: String = "t3entreprises@upi",
    val deliveryFee: Int = 50,
    val centerLat: Double = 27.70389,
    val centerLng: Double = 93.69101,
    val deliveryRadiusKm: Double = 5.0
)

object MartGeo {
    const val PALIN_HQ_LAT = 27.70389
    const val PALIN_HQ_LNG = 93.69101
    const val OLD_PALIN_LAT = 27.7417
    const val OLD_PALIN_LNG = 93.6029

    fun distanceKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }
}

class PartnerStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("t3_partner_session_v1", Context.MODE_PRIVATE)
    private val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()

    var session by mutableStateOf<PartnerSession?>(null)
        private set

    var adminConfig by mutableStateOf<AdminConfig?>(null)
        private set

    var adminLoaded by mutableStateOf(false)
        private set

    var settings by mutableStateOf(ShopSettings())
        private set

    var products by mutableStateOf(emptyList<ProductGroup>())
        private set

    var orders by mutableStateOf(emptyList<PartnerOrder>())
        private set

    var deliveryBoys by mutableStateOf(emptyList<DeliveryBoy>())
        private set

    private var adminListener: ListenerRegistration? = null
    private var settingsListener: ListenerRegistration? = null
    private var productsListener: ListenerRegistration? = null
    private var ordersListener: ListenerRegistration? = null
    private var boysListener: ListenerRegistration? = null

    init {
        restoreSession()
        startListeners()
    }

    private fun restoreSession() {
        val roleStr = prefs.getString("role", "") ?: ""
        val name = prefs.getString("name", "") ?: ""
        val phone = prefs.getString("phone", "") ?: ""
        if (roleStr.isNotBlank() && phone.isNotBlank()) {
            val role = runCatching { PartnerRole.valueOf(roleStr) }.getOrNull()
            if (role != null) {
                session = PartnerSession(role, name, phone)
            }
        }
    }

    private fun saveSession(s: PartnerSession?) {
        prefs.edit().apply {
            if (s == null) {
                clear()
            } else {
                putString("role", s.role.name)
                putString("name", s.name)
                putString("phone", s.phone)
            }
            apply()
        }
    }

    private fun startListeners() {
        adminListener?.remove()
        adminListener = db.collection("partner_config").document("admin")
            .addSnapshotListener { doc, _ ->
                adminLoaded = true
                if (doc != null && doc.exists()) {
                    val d = doc.data
                    if (d != null) {
                        adminConfig = AdminConfig(
                            name = d["name"] as? String ?: "Admin",
                            phone = d["phone"] as? String ?: "",
                            pin = d["pin"] as? String ?: ""
                        )
                    }
                } else {
                    adminConfig = null
                }
            }

        settingsListener?.remove()
        settingsListener = db.collection("settings").document("shop")
            .addSnapshotListener { doc, _ ->
                val d = doc?.data ?: return@addSnapshotListener
                settings = ShopSettings(
                    shopName = d["shopName"] as? String ?: "T3 Entreprises Mart",
                    upiId = d["upiId"] as? String ?: "t3entreprises@upi",
                    deliveryFee = (d["deliveryFee"] as? Number)?.toInt() ?: 50,
                    centerLat = (d["centerLat"] as? Number)?.toDouble() ?: MartGeo.PALIN_HQ_LAT,
                    centerLng = (d["centerLng"] as? Number)?.toDouble() ?: MartGeo.PALIN_HQ_LNG,
                    deliveryRadiusKm = (d["deliveryRadiusKm"] as? Number)?.toDouble() ?: 5.0
                )
            }

        productsListener?.remove()
        productsListener = db.collection("products")
            .addSnapshotListener { snap, _ ->
                if (snap == null) return@addSnapshotListener
                products = snap.documents.mapNotNull { doc ->
                    val data = doc.data ?: return@mapNotNull null
                    val id = data["id"] as? String ?: doc.id
                    val name = data["name"] as? String ?: return@mapNotNull null
                    val sectionStr = data["section"] as? String ?: "REGULAR"
                    val section = runCatching { MartSection.valueOf(sectionStr) }.getOrDefault(MartSection.REGULAR)
                    val rawVariants = data["variants"] as? List<*> ?: emptyList<Any>()
                    val variants = rawVariants.mapNotNull { entry ->
                        val vm = entry as? Map<*, *> ?: return@mapNotNull null
                        val vId = vm["id"] as? String ?: return@mapNotNull null
                        val photos = (vm["photoPaths"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                        val primary = (vm["photoPath"] as? String).orEmpty().ifBlank { photos.firstOrNull().orEmpty() }
                        ProductVariant(
                            id = vId,
                            flavorName = vm["flavorName"] as? String ?: "Standard",
                            packSize = vm["packSize"] as? String ?: "1 pc",
                            price = (vm["price"] as? Number)?.toInt() ?: 0,
                            stock = (vm["stock"] as? Number)?.toInt() ?: 0,
                            codAllowed = vm["codAllowed"] as? Boolean ?: true,
                            photoPath = primary,
                            photoPaths = if (photos.isNotEmpty()) photos else if (primary.isNotBlank()) listOf(primary) else emptyList(),
                            accentHex = (vm["accentHex"] as? Number)?.toLong() ?: 0xFF0B4F71L,
                            barcode = vm["barcode"] as? String ?: ""
                        )
                    }
                    ProductGroup(
                        id = id,
                        name = name,
                        brand = data["brand"] as? String ?: "T3 Mart",
                        section = section,
                        category = data["category"] as? String ?: "Groceries",
                        description = data["description"] as? String ?: "",
                        variants = variants,
                        isLiveOnStore = data["isLiveOnStore"] as? Boolean ?: true
                    )
                }
            }

        ordersListener?.remove()
        ordersListener = db.collection("orders")
            .addSnapshotListener { snap, _ ->
                if (snap == null) return@addSnapshotListener
                orders = snap.documents.mapNotNull { doc ->
                    val data = doc.data ?: return@mapNotNull null
                    val id = data["id"] as? String ?: doc.id
                    val statusStr = data["status"] as? String ?: "CONFIRMED"
                    val status = runCatching { OrderStatus.valueOf(statusStr) }.getOrDefault(OrderStatus.CONFIRMED)
                    val rawItems = data["items"] as? List<*> ?: emptyList<Any>()
                    val items = rawItems.mapNotNull { entry ->
                        val im = entry as? Map<*, *> ?: return@mapNotNull null
                        OrderItem(
                            productId = im["productId"] as? String ?: "",
                            productName = im["productName"] as? String ?: "",
                            variantId = im["variantId"] as? String ?: "",
                            flavorName = im["flavorName"] as? String ?: "Standard",
                            packSize = im["packSize"] as? String ?: "1 pc",
                            unitPrice = (im["unitPrice"] as? Number)?.toInt() ?: 0,
                            codAllowed = im["codAllowed"] as? Boolean ?: true,
                            quantity = (im["quantity"] as? Number)?.toInt() ?: 1,
                            photoPath = im["photoPath"] as? String ?: "",
                            brand = im["brand"] as? String ?: "",
                            accentHex = (im["accentHex"] as? Number)?.toLong() ?: 0xFF0B4F71L
                        )
                    }
                    PartnerOrder(
                        id = id,
                        customerName = data["customerName"] as? String ?: "",
                        customerPhone = data["customerPhone"] as? String ?: "",
                        addressLabel = data["addressLabel"] as? String ?: "",
                        lat = (data["lat"] as? Number)?.toDouble() ?: 0.0,
                        lng = (data["lng"] as? Number)?.toDouble() ?: 0.0,
                        items = items,
                        itemTotal = (data["itemTotal"] as? Number)?.toInt() ?: 0,
                        deliveryFee = (data["deliveryFee"] as? Number)?.toInt() ?: 50,
                        grandTotal = (data["grandTotal"] as? Number)?.toInt() ?: 0,
                        codEligible = data["codEligible"] as? Boolean ?: true,
                        paymentMethod = data["paymentMethod"] as? String ?: "COD",
                        status = status,
                        declineReason = data["declineReason"] as? String ?: "",
                        utrRef = data["utrRef"] as? String ?: "",
                        createdAt = (data["createdAt"] as? Number)?.toLong() ?: 0L,
                        deliveryCode = data["deliveryCode"] as? String ?: "",
                        assignedDeliveryPhone = data["assignedDeliveryPhone"] as? String ?: "",
                        assignedDeliveryName = data["assignedDeliveryName"] as? String ?: ""
                    )
                }.sortedByDescending { it.createdAt }
            }

        boysListener?.remove()
        boysListener = db.collection("delivery_boys")
            .addSnapshotListener { snap, _ ->
                if (snap == null) return@addSnapshotListener
                deliveryBoys = snap.documents.mapNotNull { doc ->
                    val d = doc.data ?: return@mapNotNull null
                    DeliveryBoy(
                        id = d["id"] as? String ?: doc.id,
                        name = d["name"] as? String ?: "",
                        phone = d["phone"] as? String ?: doc.id,
                        pin = d["pin"] as? String ?: "",
                        active = d["active"] as? Boolean ?: true,
                        createdAt = (d["createdAt"] as? Number)?.toLong() ?: 0L
                    )
                }.sortedBy { it.name.lowercase() }
            }
    }

    // ---- AUTH ----

    fun setupOrLoginAdmin(name: String, phone: String, pin: String): String {
        val cleanPhone = phone.filter { it.isDigit() }
        if (cleanPhone.length != 10 || cleanPhone.first() !in '6'..'9') {
            return "Enter a valid 10-digit Indian mobile number."
        }
        if (pin.length != 4) return "Enter a 4-digit PIN."

        val existing = adminConfig
        if (existing == null || existing.phone.isBlank()) {
            val cleanName = name.trim().ifBlank { "Shop Admin" }
            val payload = hashMapOf(
                "name" to cleanName,
                "phone" to cleanPhone,
                "pin" to pin
            )
            db.collection("partner_config").document("admin").set(payload)
            val s = PartnerSession(PartnerRole.ADMIN, cleanName, cleanPhone)
            session = s
            saveSession(s)
            return ""
        } else {
            if (existing.phone == cleanPhone && existing.pin == pin) {
                val s = PartnerSession(PartnerRole.ADMIN, existing.name, existing.phone)
                session = s
                saveSession(s)
                return ""
            }
            return "Wrong Admin phone or PIN."
        }
    }

    fun loginDeliveryBoy(phone: String, pin: String): String {
        val cleanPhone = phone.filter { it.isDigit() }
        if (cleanPhone.length != 10) return "Enter your 10-digit registered mobile number."
        if (pin.length != 4) return "Enter your 4-digit PIN."

        val boy = deliveryBoys.find { it.phone == cleanPhone }
            ?: return "No delivery account found for +91 $cleanPhone. Ask Admin to add you."
        if (!boy.active) return "Your delivery account is currently paused by Admin."
        if (boy.pin != pin) return "Incorrect 4-digit PIN."

        val s = PartnerSession(PartnerRole.DELIVERY, boy.name, boy.phone)
        session = s
        saveSession(s)
        return ""
    }

    fun logout() {
        session = null
        saveSession(null)
    }

    // ---- PRODUCTS & SHELF VAULT ----

    fun saveProduct(group: ProductGroup) {
        val vMaps = group.variants.map { v ->
            val photos = v.allPhotos()
            mapOf(
                "id" to v.id,
                "flavorName" to v.flavorName,
                "packSize" to v.packSize,
                "price" to v.price,
                "stock" to v.stock,
                "codAllowed" to v.codAllowed,
                "photoPath" to (photos.firstOrNull() ?: ""),
                "photoPaths" to photos,
                "accentHex" to v.accentHex,
                "barcode" to v.barcode
            )
        }
        val payload = hashMapOf(
            "id" to group.id,
            "name" to group.name,
            "brand" to group.brand,
            "section" to group.section.name,
            "category" to group.category,
            "description" to group.description,
            "isLiveOnStore" to group.isLiveOnStore,
            "variants" to vMaps
        )
        db.collection("products").document(group.id).set(payload)
    }

    fun toggleProductLive(productId: String, isLive: Boolean) {
        db.collection("products").document(productId).update("isLiveOnStore", isLive)
    }

    fun deleteProduct(productId: String) {
        db.collection("products").document(productId).delete()
    }

    // ---- ORDERS & DELIVERY CODE ----

    fun confirmUpiPaid(orderId: String) {
        db.collection("orders").document(orderId).update("status", OrderStatus.PAID_UPI.name)
    }

    fun assignOrderToDeliveryBoy(orderId: String, boy: DeliveryBoy) {
        db.collection("orders").document(orderId).update(
            mapOf(
                "assignedDeliveryPhone" to boy.phone,
                "assignedDeliveryName" to boy.name
            )
        )
    }

    fun cancelOrder(orderId: String, reason: String = "Cancelled by Admin") {
        db.collection("orders").document(orderId).update(
            mapOf(
                "status" to OrderStatus.DECLINED.name,
                "declineReason" to reason
            )
        )
    }

    fun verifyDeliveryCodeAndComplete(order: PartnerOrder, enteredCode: String): String {
        val clean = enteredCode.filter { it.isDigit() }
        if (clean.length != 4) return "Enter the 4-digit code from the customer."
        if (order.deliveryCode.isNotBlank() && clean != order.deliveryCode) {
            return "Wrong code! Ask the customer to check their My Orders screen."
        }
        db.collection("orders").document(order.id).update("status", OrderStatus.DELIVERED.name)
        return ""
    }

    fun markDeliveredByAdmin(orderId: String) {
        db.collection("orders").document(orderId).update("status", OrderStatus.DELIVERED.name)
    }

    // ---- DELIVERY BOYS ----

    fun addDeliveryBoy(name: String, phone: String, pin: String): String {
        val cleanName = name.trim()
        val cleanPhone = phone.filter { it.isDigit() }
        val cleanPin = pin.filter { it.isDigit() }
        if (cleanName.length < 2) return "Enter delivery boy's full name."
        if (cleanPhone.length != 10 || cleanPhone.first() !in '6'..'9') {
            return "Enter a valid 10-digit mobile number."
        }
        if (cleanPin.length != 4) return "Set a 4-digit login PIN."

        val boy = DeliveryBoy(
            id = "DLV-${UUID.randomUUID().toString().take(6).uppercase()}",
            name = cleanName,
            phone = cleanPhone,
            pin = cleanPin,
            active = true
        )
        val payload = hashMapOf(
            "id" to boy.id,
            "name" to boy.name,
            "phone" to boy.phone,
            "pin" to boy.pin,
            "active" to boy.active,
            "createdAt" to boy.createdAt
        )
        db.collection("delivery_boys").document(cleanPhone).set(payload)
        return ""
    }

    fun toggleDeliveryBoyActive(phone: String, active: Boolean) {
        db.collection("delivery_boys").document(phone).update("active", active)
    }

    fun removeDeliveryBoy(phone: String) {
        db.collection("delivery_boys").document(phone).delete()
    }

    // ---- SHOP SETTINGS ----

    fun updateSettings(newSettings: ShopSettings) {
        val payload = hashMapOf(
            "shopName" to newSettings.shopName,
            "upiId" to newSettings.upiId,
            "deliveryFee" to newSettings.deliveryFee,
            "centerLat" to newSettings
