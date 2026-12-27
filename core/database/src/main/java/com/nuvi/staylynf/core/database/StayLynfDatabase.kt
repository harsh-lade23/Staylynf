package com.nuvi.staylynf.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.nuvi.staylynf.core.database.dao.BillingDao
import com.nuvi.staylynf.core.database.dao.PropertyDao
import com.nuvi.staylynf.core.database.dao.SyncOutboxDao
import com.nuvi.staylynf.core.database.entity.BedEntity
import com.nuvi.staylynf.core.database.entity.ComplaintEntity
import com.nuvi.staylynf.core.database.entity.FloorEntity
import com.nuvi.staylynf.core.database.entity.InvoiceEntity
import com.nuvi.staylynf.core.database.entity.InvoiceItemEntity
import com.nuvi.staylynf.core.database.entity.MeterReadingEntity
import com.nuvi.staylynf.core.database.entity.NoticeEntity
import com.nuvi.staylynf.core.database.entity.PaymentEntity
import com.nuvi.staylynf.core.database.entity.PropertyEntity
import com.nuvi.staylynf.core.database.entity.RoomEntity
import com.nuvi.staylynf.core.database.entity.RoomTypeEntity
import com.nuvi.staylynf.core.database.entity.SyncOutboxEntity
import com.nuvi.staylynf.core.database.entity.TenancyEntity

@Database(
    entities = [
        PropertyEntity::class,
        FloorEntity::class,
        RoomTypeEntity::class,
        RoomEntity::class,
        BedEntity::class,
        TenancyEntity::class,
        InvoiceEntity::class,
        InvoiceItemEntity::class,
        PaymentEntity::class,
        MeterReadingEntity::class,
        ComplaintEntity::class,
        NoticeEntity::class,
        SyncOutboxEntity::class,
    ],
    version = StayLynfDatabaseSpec.SCHEMA_VERSION,
    exportSchema = true,
)
abstract class StayLynfDatabase : RoomDatabase() {
    abstract fun propertyDao(): PropertyDao
    abstract fun billingDao(): BillingDao
    abstract fun syncOutboxDao(): SyncOutboxDao

    companion object {
        fun build(context: Context): StayLynfDatabase = Room.databaseBuilder(
            context.applicationContext,
            StayLynfDatabase::class.java,
            StayLynfDatabaseSpec.DATABASE_NAME,
        ).build()
    }
}
