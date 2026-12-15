package ua.helpradar.app.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import io.getstream.chat.android.client.ChatClient
import io.getstream.chat.android.client.api.models.QueryChannelRequest
import io.getstream.chat.android.client.api.models.QueryChannelsRequest
import io.getstream.chat.android.client.events.ChatEvent
import io.getstream.chat.android.client.events.ConnectedEvent
import io.getstream.chat.android.client.events.MarkAllReadEvent
import io.getstream.chat.android.client.events.MessageReadEvent
import io.getstream.chat.android.client.events.NewMessageEvent
import io.getstream.chat.android.client.events.NotificationMarkReadEvent
import io.getstream.chat.android.client.events.NotificationMessageNewEvent
import io.getstream.chat.android.client.logger.ChatLogLevel
import io.getstream.chat.android.client.utils.observable.Disposable
import io.getstream.chat.android.models.Attachment
import io.getstream.chat.android.models.Channel
import io.getstream.chat.android.models.Filters
import io.getstream.chat.android.models.Message
import io.getstream.chat.android.models.User
import io.getstream.chat.android.offline.plugin.factory.StreamOfflinePluginFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import ua.helpradar.app.R
import ua.helpradar.app.data.local.SessionManager
import ua.helpradar.app.data.network.ApiClient
import ua.helpradar.app.data.network.Resource
import ua.helpradar.app.data.network.api.ChatApiService
import ua.helpradar.app.data.network.dto.*
import ua.helpradar.app.util.UiText
import java.io.File
import java.io.FileOutputStream
import ua.helpradar.app.data.network.api.CreateComplaintRequest

class ChatRepository(
    private val api: ChatApiService = ApiClient.chatService
) {
    companion object {
        private val connectMutex = Mutex()
        private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private var initializedApiKey: String? = null
        private var connectedUserId: String? = null
        private var tokenExpiresAtMs: Long = 0L
        private var globalEventSub: Disposable? = null

        const val CHANNEL_TYPE = "helpradar"

        private val _unreadCount = MutableStateFlow(0)
        val unreadCount: StateFlow<Int> = _unreadCount.asStateFlow()

        fun stripChannelPrefix(rawId: String): String =
            rawId.removePrefix("helpradar:").removePrefix("messaging:")

        fun disconnect() {
            try {
                globalEventSub?.dispose()
                globalEventSub = null
                if (ChatClient.isInitialized) {
                    ChatClient.instance().disconnect(flushPersistence = true).execute()
                }
            } catch (_: Exception) {
            }
            connectedUserId = null
            tokenExpiresAtMs = 0L
            _unreadCount.value = 0
        }

        private fun attachGlobalUnreadListener(client: ChatClient) {
            globalEventSub?.dispose()
            globalEventSub = client.subscribe { event: ChatEvent ->
                when (event) {
                    is ConnectedEvent -> {
                        _unreadCount.value = event.me.totalUnreadCount
                    }
                    is NotificationMessageNewEvent -> {
                        _unreadCount.value = event.totalUnreadCount
                    }
                    is NotificationMarkReadEvent -> {
                        _unreadCount.value = event.totalUnreadCount
                    }
                    is MarkAllReadEvent -> {
                        _unreadCount.value = 0
                    }
                    is NewMessageEvent, is MessageReadEvent -> {
                        refreshUnreadCountFromServer(client)
                    }
                    else -> {}
                }
            }
        }

        fun refreshUnreadCountFromServer(
            client: ChatClient? = if (ChatClient.isInitialized) ChatClient.instance() else null
        ) {
            val activeClient = client ?: return
            repoScope.launch {
                try {
                    val listResp = ApiClient.chatService.getChannels(unread = "true")
                    if (listResp.isSuccessful) {
                        val ids = listResp.body()?.ids.orEmpty().map { stripChannelPrefix(it) }
                        if (ids.isEmpty()) {
                            _unreadCount.value = 0
                            return@launch
                        }
                        val myId = activeClient.getCurrentUser()?.id
                        var total = 0
                        for (id in ids) {
                            val req = QueryChannelRequest().withState().withMessages(1)
                            val res = activeClient.channel(CHANNEL_TYPE, id).query(req).execute()
                            if (res.isSuccess) {
                                val ch = res.getOrThrow()
                                @Suppress("DEPRECATION")
                                val count = ch.read.firstOrNull { it.user.id == myId }?.unreadMessages
                                    ?: ch.unreadCount
                                total += if (count > 0) count else 1
                            }
                        }
                        _unreadCount.value = total
                    }
                } catch (_: Exception) {
                }
            }
        }
    }

    suspend fun ensureConnected(context: Context): Resource<ChatClient> =
        connectMutex.withLock {
            return try {
                val expectedStreamUserId = SessionManager.currentUserId?.let { "user-$it" }
                val now = System.currentTimeMillis()

                if (ChatClient.isInitialized) {
                    val existingClient = ChatClient.instance()
                    val currentStreamUser = existingClient.getCurrentUser()
                    if (currentStreamUser != null &&
                        expectedStreamUserId != null &&
                        currentStreamUser.id == expectedStreamUserId &&
                        connectedUserId == currentStreamUser.id &&
                        now < tokenExpiresAtMs - 60_000L
                    ) {
                        return Resource.Success(existingClient)
                    }
                }

                val resp = api.getChatSession()
                val session = resp.body()
                if (!resp.isSuccessful || session == null) {
                    return Resource.Error.fromUiText(
                        ProfileRepository.parseErrorUiText(
                            resp.errorBody()?.string(),
                            UiText.StringResource(R.string.error_chat_init)
                        ),
                        resp.code()
                    )
                }

                withContext(Dispatchers.IO) {
                    if (!ChatClient.isInitialized || initializedApiKey != session.apiKey) {
                        val offlinePluginFactory = StreamOfflinePluginFactory(
                            appContext = context.applicationContext
                        )
                        ChatClient.Builder(session.apiKey, context.applicationContext)
                            .withPlugins(offlinePluginFactory)
                            .logLevel(ChatLogLevel.NOTHING)
                            .build()
                        initializedApiKey = session.apiKey
                    }

                    val client = ChatClient.instance()
                    val alreadyConnectedId = client.getCurrentUser()?.id
                    if (alreadyConnectedId == session.userId && now < tokenExpiresAtMs - 60_000L) {
                        connectedUserId = session.userId
                        attachGlobalUnreadListener(client)
                        refreshUnreadCountFromServer(client)
                        return@withContext Resource.Success(client)
                    }

                    if (alreadyConnectedId != null) {
                        client.disconnect(flushPersistence = true).execute()
                    }

                    val streamUser = User(
                        id = session.userId,
                        name = SessionManager.currentUserName.ifBlank { context.getString(R.string.common_user) }
                    )
                    val connectResult = client.connectUser(streamUser, session.token).execute()
                    if (connectResult.isSuccess) {
                        connectedUserId = session.userId
                        tokenExpiresAtMs = System.currentTimeMillis() + 50 * 60_000L
                        _unreadCount.value = connectResult.getOrNull()?.user?.totalUnreadCount ?: 0
                        attachGlobalUnreadListener(client)
                        refreshUnreadCountFromServer(client)
                        Resource.Success(client)
                    } else {
                        val msg = connectResult.errorOrNull()?.message
                        if (!msg.isNullOrBlank()) Resource.Error(msg)
                        else Resource.Error.fromRes(R.string.error_chat_connect)
                    }
                }
            } catch (e: Exception) {
                Resource.Error.fromRes(R.string.error_chat_connect_detail, args = arrayOf(e.localizedMessage ?: ""))
            }
        }

    suspend fun openDialogue(
        announcementId: Int? = null,
        gatheringId: Int? = null,
        otherUserId: Int
    ): Resource<String> {
        return try {
            val resp = api.openChannel(
                OpenChatRequest(
                    announcementId = announcementId,
                    gatheringId = gatheringId,
                    userId = otherUserId
                )
            )
            val body = resp.body()
            if (resp.isSuccessful && body != null) {
                Resource.Success(stripChannelPrefix(body.channelId))
            } else {
                Resource.Error.fromUiText(
                    ProfileRepository.parseErrorUiText(
                        resp.errorBody()?.string(),
                        UiText.StringResource(R.string.error_chat_open)
                    ),
                    resp.code()
                )
            }
        } catch (_: Exception) {
            Resource.Error.fromRes(R.string.error_server_connection)
        }
    }

    suspend fun loadChannels(
        context: Context,
        query: String? = null,
        unreadOnly: Boolean = false
    ): Resource<List<Channel>> {
        val clientRes = ensureConnected(context)
        if (clientRes is Resource.Error) return clientRes
        val client = (clientRes as Resource.Success).data

        return try {
            val listResp = api.getChannels(
                search = query?.trim()?.takeIf { it.isNotEmpty() },
                unread = if (unreadOnly) "true" else null
            )
            val ids = listResp.body()?.ids.orEmpty().map { stripChannelPrefix(it) }
            if (!listResp.isSuccessful) {
                return Resource.Error.fromUiText(
                    ProfileRepository.parseErrorUiText(
                        listResp.errorBody()?.string(),
                        UiText.StringResource(R.string.error_chat_load_list)
                    ),
                    listResp.code()
                )
            }
            if (ids.isEmpty()) {
                if (unreadOnly) _unreadCount.value = 0
                return Resource.Success(emptyList())
            }

            withContext(Dispatchers.IO) {
                val myId = client.getCurrentUser()?.id
                var totalUnread = 0

                val batchFilter = Filters.and(
                    Filters.eq("type", CHANNEL_TYPE),
                    Filters.`in`("id", ids)
                )
                val batchReq = QueryChannelsRequest(
                    filter = batchFilter,
                    offset = 0,
                    limit = ids.size.coerceAtLeast(20),
                    messageLimit = 5
                ).withWatch().withState().withPresence()

                val batchResult = client.queryChannels(batchReq).execute()
                val channelsFromBatch = if (batchResult.isSuccess) {
                    val byId = batchResult.getOrThrow().associateBy { stripChannelPrefix(it.id) }
                    ids.mapNotNull { id -> byId[id] }
                } else {
                    emptyList()
                }

                val resolvedChannels = if (channelsFromBatch.isNotEmpty()) {
                    channelsFromBatch
                } else {
                    ids.mapNotNull { id ->
                        try {
                            val req = QueryChannelRequest()
                                .withWatch()
                                .withState()
                                .withPresence()
                                .withMembers(10, 0)
                                .withMessages(5)
                            val res = client.channel(CHANNEL_TYPE, id).query(req).execute()
                            if (res.isSuccess) res.getOrThrow() else null
                        } catch (_: Exception) {
                            null
                        }
                    }
                }

                val visible = resolvedChannels.filter { ch ->
                    ch.hidden != true || ch.lastMessageAt != null
                }

                for (ch in visible) {
                    @Suppress("DEPRECATION")
                    val count = ch.read.firstOrNull { it.user.id == myId }?.unreadMessages
                        ?: ch.unreadCount
                    totalUnread += count
                }
                if (query.isNullOrBlank()) {
                    _unreadCount.value = totalUnread
                }
                Resource.Success(visible)
            }
        } catch (_: Exception) {
            Resource.Error.fromRes(R.string.error_chat_load_dialogues)
        }
    }

    suspend fun hideChannelForMe(channelId: String): Resource<Unit> {
        if (!ChatClient.isInitialized) return Resource.Error.fromRes(R.string.error_chat_not_connected)
        val cleanChannelId = stripChannelPrefix(channelId)
        return withContext(Dispatchers.IO) {
            try {
                val channelClient = ChatClient.instance().channel(CHANNEL_TYPE, cleanChannelId)
                try {
                    channelClient.markRead().execute()
                } catch (_: Exception) {
                }
                val res = channelClient.hide(clearHistory = true).execute()
                if (res.isSuccess) {
                    refreshUnreadCountFromServer()
                    Resource.Success(Unit)
                } else {
                    val msg = res.errorOrNull()?.message
                    if (!msg.isNullOrBlank()) Resource.Error(msg)
                    else Resource.Error.fromRes(R.string.error_chat_delete)
                }
            } catch (e: Exception) {
                Resource.Error.fromRes(R.string.error_chat_delete_detail, args = arrayOf(e.localizedMessage ?: ""))
            }
        }
    }

    suspend fun getChannelContext(channelId: String): Resource<ChatContextResponse> {
        return try {
            val resp = api.getChannelContext(stripChannelPrefix(channelId))
            val body = resp.body()
            if (resp.isSuccessful && body != null) {
                Resource.Success(body)
            } else {
                Resource.Error.fromUiText(
                    ProfileRepository.parseErrorUiText(
                        resp.errorBody()?.string(),
                        UiText.StringResource(R.string.error_chat_load_context)
                    ),
                    resp.code()
                )
            }
        } catch (_: Exception) {
            Resource.Error.fromRes(R.string.error_server_connection)
        }
    }

    suspend fun setBlocked(channelId: String, blocked: Boolean): Resource<ChatBlockResponse> {
        return try {
            val cleanId = stripChannelPrefix(channelId)
            val resp = if (blocked) {
                api.blockParticipant(cleanId)
            } else {
                api.unblockParticipant(cleanId)
            }
            val body = resp.body()
            if (resp.isSuccessful && body != null) {
                Resource.Success(body)
            } else {
                Resource.Error.fromUiText(
                    ProfileRepository.parseErrorUiText(
                        resp.errorBody()?.string(),
                        UiText.StringResource(R.string.error_chat_block)
                    ),
                    resp.code()
                )
            }
        } catch (_: Exception) {
            Resource.Error.fromRes(R.string.error_server_connection)
        }
    }

    suspend fun loadChannelWithMessages(
        context: Context,
        channelId: String,
        messageLimit: Int = 50
    ): Resource<Channel> {
        val clientRes = ensureConnected(context)
        if (clientRes is Resource.Error) return clientRes
        val client = (clientRes as Resource.Success).data

        val cleanChannelId = stripChannelPrefix(channelId)

        return withContext(Dispatchers.IO) {
            try {
                val channelClient = client.channel(CHANNEL_TYPE, cleanChannelId)
                val queryReq = QueryChannelRequest()
                    .withWatch()
                    .withState()
                    .withMembers(10, 0)
                    .withMessages(messageLimit)
                val res = channelClient.query(queryReq).execute()
                if (res.isSuccess) {
                    channelClient.markRead().execute()
                    refreshUnreadCountFromServer(client)
                    Resource.Success(res.getOrThrow())
                } else {
                    val msg = res.errorOrNull()?.message
                    if (!msg.isNullOrBlank()) Resource.Error(msg)
                    else Resource.Error.fromRes(R.string.error_chat_load_messages)
                }
            } catch (e: Exception) {
                Resource.Error.fromRes(R.string.error_chat_open_detail, args = arrayOf(e.localizedMessage ?: ""))
            }
        }
    }

    suspend fun sendTextMessage(
        channelId: String,
        text: String,
        quotedMessageId: String? = null
    ): Resource<Message> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return Resource.Error.fromRes(R.string.error_chat_empty_message)
        if (!ChatClient.isInitialized) return Resource.Error.fromRes(R.string.error_chat_not_connected)

        val cleanChannelId = stripChannelPrefix(channelId)

        return withContext(Dispatchers.IO) {
            try {
                val channelClient = ChatClient.instance().channel(CHANNEL_TYPE, cleanChannelId)
                val msg = Message(
                    text = trimmed,
                    replyMessageId = quotedMessageId
                )
                val res = channelClient.sendMessage(msg).execute()
                if (res.isSuccess) {
                    Resource.Success(res.getOrThrow())
                } else {
                    val err = res.errorOrNull()?.message
                    if (!err.isNullOrBlank()) Resource.Error(err)
                    else Resource.Error.fromRes(R.string.error_chat_send)
                }
            } catch (_: Exception) {
                Resource.Error.fromRes(R.string.error_chat_send_exception)
            }
        }
    }

    suspend fun editTextMessage(
        messageId: String,
        newText: String
    ): Resource<Message> {
        val trimmed = newText.trim()
        if (trimmed.isEmpty()) return Resource.Error.fromRes(R.string.error_chat_empty_message)
        if (!ChatClient.isInitialized) return Resource.Error.fromRes(R.string.error_chat_not_connected)

        return withContext(Dispatchers.IO) {
            try {
                val res = ChatClient.instance().partialUpdateMessage(
                    messageId = messageId,
                    set = mutableMapOf("text" to trimmed)
                ).execute()
                if (res.isSuccess) {
                    Resource.Success(res.getOrThrow())
                } else {
                    val err = res.errorOrNull()?.message
                    if (!err.isNullOrBlank()) Resource.Error(err)
                    else Resource.Error.fromRes(R.string.error_chat_send)
                }
            } catch (_: Exception) {
                Resource.Error.fromRes(R.string.error_chat_send_exception)
            }
        }
    }

    suspend fun deleteMessage(messageId: String): Resource<Message> {
        if (!ChatClient.isInitialized) return Resource.Error.fromRes(R.string.error_chat_not_connected)
        return withContext(Dispatchers.IO) {
            try {
                val res = ChatClient.instance().deleteMessage(messageId).execute()
                if (res.isSuccess) {
                    Resource.Success(res.getOrThrow())
                } else {
                    val err = res.errorOrNull()?.message
                    if (!err.isNullOrBlank()) Resource.Error(err)
                    else Resource.Error.fromRes(R.string.chat_action_failed)
                }
            } catch (_: Exception) {
                Resource.Error.fromRes(R.string.chat_action_failed)
            }
        }
    }

    suspend fun toggleReaction(
        channelId: String,
        messageId: String,
        reactionType: String,
        alreadyMine: Boolean
    ): Resource<Unit> {
        if (!ChatClient.isInitialized) return Resource.Error.fromRes(R.string.error_chat_not_connected)
        val cleanChannelId = stripChannelPrefix(channelId)
        return withContext(Dispatchers.IO) {
            try {
                val channelClient = ChatClient.instance().channel(CHANNEL_TYPE, cleanChannelId)
                val res = if (alreadyMine) {
                    channelClient.deleteReaction(messageId, reactionType).execute()
                } else {
                    channelClient.sendReaction(
                        io.getstream.chat.android.models.Reaction(
                            messageId = messageId,
                            type = reactionType
                        ),
                        enforceUnique = false
                    ).execute()
                }
                if (res.isSuccess) Resource.Success(Unit)
                else Resource.Error.fromRes(R.string.chat_action_failed)
            } catch (_: Exception) {
                Resource.Error.fromRes(R.string.chat_action_failed)
            }
        }
    }

    suspend fun checkCallHasActiveParticipants(
        context: Context,
        callId: String
    ): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val sessionRes = fetchChatSession()
                if (sessionRes !is Resource.Success) return@withContext false
                val session = sessionRes.data

                val videoClient = if (io.getstream.video.android.core.StreamVideo.isInstalled) {
                    io.getstream.video.android.core.StreamVideo.instance()
                } else {
                    io.getstream.video.android.core.StreamVideoBuilder(
                        context = context.applicationContext,
                        apiKey = session.apiKey,
                        user = io.getstream.video.android.model.User(
                            id = session.userId,
                            name = SessionManager.currentUserName.ifBlank { "User" }
                        ),
                        token = session.token
                    ).build()
                }

                val roomCall = videoClient.call(type = "default", id = callId)
                val info = roomCall.get().getOrNull() ?: return@withContext false
                val callData = info.call
                val ended = callData.endedAt != null
                val activeCount = callData.session?.participants?.size ?: 0
                !ended && activeCount > 0
            } catch (_: Exception) {
                false
            }
        }
    }

    suspend fun sendAttachmentMessage(
        context: Context,
        channelId: String,
        uri: Uri,
        caption: String = ""
    ): Resource<Message> {
        if (!ChatClient.isInitialized) return Resource.Error.fromRes(R.string.error_chat_not_connected)

        val cleanChannelId = stripChannelPrefix(channelId)

        return withContext(Dispatchers.IO) {
            try {
                val contentResolver = context.contentResolver
                val mimeType = contentResolver.getType(uri) ?: "application/octet-stream"
                val isImage = mimeType.startsWith("image/")

                var fileName = "attachment_${System.currentTimeMillis()}"
                var fileSize = 0L
                contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (cursor.moveToFirst()) {
                        if (nameIdx >= 0) fileName = cursor.getString(nameIdx) ?: fileName
                        if (sizeIdx >= 0) fileSize = cursor.getLong(sizeIdx)
                    }
                }

                if (fileSize > 10 * 1024 * 1024L) {
                    return@withContext Resource.Error.fromRes(R.string.error_chat_file_too_large)
                }

                val tempFile = File(context.cacheDir, fileName)
                contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(tempFile).use { output ->
                        input.copyTo(output)
                    }
                } ?: return@withContext Resource.Error.fromRes(R.string.error_chat_read_file)

                if (tempFile.length() > 10 * 1024 * 1024L) {
                    tempFile.delete()
                    return@withContext Resource.Error.fromRes(R.string.error_chat_file_too_large)
                }

                val channelClient = ChatClient.instance().channel(CHANNEL_TYPE, cleanChannelId)
                val uploadResult = if (isImage) {
                    channelClient.sendImage(tempFile).execute()
                } else {
                    channelClient.sendFile(tempFile).execute()
                }

                tempFile.delete()

                if (!uploadResult.isSuccess) {
                    val err = uploadResult.errorOrNull()?.message
                    return@withContext if (!err.isNullOrBlank()) Resource.Error(err)
                    else Resource.Error.fromRes(R.string.error_chat_upload_file)
                }

                val uploadedUrl = uploadResult.getOrThrow().file
                val attachment = Attachment(
                    type = if (isImage) "image" else "file",
                    name = fileName,
                    title = fileName,
                    mimeType = mimeType,
                    fileSize = fileSize.toInt(),
                    imageUrl = if (isImage) uploadedUrl else null,
                    assetUrl = uploadedUrl
                )

                val message = Message(
                    text = caption.trim(),
                    attachments = mutableListOf(attachment)
                )
                val sendRes = channelClient.sendMessage(message).execute()
                if (sendRes.isSuccess) {
                    Resource.Success(sendRes.getOrThrow())
                } else {
                    val err = sendRes.errorOrNull()?.message
                    if (!err.isNullOrBlank()) Resource.Error(err)
                    else Resource.Error.fromRes(R.string.error_chat_send_attachment)
                }
            } catch (e: Exception) {
                Resource.Error.fromRes(R.string.error_chat_upload_detail, args = arrayOf(e.localizedMessage ?: ""))
            }
        }
    }

    suspend fun fetchChatSession(): Resource<ChatSessionResponse> {
        return try {
            val resp = api.getChatSession()
            val body = resp.body()
            if (resp.isSuccessful && body != null) {
                Resource.Success(body)
            } else {
                Resource.Error.fromUiText(
                    ProfileRepository.parseErrorUiText(
                        resp.errorBody()?.string(),
                        UiText.StringResource(R.string.error_chat_init)
                    ),
                    resp.code()
                )
            }
        } catch (_: Exception) {
            Resource.Error.fromRes(R.string.error_server_connection)
        }
    }

    suspend fun sendCallInvitation(
        channelId: String,
        callId: String,
        title: String
    ): Resource<Message> {
        if (!ChatClient.isInitialized) return Resource.Error.fromRes(R.string.error_chat_not_connected)
        val cleanChannelId = stripChannelPrefix(channelId)

        return withContext(Dispatchers.IO) {
            try {
                val channelClient = ChatClient.instance().channel(CHANNEL_TYPE, cleanChannelId)
                val attachment = Attachment(
                    type = "call",
                    name = callId,
                    title = title,
                    extraData = mutableMapOf("call_id" to callId)
                )
                val message = Message(
                    text = "",
                    attachments = mutableListOf(attachment)
                )
                val res = channelClient.sendMessage(message).execute()
                if (res.isSuccess) {
                    Resource.Success(res.getOrThrow())
                } else {
                    val err = res.errorOrNull()?.message
                    if (!err.isNullOrBlank()) Resource.Error(err)
                    else Resource.Error.fromRes(R.string.error_chat_send)
                }
            } catch (_: Exception) {
                Resource.Error.fromRes(R.string.error_chat_send_exception)
            }
        }
    }
    suspend fun reportUser(
        targetUserId: Int,
        reason: String,
        comment: String?
    ): Resource<Unit> {
        return try {
            val resp = ApiClient.complaintService.createComplaint(
                CreateComplaintRequest(
                    targetType = "User",
                    targetId = targetUserId,
                    reason = reason,
                    comment = comment?.trim()?.takeIf { it.isNotEmpty() }
                )
            )
            if (resp.isSuccessful || resp.code() == 409) {
                Resource.Success(Unit)
            } else {
                Resource.Error.fromRes(R.string.chat_action_failed)
            }
        } catch (_: Exception) {
            Resource.Error.fromRes(R.string.error_server_connection)
        }
    }

    suspend fun submitComplaint(
        targetType: String,
        targetId: Int,
        reason: String,
        comment: String?
    ): Resource<Int> {
        return try {
            val resp = ApiClient.complaintService.createComplaint(
                CreateComplaintRequest(
                    targetType = targetType,
                    targetId = targetId,
                    reason = reason,
                    comment = comment?.trim()?.takeIf { it.isNotEmpty() }
                )
            )
            when {
                resp.isSuccessful -> Resource.Success(201)
                resp.code() == 409 -> Resource.Success(409)
                else -> Resource.Error.fromRes(R.string.chat_action_failed)
            }
        } catch (_: Exception) {
            Resource.Error.fromRes(R.string.error_server_connection)
        }
    }
}