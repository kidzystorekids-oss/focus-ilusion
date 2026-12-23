package com.zenith.detox.ui.screens

import android.app.Activity
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenith.detox.BuildConfig
import com.zenith.detox.data.prefs.ProPlanType
import com.zenith.detox.ui.ZenithViewModel

@Composable
fun PaywallScreen(
    vm: ZenithViewModel,
    isDismissible: Boolean,
    onDismiss: () -> Unit = {}
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val trialStatus by vm.trialStatus.collectAsState()
    val yearlyDetails by vm.billingManager.yearlyDetails.collectAsState()
    val lifetimeDetails by vm.billingManager.lifetimeDetails.collectAsState()
    val billingMsg by vm.billingManager.billingMessage.collectAsState()

    var selectedPlan by remember { mutableStateOf(ProPlanType.LIFETIME) }

    val yearlyPrice = yearlyDetails?.subscriptionOfferDetails?.firstOrNull()
        ?.pricingPhases?.pricingPhaseList?.firstOrNull()?.formattedPrice ?: "$1.00 / year"
    val lifetimePrice = lifetimeDetails?.oneTimePurchaseOfferDetails?.formattedPrice ?: "$3.00"

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = if (trialStatus.isPaywallRequired) "3-DAY FREE TRIAL ENDED" else trialStatus.remainingLabel.uppercase(),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (isDismissible) {
                    TextButton(onClick = onDismiss) { Text("Close") }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "Unlock Focus Illusion Pro",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Aapka 3-day free trial poora ho gaya hai. Continue karne ke liye Lifetime (\$3) ya Yearly (\$1) plan choose karein.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            val perks = listOf(
                "YT / FB / IG Reel-End 7s Pause + 5s Auto-Close Gate",
                "Minimalist Launcher + Wave Alphabet + Work/Personal Profiles",
                "Hard Mode ('No Way Out') + Allow-Only + Uninstall Guard",
                "On-Device Website & Adult DNS Blocker",
                "Habit Stacking, Smart Reminders, Calendar Heatmap & Confetti",
                "Daily & Weekly Wellness Score + Smart Notification Digest"
            )
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    perks.forEach { perk ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(perk, fontSize = 13.sp)
                        }
                    }
                }
            }
        }

        // Plan Option 1: Lifetime $3
        item {
            PlanOptionCard(
                title = "Lifetime Access",
                subtitle = "Ek baar payment • Hamesha ke liye unlocked",
                price = lifetimePrice,
                badge = "BEST VALUE",
                selected = selectedPlan == ProPlanType.LIFETIME,
                onClick = { selectedPlan = ProPlanType.LIFETIME }
            )
        }

        // Plan Option 2: Yearly $1
        item {
            PlanOptionCard(
                title = "Yearly Plan",
                subtitle = "Har saal renew • Sirf \$1/year",
                price = yearlyPrice,
                badge = null,
                selected = selectedPlan == ProPlanType.YEARLY,
                onClick = { selectedPlan = ProPlanType.YEARLY }
            )
        }

        item {
            Button(
                onClick = {
                    if (activity != null) {
                        if (selectedPlan == ProPlanType.LIFETIME) {
                            vm.billingManager.launchLifetimePurchase(activity)
                        } else {
                            vm.billingManager.launchYearlyPurchase(activity)
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Default.Lock, contentDescription = null)
                Text(
                    text = if (selectedPlan == ProPlanType.LIFETIME) {
                        "  Pay $lifetimePrice • Unlock Lifetime"
                    } else {
                        "  Subscribe $yearlyPrice"
                    },
                    fontWeight = FontWeight.Bold
                )
            }

            if (billingMsg != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = billingMsg.orEmpty(),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = { vm.billingManager.restorePurchases() }) {
                    Text("Restore Purchase")
                }
                TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }) {
                    Text("Switch Launcher")
                }
            }

            if (BuildConfig.DEBUG) {
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = {
                        vm.unlockProDebugOnly(selectedPlan)
                        if (isDismissible) onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Debug Build Only: Test Unlock ($selectedPlan)")
                }
            }
        }
    }
}

@Composable
private fun PlanOptionCard(
    title: String,
    subtitle: String,
    price: String,
    badge: String?,
    selected: Boolean,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    if (badge != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Text(
                                badge,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
                Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(price, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.primary)
        }
    }
}
