package com.t3entreprises.partner

import android.app.Activity
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeliveryDining
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.t3entreprises.partner.data.PartnerStore
import com.t3entreprises.partner.ui.AdminDeliveryBoysTab
import com.t3entreprises.partner.ui.AdminOrdersTab
import com.t3entreprises.partner.ui.AdminProductsTab
import com.t3entreprises.partner.ui.AdminSettingsTab
import com.t3entreprises.partner.ui.DeliveryBoyDashboard
import com.t3entreprises.partner.ui.PartnerColors

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = PartnerColors.SkyTop.toArgb()
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = true

        setContent {
            val scheme = lightColorScheme(
                primary = PartnerColors.OceanDeep,
                onPrimary = Color.White,
                background = PartnerColors.Canvas,
                surface = PartnerColors.CardWhite,
                onSurface = PartnerColors.TextDark
            )
            MaterialTheme(colorScheme = scheme) {
                PartnerAppRoot()
            }
        }
    }
}

@Composable
private fun PartnerAppRoot() {
    val context = LocalContext.current
    val store = remember { PartnerStore(context.applicationContext) }
    var lastBackPressMs by remember { mutableLongStateOf(0L) }

    BackHandler {
        val now = System.currentTimeMillis()
        if (now - lastBackPressMs < 2000L) {
            (context as? Activity)?.finish()
        } else {
            lastBackPressMs = now
            Toast.makeText(context, "Press back again to exit", Toast.LENGTH_SHORT).show()
        }
    }

    val activeSession = store.session
    if (activeSession == null) {
        PartnerLoginScreen(store = store)
    } else if (activeSession.role == "ADMIN") {
        AdminShell(store = store, adminName = activeSession.name)
    } else {
        DeliveryShell(
            store = store,
            deliveryName = activeSession.name,
            deliveryPhone = activeSession.phone
        )
    }
}

@Composable
private fun PartnerLoginScreen(store: PartnerStore) {
    val context = LocalContext.current
    var roleTab by remember { mutableIntStateOf(0) } // 0 = Admin, 1 = Delivery Boy
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }

    val isFirstAdminSetup = store.adminLoaded && store.adminConfig == null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PartnerColors.Canvas)
            .verticalScroll(rememberScrollState())
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(PartnerColors.HeaderGradient)
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 28.dp)
        ) {
            Column {
                Text(
                    text = "T3 Entreprises Partner",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = PartnerColors.OceanDeep
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Store Admin & Delivery Portal",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = PartnerColors.TextDark
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LoginRolePill(
                    label = "Store Admin",
                    selected = roleTab == 0,
                    onClick = { roleTab = 0 },
                    modifier = Modifier.weight(1f)
                )
                LoginRolePill(
                    label = "Delivery Boy",
                    selected = roleTab == 1,
                    onClick = { roleTab = 1 },
                    modifier = Modifier.weight(1f)
                )
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = PartnerColors.CardWhite),
                border = BorderStroke(1.dp, PartnerColors.Border)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (roleTab == 0) {
                        Text(
                            text = if (isFirstAdminSetup) "First-Time Admin Setup" else "Admin Sign In",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = PartnerColors.TextDark
                        )
                        Text(
                            text = if (isFirstAdminSetup) {
                                "Create your owner phone + 4-digit PIN once to lock this store."
                            } else {
                                "Enter your Admin phone number and 4-digit PIN."
                            },
                            fontSize = 13.sp,
                            color = PartnerColors.TextMuted
                        )
                        if (isFirstAdminSetup) {
                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it },
                                label = { Text("Your Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        Text(
                            text = "Delivery Boy Sign In",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = PartnerColors.TextDark
                        )
                        Text(
                            text = "Use the phone number and 4-digit PIN created by your Store Admin.",
                            fontSize = 13.sp,
                            color = PartnerColors.TextMuted
                        )
                    }

                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it.filter { ch -> ch.isDigit() }.take(10) },
                        label = { Text("10-Digit Phone Number") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = pin,
                        onValueChange = { pin = it.filter { ch -> ch.isDigit() }.take(4) },
                        label = { Text("4-Digit PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            val msg = if (roleTab == 0) {
                                store.setupOrLoginAdmin(name.ifBlank { "Admin" }, phone, pin)
                            } else {
                                store.loginDeliveryBoy(phone, pin)
                            }
                            if (msg.isNotBlank() && !msg.equals("OK", ignoreCase = true)) {
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = PartnerColors.YellowCta)
                    ) {
                        Text(
                            text = when {
                                roleTab == 0 && isFirstAdminSetup -> "Create Admin Account"
                                roleTab == 0 -> "Sign In as Admin"
                                else -> "Sign In as Delivery Boy"
                            },
                            color = PartnerColors.TextDark,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminShell(
    store: PartnerStore,
    adminName: String
) {
    var tabIndex by remember { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            PartnerTopHeader(
                title = store.settings.shopName,
                subtitle = "Admin • $adminName",
                onLogout = { store.logout() }
            )
        },
        bottomBar = {
            NavigationBar(containerColor = PartnerColors.CardWhite) {
                NavigationBarItem(
                    selected = tabIndex == 0,
                    onClick = { tabIndex = 0 },
                    icon = { Icon(Icons.Default.ReceiptLong, contentDescription = "Orders") },
                    label = { Text("Orders", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = PartnerColors.OceanDeep,
                        selectedTextColor = PartnerColors.OceanDeep,
                        indicatorColor = PartnerColors.OceanLight
                    )
                )
                NavigationBarItem(
                    selected = tabIndex == 1,
                    onClick = { tabIndex = 1 },
                    icon = { Icon(Icons.Default.Inventory2, contentDescription = "Products") },
                    label = { Text("Products", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = PartnerColors.OceanDeep,
                        selectedTextColor = PartnerColors.OceanDeep,
                        indicatorColor = PartnerColors.OceanLight
                    )
                )
                NavigationBarItem(
                    selected = tabIndex == 2,
                    onClick = { tabIndex = 2 },
                    icon = { Icon(Icons.Default.DeliveryDining, contentDescription = "Delivery") },
                    label = { Text("Delivery", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = PartnerColors.OceanDeep,
                        selectedTextColor = PartnerColors.OceanDeep,
                        indicatorColor = PartnerColors.OceanLight
                    )
                )
                NavigationBarItem(
                    selected = tabIndex == 3,
                    onClick = { tabIndex = 3 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                    label = { Text("Reach", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = PartnerColors.OceanDeep,
                        selectedTextColor = PartnerColors.OceanDeep,
                        indicatorColor = PartnerColors.OceanLight
                    )
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (tabIndex) {
                0 -> AdminOrdersTab(store)
                1 -> AdminProductsTab(store)
                2 -> AdminDeliveryBoysTab(store)
                else -> AdminSettingsTab(store)
            }
        }
    }
}

@Composable
private fun DeliveryShell(
    store: PartnerStore,
    deliveryName: String,
    deliveryPhone: String
) {
    Scaffold(
        topBar = {
            PartnerTopHeader(
                title = store.settings.shopName,
                subtitle = "Delivery • $deliveryName",
                onLogout = { store.logout() }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            DeliveryBoyDashboard(
                store = store,
                deliveryPhone = deliveryPhone,
                deliveryName = deliveryName
            )
        }
    }
}

@Composable
private fun PartnerTopHeader(
    title: String,
    subtitle: String,
    onLogout: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(PartnerColors.HeaderGradient)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = PartnerColors.OceanDeep
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = PartnerColors.TextDark
            )
        }
        IconButton(onClick = onLogout) {
            Icon(
                imageVector = Icons.Default.Logout,
                contentDescription = "Sign Out",
                tint = PartnerColors.OceanDeep
            )
        }
    }
}

@Composable
private fun LoginRolePill(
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
            .padding(vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) Color.White else PartnerColors.TextDark
        )
    }
}
