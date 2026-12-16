package com.gasperpintar.smokingtracker.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import com.gasperpintar.smokingtracker.database.entity.TriggerEntity

@Dao
interface TriggerDao : Base<TriggerEntity> {

    @Query(value = """
        SELECT * 
        FROM triggers 
        ORDER BY id ASC
    """)
    suspend fun all(): List<TriggerEntity>

    @Transaction
    suspend fun deleteAll() {
        delete()
        resetAutoIncrement()
    }

    @Query("DELETE FROM triggers")
    suspend fun delete()

    @Query("""
        DELETE FROM sqlite_sequence
        WHERE name = 'triggers'
    """)
    suspend fun resetAutoIncrement()
}