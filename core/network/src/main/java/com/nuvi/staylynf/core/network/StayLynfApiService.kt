package com.nuvi.staylynf.core.network

import com.nuvi.staylynf.core.network.dto.AuthMeResponseDto
import com.nuvi.staylynf.core.network.dto.ComplaintsResponseDto
import com.nuvi.staylynf.core.network.dto.CreatePropertyRequestDto
import com.nuvi.staylynf.core.network.dto.FloorsResponseDto
import com.nuvi.staylynf.core.network.dto.HealthResponseDto
import com.nuvi.staylynf.core.network.dto.InvoicesResponseDto
import com.nuvi.staylynf.core.network.dto.JoinByInviteRequestDto
import com.nuvi.staylynf.core.network.dto.JoinByInviteResponseDto
import com.nuvi.staylynf.core.network.dto.MediaUploadResponseDto
import com.nuvi.staylynf.core.network.dto.MyStayResponseDto
import com.nuvi.staylynf.core.network.dto.NoticesResponseDto
import com.nuvi.staylynf.core.network.dto.PropertiesResponseDto
import com.nuvi.staylynf.core.network.dto.PropertyDto
import com.nuvi.staylynf.core.network.dto.RegisterFcmTokenRequestDto
import com.nuvi.staylynf.core.network.dto.RoomsResponseDto
import com.nuvi.staylynf.core.network.dto.TenanciesResponseDto
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Url

interface StayLynfApiService {

    @GET("api/v1/health")
    suspend fun health(): HealthResponseDto

    @GET("api/v1/auth/me")
    suspend fun getMe(): AuthMeResponseDto

    @POST("api/v1/auth/fcm-token")
    suspend fun registerFcmToken(@Body body: RegisterFcmTokenRequestDto): Response<ResponseBody>

    @GET("api/v1/properties")
    suspend fun getProperties(): PropertiesResponseDto

    @POST("api/v1/properties")
    suspend fun createProperty(@Body body: CreatePropertyRequestDto): PropertyDto

    @GET("api/v1/properties/{propertyId}/floors")
    suspend fun getFloors(@Path("propertyId") propertyId: String): FloorsResponseDto

    @GET("api/v1/properties/{propertyId}/rooms")
    suspend fun getRooms(
        @Path("propertyId") propertyId: String,
        @Query("floorId") floorId: String? = null,
    ): RoomsResponseDto

    @GET("api/v1/properties/{propertyId}/invoices")
    suspend fun getPropertyInvoices(
        @Path("propertyId") propertyId: String,
        @Query("billingMonth") billingMonth: String? = null,
    ): InvoicesResponseDto

    @GET("api/v1/properties/{propertyId}/tenancies")
    suspend fun getTenancies(@Path("propertyId") propertyId: String): TenanciesResponseDto

    @GET("api/v1/properties/{propertyId}/complaints")
    suspend fun getComplaints(@Path("propertyId") propertyId: String): ComplaintsResponseDto

    @GET("api/v1/properties/{propertyId}/notices")
    suspend fun getNotices(@Path("propertyId") propertyId: String): NoticesResponseDto

    @POST("api/v1/tenancies/join")
    suspend fun joinByInviteCode(@Body body: JoinByInviteRequestDto): JoinByInviteResponseDto

    @GET("api/v1/tenancies/my-stay")
    suspend fun getMyStay(): MyStayResponseDto

    @GET("api/v1/tenancies/my-invoices")
    suspend fun getMyInvoices(): InvoicesResponseDto

    @GET("api/v1/tenancies/my-complaints")
    suspend fun getMyComplaints(): ComplaintsResponseDto

    @POST("api/v1/media/{propertyId}/{category}")
    suspend fun uploadMedia(
        @Path("propertyId") propertyId: String,
        @Path("category") category: String,
        @Body imageBytes: RequestBody,
    ): MediaUploadResponseDto

    /**
     * Generic idempotent outbox replay endpoints drained by WorkManager OutboxSyncWorker.
     */
    @POST
    suspend fun replayPostMutation(
        @Url relativeEndpoint: String,
        @Header(StayLynfApiConfig.IDEMPOTENCY_HEADER) clientMutationId: String,
        @Body rawJsonBody: RequestBody,
    ): Response<ResponseBody>

    @PATCH
    suspend fun replayPatchMutation(
        @Url relativeEndpoint: String,
        @Header(StayLynfApiConfig.IDEMPOTENCY_HEADER) clientMutationId: String,
        @Body rawJsonBody: RequestBody,
    ): Response<ResponseBody>
}
