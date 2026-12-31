package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.CustomerEntity
import com.example.data.local.ProductEntity
import com.example.data.local.SaleWithItems
import com.example.data.local.TaxCategoryEntity
import com.example.data.preferences.BusinessSettings
import com.example.data.tax.TaxCalculationResult
import com.example.data.tax.TaxCalculator
import com.example.data.tax.TaxableLineInput
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.NavyHeader
import com.example.ui.components.StatusBadge
import com.example.ui.i18n.AppStrings
import com.example.ui.state.PosCartState
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NavyPrimary
import com.example.util.ExportHelper
import com.example.util.Formatters
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalesScreen(
    products: List<ProductEntity>,
    customers: List<CustomerEntity>,
    sales: List<SaleWithItems>,
    cart: PosCartState,
    latestReceipt: SaleWithItems?,
    settings: BusinessSettings,
    strings: AppStrings,
    taxCategories: List<TaxCategoryEntity> = emptyList(),
    lastPrintError: String? = null,
    onAddToCart: (ProductEntity) -> Unit,
    onDecrementCart: (Long) -> Unit,
    onClearCart: () -> Unit,
    onUpdateDiscount: (Double, Boolean) -> Unit,
    onUpdatePaymentMethod: (String) -> Unit,
    onUpdatePaymentReference: (String) -> Unit,
    onSelectCustomer: (Long?) -> Unit,
    onUpdateAmountPaid: (String) -> Unit,
    onUpdateNote: (String) -> Unit,
    onCompleteSale: () -> Unit,
    onShowReceipt: (SaleWithItems?) -> Unit,
    onPrintReceipt: (SaleWithItems, Boolean) -> Unit = { _, _ -> },
    onClearPrintError: () -> Unit = {},
    onNotify: (String) -> Unit = {},
    onGoToStock: () -> Unit
) {
    val cur = settings.currencyCode
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = POS, 1 = History
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var showCheckoutSheet by remember { mutableStateOf(false) }

    val productMap = remember(products) { products.associateBy { it.id } }
    val cartCount = cart.items.values.sum()
    val subtotal = cart.items.entries.sumOf { (pid, qty) ->
        (productMap[pid]?.sellingPrice ?: 0.0) * qty
    }
    val discountAmount = if (cart.discountIsPercent) {
        subtotal * (cart.discountValue.coerceIn(0.0, 100.0) / 100.0)
    } else {
        cart.discountValue.coerceIn(0.0, subtotal)
    }
    val countryCats = remember(taxCategories, settings.countryCode) {
        taxCategories.filter { it.countryCode == settings.countryCode }
    }
    val defaultTaxCat = remember(countryCats) {
        countryCats.firstOrNull { it.isDefault } ?: countryCats.firstOrNull()
    }
    val taxCatMap = remember(taxCategories) { taxCategories.associateBy { it.id } }
    val taxResult = remember(cart.items, productMap, discountAmount, settings.taxEnabled, settings.taxInclusive, taxCatMap, defaultTaxCat) {
        val inputs = cart.items.entries.mapNotNull { (pid, qty) ->
            val p = productMap[pid] ?: return@mapNotNull null
            val cat = p.taxCategoryId?.let { taxCatMap[it] } ?: defaultTaxCat
            TaxableLineInput(
                lineId = p.id,
                grossLineTotal = p.sellingPrice * qty,
                taxCategoryName = cat?.name ?: "",
                taxRatePercent = if (settings.taxEnabled) (cat?.ratePercent ?: 0.0) else 0.0
            )
        }
        TaxCalculator.calculate(
            lines = inputs,
            discountAmount = discountAmount,
            taxEnabled = settings.taxEnabled,
            taxInclusive = settings.taxInclusive
        )
    }
    val netTotal = taxResult.grandTotal

    val categories = remember(products) {
        listOf("All") + products.map { it.category }.distinct().sorted()
    }

    val filteredProducts = remember(products, searchQuery, selectedCategory) {
        products.filter { p ->
            val matchQ = searchQuery.isBlank() ||
                p.name.contains(searchQuery, ignoreCase = true) ||
                p.sku.contains(searchQuery, ignoreCase = true)
            val matchCat = selectedCategory == "All" || p.category == selectedCategory
            matchQ && matchCat
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            NavyHeader(
                title = strings.navSales,
                subtitle = if (selectedTab == 0) "Point of Sale · $cur" else "${sales.size} completed sales",
                bottomContent = {
                    if (selectedTab == 0) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(strings.searchProducts, color = Color(0xFFCBD5E1)) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFFCBD5E1)) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear", tint = Color.White)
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
                            modifier = Modifier.fillMaxWidth().testTag("pos_search_input")
                        )
                    }
                }
            )

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = NavyPrimary
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("POS Register") },
                    icon = { Icon(Icons.Default.PointOfSale, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Sales History (${sales.size})") },
                    icon = { Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
            }

            if (selectedTab == 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NavyPrimary,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                if (filteredProducts.isEmpty()) {
                    Box(modifier = Modifier.padding(16.dp)) {
                        EmptyStateCard(
                            icon = Icons.Default.PointOfSale,
                            title = if (products.isEmpty()) "No products ready for sale" else "No matching products",
                            description = if (products.isEmpty()) {
                                "Add products in Stock first, then tap them here to sell and generate receipts."
                            } else {
                                "Try another product name or category."
                            },
                            actionLabel = if (products.isEmpty()) "Go to Stock" else null,
                            onAction = if (products.isEmpty()) onGoToStock else null
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            bottom = if (cartCount > 0) 96.dp else 20.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredProducts, key = { it.id }) { product ->
                            val inCartQty = cart.items[product.id] ?: 0
                            PosProductRow(
                                product = product,
                                inCartQty = inCartQty,
                                currencyCode = cur,
                                onAdd = { onAddToCart(product) },
                                onDecrement = { onDecrementCart(product.id) }
                            )
                        }
                    }
                }
            } else {
                // Sales History List
                if (sales.isEmpty()) {
                    Box(modifier = Modifier.padding(16.dp)) {
                        EmptyStateCard(
                            icon = Icons.Default.History,
                            title = "No completed sales yet",
                            description = "Every sale completed in POS will appear here with its printable receipt."
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(sales, key = { it.sale.id }) { swi ->
                            SaleHistoryCard(
                                saleWithItems = swi,
                                currencyCode = cur,
                                settings = settings,
                                onClick = { onShowReceipt(swi) }
                            )
                        }
                    }
                }
            }
        }

        // Sticky green Cart / Checkout bar when items in cart
        if (selectedTab == 0 && cartCount > 0) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { showCheckoutSheet = true }
                    .testTag("open_checkout_button"),
                shape = RoundedCornerShape(18.dp),
                color = EmeraldPrimary,
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$cartCount",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "View ${strings.cart} & ${strings.checkout}",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                            Text(
                                text = Formatters.formatMoney(netTotal, cur),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }
                    Icon(Icons.Default.ShoppingCart, contentDescription = null, tint = Color.White)
                }
            }
        }
    }

    if (showCheckoutSheet && cartCount > 0) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showCheckoutSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            CheckoutSheetContent(
                cart = cart,
                productMap = productMap,
                customers = customers,
                subtotal = subtotal,
                discountAmount = discountAmount,
                netTotal = netTotal,
                taxResult = taxResult,
                settings = settings,
                strings = strings,
                onAddToCart = onAddToCart,
                onDecrementCart = onDecrementCart,
                onClearCart = {
                    onClearCart()
                    showCheckoutSheet = false
                },
                onUpdateDiscount = onUpdateDiscount,
                onUpdatePaymentMethod = onUpdatePaymentMethod,
                onUpdatePaymentReference = onUpdatePaymentReference,
                onSelectCustomer = onSelectCustomer,
                onUpdateAmountPaid = onUpdateAmountPaid,
                onUpdateNote = onUpdateNote,
                onCompleteSale = {
                    onCompleteSale()
                    showCheckoutSheet = false
                }
            )
        }
    }

    latestReceipt?.let { receipt ->
        ReceiptPreviewDialog(
            saleWithItems = receipt,
            settings = settings,
            strings = strings,
            lastPrintError = lastPrintError,
            onPrintReceipt = { isReprint -> onPrintReceipt(receipt, isReprint) },
            onClearPrintError = onClearPrintError,
            onNotify = onNotify,
            onDismiss = { onShowReceipt(null) }
        )
    }
}

@Composable
private fun PosProductRow(
    product: ProductEntity,
    inCartQty: Int,
    currencyCode: String,
    onAdd: () -> Unit,
    onDecrement: () -> Unit
) {
    val outOfStock = product.quantity <= 0
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !outOfStock, onClick = onAdd),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (inCartQty > 0) 1.5.dp else 1.dp,
            color = if (inCartQty > 0) EmeraldPrimary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val file = product.imagePath?.let { File(it) }?.takeIf { it.exists() }
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (file != null) {
                    AsyncImage(
                        model = file,
                        contentDescription = product.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Icons.Default.Inventory2, contentDescription = null, tint = NavyPrimary.copy(alpha = 0.7f))
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    product.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = Formatters.formatMoney(product.sellingPrice, currencyCode),
                    style = MaterialTheme.typography.labelLarge,
                    color = EmeraldPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (outOfStock) "Out of stock" else "${product.quantity} ${product.unit} left",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (outOfStock) CoralDanger else if (product.quantity <= product.lowStockThreshold) AmberWarning else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (inCartQty > 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDecrement) {
                        Icon(Icons.Default.Remove, contentDescription = "Decrease quantity", tint = CoralDanger)
                    }
                    Text(
                        "$inCartQty",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    IconButton(onClick = onAdd) {
                        Icon(Icons.Default.Add, contentDescription = "Increase quantity", tint = EmeraldPrimary)
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (outOfStock) MaterialTheme.colorScheme.surfaceVariant else EmeraldContainer
                ) {
                    IconButton(onClick = onAdd, enabled = !outOfStock) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = "Add to cart",
                            tint = if (outOfStock) MaterialTheme.colorScheme.onSurfaceVariant else EmeraldPrimary
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CheckoutSheetContent(
    cart: PosCartState,
    productMap: Map<Long, ProductEntity>,
    customers: List<CustomerEntity>,
    subtotal: Double,
    discountAmount: Double,
    netTotal: Double,
    taxResult: TaxCalculationResult,
    settings: BusinessSettings,
    strings: AppStrings,
    onAddToCart: (ProductEntity) -> Unit,
    onDecrementCart: (Long) -> Unit,
    onClearCart: () -> Unit,
    onUpdateDiscount: (Double, Boolean) -> Unit,
    onUpdatePaymentMethod: (String) -> Unit,
    onUpdatePaymentReference: (String) -> Unit,
    onSelectCustomer: (Long?) -> Unit,
    onUpdateAmountPaid: (String) -> Unit,
    onUpdateNote: (String) -> Unit,
    onCompleteSale: () -> Unit
) {
    val cur = settings.currencyCode
    var discountInput by remember { mutableStateOf(if (cart.discountValue > 0) cart.discountValue.toString() else "") }
    var customerMenuExpanded by remember { mutableStateOf(false) }

    val paidParsed = Formatters.parseDoubleSafe(cart.amountPaidInput)
    val effectivePaid = when (cart.paymentMethod) {
        "CREDIT" -> paidParsed ?: 0.0
        else -> paidParsed ?: netTotal
    }
    val changeDue = if (cart.paymentMethod != "CREDIT") (effectivePaid - netTotal).coerceAtLeast(0.0) else 0.0
    val balanceDue = if (cart.paymentMethod == "CREDIT") (netTotal - effectivePaid).coerceAtLeast(0.0) else 0.0

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(strings.checkout, style = MaterialTheme.typography.headlineSmall, color = NavyPrimary)
            TextButton(onClick = onClearCart) {
                Icon(Icons.Default.Delete, contentDescription = null, tint = CoralDanger, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Clear", color = CoralDanger)
            }
        }

        // Line items
        cart.items.entries.forEach { (pid, qty) ->
            val p = productMap[pid] ?: return@forEach
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(p.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${Formatters.formatMoney(p.sellingPrice, cur)} each",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onDecrementCart(pid) }) {
                        Icon(Icons.Default.Remove, contentDescription = "Less", tint = CoralDanger)
                    }
                    Text("$qty", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    IconButton(onClick = { onAddToCart(p) }) {
                        Icon(Icons.Default.Add, contentDescription = "More", tint = EmeraldPrimary)
                    }
                    Text(
                        Formatters.formatCompactMoney(p.sellingPrice * qty, cur),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Discount Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = discountInput,
                onValueChange = {
                    discountInput = it
                    onUpdateDiscount(Formatters.parseDoubleSafe(it) ?: 0.0, cart.discountIsPercent)
                },
                label = { Text(if (cart.discountIsPercent) "Discount (%)" else "Discount ($cur)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = !cart.discountIsPercent,
                onClick = { onUpdateDiscount(Formatters.parseDoubleSafe(discountInput) ?: 0.0, false) },
                label = { Text(cur) }
            )
            FilterChip(
                selected = cart.discountIsPercent,
                onClick = { onUpdateDiscount(Formatters.parseDoubleSafe(discountInput) ?: 0.0, true) },
                label = { Text("%") }
            )
        }

        // Payment Method Selector
        Text("Payment Method", style = MaterialTheme.typography.titleSmall)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("CASH" to strings.cash, "MOBILE_MONEY" to strings.mobileMoney, "CREDIT" to strings.creditSale).forEach { (code, label) ->
                FilterChip(
                    selected = cart.paymentMethod == code,
                    onClick = { onUpdatePaymentMethod(code) },
                    label = { Text(label, maxLines = 1) },
                    modifier = Modifier.weight(1f),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = if (code == "CREDIT") AmberWarning else NavyPrimary,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        // Optional Customer Selection (required for Credit)
        if (cart.paymentMethod == "CREDIT" || customers.isNotEmpty()) {
            val selectedCustomer = customers.firstOrNull { it.id == cart.selectedCustomerId }
            ExposedDropdownMenuBox(
                expanded = customerMenuExpanded,
                onExpandedChange = { customerMenuExpanded = it }
            ) {
                OutlinedTextField(
                    value = selectedCustomer?.name ?: if (cart.paymentMethod == "CREDIT") "Select customer *" else "Walk-in Customer",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(if (cart.paymentMethod == "CREDIT") "Customer (Required)" else "Customer (Optional)") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = customerMenuExpanded) },
                    modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                )
                ExposedDropdownMenu(
                    expanded = customerMenuExpanded,
                    onDismissRequest = { customerMenuExpanded = false }
                ) {
                    if (cart.paymentMethod != "CREDIT") {
                        DropdownMenuItem(
                            text = { Text("Walk-in Customer") },
                            onClick = {
                                onSelectCustomer(null)
                                customerMenuExpanded = false
                            }
                        )
                    }
                    if (customers.isEmpty()) {
                        DropdownMenuItem(
                            text = { Text("No customers registered yet") },
                            onClick = { customerMenuExpanded = false }
                        )
                    } else {
                        customers.forEach { c ->
                            DropdownMenuItem(
                                text = {
                                    Text("${c.name} ${if (c.balance > 0) "(Owes ${Formatters.formatCompactMoney(c.balance, cur)})" else ""}")
                                },
                                onClick = {
                                    onSelectCustomer(c.id)
                                    customerMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        }

        if (cart.paymentMethod == "MOBILE_MONEY") {
            OutlinedTextField(
                value = cart.paymentReference,
                onValueChange = onUpdatePaymentReference,
                label = { Text("Mobile Money Ref (Airtel Money / Mpamba)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        OutlinedTextField(
            value = cart.amountPaidInput,
            onValueChange = onUpdateAmountPaid,
            label = {
                Text(
                    if (cart.paymentMethod == "CREDIT") "Deposit Paid Now (leave blank for 0)"
                    else "Amount Received (blank = exact total)"
                )
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = cart.note,
            onValueChange = onUpdateNote,
            label = { Text("Note (Optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        // Totals Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(strings.subtotal, style = MaterialTheme.typography.bodyMedium)
                    Text(Formatters.formatMoney(subtotal, cur, settings.numberFormatStyle), style = MaterialTheme.typography.bodyMedium)
                }
                if (discountAmount > 0) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(strings.discount, style = MaterialTheme.typography.bodyMedium, color = CoralDanger)
                        Text("-${Formatters.formatMoney(discountAmount, cur, settings.numberFormatStyle)}", style = MaterialTheme.typography.bodyMedium, color = CoralDanger)
                    }
                }
                if (settings.taxEnabled && (taxResult.totalTax > 0.0 || taxResult.breakdown.isNotEmpty())) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(strings.taxableAmount, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(Formatters.formatMoney(taxResult.taxableAmount, cur, settings.numberFormatStyle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    taxResult.breakdown.forEach { tb ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${tb.categoryName} (${Formatters.formatRate(tb.ratePercent)})", style = MaterialTheme.typography.bodySmall, color = NavyPrimary)
                            Text(Formatters.formatMoney(tb.taxAmount, cur, settings.numberFormatStyle), style = MaterialTheme.typography.bodySmall, color = NavyPrimary)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            if (settings.taxInclusive) "${strings.taxLabel} (${strings.taxInclusive})" else "${strings.taxLabel} (${strings.taxExclusive})",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = NavyPrimary
                        )
                        Text(
                            Formatters.formatMoney(taxResult.totalTax, cur, settings.numberFormatStyle),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = NavyPrimary
                        )
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(strings.grandTotal.uppercase(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(Formatters.formatMoney(netTotal, cur, settings.numberFormatStyle), style = MaterialTheme.typography.titleLarge, color = EmeraldPrimary, fontWeight = FontWeight.Bold)
                }
                if (changeDue > 0) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Change Due", style = MaterialTheme.typography.bodyMedium, color = NavyPrimary)
                        Text(Formatters.formatMoney(changeDue, cur), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = NavyPrimary)
                    }
                }
                if (balanceDue > 0) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Added to Customer Debt", style = MaterialTheme.typography.bodyMedium, color = AmberWarning)
                        Text(Formatters.formatMoney(balanceDue, cur), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = AmberWarning)
                    }
                }
            }
        }

        Button(
            onClick = onCompleteSale,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("complete_sale_button"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
        ) {
            Icon(Icons.Default.CheckCircle, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("${strings.completeSale} · ${Formatters.formatMoney(netTotal, cur)}", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun SaleHistoryCard(
    saleWithItems: SaleWithItems,
    currencyCode: String,
    settings: BusinessSettings,
    onClick: () -> Unit
) {
    val s = saleWithItems.sale
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(s.receiptNumber, style = MaterialTheme.typography.titleSmall, fontFamily = MonoFontFamily)
                    if (s.reprintCount > 0) {
                        StatusBadge("R${s.reprintCount}", NavyPrimary, MaterialTheme.colorScheme.secondaryContainer)
                    }
                }
                Text(
                    text = "${Formatters.formatDateTime(s.timestamp, settings.dateFormatPattern)} · ${saleWithItems.items.sumOf { it.quantity }} item(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!s.customerName.isNullOrBlank()) {
                    Text(
                        text = s.customerName,
                        style = MaterialTheme.typography.labelSmall,
                        color = NavyPrimary
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    Formatters.formatMoney(s.totalAmount, currencyCode),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = EmeraldPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                StatusBadge(
                    text = s.paymentMethod.replace("_", " "),
                    color = if (s.paymentMethod == "CREDIT") AmberWarning else NavyPrimary,
                    containerColor = if (s.paymentMethod == "CREDIT") AmberContainer else MaterialTheme.colorScheme.secondaryContainer
                )
            }
        }
    }
}

@Composable
fun ReceiptPreviewDialog(
    saleWithItems: SaleWithItems,
    settings: BusinessSettings,
    strings: AppStrings,
    lastPrintError: String? = null,
    onPrintReceipt: (isReprint: Boolean) -> Unit = {},
    onClearPrintError: () -> Unit = {},
    onNotify: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val cur = settings.currencyCode
    val numStyle = settings.numberFormatStyle
    val s = saleWithItems.sale
    val breakdown = remember(s.taxBreakdownJson) { TaxCalculator.breakdownFromJson(s.taxBreakdownJson) }
    var previewWidthMm by remember(settings.defaultPaperWidthMm) { mutableIntStateOf(settings.defaultPaperWidthMm) }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
        onResult = { uri ->
            if (uri != null) {
                runCatching {
                    val bytes = ExportHelper.buildReceiptPdfBytes(saleWithItems, settings, previewWidthMm, strings)
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                }.onSuccess {
                    onNotify("Receipt PDF saved")
                }.onFailure {
                    onNotify("Could not save receipt PDF")
                }
            }
        }
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (s.taxAmount > 0.0 || settings.taxEnabled) settings.taxInvoiceTitle else "Receipt", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Paper width preview toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    listOf(58 to "58mm", 80 to "80mm").forEach { (mm, label) ->
                        FilterChip(
                            selected = previewWidthMm == mm,
                            onClick = { previewWidthMm = mm },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NavyPrimary,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                // Printer disconnect error + retry banner
                if (!lastPrintError.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CoralContainer,
                        border = BorderStroke(1.dp, CoralDanger.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = CoralDanger, modifier = Modifier.size(18.dp))
                                Text(lastPrintError, style = MaterialTheme.typography.bodySmall, color = CoralDanger, modifier = Modifier.weight(1f))
                            }
                            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                TextButton(onClick = onClearPrintError) { Text(strings.close) }
                                Button(
                                    onClick = { onPrintReceipt(s.reprintCount > 0) },
                                    colors = ButtonDefaults.buttonColors(containerColor = CoralDanger),
                                    modifier = Modifier.height(48.dp)
                                ) { Text(strings.retry) }
                            }
                        }
                    }
                }

                // Thermal receipt paper card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (settings.receiptShowLogo) {
                        val logoFile = settings.logoPath?.let { File(it) }?.takeIf { it.exists() }
                        if (logoFile != null) {
                            AsyncImage(
                                model = logoFile,
                                contentDescription = "Business logo",
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .align(Alignment.CenterHorizontally),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                    }
                    Text(
                        text = settings.businessName.uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (settings.address.isNotBlank()) {
                        Text(settings.address, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    }
                    Text(settings.countryName, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    if (settings.receiptShowPhone && settings.phone.isNotBlank()) {
                        Text("Tel: ${settings.phone}", style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    }
                    if (settings.taxId.isNotBlank()) {
                        Text("${settings.taxIdLabel}: ${settings.taxId}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    }
                    val docHeader = if (settings.taxEnabled || s.taxAmount > 0.0) settings.taxInvoiceTitle else settings.receiptHeader
                    if (docHeader.isNotBlank()) {
                        Text(docHeader, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    }
                    if (s.reprintCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = AmberContainer,
                            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 2.dp)
                        ) {
                            Text(
                                "COPY / REPRINT #${s.reprintCount}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberWarning,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    Text("${strings.receiptNumber}: ${s.receiptNumber}", style = MaterialTheme.typography.labelSmall, fontFamily = MonoFontFamily)
                    Text("${strings.dateAndTime}: ${Formatters.formatDateTime(s.timestamp, settings.dateFormatPattern)}", style = MaterialTheme.typography.labelSmall)
                    Text("${strings.cashier}: ${s.cashierName}", style = MaterialTheme.typography.labelSmall)
                    if (!s.customerName.isNullOrBlank()) {
                        Text("${strings.customer}: ${s.customerName}", style = MaterialTheme.typography.labelSmall)
                    }
                    Text("${strings.paymentMethod}: ${s.paymentMethod.replace("_", " ")}", style = MaterialTheme.typography.labelSmall)
                    if (s.paymentReference.isNotBlank()) {
                        Text("Ref: ${s.paymentReference}", style = MaterialTheme.typography.labelSmall)
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    saleWithItems.items.forEach { item ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.productName, style = MaterialTheme.typography.bodySmall, fontFamily = MonoFontFamily, fontWeight = FontWeight.SemiBold)
                                val rateTag = if (item.taxRatePercent > 0.0) " (${Formatters.formatRate(item.taxRatePercent)})" else ""
                                Text(
                                    "${item.quantity} ${item.unit} x ${Formatters.formatMoney(item.sellingPrice, cur, numStyle)}$rateTag",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                Formatters.formatMoney(item.lineTotal, cur, numStyle),
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = MonoFontFamily
                            )
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(strings.subtotal, style = MaterialTheme.typography.bodySmall)
                        Text(Formatters.formatMoney(s.subtotal, cur, numStyle), style = MaterialTheme.typography.bodySmall)
                    }
                    if (s.discountAmount > 0) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(strings.discount, style = MaterialTheme.typography.bodySmall, color = CoralDanger)
                            Text("-${Formatters.formatMoney(s.discountAmount, cur, numStyle)}", style = MaterialTheme.typography.bodySmall, color = CoralDanger)
                        }
                    }
                    if (s.taxAmount > 0.0 || breakdown.isNotEmpty()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(strings.taxableAmount, style = MaterialTheme.typography.bodySmall)
                            Text(Formatters.formatMoney(s.taxableAmount, cur, numStyle), style = MaterialTheme.typography.bodySmall)
                        }
                        breakdown.forEach { tb ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${tb.categoryName} (${Formatters.formatRate(tb.ratePercent)})", style = MaterialTheme.typography.labelSmall, color = NavyPrimary)
                                Text(Formatters.formatMoney(tb.taxAmount, cur, numStyle), style = MaterialTheme.typography.labelSmall, color = NavyPrimary)
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                if (s.taxInclusive) "${strings.taxLabel} (incl.)" else "${strings.taxLabel} (excl.)",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(Formatters.formatMoney(s.taxAmount, cur, numStyle), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(strings.grandTotal.uppercase(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(Formatters.formatMoney(s.totalAmount, cur, numStyle), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(strings.amountPaid, style = MaterialTheme.typography.bodySmall)
                        Text(Formatters.formatMoney(s.amountPaid, cur, numStyle), style = MaterialTheme.typography.bodySmall)
                    }
                    if (s.changeGiven > 0) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(strings.changeDue, style = MaterialTheme.typography.bodySmall)
                            Text(Formatters.formatMoney(s.changeGiven, cur, numStyle), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (s.balanceDue > 0) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(strings.balanceDue, style = MaterialTheme.typography.bodySmall, color = AmberWarning, fontWeight = FontWeight.Bold)
                            Text(Formatters.formatMoney(s.balanceDue, cur, numStyle), style = MaterialTheme.typography.bodySmall, color = AmberWarning, fontWeight = FontWeight.Bold)
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    Text(
                        text = if (s.fiscalReference.isNotBlank()) "Fiscal Ref: ${s.fiscalReference}" else "Offline Record - Not Fiscalised",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val footer = settings.receiptFooter.ifBlank { strings.thankYou }
                    Text(
                        footer,
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // 4 Required Action Buttons (2x2 grid for clean phone layout & 48dp touch targets)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { onPrintReceipt(false) },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("print_receipt_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.printReceipt, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
                        }
                        Button(
                            onClick = { savePdfLauncher.launch("${s.receiptNumber}.pdf") },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("save_receipt_pdf_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.saveAsPdf, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                val txt = ExportHelper.buildReceiptText(saleWithItems, settings, previewWidthMm, strings)
                                ExportHelper.shareText(context, "Receipt ${s.receiptNumber}", txt)
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("share_receipt_button"),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.shareReceipt, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { onPrintReceipt(true) },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("reprint_receipt_button"),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.reprintReceipt, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("receipt_done_button")) {
                Text(strings.done)
            }
        }
    )
}
