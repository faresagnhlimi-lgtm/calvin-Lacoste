package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppThemePack
import com.example.data.model.BillingPlanInfo
import com.example.data.model.BillingStoreStatus
import com.example.data.model.BillingUiState
import com.example.data.model.ThemeMode
import com.example.monetization.BillingManager
import com.example.ui.components.SpotymeAmbientBackdrop
import com.example.ui.theme.IndigoDeep
import com.example.ui.theme.OrchidMagenta
import com.example.ui.theme.VioletBright

@Composable
fun PremiumScreen(
    billingState: BillingUiState,
    themeMode: ThemeMode,
    currentThemePack: AppThemePack,
    bottomPadding: PaddingValues,
    onBack: () -> Unit,
    onPurchase: (Activity, String) -> Unit,
    onRestorePurchases: () -> Unit,
    onSelectThemePack: (AppThemePack) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val activity = context as? Activity

    Box(modifier = modifier.fillMaxSize()) {
        SpotymeAmbientBackdrop(themeMode = themeMode, animateOrbs = true, intensity = 1.0f)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 10.dp,
                bottom = bottomPadding.calculateBottomPadding() + 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "prem_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("premium_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Text(
                        text = stringResource(R.string.premium_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            // Hero Card
            item(key = "prem_hero") {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.9f),
                    border = BorderStroke(
                        1.dp,
                        Brush.horizontalGradient(listOf(IndigoDeep, VioletBright, OrchidMagenta))
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(IndigoDeep, VioletBright, OrchidMagenta))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = if (billingState.isPremium) {
                                stringResource(R.string.premium_active_badge)
                            } else {
                                stringResource(R.string.premium_title)
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.premium_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Benefits
            item(key = "prem_benefits") {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        BenefitRow(
                            icon = Icons.Rounded.Favorite,
                            title = stringResource(R.string.premium_benefit_no_ads_title),
                            body = stringResource(R.string.premium_benefit_no_ads_body)
                        )
                        BenefitRow(
                            icon = Icons.Rounded.Palette,
                            title = stringResource(R.string.premium_benefit_themes_title),
                            body = stringResource(R.string.premium_benefit_themes_body)
                        )
                        BenefitRow(
                            icon = Icons.Rounded.Equalizer,
                            title = stringResource(R.string.premium_benefit_eq_title),
                            body = stringResource(R.string.premium_benefit_eq_body)
                        )
                    }
                }
            }

            // Theme Pack Swatch Preview
            item(key = "prem_themes") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.theme_pack_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(AppThemePack.entries) { pack ->
                            val unlocked = !pack.isPremium || billingState.isPremium
                            val selected = currentThemePack == pack
                            val (labelRes, colors) = themePackMeta(pack)

                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.9f),
                                border = if (selected) {
                                    BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                                } else null,
                                modifier = Modifier
                                    .width(136.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { onSelectThemePack(pack) }
                                    .testTag("premium_theme_${pack.name.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(CircleShape)
                                            .background(Brush.linearGradient(colors)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (!unlocked) {
                                            Icon(
                                                imageVector = Icons.Rounded.Lock,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        } else if (selected) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = stringResource(labelRes),
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Real Google Play Billing Plans / Honest Store Status
            item(key = "prem_billing") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    when (billingState.status) {
                        BillingStoreStatus.CONNECTING -> {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(18.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(stringResource(R.string.premium_store_connecting))
                                }
                            }
                        }
                        BillingStoreStatus.READY -> {
                            billingState.yearlyPlan?.let { plan ->
                                BillingPlanCard(
                                    label = stringResource(R.string.premium_plan_yearly),
                                    plan = plan,
                                    highlighted = true,
                                    enabled = activity != null && !billingState.isPremium && !billingState.isProcessingPurchase,
                                    onClick = { activity?.let { onPurchase(it, plan.productId) } }
                                )
                            }
                            billingState.monthlyPlan?.let { plan ->
                                BillingPlanCard(
                                    label = stringResource(R.string.premium_plan_monthly),
                                    plan = plan,
                                    highlighted = false,
                                    enabled = activity != null && !billingState.isPremium && !billingState.isProcessingPurchase,
                                    onClick = { activity?.let { onPurchase(it, plan.productId) } }
                                )
                            }
                        }
                        BillingStoreStatus.PRODUCTS_UNAVAILABLE -> {
                            StoreStatusCard(stringResource(R.string.premium_store_products_missing))
                        }
                        BillingStoreStatus.BILLING_UNAVAILABLE,
                        BillingStoreStatus.ERROR -> {
                            StoreStatusCard(
                                billingState.message ?: stringResource(R.string.premium_store_unavailable)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onRestorePurchases,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("premium_restore_button")
                        ) {
                            Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.premium_restore_purchases), maxLines = 1)
                        }
                    }

                    TextButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(BillingManager.PLAY_SUBSCRIPTIONS_URL))
                            runCatching { context.startActivity(intent) }
                        },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text(stringResource(R.string.premium_manage_subscription))
                    }
                }
            }
        }
    }
}

@Composable
private fun BenefitRow(icon: ImageVector, title: String, body: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BillingPlanCard(
    label: String,
    plan: BillingPlanInfo,
    highlighted: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (highlighted) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.9f)
        },
        border = if (highlighted) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = label, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Text(
                    text = plan.formattedPrice,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Button(
                onClick = onClick,
                enabled = enabled,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("subscribe_${plan.productId}")
            ) {
                Text(stringResource(R.string.premium_plan_subscribe))
            }
        }
    }
}

@Composable
private fun StoreStatusCard(text: String) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

internal fun themePackMeta(pack: AppThemePack): Pair<Int, List<Color>> = when (pack) {
    AppThemePack.VIOLET_CORE -> R.string.theme_pack_violet to listOf(IndigoDeep, VioletBright, OrchidMagenta)
    AppThemePack.MIDNIGHT_AURORA -> R.string.theme_pack_aurora to listOf(Color(0xFF0EA5E9), Color(0xFF6366F1), Color(0xFF2DD4BF))
    AppThemePack.OCEAN_SAPPHIRE -> R.string.theme_pack_sapphire to listOf(Color(0xFF1D4ED8), Color(0xFF38BDF8), Color(0xFF22D3EE))
    AppThemePack.SUNSET_CORAL -> R.string.theme_pack_coral to listOf(Color(0xFFE11D48), Color(0xFFFB923C), Color(0xFFFBBF24))
    AppThemePack.ROSE_VELVET -> R.string.theme_pack_rose to listOf(Color(0xFFEC4899), Color(0xFFA855F7))
    AppThemePack.SOLAR_AMBER -> R.string.theme_pack_amber to listOf(Color(0xFFF59E0B), Color(0xFFEA580C))
    AppThemePack.CRIMSON_NEBULA -> R.string.theme_pack_crimson to listOf(Color(0xFFF43F5E), Color(0xFFD946EF), Color(0xFFA855F7))
}
