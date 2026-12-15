package ua.helpradar.app.data.network.api

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

data class CreateComplaintRequest(
    val targetType: String,
    val targetId: Int,
    val reason: String,
    val comment: String? = null
)

interface ComplaintApiService {
    @POST("api/complaints")
    suspend fun createComplaint(
        @Body request: CreateComplaintRequest
    ): Response<Unit>
}