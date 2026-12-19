package com.listok.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface PlantDao {
    @Query("SELECT * FROM plants WHERE archived = 0 AND sold = 0 ORDER BY createdAt ASC")
    fun observePlants(): Flow<List<PlantEntity>>

    @Query("SELECT * FROM plants WHERE archived = 0 AND sold = 0 ORDER BY createdAt ASC")
    suspend fun allActive(): List<PlantEntity>

    @Query("SELECT * FROM plants WHERE archived = 1 AND sold = 0 ORDER BY createdAt ASC")
    fun observeArchived(): Flow<List<PlantEntity>>

    @Query("SELECT * FROM plants WHERE sold = 1 ORDER BY createdAt ASC")
    fun observeSold(): Flow<List<PlantEntity>>

    @Query("SELECT * FROM plants ORDER BY createdAt ASC")
    suspend fun all(): List<PlantEntity>

    @Query("DELETE FROM plants")
    suspend fun deleteAll()

    @Query("SELECT * FROM plants WHERE id = :id LIMIT 1")
    suspend fun byId(id: String): PlantEntity?

    @Query("SELECT COUNT(*) FROM plants")
    suspend fun count(): Int

    @Upsert
    suspend fun upsert(plant: PlantEntity)

    @Query("DELETE FROM plants WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface EventDao {
    @Insert
    suspend fun insert(event: WateringEventEntity): Long

    @Query("DELETE FROM events WHERE id = :id")
    suspend fun delete(id: Long)

    @Query(
        """
        SELECT e.id, e.plantId, e.type, e.timestamp, e.note,
               p.name AS plantName, p.photoPath AS photoPath
        FROM events e
        LEFT JOIN plants p ON p.id = e.plantId
        ORDER BY e.timestamp DESC
        LIMIT 300
        """,
    )
    fun observeRecent(): Flow<List<EventWithPlant>>

    @Query(
        """
        SELECT e.id, e.plantId, e.type, e.timestamp, e.note,
               p.name AS plantName, p.photoPath AS photoPath
        FROM events e
        LEFT JOIN plants p ON p.id = e.plantId
        WHERE e.plantId = :plantId
        ORDER BY e.timestamp DESC
        """,
    )
    fun observeForPlant(plantId: String): Flow<List<EventWithPlant>>

    @Query(
        """
        SELECT * FROM events
        WHERE plantId = :plantId AND type = 'watered'
        ORDER BY timestamp DESC, id DESC
        LIMIT 1
        """,
    )
    suspend fun latestWatered(plantId: String): WateringEventEntity?

    @Query(
        """
        SELECT * FROM events
        WHERE plantId = :plantId
        ORDER BY timestamp DESC, id DESC
        LIMIT 1
        """,
    )
    suspend fun latestForPlant(plantId: String): WateringEventEntity?

    @Query("SELECT * FROM events ORDER BY timestamp ASC, id ASC")
    suspend fun all(): List<WateringEventEntity>

    @Query("DELETE FROM events")
    suspend fun deleteAll()
}
