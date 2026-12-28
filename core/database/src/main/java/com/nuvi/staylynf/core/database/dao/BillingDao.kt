package com.nuvi.staylynf.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.nuvi.staylynf.core.database.entity.ComplaintEntity
import com.nuvi.staylynf.core.database.entity.InvoiceEntity
import com.nuvi.staylynf.core.database.entity.InvoiceItemEntity
import com.nuvi.staylynf.core.database.entity.MeterReadingEntity
import com.nuvi.staylynf.core.database.entity.NoticeEntity
import com.nuvi.staylynf.core.database.entity.PaymentEntity
import com.nuvi.staylynf.core.database.entity.SyncOutboxEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BillingDao {

    @Query("SELECT * FROM invoices WHERE property_id = :propertyId AND billing_month = :billingMonth ORDER BY room_number ASC")
    fun observeInvoicesForMonth(propertyId: String, billingMonth: String): Flow<List<InvoiceEntity>>

    @Query("SELECT * FROM invoices WHERE tenancy_id = :tenancyId ORDER BY billing_month DESC")
    fun observeInvoicesForTenancy(tenancyId: String): Flow<List<InvoiceEntity>>

    @Query("SELECT * FROM invoice_items WHERE invoice_id = :invoiceId")
    fun observeInvoiceItems(invoiceId: String): Flow<List<InvoiceItemEntity>>

    @Query(
        """
        SELECT invoice_items.* FROM invoice_items
        INNER JOIN invoices ON invoice_items.invoice_id = invoices.id
        WHERE invoices.property_id = :propertyId
        """,
    )
    fun observeInvoiceItemsForProperty(propertyId: String): Flow<List<InvoiceItemEntity>>

    @Query("SELECT * FROM payments WHERE invoice_id = :invoiceId ORDER BY paid_at_epoch_ms DESC")
    fun observePaymentsForInvoice(invoiceId: String): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE property_id = :propertyId ORDER BY paid_at_epoch_ms DESC")
    fun observePaymentsForProperty(propertyId: String): Flow<List<PaymentEntity>>

    @Query("UPDATE payments SET verification_status = :status WHERE id = :paymentId")
    suspend fun updatePaymentVerificationStatus(paymentId: String, status: String)

    @Query("UPDATE invoices SET paid_amount = :paidAmount, status = :status, sync_state = :syncState WHERE id = :invoiceId")
    suspend fun updateInvoiceStatusAndPaid(
        invoiceId: String,
        paidAmount: Double,
        status: String,
        syncState: String,
    )

    @Query("UPDATE complaints SET status = :status, updated_at_epoch_ms = :updatedAt, sync_state = :syncState WHERE id = :complaintId")
    suspend fun updateComplaintStatus(
        complaintId: String,
        status: String,
        updatedAt: Long,
        syncState: String,
    )

    @Upsert
    suspend fun upsertInvoices(items: List<InvoiceEntity>)

    @Upsert
    suspend fun upsertInvoiceItems(items: List<InvoiceItemEntity>)

    @Query("DELETE FROM invoice_items WHERE invoice_id IN (:invoiceIds)")
    suspend fun deleteInvoiceItemsForInvoices(invoiceIds: List<String>)

    @Upsert
    suspend fun upsertPayments(items: List<PaymentEntity>)

    @Upsert
    suspend fun upsertPayment(item: PaymentEntity)

    @Query("UPDATE invoices SET paid_amount = paid_amount + :deltaAmount, status = :newStatus, sync_state = :syncState WHERE id = :invoiceId")
    suspend fun applyOptimisticPaymentToInvoice(
        invoiceId: String,
        deltaAmount: Double,
        newStatus: String,
        syncState: String,
    )

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOutboxItem(item: SyncOutboxEntity): Long

    /**
     * Atomic offline-first transaction: records an optimistic payment, updates the local invoice
     * balance immediately (<16ms UI update), and enqueues the idempotent sync_outbox entry.
     */
    @Transaction
    suspend fun recordOfflinePaymentTransaction(
        payment: PaymentEntity,
        updatedInvoiceStatus: String,
        outboxEntry: SyncOutboxEntity,
    ) {
        upsertPayment(payment)
        applyOptimisticPaymentToInvoice(
            invoiceId = payment.invoiceId,
            deltaAmount = payment.amount,
            newStatus = updatedInvoiceStatus,
            syncState = payment.syncState,
        )
        insertOutboxItem(outboxEntry)
    }

    @Query("SELECT * FROM meter_readings WHERE property_id = :propertyId AND billing_month = :billingMonth")
    fun observeMeterReadings(propertyId: String, billingMonth: String): Flow<List<MeterReadingEntity>>

    @Upsert
    suspend fun upsertMeterReadings(items: List<MeterReadingEntity>)

    @Query("SELECT * FROM complaints WHERE property_id = :propertyId ORDER BY created_at_epoch_ms DESC")
    fun observeComplaints(propertyId: String): Flow<List<ComplaintEntity>>

    @Upsert
    suspend fun upsertComplaints(items: List<ComplaintEntity>)

    @Query("SELECT * FROM notices WHERE property_id = :propertyId ORDER BY created_at_epoch_ms DESC")
    fun observeNotices(propertyId: String): Flow<List<NoticeEntity>>

    @Upsert
    suspend fun upsertNotices(items: List<NoticeEntity>)
}
