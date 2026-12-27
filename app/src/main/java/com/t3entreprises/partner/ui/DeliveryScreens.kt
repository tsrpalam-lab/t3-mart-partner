package com.t3entreprises.partner.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.t3entreprises.partner.data.PartnerOrder
import com.t3entreprises.partner.data.PartnerStore

@Composable
fun DeliveryBoyDashboard(
    store: PartnerStore,
    deliveryPhone: String,
    deliveryName: String
) {
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) } // 0 = Assigned, 1 = Completed

    val cleanMyPhone = deliveryPhone.filter { it.isDigit() }.takeLast(10)
    val myOrders = store.orders.filter { o ->
        val assigned = o.assignedDeliveryPhone.filter { it.isDigit() }.takeLast(10)
        assigned.isNotBlank() && assigned == cleanMyPhone && o.status != "DECLINED"
    }

    val activeOrders = myOrders.filter { it.status != "DELIVERED" }
    val doneOrders = myOrders.filter { it.status == "DELIVERED" }
    val showing = if (tab == 0) activeOrders else doneOrders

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
            DeliveryTabPill(
                label = "Assigned (${activeOrders.size})",
                selected = tab == 0,
                onClick = { tab = 0 },
                modifier = Modifier.weight(1f)
            )
            DeliveryTabPill(
                label = "Completed (${doneOrders.size})",
                selected = tab == 1,
                onClick = { tab = 1 },
                modifier = Modifier.weight(1f)
            )
        }
        HorizontalDivider(color = PartnerColors.Border)

        if (showing.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (tab == 0) "No assigned deliveries right now." else "No completed deliveries yet.",
                        color = PartnerColors.TextMuted,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Logged in as $deliveryName",
                        color = PartnerColors.TextSubtle,
                        fontSize = 12.sp
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(showing, key = { it.id }) { order ->
                    DeliveryOrderCard(
                        order = order,
                        isCompleted = tab == 1,
                        onCall = {
                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${order.customerPhone}"))
                            context.startActivity(intent)
                        },
                        onMap = {
                            val uri = Uri.parse("geo:${order.lat},${order.lng}?q=${order.lat},${order.lng}(${Uri.encode(order.customerName)})")
                            val intent = Intent(Intent.ACTION_VIEW, uri)
                            context.startActivity(intent)
                        },
                        onVerifyCode = { code ->
                            val msg = store.verifyDeliveryCodeAndComplete(order, code)
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun DeliveryOrderCard(
    order: PartnerOrder,
    isCompleted: Boolean,
    onCall: () -> Unit,
    onMap: () -> Unit,
    onVerifyCode: (String) -> Unit
) {
    var enteredCode by remember(order.id) { mutableStateOf("") }
    val isUpi = order.paymentMethod.equals("UPI", ignoreCase = true)
    val isPaidUpi = isUpi && (order.status == "PAID_UPI" || order.status == "DELIVERED")

    Card(
        modifier = Modifier.fillMaxWidth(),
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
                Text(
                    text = "Order #${order.id.takeLast(6).uppercase()}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = PartnerColors.TextDark
                )
                PartnerStatusBadge(
                    text = if (isCompleted) "DELIVERED" else "OUT FOR DELIVERY",
                    bg = if (isCompleted) PartnerColors.PaidBlueLight else PartnerColors.OceanLight,
                    fg = if (isCompleted) PartnerColors.PaidBlue else PartnerColors.OceanDeep
                )
            }

            // Payment collection banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isPaidUpi) PartnerColors.PaidBlueLight else PartnerColors.AmberLight)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Column {
                    Text(
                        text = when {
                            isPaidUpi -> "PREPAID UPI — DO NOT COLLECT CASH"
                            isUpi -> "UPI PENDING CHECK — ₹${order.grandTotal}"
                            else -> "COLLECT CASH (COD): ₹${order.grandTotal}"
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = if (isPaidUpi) PartnerColors.PaidBlue else PartnerColors.Amber
                    )
                    Text(
                        text = "Items ₹${order.itemTotal} + Delivery ₹${order.deliveryFee}",
                        fontSize = 12.sp,
                        color = PartnerColors.TextMuted
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(order.customerName, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = PartnerColors.TextDark)
                Text(order.customerPhone, fontSize = 13.sp, color = PartnerColors.TextMuted)
                Text(order.addressLabel, fontSize = 13.sp, color = PartnerColors.TextDark)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCall,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, PartnerColors.OceanDeep)
                ) {
                    Icon(Icons.Default.Call, contentDescription = null, tint = PartnerColors.OceanDeep, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Call", color = PartnerColors.OceanDeep, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                Button(
                    onClick = onMap,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = PartnerColors.OceanDeep)
                ) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open Maps", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }

            HorizontalDivider(color = PartnerColors.Border)

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Items to Deliver:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PartnerColors.TextMuted)
                order.items.forEach { line ->
                    Text(
                        text = "• ${formatOrderItemLine(line)}",
                        fontSize = 13.sp,
                        color = PartnerColors.TextDark
                    )
                }
            }

            if (!isCompleted) {
                HorizontalDivider(color = PartnerColors.Border)
                Text(
                    text = "Ask customer for their 4-digit Delivery Code:",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = PartnerColors.TextDark
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = enteredCode,
                        onValueChange = { enteredCode = it.filter { ch -> ch.isDigit() }.take(4) },
                        placeholder = { Text("4-digit code") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { onVerifyCode(enteredCode) },
                        enabled = enteredCode.length == 4,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PartnerColors.YellowCta,
                            disabledContainerColor = PartnerColors.Border
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Text("Complete", color = PartnerColors.TextDark, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun DeliveryTabPill(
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
