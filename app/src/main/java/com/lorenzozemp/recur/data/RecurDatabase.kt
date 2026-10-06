package com.lorenzozemp.recur.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface SubscriptionDao {
    /** Emits again whenever the table changes, so the UI never has to ask for a refresh. */
    @Query("SELECT * FROM subscriptions")
    fun observeAll(): Flow<List<SubscriptionEntity>>

    @Query("SELECT * FROM subscriptions")
    suspend fun getAll(): List<SubscriptionEntity>

    @Upsert
    suspend fun upsert(subscription: SubscriptionEntity)

    @Query("DELETE FROM subscriptions WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(entities = [SubscriptionEntity::class], version = 1)
abstract class RecurDatabase : RoomDatabase() {
    abstract fun subscriptions(): SubscriptionDao

    companion object {
        fun create(context: Context): RecurDatabase =
            Room.databaseBuilder(context, RecurDatabase::class.java, "recur.db").build()

        /** An empty database that disappears with the process, for tests. */
        fun inMemory(context: Context): RecurDatabase =
            Room.inMemoryDatabaseBuilder(context, RecurDatabase::class.java).build()
    }
}
