package com.nuvi.staylynf.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.nuvi.staylynf.core.database.entity.BedEntity
import com.nuvi.staylynf.core.database.entity.FloorEntity
import com.nuvi.staylynf.core.database.entity.PropertyEntity
import com.nuvi.staylynf.core.database.entity.RoomEntity
import com.nuvi.staylynf.core.database.entity.RoomTypeEntity
import com.nuvi.staylynf.core.database.entity.TenancyEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PropertyDao {

    @Query("SELECT * FROM properties ORDER BY name ASC")
    fun observeProperties(): Flow<List<PropertyEntity>>

    @Upsert
    suspend fun upsertProperties(items: List<PropertyEntity>)

    @Upsert
    suspend fun upsertProperty(item: PropertyEntity)

    @Query("SELECT * FROM floors WHERE property_id = :propertyId AND is_archived = 0 ORDER BY sort_order ASC, name ASC")
    fun observeFloors(propertyId: String): Flow<List<FloorEntity>>

    @Upsert
    suspend fun upsertFloors(items: List<FloorEntity>)

    @Query("SELECT * FROM room_types WHERE property_id = :propertyId ORDER BY name ASC")
    fun observeRoomTypes(propertyId: String): Flow<List<RoomTypeEntity>>

    @Upsert
    suspend fun upsertRoomTypes(items: List<RoomTypeEntity>)

    @Query("SELECT * FROM rooms WHERE property_id = :propertyId ORDER BY room_number ASC")
    fun observeRooms(propertyId: String): Flow<List<RoomEntity>>

    @Upsert
    suspend fun upsertRooms(items: List<RoomEntity>)

    @Query("SELECT * FROM beds WHERE room_id IN (:roomIds) ORDER BY bed_label ASC")
    fun observeBedsForRooms(roomIds: List<String>): Flow<List<BedEntity>>

    @Query(
        """
        SELECT beds.* FROM beds
        INNER JOIN rooms ON beds.room_id = rooms.id
        WHERE rooms.property_id = :propertyId
        ORDER BY beds.bed_label ASC
        """,
    )
    fun observeBedsForProperty(propertyId: String): Flow<List<BedEntity>>

    @Upsert
    suspend fun upsertBeds(items: List<BedEntity>)

    @Query("SELECT * FROM tenancies WHERE property_id = :propertyId ORDER BY move_in_date DESC")
    fun observeTenancies(propertyId: String): Flow<List<TenancyEntity>>

    @Query("SELECT * FROM tenancies WHERE status IN ('ACTIVE', 'ON_NOTICE') LIMIT 1")
    fun observeActiveResidentStay(): Flow<TenancyEntity?>

    @Upsert
    suspend fun upsertTenancies(items: List<TenancyEntity>)
}
