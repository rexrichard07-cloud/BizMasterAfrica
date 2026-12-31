package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.preferences.BusinessSettings
import com.example.ui.components.AmberNoticeBanner
import com.example.ui.components.KpiCard
import com.example.ui.components.OfflineStatusPill
import com.example.ui.components.SalesBarChart
import com.example.ui.components.SalesLineChart
import com.example.ui.components.ShortcutActionTile
import com.example.ui.i18n.AppStrings
import com.example.ui.state.DashboardMetrics
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldLight
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.NavyContainer
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import com.example.util.Formatters
import java.io.File

@Composable
fun DashboardScreen(
    settings: BusinessSettings,
    strings: AppStrings,
    metrics: DashboardMetrics,
    isOnline: Boolean,
    pendingSyncCount: Int,
    onNewSale: () -> Unit,
    onAddProduct: () -> Unit,
    onRecordExpense: () -> Unit,
    onAddCustomer: () -> Unit,
    onViewReports: () -> Unit,
    onOpenLowStock: () -> Unit,
    onOpenDebts: () -> Unit,
    onOpenSettings: () -> Unit,
    onLockApp: () -> Unit
) {
    val cur = settings.currencyCode
    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_business_hero) else null

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        // Dark Navy Hero Header with Business Name, Logo, Offline Status & Today's Headline Sales
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(NavyDeep, NavyPrimary)))
            ) {
                // Subtle decorative hero illustration on the right
                AsyncImage(
                    model = R.drawable.img_business_hero,
                    contentDescription = null,
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    alpha = 0.22f,
                    modifier = Modifier
                        .matchParentSize()
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Business Logo or Storefront icon
                        val logoFile = settings.logoPath?.let { File(it) }?.takeIf { it.exists() }
                        Surface(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(onClick = onOpenSettings),
                            shape = RoundedCornerShape(14.dp),
                            color = EmeraldPrimary.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, EmeraldLight.copy(alpha = 0.5f))
                        ) {
                            if (logoFile != null) {
                                AsyncImage(
                                    model = logoFile,
                                    contentDescription = "Business logo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Storefront,
                                        contentDescription = "Business logo",
                                        tint = EmeraldLight,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = settings.businessName,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = settings.ownerName,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFCBD5E1),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (settings.pinEnabled) {
                            IconButton(onClick = onLockApp) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Lock app",
                                    tint = Color.White
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OfflineStatusPill(
                            isOnline = isOnline,
                            offlineText = strings.offlineLocal,
                            onlineText = strings.onlineLocal
                        )
                        if (pendingSyncCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(50.dp),
                                color = Color.White.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "$pendingSyncCount queued",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFE2E8F0),
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.todaysSales.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFCBD5E1),
                                    letterSpacing = 0.8.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = Formatters.formatMoney(metrics.todaySales, cur),
                                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 28.sp),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${metrics.todaySalesCount} sale(s) today · $cur",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EmeraldLight
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = EmeraldPrimary,
                                modifier = Modifier.clickable(onClick = onNewSale)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PointOfSale,
                                        contentDescription = strings.newSale,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = strings.newSale,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Low stock notice banner if needed
        if (metrics.lowStockCount > 0) {
            item {
                Spacer(modifier = Modifier.height(14.dp))
                AmberNoticeBanner(
                    text = "${metrics.lowStockCount} product(s) are running low on stock. Tap to review and restock.",
                    onClick = onOpenLowStock,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }

        // Setup prompt on fresh install before business name is customized
        if (!settings.onboardingCompleted) {
            item {
                Spacer(modifier = Modifier.height(14.dp))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable(onClick = onOpenSettings),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(EmeraldPrimary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Storefront,
                                contentDescription = null,
                                tint = Color.White
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Personalize your shop profile",
                                style = MaterialTheme.typography.titleSmall,
                                color = EmeraldDark
                            )
                            Text(
                                text = "Set business name, logo, receipt footer & optional PIN lock.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Quick Action Shortcuts
        item {
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = strings.quickActions,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ShortcutActionTile(
                    label = strings.newSale,
                    icon = Icons.Default.PointOfSale,
                    containerColor = EmeraldPrimary,
                    contentColor = Color.White,
                    testTag = "shortcut_new_sale",
                    modifier = Modifier.weight(1f),
                    onClick = onNewSale
                )
                ShortcutActionTile(
                    label = strings.addProduct,
                    icon = Icons.Default.AddBox,
                    containerColor = NavyPrimary,
                    contentColor = Color.White,
                    testTag = "shortcut_add_product",
                    modifier = Modifier.weight(1f),
                    onClick = onAddProduct
                )
                ShortcutActionTile(
                    label = strings.recordExpense,
                    icon = Icons.Default.ReceiptLong,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = CoralDanger,
                    testTag = "shortcut_record_expense",
                    modifier = Modifier.weight(1f),
                    onClick = onRecordExpense
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ShortcutActionTile(
                    label = strings.addCustomer,
                    icon = Icons.Default.PersonAdd,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = NavyPrimary,
                    testTag = "shortcut_add_customer",
                    modifier = Modifier.weight(1f),
                    onClick = onAddCustomer
                )
                ShortcutActionTile(
                    label = strings.viewReports,
                    icon = Icons.Default.Assessment,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = EmeraldDark,
                    testTag = "shortcut_view_reports",
                    modifier = Modifier.weight(1f),
                    onClick = onViewReports
                )
            }
        }

        // Key Business KPIs Grid
        item {
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "Today's Overview",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                KpiCard(
                    title = strings.todaysExpenses,
                    value = Formatters.formatCompactMoney(metrics.todayExpenses, cur),
                    icon = Icons.Default.ReceiptLong,
                    accentColor = CoralDanger,
                    containerColor = CoralContainer,
                    modifier = Modifier.weight(1f),
                    onClick = onRecordExpense
                )
                KpiCard(
                    title = strings.estimatedProfit,
                    value = Formatters.formatCompactMoney(metrics.todayProfit, cur),
                    icon = Icons.Default.TrendingUp,
                    accentColor = if (metrics.todayProfit >= 0) EmeraldPrimary else CoralDanger,
                    containerColor = if (metrics.todayProfit >= 0) EmeraldContainer else CoralContainer,
                    subtitle = if (metrics.todayProfit >= 0) "Net today" else "Loss today",
                    modifier = Modifier.weight(1f),
                    onClick = onViewReports
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                KpiCard(
                    title = strings.stockItems,
                    value = "${metrics.totalStockItems}",
                    icon = Icons.Default.Inventory2,
                    accentColor = NavyPrimary,
                    containerColor = NavyContainer,
                    subtitle = "${metrics.totalStockProducts} products",
                    modifier = Modifier.weight(1f),
                    onClick = onAddProduct
                )
                KpiCard(
                    title = strings.customerDebts,
                    value = Formatters.formatCompactMoney(metrics.outstandingDebts, cur),
                    icon = Icons.Default.AccountBalanceWallet,
                    accentColor = AmberWarning,
                    containerColor = AmberContainer,
                    subtitle = "${metrics.debtorCount} owing",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenDebts
                )
            }
        }

        // Weekly Sales Graph
        item {
            Spacer(modifier = Modifier.height(20.dp))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.weeklySales,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = cur,
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    SalesBarChart(
                        points = metrics.weeklySalesPoints,
                        currencyCode = cur,
                        barColor = EmeraldPrimary
                    )
                }
            }
        }

        // Monthly Sales Graph
        item {
            Spacer(modifier = Modifier.height(14.dp))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.monthlySales,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Icon(
                            imageVector = Icons.Default.TrendingUp,
                            contentDescription = null,
                            tint = NavyPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    SalesLineChart(
                        points = metrics.monthlySalesPoints,
                        currencyCode = cur,
                        lineColor = NavyPrimary
                    )
                }
            }
        }

        // Inventory valuation summary strip
        item {
            Spacer(modifier = Modifier.height(14.dp))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = NavyPrimary)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "STOCK COST VALUE",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFCBD5E1)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = Formatters.formatMoney(metrics.totalStockValueCost, cur),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "RETAIL VALUE",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldLight
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = Formatters.formatMoney(metrics.totalStockValueSell, cur),
                            style = MaterialTheme.typography.titleMedium,
                            color = EmeraldLight,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
