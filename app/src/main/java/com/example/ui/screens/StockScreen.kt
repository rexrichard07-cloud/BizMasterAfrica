package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.ProductEntity
import com.example.data.local.StockMovementEntity
import com.example.data.local.TaxCategoryEntity
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.NavyHeader
import com.example.ui.components.StatusBadge
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.NavyPrimary
import com.example.util.Formatters
import com.example.util.ImageStorage
import kotlinx.coroutines.launch
import java.io.File

val defaultProductCategories = listOf(
    "Groceries",
    "Beverages",
    "Grains & Flour",
    "Household",
    "Personal Care",
    "Clothing",
    "Electronics",
    "Hardware",
    "Stationery",
    "Pharmacy",
    "Other"
)

@Composable
fun StockScreen(
    products: List<ProductEntity>,
    movements: List<StockMovementEntity>,
    currencyCode: String,
    strings: AppStrings,
    taxCategories: List<TaxCategoryEntity> = emptyList(),
    countryCode: String = "MW",
    openAddOnLaunch: Boolean = false,
    filterLowStockOnLaunch: Boolean = false,
    onConsumeLaunchFlags: () -> Unit = {},
    onSaveProduct: (Long, String, String, String, Double, Double, Int, Int, String, String?, String, Long?) -> Unit,
    onAdjustStock: (Long, Int, String, String) -> Unit,
    onDeleteProduct: (ProductEntity) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(if (filterLowStockOnLaunch) "Low Stock" else "All") }
    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showProductForm by remember { mutableStateOf(openAddOnLaunch) }
    var deletingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var adjustingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showMovementsDialog by remember { mutableStateOf(false) }

    LaunchedEffect(openAddOnLaunch, filterLowStockOnLaunch) {
        if (openAddOnLaunch) showProductForm = true
        if (filterLowStockOnLaunch) selectedFilter = "Low Stock"
        if (openAddOnLaunch || filterLowStockOnLaunch) onConsumeLaunchFlags()
    }

    val totalValueCost = products.sumOf { it.buyingPrice * it.quantity }
    val totalValueSell = products.sumOf { it.sellingPrice * it.quantity }
    val lowStockCount = products.count { it.quantity <= it.lowStockThreshold }
    val countryTaxCategories = remember(taxCategories, countryCode) {
        taxCategories.filter { it.countryCode == countryCode }
    }
    val taxCatMap = remember(taxCategories) { taxCategories.associateBy { it.id } }

    val categories = remember(products) {
        val dynamic = products.map { it.category }.distinct().sorted()
        listOf("All", "Low Stock") + dynamic
    }

    val filteredProducts = remember(products, searchQuery, selectedFilter) {
        products.filter { p ->
            val matchesQuery = searchQuery.isBlank() ||
                p.name.contains(searchQuery, ignoreCase = true) ||
                p.category.contains(searchQuery, ignoreCase = true) ||
                p.sku.contains(searchQuery, ignoreCase = true)
            val matchesCat = when (selectedFilter) {
                "All" -> true
                "Low Stock" -> p.quantity <= p.lowStockThreshold
                else -> p.category == selectedFilter
            }
            matchesQuery && matchesCat
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingProduct = null
                    showProductForm = true
                },
                containerColor = EmeraldPrimary,
                contentColor = Color.White,
                modifier = Modifier.testTag("add_product_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = strings.addProduct)
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            NavyHeader(
                title = strings.navStock,
                subtitle = "${products.size} products · $lowStockCount low stock",
                trailing = {
                    IconButton(
                        onClick = { showMovementsDialog = true },
                        modifier = Modifier.testTag("stock_movements_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = "Stock movements",
                            tint = Color.White
                        )
                    }
                },
                bottomContent = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        // Valuation summary bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.11f))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("COST VALUE", style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD5E1))
                                Text(
                                    Formatters.formatMoney(totalValueCost, currencyCode),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("SELLING VALUE", style = MaterialTheme.typography.labelSmall, color = Color(0xFF6EE7B7))
                                Text(
                                    Formatters.formatMoney(totalValueSell, currencyCode),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color(0xFF6EE7B7),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // Search bar
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(strings.searchProducts, color = Color(0xFFCBD5E1)) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFFCBD5E1)) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear search", tint = Color.White)
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = EmeraldPrimary,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedContainerColor = Color.White.copy(alpha = 0.08f),
                                unfocusedContainerColor = Color.White.copy(alpha = 0.06f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("stock_search_input")
                        )
                    }
                }
            )

            // Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { cat ->
                    val selected = selectedFilter == cat
                    FilterChip(
                        selected = selected,
                        onClick = { selectedFilter = cat },
                        label = {
                            Text(
                                text = if (cat == "Low Stock" && lowStockCount > 0) "Low Stock ($lowStockCount)" else cat,
                                maxLines = 1
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = if (cat == "Low Stock") AmberWarning else NavyPrimary,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            if (filteredProducts.isEmpty()) {
                Box(modifier = Modifier.padding(16.dp)) {
                    EmptyStateCard(
                        icon = Icons.Default.Inventory2,
                        title = if (products.isEmpty()) "No products added yet" else "No matching products",
                        description = if (products.isEmpty()) {
                            "Add your shop inventory with buying price, selling price, quantity, and photos to start selling."
                        } else {
                            "Try a different search term or filter."
                        },
                        actionLabel = if (products.isEmpty()) strings.addProduct else null,
                        onAction = if (products.isEmpty()) {
                            {
                                editingProduct = null
                                showProductForm = true
                            }
                        } else null
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredProducts, key = { it.id }) { product ->
                        ProductStockCard(
                            product = product,
                            currencyCode = currencyCode,
                            taxCategory = product.taxCategoryId?.let { taxCatMap[it] },
                            onEdit = {
                                editingProduct = product
                                showProductForm = true
                            },
                            onAdjust = { adjustingProduct = product },
                            onDelete = { deletingProduct = product }
                        )
                    }
                }
            }
        }
    }

    if (showProductForm) {
        ProductFormDialog(
            initial = editingProduct,
            currencyCode = currencyCode,
            taxCategories = countryTaxCategories,
            onDismiss = { showProductForm = false },
            onSave = { name, sku, category, buy, sell, qty, lowThreshold, unit, imagePath, notes, taxCatId ->
                onSaveProduct(editingProduct?.id ?: 0L, name, sku, category, buy, sell, qty, lowThreshold, unit, imagePath, notes, taxCatId)
                showProductForm = false
            }
        )
    }

    adjustingProduct?.let { prod ->
        StockAdjustDialog(
            product = prod,
            onDismiss = { adjustingProduct = null },
            onApply = { delta, type, note ->
                onAdjustStock(prod.id, delta, type, note)
                adjustingProduct = null
            }
        )
    }

    deletingProduct?.let { prod ->
        ConfirmDeleteDialog(
            title = "Delete Product?",
            message = "Remove '${prod.name}' from inventory? Past sales history will remain intact.",
            onConfirm = {
                onDeleteProduct(prod)
                deletingProduct = null
            },
            onDismiss = { deletingProduct = null }
        )
    }

    if (showMovementsDialog) {
        StockMovementsDialog(
            movements = movements,
            currencyCode = currencyCode,
            onDismiss = { showMovementsDialog = false }
        )
    }
}

@Composable
private fun ProductStockCard(
    product: ProductEntity,
    currencyCode: String,
    taxCategory: TaxCategoryEntity? = null,
    onEdit: () -> Unit,
    onAdjust: () -> Unit,
    onDelete: () -> Unit
) {
    val isOut = product.quantity <= 0
    val isLow = !isOut && product.quantity <= product.lowStockThreshold
    val profitPerUnit = product.sellingPrice - product.buyingPrice

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(
            1.dp,
            when {
                isOut -> CoralDanger.copy(alpha = 0.4f)
                isLow -> AmberWarning.copy(alpha = 0.4f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val imgFile = product.imagePath?.let { File(it) }?.takeIf { it.exists() }
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    if (imgFile != null) {
                        AsyncImage(
                            model = imgFile,
                            contentDescription = product.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Inventory2,
                            contentDescription = product.name,
                            tint = NavyPrimary.copy(alpha = 0.7f),
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = product.category + if (product.sku.isNotBlank()) " · #${product.sku}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        StatusBadge(
                            text = when {
                                isOut -> "OUT OF STOCK"
                                isLow -> "LOW: ${product.quantity} ${product.unit}"
                                else -> "${product.quantity} ${product.unit} left"
                            },
                            color = when {
                                isOut -> CoralDanger
                                isLow -> AmberWarning
                                else -> EmeraldPrimary
                            },
                            containerColor = when {
                                isOut -> CoralContainer
                                isLow -> AmberContainer
                                else -> EmeraldContainer
                            }
                        )
                        if (taxCategory != null) {
                            StatusBadge(
                                text = "${taxCategory.name} ${Formatters.formatRate(taxCategory.ratePercent)}",
                                color = NavyPrimary,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Buy", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(Formatters.formatMoney(product.buyingPrice, currencyCode), style = MaterialTheme.typography.labelLarge)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Sell", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        Formatters.formatMoney(product.sellingPrice, currencyCode),
                        style = MaterialTheme.typography.labelLarge,
                        color = NavyPrimary
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Margin/unit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        Formatters.formatMoney(profitPerUnit, currencyCode),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (profitPerUnit >= 0) EmeraldPrimary else CoralDanger
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onAdjust) {
                    Icon(Icons.Default.SwapVert, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Adjust Stock")
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit product", tint = NavyPrimary)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete product", tint = CoralDanger)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductFormDialog(
    initial: ProductEntity?,
    currencyCode: String,
    taxCategories: List<TaxCategoryEntity> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (String, String, String, Double, Double, Int, Int, String, String?, String, Long?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf(initial?.name ?: "") }
    var sku by remember { mutableStateOf(initial?.sku ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "Groceries") }
    var categoryExpanded by remember { mutableStateOf(false) }
    var taxCatId by remember { mutableStateOf(initial?.taxCategoryId) }
    var taxExpanded by remember { mutableStateOf(false) }
    var buyingPrice by remember { mutableStateOf(initial?.buyingPrice?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: "") }
    var sellingPrice by remember { mutableStateOf(initial?.sellingPrice?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: "") }
    var quantity by remember { mutableStateOf(initial?.quantity?.toString() ?: "") }
    var lowThreshold by remember { mutableStateOf(initial?.lowStockThreshold?.toString() ?: "5") }
    var unit by remember { mutableStateOf(initial?.unit ?: "pcs") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var imagePath by remember { mutableStateOf(initial?.imagePath) }
    var error by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri: Uri? ->
            if (uri != null) {
                scope.launch {
                    val saved = ImageStorage.copyImageToPrivateStorage(context, uri, "product")
                    if (saved != null) imagePath = saved
                }
            }
        }
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (initial == null) "Add New Product" else "Edit Product")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Zero-permission Photo Picker tile
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    val file = imagePath?.let { File(it) }?.takeIf { it.exists() }
                    if (file != null) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            AsyncImage(
                                model = file,
                                contentDescription = "Selected product photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(6.dp),
                                shape = RoundedCornerShape(8.dp),
                                color = Color.Black.copy(alpha = 0.65f)
                            ) {
                                Text(
                                    "Change photo",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, tint = NavyPrimary)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Tap to upload product picture (Optional)", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("Product Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("product_name_input")
                )

                ExposedDropdownMenuBox(
                    expanded = categoryExpanded,
                    onExpandedChange = { categoryExpanded = it }
                ) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text("Category") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = categoryExpanded,
                        onDismissRequest = { categoryExpanded = false }
                    ) {
                        defaultProductCategories.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option) },
                                onClick = {
                                    category = option
                                    categoryExpanded = false
                                }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = buyingPrice,
                        onValueChange = { buyingPrice = it; error = null },
                        label = { Text("Buy ($currencyCode) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("product_buy_input")
                    )
                    OutlinedTextField(
                        value = sellingPrice,
                        onValueChange = { sellingPrice = it; error = null },
                        label = { Text("Sell ($currencyCode) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("product_sell_input")
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = quantity,
                        onValueChange = { quantity = it; error = null },
                        label = { Text("Quantity *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("product_qty_input")
                    )
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it },
                        label = { Text("Unit (pcs/kg)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = lowThreshold,
                        onValueChange = { lowThreshold = it },
                        label = { Text("Low Alert Qty") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = sku,
                        onValueChange = { sku = it },
                        label = { Text("Code / SKU") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (taxCategories.isNotEmpty()) {
                    val selectedTax = taxCategories.firstOrNull { it.id == taxCatId }
                    ExposedDropdownMenuBox(
                        expanded = taxExpanded,
                        onExpandedChange = { taxExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = selectedTax?.let { "${it.name} (${Formatters.formatRate(it.ratePercent)})" }
                                ?: "Country Default",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Tax Category") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = taxExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(
                            expanded = taxExpanded,
                            onDismissRequest = { taxExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Use Country Default") },
                                onClick = {
                                    taxCatId = null
                                    taxExpanded = false
                                }
                            )
                            taxCategories.forEach { tc ->
                                DropdownMenuItem(
                                    text = { Text("${tc.name} (${Formatters.formatRate(tc.ratePercent)})") },
                                    onClick = {
                                        taxCatId = tc.id
                                        taxExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (Optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                error?.let {
                    Text(it, color = CoralDanger, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val buy = Formatters.parseDoubleSafe(buyingPrice)
                    val sell = Formatters.parseDoubleSafe(sellingPrice)
                    val qty = Formatters.parseIntSafe(quantity)
                    val low = Formatters.parseIntSafe(lowThreshold) ?: 5
                    when {
                        name.isBlank() -> error = "Please enter product name"
                        buy == null || buy < 0 -> error = "Enter valid buying price"
                        sell == null || sell < 0 -> error = "Enter valid selling price"
                        qty == null || qty < 0 -> error = "Enter valid quantity"
                        else -> onSave(name, sku, category, buy, sell, qty, low, unit, imagePath, notes, taxCatId)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                modifier = Modifier.testTag("save_product_button")
            ) {
                Text("Save Product")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun StockAdjustDialog(
    product: ProductEntity,
    onDismiss: () -> Unit,
    onApply: (Int, String, String) -> Unit
) {
    var mode by remember { mutableStateOf("RESTOCK") } // RESTOCK or ADJUSTMENT
    var qtyText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adjust Stock: ${product.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Current stock: ${product.quantity} ${product.unit}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = mode == "RESTOCK",
                        onClick = { mode = "RESTOCK" },
                        label = { Text("Stock In (+)") }
                    )
                    FilterChip(
                        selected = mode == "ADJUSTMENT",
                        onClick = { mode = "ADJUSTMENT" },
                        label = { Text("Remove (-)") }
                    )
                }
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it; error = null },
                    label = { Text("Quantity") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Reason (e.g. New delivery, Damaged)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let { Text(it, color = CoralDanger, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = Formatters.parseIntSafe(qtyText)
                    if (qty == null || qty <= 0) {
                        error = "Enter a quantity greater than 0"
                    } else {
                        val delta = if (mode == "RESTOCK") qty else -qty
                        onApply(delta, mode, note)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
            ) { Text("Update Stock") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun StockMovementsDialog(
    movements: List<StockMovementEntity>,
    currencyCode: String,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Stock Movement History") },
        text = {
            if (movements.isEmpty()) {
                Text("No stock movements recorded yet.", style = MaterialTheme.typography.bodyMedium)
            } else {
                LazyColumn(
                    modifier = Modifier.height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(movements.take(100), key = { it.id }) { m ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(m.productName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${m.type} · ${m.note}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        Formatters.formatDateTime(m.timestamp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = if (m.quantityChange > 0) "+${m.quantityChange}" else "${m.quantityChange}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (m.quantityChange > 0) EmeraldPrimary else CoralDanger,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "Bal: ${m.quantityAfter}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
