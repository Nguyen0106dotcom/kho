package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Output
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.MovementType
import com.example.data.repository.FoodInventoryItem
import com.example.data.repository.StockHealth
import com.example.data.repository.formatDateTime
import com.example.data.repository.formatQty
import com.example.ui.components.EmptyPantryCard
import com.example.ui.components.MovementTypeBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StepIndicatorChip
import com.example.ui.components.StockHealthBadge
import com.example.ui.components.ThresholdProgressBar
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.InventoryUiState
import kotlin.math.abs

@Composable
fun OverviewScreen(
    uiState: InventoryUiState,
    onAddFood: () -> Unit,
    onSeedSample: () -> Unit,
    onCreateOrderFromLowStock: () -> Unit,
    onOrderSingleItem: (Long) -> Unit,
    onOpenIssueStock: () -> Unit,
    onOpenFoodDetail: (Long) -> Unit,
    onNavigateTab: (AppTab) -> Unit,
    onNavigateLowStock: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lowStockItems = uiState.items.filter { it.health != StockHealth.HEALTHY }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            HeroClosedLoopBanner(
                totalItems = uiState.summary.totalItems,
                lowCount = uiState.summary.outOfStockCount + uiState.summary.belowThresholdCount,
                openOrders = uiState.summary.openOrdersCount
            )
        }

        if (uiState.items.isEmpty()) {
            item {
                EmptyPantryCard(
                    onAddFood = onAddFood,
                    onSeedSample = onSeedSample
                )
            }
        } else {
            // Closed-loop 4-step interactive pipeline
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Vòng kiểm soát khép kín",
                        subtitle = "Chạm từng bước để thao tác trực tiếp"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StepIndicatorChip(
                            stepNumber = "1",
                            title = "Đặt hàng",
                            value = "${uiState.summary.unOrderedLowStockCount} cần gọi",
                            accentColor = MaterialTheme.colorScheme.secondary,
                            onClick = {
                                if (uiState.summary.unOrderedLowStockCount > 0) {
                                    onCreateOrderFromLowStock()
                                } else {
                                    onNavigateTab(AppTab.ORDERS)
                                }
                            },
                            testTag = "step_order_chip",
                            modifier = Modifier.weight(1f)
                        )
                        StepIndicatorChip(
                            stepNumber = "2",
                            title = "Nhận hàng",
                            value = "${uiState.summary.openOrdersCount} đơn chờ",
                            accentColor = MaterialTheme.colorScheme.tertiary,
                            onClick = { onNavigateTab(AppTab.ORDERS) },
                            testTag = "step_receive_chip",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StepIndicatorChip(
                            stepNumber = "3",
                            title = "Xuất dùng",
                            value = "${uiState.summary.todayOutboundCount} lượt nay",
                            accentColor = MaterialTheme.colorScheme.primary,
                            onClick = onOpenIssueStock,
                            testTag = "step_issue_chip",
                            modifier = Modifier.weight(1f)
                        )
                        StepIndicatorChip(
                            stepNumber = "4",
                            title = "Tồn kho",
                            value = "${uiState.summary.healthyCount}/${uiState.summary.totalItems} đạt chuẩn",
                            accentColor = if (lowStockItems.isNotEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            onClick = {
                                if (lowStockItems.isNotEmpty()) onNavigateLowStock() else onNavigateTab(AppTab.INVENTORY)
                            },
                            testTag = "step_stock_chip",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Quick Actions Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onOpenIssueStock,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("overview_issue_stock_button")
                    ) {
                        Icon(Icons.Default.Output, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Xuất sử dụng", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(
                        onClick = onCreateOrderFromLowStock,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("overview_create_order_button")
                    ) {
                        Icon(Icons.Default.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Đặt thêm hàng", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            // Low-stock Alert & Reorder Queue
            item {
                SectionHeader(
                    title = "Cảnh báo dưới định mức (${lowStockItems.size})",
                    subtitle = "Hàng hoá dưới khung tồn tối thiểu cần gọi thêm",
                    actionLabel = if (lowStockItems.isNotEmpty()) "Xem kho" else null,
                    onAction = if (lowStockItems.isNotEmpty()) onNavigateLowStock else null
                )
            }

            if (lowStockItems.isEmpty()) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Inventory2,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Tất cả thực phẩm đều đạt định mức",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Chưa có mặt hàng nào rơi xuống dưới ngưỡng tồn tối thiểu.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else {
                if (uiState.summary.unOrderedLowStockCount > 0) {
                    item {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.WarningAmber,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "${uiState.summary.unOrderedLowStockCount} món dưới khung chưa lên đơn đặt",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = onCreateOrderFromLowStock,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.secondary,
                                        contentColor = MaterialTheme.colorScheme.onSecondary
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("reorder_all_low_stock_button")
                                ) {
                                    Text("Gọi thêm ngay")
                                }
                            }
                        }
                    }
                }

                items(lowStockItems.take(6), key = { "low_${it.id}" }) { item ->
                    LowStockActionCard(
                        item = item,
                        onOpenDetail = { onOpenFoodDetail(item.id) },
                        onOrderItem = { onOrderSingleItem(item.id) }
                    )
                }
            }

            // Recent movements
            if (uiState.movements.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Biến động kho gần đây",
                        subtitle = "Nhập kho, xuất sử dụng & kiểm kê mới nhất",
                        actionLabel = "Sổ kho",
                        onAction = { onNavigateTab(AppTab.LEDGER) }
                    )
                }
                items(uiState.movements.take(5), key = { "mv_${it.id}" }) { mv ->
                    val type = MovementType.fromRaw(mv.type)
                    val isPositive = mv.quantityDelta >= 0.0
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    MovementTypeBadge(type = type)
                                    Text(
                                        text = formatDateTime(mv.timestamp),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = mv.foodNameSnapshot,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (mv.referenceCode.isNotBlank()) {
                                    Text(
                                        text = mv.referenceCode,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                val sign = if (isPositive) "+" else "-"
                                Text(
                                    text = "$sign${formatQty(abs(mv.quantityDelta))} ${mv.unitSnapshot}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isPositive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = "Tồn: ${formatQty(mv.stockAfter)} ${mv.unitSnapshot}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
private fun HeroClosedLoopBanner(
    totalItems: Int,
    lowCount: Int,
    openOrders: Int
) {
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_hero_warehouse),
                contentDescription = stringResource(id = R.string.hero_banner_desc),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.94f),
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.78f),
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    color = Color.White.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Kiểm soát kho khép kín",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                }

                Column {
                    Text(
                        text = "Kho Thực Phẩm",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )
                    Text(
                        text = "Đặt hàng • Nhận hàng • Xuất dùng • Định mức tối thiểu",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HeroPill(label = "$totalItems mặt hàng")
                    HeroPill(label = "$lowCount dưới định mức")
                    HeroPill(label = "$openOrders đơn chờ")
                }
            }
        }
    }
}

@Composable
private fun HeroPill(label: String) {
    Surface(
        color = Color.Black.copy(alpha = 0.28f),
        shape = RoundedCornerShape(50)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun LowStockActionCard(
    item: FoodInventoryItem,
    onOpenDetail: () -> Unit,
    onOrderItem: () -> Unit
) {
    Card(
        onClick = onOpenDetail,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (item.health == StockHealth.OUT_OF_STOCK) {
                MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("low_stock_card_${item.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.category.label}${if (item.supplierName.isNotBlank()) " • ${item.supplierName}" else ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                StockHealthBadge(health = item.health)
            }
            Spacer(modifier = Modifier.height(10.dp))
            ThresholdProgressBar(item = item)
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (item.suggestedReorderQty > 0.0) {
                        "Gợi ý gọi thêm: +${formatQty(item.suggestedReorderQty)} ${item.unit}"
                    } else {
                        "Đã có đơn đặt bù đủ định mức"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (item.suggestedReorderQty > 0.0) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.tertiary
                    },
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = onOrderItem,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("order_single_item_${item.id}")
                ) {
                    Text("Gọi thêm")
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}
