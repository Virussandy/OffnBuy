package com.ozonic.offnbuy.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Error
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.ozonic.offnbuy.di.DataModule
import com.ozonic.offnbuy.domain.model.ContentType
import com.ozonic.offnbuy.domain.model.NavigationItem
import com.ozonic.offnbuy.domain.model.SupportedStore
import com.ozonic.offnbuy.domain.model.WalletSummary
import com.ozonic.offnbuy.domain.model.WalletTransaction
import com.ozonic.offnbuy.domain.model.WithdrawalHistory
import com.ozonic.offnbuy.presentation.viewmodel.WalletUiState
import com.ozonic.offnbuy.presentation.viewmodel.WalletViewModel
import com.ozonic.offnbuy.presentation.viewmodel.WalletViewModelFactory
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletScreen(
    navController: NavController,
) {
    val context = LocalContext.current
    val viewModel: WalletViewModel = viewModel(
        factory = WalletViewModelFactory(
            userDataRepository = DataModule.provideUserDataRepository(context),
            supportedStoreRepository = DataModule.provideSupportedStoreRepository(context),
            authRepository = DataModule.provideAuthRepository()
        )
    )

    val summary by viewModel.walletSummary.collectAsState()
    val uiState by viewModel.uiState.collectAsState()
    val supportedStores by viewModel.supportedStores.collectAsState()
    val minWithdrawalAmount by viewModel.minWithdrawalAmount.collectAsState()
    val hasPendingWithdrawal by viewModel.hasPendingWithdrawal.collectAsState()
    var showSubmitDialog by remember { mutableStateOf(false) }

    var showWithdrawDialog by remember { mutableStateOf(false) }
    var actionRequiredTransaction by remember { mutableStateOf<WalletTransaction?>(null) }

    var showDialog by remember { mutableStateOf(false) }
    var transactionToDelete by remember { mutableStateOf<WalletTransaction?>(null) }

    var showCancelDetailsDialog by remember { mutableStateOf(false) }
    var transactionCancelledDetails by remember { mutableStateOf<WalletTransaction?>(null) }

    LaunchedEffect(uiState) {
        if (uiState is WalletUiState.Error) {
            Toast.makeText(context, (uiState as WalletUiState.Error).message, Toast.LENGTH_LONG)
                .show()
            viewModel.dismissError()
        }
    }

    if (showSubmitDialog) {
        SubmitOrderDialog(
            supportedStores = supportedStores,
            onDismiss = { showSubmitDialog = false },
            onSubmit = { orderId, storeName, purchaseDate, screenshotUri ->
                viewModel.submitInitialOrder(orderId, storeName, purchaseDate, screenshotUri)
                showSubmitDialog = false
            }
        )
    }

    actionRequiredTransaction?.let { transaction ->
        ActionRequiredDialog(
            transaction = transaction,
            onDismiss = { actionRequiredTransaction = null },
            onSubmit = { productName, price, screenshotUri ->
                viewModel.submitActionRequiredDetails(
                    transaction.orderId,
                    productName,
                    price,
                    screenshotUri
                )
                actionRequiredTransaction = null
            }
        )
    }

    if (showWithdrawDialog) {
        WithdrawDialog(
            availableBalance = summary?.availableBalance ?: 0.0,
            onDismiss = { showWithdrawDialog = false },
            onWithdraw = { upiId, amount ->
                viewModel.requestWithdrawal(upiId, amount)
                showWithdrawDialog = false
            }
        )
    }

    AppScaffold(
        navController = navController,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "My Wallet",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        navController.navigate(NavigationItem.ContentScreen.withArgs(ContentType.HelpAndSupport.route))
                    }) {
                        Icon(Icons.Outlined.Info, contentDescription = "How it works")
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // --- Top Section (Summary & Buttons) ---
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                WalletSummarySection(summary = summary)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(onClick = { showSubmitDialog = true }, modifier = Modifier.weight(1f)) {
                        Text("Submit Order")
                    }
                    Button(
                        onClick = { showWithdrawDialog = true },
                        enabled = (summary?.availableBalance
                            ?: 0.0) > 0 && (summary?.availableBalance
                            ?: 0.0) >= minWithdrawalAmount && !hasPendingWithdrawal,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Withdraw")
                    }
                }
            }

            // --- Tab Layout Section ---
            HistoryTabLayout(
                viewModel = viewModel,
                onTransactionClick = { transaction ->
                    if (transaction.status == "Action Required") {
                        actionRequiredTransaction = transaction
                    }
                },
                onTransactionDeleteClick = { transaction ->
                    transactionToDelete = transaction
                    showDialog = true
                },
                onTransactionCancelDetailsClick = { transaction ->
                    transactionCancelledDetails = transaction
                    showCancelDetailsDialog = true
                }
            )
        }

        if (uiState is WalletUiState.Loading) {
            LoadingOverlay(modifier = Modifier.fillMaxSize())
        }
    }
    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("Delete Submission?") },
            text = { Text("Are you sure you want to delete this Order ID submission? This action cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        transactionToDelete?.let {
                            viewModel.deleteTransaction(it.orderId)
                        }
                        showDialog = false
                    }
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
    if (showCancelDetailsDialog) {
        AlertDialog(
            onDismissRequest = { showCancelDetailsDialog = false },
            title = { Text("Reason for Cancellation:") },
            text = { Text(transactionCancelledDetails?.rejectionReason.toString()) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCancelDetailsDialog = false
                    }
                ) {
                    Text("Ok")
                }
            },
        )
    }
}

@Composable
fun HistoryTabLayout(
    viewModel: WalletViewModel,
    onTransactionClick: (WalletTransaction) -> Unit,
    onTransactionDeleteClick: (WalletTransaction) -> Unit,
    onTransactionCancelDetailsClick: (WalletTransaction) -> Unit,
) {
    val tabTitles = listOf("Order History", "Withdrawals")
    var selectedTabIndex by remember { mutableIntStateOf(0) }

    Column {
        TabRow(selectedTabIndex = selectedTabIndex) {
            tabTitles.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTabIndex == index,
                    onClick = { selectedTabIndex = index },
                    text = { Text(text = title) }
                )
            }
        }

        // Content for the selected tab
        when (selectedTabIndex) {
            0 -> OrderHistoryPage(
                viewModel = viewModel,
                onTransactionClick = onTransactionClick,
                onTransactionDelete = onTransactionDeleteClick,
                onMoreDetailsClick = onTransactionCancelDetailsClick
            )

            1 -> WithdrawalHistoryPage(viewModel = viewModel)
        }
    }
}

@Composable
fun OrderHistoryPage(
    viewModel: WalletViewModel,
    onTransactionClick: (WalletTransaction) -> Unit,
    onTransactionDelete: (WalletTransaction) -> Unit,
    onMoreDetailsClick: (WalletTransaction) -> Unit,
) {
    val filteredTransactions by viewModel.filteredOrderTransactions.collectAsState()

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OrderHistorySection(viewModel) // This now only contains the filter chips
        }

        if (filteredTransactions.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No orders found.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            items(filteredTransactions, key = { it.orderId }) { transaction ->
                OrderHistoryItem(
                    transaction = transaction,
                    onActionClick = { onTransactionClick(transaction) },
                    onDeleteClick = { onTransactionDelete(transaction) },
                    onMoreDetailsClick = { onMoreDetailsClick(transaction) }
                )
            }
        }
    }
}

@Composable
fun WithdrawalHistoryPage(viewModel: WalletViewModel) {
    val withdrawals by viewModel.withdrawalHistory.collectAsState()

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (withdrawals.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "No withdrawal history.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(withdrawals, key = { it.withdrawalId!! }) { withdrawal ->
                WithdrawalHistoryItem(withdrawal = withdrawal)
            }
        }
    }
}


@Composable
fun WalletSummarySection(summary: WalletSummary?) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            SummaryCard(
                title = "Available Balance",
                amount = summary?.availableBalance ?: 0.0,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
            SummaryCard(
                title = "Pending Balance",
                amount = summary?.pendingBalance ?: 0.0,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f)
            )
        }
        SummaryCard(
            title = "Total Lifetime Earnings",
            amount = summary?.totalLifetimeEarnings ?: 0.0,
            color = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun SummaryCard(
    title: String,
    amount: Double,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.1f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(text = title, style = MaterialTheme.typography.labelLarge)
            Text(
                text = "₹${"%.2f".format(amount)}",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = color
            )
        }
    }
}

@Composable
fun OrderHistorySection(viewModel: WalletViewModel) {
    val selectedFilter by viewModel.selectedFilter.collectAsState()
    val filters = listOf(
        "All",
        "Submitted",
        "Pending",
        "Action Required",
        "Under Review",
        "Completed",
        "Cancelled"
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Order History",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
            filters.forEach { filter ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { viewModel.setFilter(filter) },
                    label = { Text(filter) },
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
        }
    }
}

@Composable
fun ActionRequiredDialog(
    transaction: WalletTransaction,
    onDismiss: () -> Unit,
    onSubmit: (productName: String, price: Double, screenshotUri: Uri?) -> Unit,
) {
    var productName by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var screenshotUri by remember { mutableStateOf<Uri?>(null) }

    // Activity result launcher to pick an image from the gallery
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        screenshotUri = uri
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Provide More Details") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "We couldn't find your order (${transaction.orderId}). Please provide the product name and price for manual verification.",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = productName,
                    onValueChange = { productName = it },
                    label = { Text("Full Product Name *") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = price,
                    onValueChange = { price = it },
                    label = { Text("Exact Price (e.g., 499.50) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                // Image Upload Section
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { imagePickerLauncher.launch("image/*") },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        Icons.Default.Upload,
                        contentDescription = "Upload",
                        modifier = Modifier.size(ButtonDefaults.IconSize)
                    )
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text("Upload Screenshot (Optional)")
                }

                // Image Preview
                screenshotUri?.let {
                    Spacer(modifier = Modifier.height(8.dp))
                    AsyncImage(
                        model = it,
                        contentDescription = "Selected Screenshot",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(productName, price.toDoubleOrNull() ?: 0.0, screenshotUri) },
                enabled = productName.isNotBlank() && (price.toDoubleOrNull() ?: 0.0) > 0.0
            ) { Text("Submit Details") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun OrderHistoryItem(
    transaction: WalletTransaction,
    onActionClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onMoreDetailsClick: () -> Unit,
) {
    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
    val isClickable = transaction.status == "Action Required"

    val statusColor = when (transaction.status) {
        "Completed" -> Color(0xFF008800)
        "Pending", "Submitted" -> MaterialTheme.colorScheme.primary
        "Action Required" -> MaterialTheme.colorScheme.error
        "Under Review" -> Color(0xFFFFA000) // A distinct orange/amber color
        else -> MaterialTheme.colorScheme.error // Cancelled
    }

    val icon = when (transaction.status) {
        "Completed" -> Icons.Outlined.CheckCircle
        "Submitted" -> Icons.Outlined.Delete
        "Pending" -> Icons.Outlined.HourglassTop
        "Action Required" -> Icons.Outlined.EditNote
        "Under Review" -> Icons.Outlined.Warning
        else -> Icons.Outlined.Error
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isClickable) Modifier.clickable(onClick = onActionClick) else Modifier),
        border = if (isClickable) BorderStroke(1.dp, MaterialTheme.colorScheme.error) else null
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IconButton(onClick = {
                when(transaction.status){
                    "Action Required" -> onActionClick()
                    "Cancelled" -> onMoreDetailsClick()
                    "Submitted" -> onDeleteClick()
                }
            }){
                Icon(icon, contentDescription = transaction.status, tint = statusColor)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    transaction.submittedAt.let { dateFormatter.format(it!!) },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Order: ${transaction.orderId}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        transaction.storeName,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    if (transaction.status == "Pending" || transaction.status == "Completed" || transaction.status == "Cancelled") {
                        Text(
                            "₹${"%.2f".format(transaction.userEarning)}",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
            Text(
                transaction.status,
                color = statusColor,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}


@Composable
fun WithdrawalHistoryItem(withdrawal: WithdrawalHistory) {
    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
    val statusColor = when (withdrawal.status) {
        "Completed" -> MaterialTheme.colorScheme.primary
        "Pending" -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.error
    }
    val statusIcon = when (withdrawal.status) {
        "Completed" -> Icons.Default.CheckCircle
        "Pending" -> Icons.Default.HourglassTop
        else -> Icons.Default.Error
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = statusIcon,
                contentDescription = withdrawal.status,
                tint = statusColor,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    withdrawal.completedAt?.let { dateFormatter.format(it) } ?: "Pending",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
//                    "Request ID: ${withdrawal.withdrawalId?.take(8)}...",
                    "Request ID: ${withdrawal.withdrawalId}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                withdrawal.transactionId?.let {
                    Text(
                        "Txn ID: $it",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                "- ₹${"%.2f".format(withdrawal.amount)}",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubmitOrderDialog(
    supportedStores: List<SupportedStore>,
    onDismiss: () -> Unit,
    onSubmit: (orderId: String, storeName: String, purchaseDate: Date, screenshotUri: Uri?) -> Unit,
) {
    var orderId by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    var selectedStore by remember { mutableStateOf<SupportedStore?>(null) }
    var selectedDate by remember { mutableStateOf(Date()) }
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = System.currentTimeMillis(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                val tenDaysAgo = Calendar.getInstance().apply {
                    add(Calendar.DAY_OF_YEAR, -9)
                }.timeInMillis
                return utcTimeMillis <= System.currentTimeMillis() && utcTimeMillis >= tenDaysAgo
            }
        }
    )
    var showDatePicker by remember { mutableStateOf(false) }

    // New state for screenshot URI and the launcher
    var screenshotUri by remember { mutableStateOf<Uri?>(null) }
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        screenshotUri = uri
    }

    var submissionType by remember { mutableIntStateOf(0) } // 0 for Order ID, 1 for Screenshot

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let {
                        selectedDate = Date(it)
                    }
                    showDatePicker = false
                }) { Text("OK") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Submit Order for Review") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                // Tabs to switch between input methods
                TabRow(selectedTabIndex = submissionType) {
                    Tab(
                        selected = submissionType == 0,
                        onClick = { submissionType = 0 },
                        text = { Text("Order ID") }
                    )
                    Tab(
                        selected = submissionType == 1,
                        onClick = { submissionType = 1 },
                        text = { Text("Screenshot") }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (submissionType == 0) {
                    // Existing Order ID TextField
                    OutlinedTextField(
                        value = orderId,
                        onValueChange = { orderId = it },
                        label = { Text("Enter Order ID *") }
                    )
                } else {
                    // New Screenshot upload button
                    OutlinedButton(
                        onClick = { imagePickerLauncher.launch("image/*") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Upload, contentDescription = "Upload")
                        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                        Text(if (screenshotUri == null) "Upload Screenshot *" else "Change Screenshot")
                    }
                    screenshotUri?.let {
                        AsyncImage(
                            model = it,
                            contentDescription = "Selected Screenshot",
                            modifier = Modifier.fillMaxWidth().height(100.dp).clip(RoundedCornerShape(8.dp))
                        )
                    }
                }

                // Store Dropdown
                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = !expanded }
                ) {
                    OutlinedTextField(
                        value = selectedStore?.name ?: "Select a Store *",
                        onValueChange = {},
                        readOnly = true,
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier.menuAnchor()
                    )
                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        supportedStores.forEach { store ->
                            DropdownMenuItem(
                                text = { Text(store.name) },
                                onClick = {
                                    selectedStore = store
                                    expanded = false
                                }
                            )
                        }
                    }
                }

                // Date Picker
                OutlinedTextField(
                    value = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(selectedDate),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Purchase Date *") },
                    trailingIcon = {
                        IconButton(onClick = { showDatePicker = true }) {
                            Icon(Icons.Default.CalendarToday, contentDescription = "Select Date")
                        }
                    }
                )
            }
        },
        confirmButton = {
            val isOrderIdValid = submissionType == 0 && orderId.isNotBlank()
            val isScreenshotValid = submissionType == 1 && screenshotUri != null
            Button(
                onClick = {
                    val finalOrderId = if (submissionType == 0) orderId else "screenshot_${System.currentTimeMillis()}"
                    onSubmit(finalOrderId, selectedStore!!.name, selectedDate, screenshotUri)
                },
                enabled = (isOrderIdValid || isScreenshotValid) && selectedStore != null
            ) { Text("Submit") }
        }
    )
}

@Composable
fun WithdrawDialog(
    availableBalance: Double,
    onDismiss: () -> Unit,
    onWithdraw: (upiId: String, amount: Double) -> Unit,
) {
    var upiId by remember { mutableStateOf("") }
    val amountToWithdraw = availableBalance

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Request Withdrawal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Your entire available balance of ₹${"%.2f".format(amountToWithdraw)} will be transferred.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "Funds will be sent to your UPI within 3-5 business days.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = upiId,
                    onValueChange = { upiId = it },
                    label = { Text("Enter your UPI ID *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onWithdraw(upiId, amountToWithdraw) },
                enabled = upiId.isNotBlank()
            ) {
                Text("Confirm Request")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}