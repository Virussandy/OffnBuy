package com.ozonic.offnbuy.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.ozonic.offnbuy.di.ViewModelModule
import com.ozonic.offnbuy.domain.model.NotifiedDeal
import com.ozonic.offnbuy.presentation.viewmodel.NotificationListItem
import com.ozonic.offnbuy.presentation.viewmodel.NotificationViewModel
import com.ozonic.offnbuy.presentation.viewmodel.NotificationViewModelFactory
import com.ozonic.offnbuy.util.getTimeAgo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationScreen(navController: NavController) {
    val context = LocalContext.current
    // Updated ViewModel instantiation
    val viewModel: NotificationViewModel = viewModel(
        factory = NotificationViewModelFactory(
            getNotificationsUseCase = ViewModelModule.provideGetNotificationsUseCase(context),
            context = context // Provide context to the factory
        )
    )
    val groupedNotifications by viewModel.groupedNotifications.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val hasMoreItems by viewModel.hasMoreItems.collectAsState()
    var toggle by remember { mutableStateOf(false) }


    AppScaffold(
        navController = navController,
        showBottomNav = true,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Notifications", // Corrected title
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                },
                // THIS IS THE NEW ACTION
                actions = {
                    Box {
                        IconButton(onClick = { toggle = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More")
                        }
                        DropdownMenu(
                            expanded = toggle,
                            onDismissRequest = { toggle = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Mark All as Read") },
                                onClick = {
                                    viewModel.markAllAsSeen()
                                    toggle = false
                                }
                            )
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        if (groupedNotifications.isEmpty() && !isLoading) {
            Box(
                modifier = Modifier.fillMaxSize().padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "No Notifications", style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(paddingValues),
                contentPadding = PaddingValues(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(groupedNotifications) { index, item ->
                    when (item) {
                        is NotificationListItem.Header -> {
                            Text(
                                text = item.date,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(start = 8.dp, top = 16.dp, bottom = 8.dp)
                            )
                        }
                        is NotificationListItem.DealItem -> {
                            NotificationItem(
                                notification = item.deal,
                                onClick = {
                                    viewModel.markAsSeen(item.deal.deal_id)
                                    navController.navigate("dealDetail/${item.deal.deal_id}")
                                }
                            )
                        }
                    }

                    //Check if we need to load more items
                    if (index >= groupedNotifications.size - 1 && hasMoreItems && !isLoading) {
                        LaunchedEffect(Unit) {
                            viewModel.loadMoreNotifications()
                        }
                    }
                }

                // Show loading indicator at the bottom
                if (isLoading && groupedNotifications.isNotEmpty()) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationItem(
    notification: NotifiedDeal,
    onClick: () -> Unit,
) {
    val cardColors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = cardColors
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AsyncImage(
                model = notification.deal.image,
                contentDescription = notification.deal.title,
                //                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(76.dp)
                    .clip(MaterialTheme.shapes.medium)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                BadgedBox(
                    badge = {
                        if(!notification.isSeen){
                            Badge()
                        }
                    }
                ){
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = notification.deal.title ?: "New Deal Available",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (notification.deal.price != null) "₹${notification.deal.price}" else "",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (notification.deal.originalPrice != null) "₹${notification.deal.originalPrice}" else "",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    textDecoration = TextDecoration.LineThrough
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = notification.deal.store ?: "Store",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "•",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = getTimeAgo(notification.deal.posted_on),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}