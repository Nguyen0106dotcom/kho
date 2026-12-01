package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Output
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.FoodCategory
import com.example.data.repository.FoodInventoryItem
import com.example.data.repository.StockHealth
import com.example.ui.components.EmptyPantryCard
import com.example.ui.components.StockHealthBadge
import com.example.ui.components.ThresholdProgressBar
import com.example.ui.viewmodel.InventoryUiState
import com.example.ui.viewmodel.StockFilter

@Composable
fun InventoryScreen(
    uiState: InventoryUiState,
    onSearchChange: (String) -> Unit,
    onSelectCategory: (FoodCategory?) -> Unit,
    onSelectStockFilter: (StockFilter) -> Unit,
    onAddFood: () -> Unit,
    onSeedSample: () -> Unit,
    onOpenDetail: (Long) -> Unit,
    onEditThreshold: (FoodInventoryItem) -> Unit,
    onQuickIssue: (Long) -> Unit,
    onQuickOrder: (Long) -> Unit,
    onAuditStock: (FoodInventoryItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Tìm thực phẩm hoặc nhà cung cấp...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Tìm kiếm") },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Xoá tìm kiếm")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("inventory_search_input")
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(StockFilter.entries) { filter ->
                    FilterChip(
                        selected = uiState.stockFilter == filter,
                        onClick = { onSelectStockFilter(filter) },
                        label = { Text(filter.label) },
                        modifier = Modifier.testTag("stock_filter_${filter.name.lowercase()}")
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = uiState.selectedCategory == null,
                        onClick = { onSelectCategory(null) },
                        label = { Text("Tất cả nhóm") }
                    )
                }
                items(FoodCategory.entries) { cat ->
                    FilterChip(
                        selected = uiState.selectedCategory == cat,
                        onClick = {
                            onSelectCategory(if (uiState.selectedCategory == cat) null else cat)
                        },
                        label = { Text(cat.label) }
                    )
                }
            }
        }

        if (uiState.items.isEmpty()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp)
            ) {
                item {
                    EmptyPantryCard(
                        onAddFood = onAddFood,
                        onSeedSample = onSeedSample
                    )
                }
            }
        } else if (uiState.filteredItems.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Không tìm thấy mặt hàng phù hợp",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Hãy thử thay đổi bộ lọc trạng thái hoặc từ khoá tìm kiếm.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(uiState.filteredItems, key = { it.id }) { item ->
                    FoodInventoryCard(
                        item = item,
                        onClick = { onOpenDetail(item.id) },
                        onEdit = { onEditThreshold(item) },
                        onIssue = { onQuickIssue(item.id) },
                        onOrder = { onQuickOrder(item.id) },
                        onAudit = { onAuditStock(item) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FoodInventoryCard(
    item: FoodInventoryItem,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onIssue: () -> Unit,
    onOrder: () -> Unit,
    onAudit: () -> Unit
) {
    val borderColor = when (item.health) {
        StockHealth.OUT_OF_STOCK -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
        StockHealth.BELOW_THRESHOLD -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
        StockHealth.HEALTHY -> MaterialTheme.colorScheme.outlineVariant
    }

    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("inventory_item_card_${item.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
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

            Spacer(modifier = Modifier.height(12.dp))
            ThresholdProgressBar(item = item)
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = onIssue,
                    enabled = item.currentStock > 0.0001,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("item_issue_btn_${item.id}")
                ) {
                    Icon(Icons.Default.Output, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Xuất", maxLines = 1)
                }

                OutlinedButton(
                    onClick = onOrder,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("item_order_btn_${item.id}")
                ) {
                    Icon(Icons.Default.AddShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (item.health == StockHealth.HEALTHY) "Đặt" else "Gọi thêm", maxLines = 1)
                }

                IconButton(
                    onClick = onAudit,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("item_audit_btn_${item.id}")
                ) {
                    Icon(Icons.Default.Tune, contentDescription = "Kiểm kê / Nhập bổ sung")
                }

                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("item_edit_btn_${item.id}")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "Sửa định mức")
                }
            }
        }
    }
}
