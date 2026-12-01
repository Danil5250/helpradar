package ua.helpradar.app.data.network.api

import retrofit2.Response
import retrofit2.http.*
import ua.helpradar.app.data.network.dto.*

interface ChatApiService {

    @POST("api/chat/session")
    suspend fun getChatSession(): Response<ChatSessionResponse>

    @POST("api/chat/channels")
    suspend fun openChannel(
        @Body request: OpenChatRequest
    ): Response<OpenChatResponse>

    @GET("api/chat/channels")
    suspend fun getChannels(
        @Query("search") search: String? = null,
        @Query("unread") unread: String? = null,
        @Query("page") page: Int? = null
    ): Response<ChatListResponse>

    @GET("api/chat/channels/{id}")
    suspend fun getChannelContext(
        @Path("id") channelId: String
    ): Response<ChatContextResponse>

    @POST("api/chat/channels/{id}/block")
    suspend fun blockParticipant(
        @Path("id") channelId: String
    ): Response<ChatBlockResponse>

    @DELETE("api/chat/channels/{id}/block")
    suspend fun unblockParticipant(
        @Path("id") channelId: String
    ): Response<ChatBlockResponse>
}