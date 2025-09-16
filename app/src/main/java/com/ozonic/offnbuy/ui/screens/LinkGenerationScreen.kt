package com.ozonic.offnbuy.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.util.Patterns
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.ozonic.offnbuy.data.remote.dto.ApiResponse
import com.ozonic.offnbuy.di.DataModule
import com.ozonic.offnbuy.domain.model.NavigationItem
import com.ozonic.offnbuy.domain.model.SupportedStore
import com.ozonic.offnbuy.presentation.viewmodel.AuthViewModel
import com.ozonic.offnbuy.presentation.viewmodel.LinkViewModel
import com.ozonic.offnbuy.presentation.viewmodel.LinkViewModelFactory
import com.ozonic.offnbuy.ui.LocalSnackbarHostState
import com.ozonic.offnbuy.util.ShareHandler
import kotlinx.coroutines.launch
import java.util.regex.Pattern

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GenerateLinkScreen(navController: NavController, authViewModel: AuthViewModel) {
    val context = LocalContext.current
    // The factory now receives its dependencies directly.
    val viewModel: LinkViewModel = viewModel(
        factory = LinkViewModelFactory(
            linkRepository = DataModule.provideLinkRepository(context),
            userDataRepository = DataModule.provideUserDataRepository(context),
            supportedStoreRepository = DataModule.provideSupportedStoreRepository(context),
            authRepository = DataModule.provideAuthRepository()
        )
    )

    val isLoading by viewModel.isLoading.collectAsState()
    val dialogState by viewModel.dialogState.collectAsState()
    val supportedStores by viewModel.supportedStores.collectAsState()

    var productLink by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }
    val snackbarHostState = LocalSnackbarHostState.current
    val isLoggedIn by authViewModel.userProfile.collectAsState()
    var trigger by remember { mutableStateOf(false) }
    val sharedUrl by ShareHandler.sharedUrl.collectAsState()
    var openDialog by remember { mutableStateOf(false) }
    var showStoreDescription by remember { mutableStateOf(false) }
    var storeDescription by remember { mutableStateOf("") }

    if (showStoreDescription && isLoggedIn != null) {
        ModalBottomSheet(
            onDismissRequest = { showStoreDescription = false },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()) // Enables vertical scrolling
                    .padding(16.dp)
            ) {
                Text("Upto",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(alignment = Alignment.Start).padding(bottom = 16.dp))
                Text(
                    text = storeDescription,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.fillMaxWidth(),
                    softWrap = true
                )
            }
        }
    }
    if (openDialog) {
        HowToUseDialog(onDismiss = { openDialog = false })
    }

    LaunchedEffect(sharedUrl) {
        sharedUrl?.let { url ->
            val extractedUrl = extractUrl(url) ?: url
            productLink = extractedUrl
            ShareHandler.consumeShare()
        }
    }

    LaunchedEffect(snackbarHostState, trigger) {
        if (isLoggedIn == null && trigger) {
            val result = snackbarHostState.showSnackbar(
                message = "Log in to continue.",
                actionLabel = "Login",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                navController.navigate(route = NavigationItem.Profile.route) {
                    popUpTo(NavigationItem.Links.route) {
                        inclusive = true
                    }
                }
            }
        }
    }

    dialogState?.let {
        GenerateLinkDialog(
            apiResponse = it,
            onDismissDialog = { viewModel.onDialogDismiss() },
            context = context
        )
    }

    AppScaffold(
        navController = navController,
        showBottomNav = true,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Generate Link",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                },
                actions = {
                    IconButton(onClick = { openDialog = true }) {
                        Icon(Icons.Outlined.Info, contentDescription = "Info")
                    }
                })
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            item { IntroCard() }

            if (supportedStores.isNotEmpty()) {
                item {
                    SupportedStoresRow(
                        stores = supportedStores,
                        storeClick = { description ->
                            storeDescription = formatDescription(description).text.trim()
                            showStoreDescription = true
                        })
                }
            }

            item {
                GenerateLinkForm(
                    productLink = productLink,
                    onProductLinkChange = { pastedText ->
                        val extractedUrl = extractUrl(pastedText) ?: pastedText
                        productLink = extractedUrl
                        isError =
                            extractedUrl.isNotBlank() && !Patterns.WEB_URL.matcher(
                                extractedUrl
                            ).matches()
                    },
                    onGenerateLink = {
                        if (!isError && isLoggedIn != null) viewModel.generateLink(productLink)
                        else trigger = !trigger
                    },
                    isLoading = isLoading,
                    isError = isError,
                    context = context
                )
            }
        }
    }
}

fun extractUrl(text: String?): String? {
    if (text == null) return null
    val pattern = Pattern.compile("(https?://\\S+)")
    val matcher = pattern.matcher(text)
    return if (matcher.find()) matcher.group(0) else null
}

fun formatDescription(description: String): AnnotatedString {

    val annotatedText = buildAnnotatedString {
        val lines = description.lines()

        lines.forEach { line ->
            val parts = line.split(" - ", limit = 2)
            if (parts.size == 2) {
                val percent = parts[0].trim()
                val description = parts[1].trim()

                // Bold percentage
                withStyle(style = SpanStyle(fontWeight = FontWeight.Bold)) {
                    append("$percent ")
                }

                // Normal text for description
                append("– $description\n\n")
            } else {
                // Fallback if line doesn't match expected pattern
                append(line + "\n\n")
            }
        }
    }
    return annotatedText
}


@Composable
fun IntroCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                "Generate Affiliate Links",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold
            )
            Icon(
                imageVector = Icons.Default.Handshake,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
            Text(
                "Paste any product URL to create your link. Always Add to Cart 🛒 before Checkout 💳. Every click helps cover our server costs and keeps the app free for everyone.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun HowToUseDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Got it")
            }
        },
        title = {
            Text(
                "📌 How to Use & Earn",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                StepItem("🔗", "Paste Product Link → Copy any product URL and paste it here.")
                StepItem(
                    "⚡",
                    "Generate Deal Link → Tap \"Generate Link\" to get your special earning link."
                )
                StepItem(
                    "🛒",
                    "Share or Buy → Share with friends & earn, or buy yourself for cashback."
                )
                StepItem(
                    "📝",
                    "Submit Order ID → Open Wallet → Submit Order → Enter your Order ID to claim cashback."
                )

                Divider()

                Text(
                    text = "Always Add to Cart 🛒 then Checkout 💳",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .padding(12.dp)
                ) {
                    Text(
                        text = "💡 Reminder: Cashback will be added only after you submit your Order ID in the Wallet → Submit Order section.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    )
}


@Composable
fun StepItem(number: String, text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = number,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun GenerateLinkForm(
    productLink: String,
    onProductLinkChange: (String) -> Unit,
    onGenerateLink: () -> Unit,
    isLoading: Boolean,
    isError: Boolean,
    context: Context,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        OutlinedTextField(
            value = productLink,
            onValueChange = onProductLinkChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Paste Product Link Here...") },
            isError = isError,
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (productLink.isBlank()) {
                        IconButton(onClick = {
                            val clipboard = ContextCompat.getSystemService(
                                context,
                                ClipboardManager::class.java
                            )
                            onProductLinkChange(
                                clipboard?.primaryClip?.getItemAt(0)?.text?.toString() ?: ""
                            )
                        }) {
                            Icon(Icons.Default.ContentPaste, "Paste")
                        }
                    } else {
                        IconButton(onClick = { onProductLinkChange("") }) {
                            Icon(Icons.Default.Clear, "Clear")
                        }
                    }
                }
            },
            keyboardOptions = KeyboardOptions(
                imeAction = ImeAction.Done,
                keyboardType = KeyboardType.Uri
            ),
            keyboardActions = KeyboardActions(onDone = { onGenerateLink() }),
        )
        if (isError) {
            Text(
                text = "Please enter a valid URL.",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 4.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = onGenerateLink,
            enabled = !isError && productLink.isNotBlank() && !isLoading,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                Text(text = "Generate Link")
            }
        }
    }
}

@Composable
fun SupportedStoresRow(stores: List<SupportedStore>, storeClick: (String) -> Unit = {}) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            "Supported Stores",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(horizontal = 4.dp)
        ) {
            items(stores, key = { it.name }) { store ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Card(
                        modifier = Modifier
                            .shadow(
                                shape = MaterialTheme.shapes.extraLarge,
                                elevation = 2.dp
                            )
                            .clickable { storeClick(store.description) },
                        shape = MaterialTheme.shapes.extraLarge,
                        elevation = CardDefaults.cardElevation(2.dp)
                    ) {
                        AsyncImage(
                            model = store.logoUrl,
                            contentDescription = store.name,
                            modifier = Modifier.size(56.dp)
                        )
                    }
                    Text(text = store.name, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
fun GeneratedLinkItem(link: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Default.Link, contentDescription = "Link")
            Text(
                text = link,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Actions")
        }
    }
}

@Composable
fun GenerateLinkDialog(apiResponse: ApiResponse, onDismissDialog: () -> Unit, context: Context) {
    AlertDialog(
        onDismissRequest = onDismissDialog,
        title = { Text(if (apiResponse.success == 1 && apiResponse.data?.startsWith("http") == true) "Link Ready" else "Error") },
        text = {
            val message = when {
                apiResponse.data?.contains("could not locate an affiliate URL") == true -> "This store is not supported yet."
                apiResponse.message != null -> apiResponse.message
                apiResponse.data != null -> apiResponse.data
                else -> "An unknown error occurred."
            }
            Text(message)
        },
        confirmButton = {
            if (apiResponse.success == 1 && apiResponse.data?.startsWith("http") == true) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(modifier = Modifier.weight(1f), onClick = {
                            val clipboard = ContextCompat.getSystemService(
                                context,
                                ClipboardManager::class.java
                            )
                            clipboard?.setPrimaryClip(
                                ClipData.newPlainText(
                                    "Generated Link",
                                    apiResponse.data
                                )
                            )
                            Toast.makeText(context, "Link Copied!", Toast.LENGTH_SHORT).show()
                            onDismissDialog()
                        }) {
                            Icon(Icons.Default.ContentCopy, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Copy")
                        }
                        Button(modifier = Modifier.weight(1f), onClick = {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, apiResponse.data)
                            }
                            context.startActivity(Intent.createChooser(intent, "Share Link"))
                            onDismissDialog()
                        }) {
                            Icon(Icons.Default.Share, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Share")
                        }
                    }
                    Button(modifier = Modifier.fillMaxWidth(), onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, apiResponse.data.toUri()))
                        onDismissDialog()
                    }) {
                        Text("Buy Now")
                    }
                }
            } else {
                TextButton(onClick = onDismissDialog) { Text("OK") }
            }
        }
    )
}