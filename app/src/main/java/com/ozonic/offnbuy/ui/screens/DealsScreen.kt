package com.ozonic.offnbuy.ui.screens

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.ozonic.offnbuy.R
import com.ozonic.offnbuy.di.AppModule
import com.ozonic.offnbuy.presentation.viewmodel.DealsViewModel
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DealsScreen(navController: NavController, viewModel: DealsViewModel = viewModel(), gridState: LazyGridState) {
    val context = LocalContext.current

    val deals by viewModel.deals.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isInitialLoad by viewModel.isInitialLoad.collectAsState()
    val hasMoreItems by viewModel.hasMoreItems.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val newAvailable by viewModel.newDealAvailable.collectAsState()
    val refreshAvailable by viewModel.refreshAvailable.collectAsState()

    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior(rememberTopAppBarState())
    val isFabVisible = remember { mutableStateOf(true) }
    val sharedPrefManager = AppModule.provideSharedPrefManager(context)
    val isDisclaimerVisible = remember { mutableStateOf(sharedPrefManager.hasSeenDisclaimers()) }
//    var loaded by remember { mutableStateOf(false) }

    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0) isFabVisible.value = false
                else if (available.y > 0) isFabVisible.value = true
                return Offset.Zero
            }
        }
    }

//    LaunchedEffect(Unit) {
//        delay(1000)
//        loaded = true
//    }

    LaunchedEffect(refreshAvailable) {
        if (refreshAvailable) {
            gridState.animateScrollToItem(0)
            viewModel.resetRefreshAvailable()
        }

    }

    AppScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        navController = navController,
        showBottomNav = true,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "OffnBuy",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }, scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background, // Set this to the same color
                ),
                navigationIcon = {
                    Image(
                        painter = painterResource(R.drawable.icon), contentDescription = null,
                        modifier = Modifier.padding(
                            start = 8.dp, end = 4.dp, top = 16.dp, bottom = 16.dp
                        ),
                    )
                },
//                actions = {
//                    IconButton(onClick = { isDisclaimerVisible.value = !isDisclaimerVisible.value }) {
//                        Icon(
//                            imageVector = Icons.Outlined.Info,
//                            contentDescription = "Info",
//                            tint = MaterialTheme.colorScheme.primary
//                        )
//                    }
//                }
            )
        },
        floatingActionButton = {
            if (newAvailable && !isInitialLoad) {
                ExtendedFloatingActionButton(
                    expanded = isFabVisible.value,
                    onClick = { viewModel.refreshDeals() },
                    icon = { Icon(Icons.Default.Refresh, "refresh") },
                    text = { Text("Refresh Deals") })
            }
        }) { paddingValues ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { viewModel.refreshDeals() },
            modifier = Modifier.padding(paddingValues)
        ) {
            // Screen content remains the same...
            if (isInitialLoad && deals.isEmpty()) {
                Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
            } else {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(2),
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(nestedScrollConnection),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp)
                ) {
                    item(span = { GridItemSpan(2) }) {
                        if (!isDisclaimerVisible.value) {
                            Disclaimer(onClick = {sharedPrefManager.setHasSeenDisclaimers(true)
                                isDisclaimerVisible.value = !isDisclaimerVisible.value
                            })
                        }
                    }

                    itemsIndexed(
                        deals, key = { _, d -> "${d.deal_id}_${d.posted_on}" }) { index, deal ->
                        DealCard(deal = deal, onClick = { goToStore(deal.redirectUrl, context) })
                        if (index >= deals.size - 12 && hasMoreItems && !isLoading) {
                            LaunchedEffect(index) { viewModel.loadMoreDeals() }
                        }
                    }
                    if (isLoading) {
                        item(span = { GridItemSpan(2) }) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp), Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                }
            }
        }
    }
}

fun goToStore(dealUrl: String?, context: Context) {
    val intent = Intent(Intent.ACTION_VIEW, dealUrl?.toUri())
    context.startActivity(intent)
}