package com.ozonic.offnbuy.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ozonic.offnbuy.data.local.model.DealEntity
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for the deals table.
 */
@Dao
interface DealDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(deals: List<DealEntity>)

    @Query("SELECT * FROM deals ORDER BY posted_on DESC LIMIT 5000")
    fun getDealsSteam(): Flow<List<DealEntity>>

    @Query("DELETE FROM deals WHERE deal_id IN (SELECT deal_id FROM deals ORDER BY posted_on ASC LIMIT -1 OFFSET 5000)")
    suspend fun deleteOldestIfExceedsLimit()

    @Query("SELECT * FROM deals ORDER BY posted_on DESC LIMIT 1")
    suspend fun getLatestDeal(): DealEntity?

    @Query("DELETE FROM deals")
    suspend fun clearAll()
}