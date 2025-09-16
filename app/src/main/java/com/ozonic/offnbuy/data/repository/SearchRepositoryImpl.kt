package com.ozonic.offnbuy.data.repository

import com.algolia.client.api.SearchClient
import com.algolia.client.model.search.SearchForHits
import com.algolia.client.model.search.SearchMethodParams
import com.algolia.client.model.search.SearchResponse
import com.google.firebase.Firebase
import com.google.firebase.remoteconfig.remoteConfig
import com.ozonic.offnbuy.data.local.dao.RecentSearchDao
import com.ozonic.offnbuy.data.local.model.RecentSearchEntity
import com.ozonic.offnbuy.domain.model.Deal
import com.ozonic.offnbuy.domain.repository.SearchRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Implementation of the [SearchRepository] interface.
 * Handles searching for deals using the Algolia API.
 */
class SearchRepositoryImpl(private val recentSearchDao: RecentSearchDao) : SearchRepository {
    private val remoteConfig = Firebase.remoteConfig

    // Lazily initialize the client with values from Remote Config
    private val client by lazy {
        SearchClient(
            appId = remoteConfig.getString("algolia_app_id"),
            apiKey = remoteConfig.getString("algolia_api_key")
        )
    }
    private val mainIndexName by lazy { remoteConfig.getString("algolia_index_name") }
    private val suggestionsIndexName by lazy { "${mainIndexName}_query_suggestions" }
    private val ioDispatcher = Dispatchers.IO

    override suspend fun addRecentSearch(query: String) {
        if (query.isNotBlank()) {
            recentSearchDao.insert(RecentSearchEntity(query = query))
        }
    }

    override fun getRecentSearches(): Flow<List<RecentSearchEntity>> {
        return recentSearchDao.getRecentSearches()
    }



    override suspend fun searchDeals(searchText: String, page: Int, sortOption: String?): Pair<List<Deal>, Boolean> {
        return withContext(Dispatchers.IO) {
            if (searchText.isBlank()) {
                return@withContext Pair(emptyList(), false)
            }
            try {
                // ✅ Choose the index based on the sort option
                val indexName = when (sortOption) {
                    "price_asc" -> "${mainIndexName}_price_asc"
                    "price_desc" -> "${mainIndexName}_price_desc"
                    "discount_desc" -> "${mainIndexName}_discount_desc"
                    "posted_on_asc" -> "${mainIndexName}_posted_on_asc"
                    "posted_on_desc" -> "${mainIndexName}_posted_on_desc"
                    else -> mainIndexName // Default to the main index (sort by relevance/time)
                }

                val result = client.search(
                    searchMethodParams = SearchMethodParams(
                        requests = listOf(
                            SearchForHits(
                                indexName = indexName, // Use the selected index
                                query = searchText,
                                page = page
                            )
                        )
                    )
                ).results.first()
                val dealItems: List<Deal> = mapHitsToDealItems(result as SearchResponse)
                val hasMore = ((result.page ?: 0) + 1) < (result.nbPages ?: 0)
                Pair(dealItems, hasMore)
            } catch (e: Exception) {
                e.printStackTrace()
                Pair(emptyList(), false)
            }
        }
    }

    override suspend fun getSearchSuggestions(query: String): List<String> {
        return withContext(ioDispatcher) {
            if (query.isBlank()) {
                return@withContext emptyList()
            }
            try {
                val result = client.search(
                    searchMethodParams = SearchMethodParams(
                        requests = listOf(
                            SearchForHits(
                                indexName = suggestionsIndexName, // Search the suggestions index
                                query = query,
                                hitsPerPage = 5 // Limit to 5 suggestions
                            )
                        )
                    )
                ).results.first()

                // Extract the 'query' text from each suggestion hit
                (result as SearchResponse).hits.mapNotNull {
                    it.additionalProperties?.get("query")?.jsonPrimitive?.contentOrNull
                }
            } catch (e: Exception) {
                e.printStackTrace()
                emptyList()
            }
        }
    }

    private fun mapHitsToDealItems(response: SearchResponse): List<Deal> {
        return response.hits.mapNotNull { hit ->
            val props = hit.additionalProperties
            try {
                Deal(
                    deal_id = props?.get("deal_id")?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null,
                    discount = props["discount"]?.jsonPrimitive?.contentOrNull ?: "",
                    image = props["image"]?.jsonPrimitive?.contentOrNull ?: "",
                    originalPrice = props["originalPrice"]?.jsonPrimitive?.contentOrNull ?: "",
                    posted_on = props["posted_on"]?.jsonPrimitive?.contentOrNull ?: "",
                    price = props["price"]?.jsonPrimitive?.contentOrNull ?: "",
                    redirectUrl = props["redirectUrl"]?.jsonPrimitive?.contentOrNull ?: "",
                    store = props["store"]?.jsonPrimitive?.contentOrNull ?: "",
                    title = props["title"]?.jsonPrimitive?.contentOrNull ?: "",
                    url = props["url"]?.jsonPrimitive?.contentOrNull ?: ""
                )
            } catch (e: Exception) {
                null
            }
        }
    }
}