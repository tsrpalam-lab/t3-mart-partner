package com.t3entreprises.partner

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class OrderAlertService : Service() {

    private var listenerRegistration: ListenerRegistration? = null
    private val knownOrderIds = HashSet<String>()
    private var initialSnapshotLoaded = false
    private var unreadAlertCount = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        startAsForeground()
        startOrderListener()
        return START_STICKY
    }

    private fun startAsForeground() {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            100,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_STATUS)
            .setSmallIcon(R.drawable.ic_launcher_partner)
            .setContentTitle("T3 Admin Online")
            .setContentText("Listening live for new customer orders")
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pendingIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIF_ID_SERVICE,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIF_ID_SERVICE, notification)
        }
    }

    private fun startOrderListener() {
        if (listenerRegistration != null) return

        val db = FirebaseFirestore.getInstance()
        listenerRegistration = db.collection("orders")
            .addSnapshotListener { snap, error ->
                if (error != null || snap == null) return@addSnapshotListener

                if (!initialSnapshotLoaded) {
                    snap.documents.forEach { knownOrderIds.add(it.id) }
                    initialSnapshotLoaded = true
                    return@addSnapshotListener
                }

                for (change in snap.documentChanges) {
                    if (change.type == DocumentChange.Type.ADDED) {
                        val doc = change.document
                        if (knownOrderIds.add(doc.id)) {
                            val status = doc.getString("status").orEmpty()
                            if (status != "DELIVERED" && status != "DECLINED") {
                                val customer = doc.getString("customerName").orEmpty().ifBlank { "Customer" }
                                val total = (doc.getLong("grandTotal") ?: 0L).toInt()
                                val payment = doc.getString("paymentMethod").orEmpty().ifBlank { "COD" }
                                unreadAlertCount += 1
                                postNewOrderNotification(
                                    customerName = customer,
                                    grandTotal = total,
                                    paymentMethod = payment,
                                    badgeCount = unreadAlertCount
                                )
                                playNewOrderChime()
                            }
                        }
                    }
                }
            }
    }

    private fun postNewOrderNotification(
        customerName: String,
        grandTotal: Int,
        paymentMethod: String,
        badgeCount: Int
    ) {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_ORDERS_TAB, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            200,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val notification = NotificationCompat.Builder(this, CHANNEL_NEW_ORDER)
            .setSmallIcon(R.drawable.ic_launcher_partner)
            .setContentTitle("New Order Received • ₹$grandTotal")
            .setContentText("$customerName • $paymentMethod — Tap to open Orders")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setSound(soundUri)
            .setVibrate(longArrayOf(0, 280, 140, 320))
            .setNumber(badgeCount)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID_NEW_ORDER, notification)
    }

    override fun onDestroy() {
        listenerRegistration?.remove()
        listenerRegistration = null
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_STATUS = "t3_store_online_channel"
        const val CHANNEL_NEW_ORDER = "t3_new_order_channel"
        const val NOTIF_ID_SERVICE = 4001
        const val NOTIF_ID_NEW_ORDER = 4002
        const val ACTION_STOP = "com.t3entreprises.partner.STOP_ORDER_ALERT"
        const val EXTRA_OPEN_ORDERS_TAB = "open_orders_tab"

        fun ensureChannels(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val statusChannel = NotificationChannel(
                CHANNEL_STATUS,
                "Store Online Listener",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps T3 Admin listening for new customer orders"
                setShowBadge(false)
            }

            val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val audioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val orderChannel = NotificationChannel(
                CHANNEL_NEW_ORDER,
                "New Customer Orders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alert sound and app icon red dot when a new order is placed"
                setShowBadge(true)
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 280, 140, 320)
                setSound(soundUri, audioAttrs)
            }

            nm.createNotificationChannel(statusChannel)
            nm.createNotificationChannel(orderChannel)
        }

        fun start(context: Context) {
            try {
                ensureChannels(context)
                val intent = Intent(context, OrderAlertService::class.java)
                ContextCompat.startForegroundService(context, intent)
            } catch (_: Exception) {
                // Ignore if OS blocks background start; will start when app returns to foreground
            }
        }

        fun stop(context: Context) {
            try {
                val intent = Intent(context, OrderAlertService::class.java).apply {
                    action = ACTION_STOP
                }
                context.startService(intent)
            } catch (_: Exception) {
            }
        }

        fun clearOrderBadge(context: Context) {
            try {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.cancel(NOTIF_ID_NEW_ORDER)
            } catch (_: Exception) {
            }
        }

        fun playNewOrderChime() {
            Thread {
                try {
                    val sampleRate = 44100
                    // Bright 4-note shop bell: C6 -> E6 -> G6 -> C7
                    val notes = listOf(
                        1046.50 to 0.14,
                        1318.51 to 0.14,
                        1567.98 to 0.14,
                        2093.00 to 0.34
                    )
                    val totalSamples = notes.sumOf { (sampleRate * it.second).toInt() }
                    val pcm = ShortArray(totalSamples)
                    var cursor = 0
                    for ((freq, durSec) in notes) {
                        val count = (sampleRate * durSec).toInt()
                        for (i in 0 until count) {
                            val t = i.toDouble() / sampleRate
                            val attack = (i / 180.0).coerceAtMost(1.0)
                            val decay = exp(-5.2 * t)
                            val fundamental = sin(2.0 * PI * freq * t)
                            val harmonic = 0.32 * sin(2.0 * PI * (freq * 2.0) * t)
                            val sample = (fundamental + harmonic) * attack * decay * 0.72
                            pcm[cursor++] = (sample * Short.MAX_VALUE).toInt()
                                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                        }
                    }

                    val audioTrack = AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build()
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(sampleRate)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build()
                        )
                        .setBufferSizeInBytes(pcm.size * 2)
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .build()

                    audioTrack.write(pcm, 0, pcm.size)
                    audioTrack.play()
                    Thread.sleep(950)
                    audioTrack.stop()
                    audioTrack.release()
                } catch (_: Exception) {
                }
            }.start()
        }
    }
}
