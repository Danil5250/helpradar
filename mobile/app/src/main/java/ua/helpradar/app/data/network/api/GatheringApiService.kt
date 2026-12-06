package ua.helpradar.app.data.network.api

import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import ua.helpradar.app.data.network.dto.*

interface GatheringApiService {
    @GET("api/gatherings")
    suspend fun getGatherings(
        @Query("page") page: Int = 1,
        @Query("sort") sort: String = "newest"
    ): Response<GatheringListResponse>

    @GET("api/gatherings/mine")
    suspend fun getMine(): Response<GatheringMineResponse>

    @GET("api/gatherings/{id}")
    suspend fun getGathering(@Path("id") id: Int): Response<GatheringResponse>

    @POST("api/payments/create")
    suspend fun createPayment(@Body request: CreatePaymentRequest): Response<CreatePaymentResponse>

    @GET("api/payments/{invoiceId}/status")
    suspend fun getPaymentStatus(@Path("invoiceId") invoiceId: String): Response<PaymentStatusResponse>

    @POST("api/gatherings")
    suspend fun create(@Body request: CreateGatheringRequest): Response<GatheringActionResponse>

    @PATCH("api/gatherings/{id}")
    suspend fun update(
        @Path("id") id: Int,
        @Body request: UpdateGatheringRequest
    ): Response<GatheringActionResponse>

    @POST("api/gatherings/{id}/close")
    suspend fun close(@Path("id") id: Int): Response<GatheringActionResponse>

    @PUT("api/gatherings/{id}/report")
    suspend fun saveReport(
        @Path("id") id: Int,
        @Body request: GatheringReportRequest
    ): Response<GatheringActionResponse>

    @DELETE("api/gatherings/{id}")
    suspend fun delete(@Path("id") id: Int): Response<Unit>

    @Multipart
    @POST("api/gatherings/{id}/photos")
    suspend fun addPhoto(
        @Path("id") id: Int,
        @Part photo: MultipartBody.Part
    ): Response<PhotoUploadResponse>

    @Multipart
    @POST("api/gatherings/{id}/report/photos")
    suspend fun addReportPhoto(
        @Path("id") id: Int,
        @Part photo: MultipartBody.Part
    ): Response<PhotoUploadResponse>

    @DELETE("api/gatherings/{id}/photos/{photoId}")
    suspend fun removePhoto(
        @Path("id") id: Int,
        @Path("photoId") photoId: Int
    ): Response<Unit>

    @GET("api/categories")
    suspend fun getCategories(): Response<CategoriesResponseDto>
}
