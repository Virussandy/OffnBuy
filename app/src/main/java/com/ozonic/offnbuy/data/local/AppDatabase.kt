package com.ozonic.offnbuy.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.ozonic.offnbuy.data.local.dao.DealDao
import com.ozonic.offnbuy.data.local.dao.NotifiedDealDao
import com.ozonic.offnbuy.data.local.dao.RecentSearchDao
import com.ozonic.offnbuy.data.local.dao.SupportedStoreDao
import com.ozonic.offnbuy.data.local.dao.UserProfileDao
import com.ozonic.offnbuy.data.local.model.DealEntity
import com.ozonic.offnbuy.data.local.model.NotifiedDealEntity
import com.ozonic.offnbuy.data.local.model.RecentSearchEntity
import com.ozonic.offnbuy.data.local.model.SupportedStoreEntity
import com.ozonic.offnbuy.data.local.model.UserProfileEntity
import java.util.Date

/**
 * The Room database for the application.
 */
@Database(
    entities = [
        DealEntity::class,
        SupportedStoreEntity::class,
        UserProfileEntity::class,
        NotifiedDealEntity::class,
        RecentSearchEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun dealDao(): DealDao
    abstract fun supportedStoreDao(): SupportedStoreDao
    abstract fun userProfileDao(): UserProfileDao
    abstract fun notifiedDealDao(): NotifiedDealDao
    abstract fun recentSearchDao(): RecentSearchDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

//        val MIGRATION_1_2 = object : Migration(1, 2) {
//            override fun migrate(database: SupportSQLiteDatabase) {
//                // If you were adding a new column, you would write SQL here. For example:
//                // database.execSQL("ALTER TABLE deals ADD COLUMN new_column_name TEXT")
//                // For now, since we are just setting up the process, it's empty.
//                database.execSQL("CREATE TABLE `generated_links` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `url` TEXT NOT NULL)")
//            }
//        }
        /**
         * Gets the singleton instance of the [AppDatabase].
         *
         * @param context The application context.
         * @return The singleton instance of the [AppDatabase].
         */
        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "offnbuy_database"
                )
                    .addMigrations()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

/**
 * Type converters for the Room database.
 */
class Converters {
    /**
     * Converts a timestamp to a [Date] object.
     *
     * @param value The timestamp.
     * @return The [Date] object.
     */
    @TypeConverter
    fun fromTimestamp(value: Long?): Date? {
        return value?.let { Date(it) }
    }

    /**
     * Converts a [Date] object to a timestamp.
     *
     * @param date The [Date] object.
     * @return The timestamp.
     */
    @TypeConverter
    fun dateToTimestamp(date: Date?): Long? {
        return date?.time
    }
}