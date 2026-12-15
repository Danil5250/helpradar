package ua.helpradar.app.presentation.chat

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.GppBad
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import coil.compose.SubcomposeAsyncImage
import io.getstream.chat.android.client.ChatClient
import io.getstream.chat.android.client.api.models.QueryChannelRequest
import io.getstream.chat.android.client.events.MessageDeletedEvent
import io.getstream.chat.android.client.events.MessageReadEvent
import io.getstream.chat.android.client.events.MessageUpdatedEvent
import io.getstream.chat.android.client.events.NewMessageEvent
import io.getstream.chat.android.client.events.ReactionDeletedEvent
import io.getstream.chat.android.client.events.ReactionNewEvent
import io.getstream.chat.android.client.events.ReactionUpdateEvent
import io.getstream.chat.android.client.events.UserPresenceChangedEvent
import io.getstream.chat.android.client.utils.observable.Disposable
import io.getstream.chat.android.models.Attachment
import io.getstream.chat.android.models.Message
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.helpradar.app.R
import ua.helpradar.app.data.local.SessionManager
import ua.helpradar.app.data.network.ApiClient
import ua.helpradar.app.data.network.Resource
import ua.helpradar.app.data.network.dto.ChatContextResponse
import ua.helpradar.app.data.repository.ChatRepository
import ua.helpradar.app.ui.theme.*
import ua.helpradar.app.util.MapNavigationUtils
import ua.helpradar.app.util.UiText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private val ChatRoomBg = Color(0xFFF2F2F2)
private val ChatHeaderBg = Color(0xFFF3F1E8)
private val ChatRoomAvatarBg = Color(0xFFDCE5D8)
private val OnlineIndicatorGreen = Color(0xFF2E7D32)
private val OfflineIndicatorGray = Color(0xFFA89F8B)
private val BlockDialogBg = Color(0xFFFAF8F2)
private val BlockConfirmRed = Color(0xFFC63328)
private val BlockChipSelectedBg = Color(0xFFE7E8D8)

private val CHAT_REACTIONS: List<Pair<String, String>> = listOf(
    "like" to "👍",
    "love" to "❤️",
    "pray" to "🙏",
    "haha" to "😂",
    "sad" to "😢"
)

private val CALL_PERMISSIONS = arrayOf(
    Manifest.permission.CAMERA,
    Manifest.permission.RECORD_AUDIO
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatRoomScreen(
    channelId: String,
    onNavigateBack: () -> Unit,
    onOpenAnnouncement: (Int) -> Unit = {}
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val coroutineScope = rememberCoroutineScope()
    val repository = remember { ChatRepository() }
    val listState = rememberLazyListState()

    var channelContext by remember { mutableStateOf<ChatContextResponse?>(null) }
    var resolvedPartnerName by remember { mutableStateOf<String?>(null) }
    var partnerAvatarUrl by remember { mutableStateOf<String?>(null) }
    var partnerStreamId by remember { mutableStateOf<String?>(null) }
    var partnerNumericIdState by remember { mutableStateOf<Int?>(null) }
    var isPartnerOnline by remember { mutableStateOf(false) }
    var partnerLastReadAt by remember { mutableStateOf<Date?>(null) }

    var messages by remember { mutableStateOf<List<Message>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<UiText?>(null) }
    var messageInput by remember { mutableStateOf("") }
    var replyingToMessage by remember { mutableStateOf<Message?>(null) }
    var editingMessage by remember { mutableStateOf<Message?>(null) }
    var actionTargetMessage by remember { mutableStateOf<Message?>(null) }

    var showBlockDialog by remember { mutableStateOf(false) }
    var isBlockingAction by remember { mutableStateOf(false) }

    var isSending by remember { mutableStateOf(false) }
    var isUploadingAttachment by remember { mutableStateOf(false) }
    var isStartingCall by remember { mutableStateOf(false) }
    var activeCallId by remember { mutableStateOf<String?>(null) }
    var pendingJoinCallId by remember { mutableStateOf<String?>(null) }
    var pendingStartNewCall by remember { mutableStateOf(false) }
    var fullScreenImageUrl by remember { mutableStateOf<String?>(null) }
    var activeCallIds by remember { mutableStateOf(emptySet<String>()) }

    val currentStreamUserId = SessionManager.currentUserId?.let { "user-$it" }
    val cleanChannelId = remember(channelId) {
        ChatRepository.stripChannelPrefix(channelId)
    }
    val isBlocked = channelContext?.blockedByMe == true || channelContext?.blockedByPartner == true
    val partnerName = resolvedPartnerName ?: stringResource(
        if (isLoading) R.string.chat_title else R.string.chat_partner_fallback
    )

    suspend fun syncChannelMessagesFromServer() {
        if (!ChatClient.isInitialized) return
        withContext(Dispatchers.IO) {
            try {
                val req = QueryChannelRequest()
                    .withState()
                    .withPresence()
                    .withMembers(10, 0)
                    .withMessages(50)
                val res = ChatClient.instance()
                    .channel(ChatRepository.CHANNEL_TYPE, cleanChannelId)
                    .query(req)
                    .execute()
                if (res.isSuccess) {
                    val ch = res.getOrThrow()
                    val partner = ch.members.firstOrNull { it.user.id != currentStreamUserId }?.user
                    if (partner != null) {
                        partnerStreamId = partner.id
                        isPartnerOnline = partner.online
                    }
                    @Suppress("DEPRECATION")
                    val readDate = ch.read.firstOrNull { it.user.id != currentStreamUserId }?.lastRead
                    if (readDate != null) partnerLastReadAt = readDate
                    messages = ch.messages
                }
            } catch (_: Exception) {
            }
        }
    }

    LaunchedEffect(messages, activeCallId) {
        val lastCallAttachment = messages
            .asReversed()
            .firstOrNull { msg -> msg.deletedAt == null && msg.attachments.any { it.type == "call" } }
            ?.attachments
            ?.firstOrNull { it.type == "call" }

        val callId = lastCallAttachment?.let { att ->
            (att.extraData["call_id"] ?: att.extraData["callId"] ?: att.name)?.toString()?.trim()
        }?.takeIf { it.isNotBlank() }

        if (callId == null) {
            activeCallIds = emptySet()
            return@LaunchedEffect
        }

        if (activeCallId == callId) {
            activeCallIds = setOf(callId)
            return@LaunchedEffect
        }

        val hasPeople = repository.checkCallHasActiveParticipants(context, callId)
        activeCallIds = if (hasPeople) setOf(callId) else emptySet()
    }

    fun launchNewCall() {
        if (isBlocked || isStartingCall) return
        val newCallId = UUID.randomUUID().toString()
        val callTitle = resources.getString(R.string.chat_call_title)
        coroutineScope.launch {
            isStartingCall = true
            when (val res = repository.sendCallInvitation(cleanChannelId, newCallId, callTitle)) {
                is Resource.Success -> {
                    if (messages.none { it.id == res.data.id }) {
                        messages = messages + res.data
                    }
                    activeCallIds = setOf(newCallId)
                    activeCallId = newCallId
                }
                is Resource.Error -> {
                    Toast.makeText(context, res.uiText.asString(context), Toast.LENGTH_SHORT).show()
                }
            }
            isStartingCall = false
        }
    }

    val callPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val allGranted = CALL_PERMISSIONS.all { perm -> grants[perm] == true }
        val joinId = pendingJoinCallId
        val shouldStart = pendingStartNewCall
        pendingJoinCallId = null
        pendingStartNewCall = false

        if (!allGranted) {
            Toast.makeText(
                context,
                resources.getString(R.string.chat_call_permissions_required),
                Toast.LENGTH_LONG
            ).show()
            return@rememberLauncherForActivityResult
        }

        if (joinId != null) {
            if (!isBlocked) activeCallId = joinId
        } else if (shouldStart) {
            launchNewCall()
        }
    }

    fun requestCallWithPermissions(joinCallId: String? = null) {
        if (isBlocked) return
        val hasPermissions = CALL_PERMISSIONS.all { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
        if (hasPermissions) {
            if (joinCallId != null) activeCallId = joinCallId else launchNewCall()
        } else {
            pendingJoinCallId = joinCallId
            pendingStartNewCall = joinCallId == null
            callPermissionLauncher.launch(CALL_PERMISSIONS)
        }
    }

    LaunchedEffect(isBlocked) {
        if (isBlocked) {
            activeCallId = null
            replyingToMessage = null
            editingMessage = null
        }
    }

    LaunchedEffect(cleanChannelId) {
        isLoading = true
        errorMessage = null
        val ctxRes = repository.getChannelContext(cleanChannelId)
        if (ctxRes is Resource.Success) {
            channelContext = ctxRes.data
        }
        when (val chRes = repository.loadChannelWithMessages(context, cleanChannelId)) {
            is Resource.Success -> {
                val ch = chRes.data
                val otherMemberUser = ch.members.firstOrNull { it.user.id != currentStreamUserId }?.user
                val otherMsgUser = ch.messages.firstOrNull { it.user.id != currentStreamUserId }?.user
                partnerStreamId = otherMemberUser?.id ?: otherMsgUser?.id
                isPartnerOnline = otherMemberUser?.online == true

                @Suppress("DEPRECATION")
                partnerLastReadAt = ch.read.firstOrNull { it.user.id != currentStreamUserId }?.lastRead

                var resolvedName = otherMemberUser?.name?.takeIf { it.isNotBlank() }
                    ?: otherMsgUser?.name?.takeIf { it.isNotBlank() }
                var resolvedAvatar = otherMemberUser?.image?.takeIf { it.isNotBlank() }
                    ?: otherMsgUser?.image?.takeIf { it.isNotBlank() }
                val parts = cleanChannelId.split("-")
                val myId = SessionManager.currentUserId
                val partnerNumericId = parts.takeLast(2)
                    .mapNotNull { it.toIntOrNull() }
                    .firstOrNull { it != myId }
                    ?: partnerStreamId?.removePrefix("user-")?.toIntOrNull()
                partnerNumericIdState = partnerNumericId

                if (partnerNumericId != null) {
                    if (partnerStreamId == null) partnerStreamId = "user-$partnerNumericId"
                    if (resolvedName == null || resolvedAvatar == null) {
                        try {
                            val profResp = ApiClient.profileService.getPublicProfile(partnerNumericId)
                            if (profResp.isSuccessful) {
                                val profile = profResp.body()
                                if (resolvedName == null) {
                                    resolvedName = profile?.name?.takeIf { it.isNotBlank() }
                                }
                                val rawAvatar = profile?.avatarUrl?.trim()
                                if (!rawAvatar.isNullOrBlank() && !rawAvatar.contains("default")) {
                                    resolvedAvatar = if (rawAvatar.startsWith("http")) {
                                        rawAvatar
                                    } else {
                                        "http://10.0.2.2:3000$rawAvatar"
                                    }
                                }
                            }
                        } catch (_: Exception) {
                        }
                    }
                }
                resolvedPartnerName = resolvedName
                partnerAvatarUrl = resolvedAvatar
                messages = ch.messages
                isLoading = false
            }
            is Resource.Error -> {
                errorMessage = chRes.uiText
                isLoading = false
            }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    DisposableEffect(cleanChannelId) {
        var channelSub: Disposable? = null
        var clientSub: Disposable? = null
        if (ChatClient.isInitialized) {
            val client = ChatClient.instance()
            val channelClient = client.channel(ChatRepository.CHANNEL_TYPE, cleanChannelId)

            clientSub = client.subscribe { event ->
                if (event is UserPresenceChangedEvent) {
                    if (event.user.id == partnerStreamId) {
                        isPartnerOnline = event.user.online
                    }
                }
            }

            channelSub = channelClient.subscribe { event ->
                when (event) {
                    is NewMessageEvent -> {
                        val incoming = event.message
                        if (messages.none { it.id == incoming.id }) {
                            messages = messages + incoming
                        }
                        coroutineScope.launch(Dispatchers.IO) {
                            try {
                                channelClient.markRead().execute()
                                ChatRepository.refreshUnreadCountFromServer()
                            } catch (_: Exception) {
                            }
                        }
                    }
                    is MessageUpdatedEvent -> {
                        val updated = event.message
                        messages = messages.map { if (it.id == updated.id) updated else it }
                    }
                    is MessageDeletedEvent -> {
                        val deleted = event.message
                        messages = messages.map { if (it.id == deleted.id) deleted else it }
                    }
                    is MessageReadEvent -> {
                        if (event.user.id != currentStreamUserId) {
                            partnerLastReadAt = event.createdAt
                        }
                    }
                    is ReactionNewEvent, is ReactionUpdateEvent, is ReactionDeletedEvent -> {
                        coroutineScope.launch { syncChannelMessagesFromServer() }
                    }
                    else -> {}
                }
            }
        }
        onDispose {
            channelSub?.dispose()
            clientSub?.dispose()
        }
    }

    val attachmentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                isUploadingAttachment = true
                when (val res = repository.sendAttachmentMessage(context, cleanChannelId, uri, messageInput)) {
                    is Resource.Success -> {
                        messageInput = ""
                        if (messages.none { it.id == res.data.id }) {
                            messages = messages + res.data
                        }
                    }
                    is Resource.Error -> {
                        Toast.makeText(context, res.uiText.asString(context), Toast.LENGTH_LONG).show()
                    }
                }
                isUploadingAttachment = false
            }
        }
    }

    // Модальне вікно блокування користувача (Figma)
    if (showBlockDialog) {
        BlockUserDialog(
            isSubmitting = isBlockingAction,
            onDismiss = { if (!isBlockingAction) showBlockDialog = false },
            onConfirm = { reasonCode, comment ->
                if (isBlockingAction) return@BlockUserDialog
                coroutineScope.launch {
                    isBlockingAction = true
                    when (val res = repository.setBlocked(cleanChannelId, true)) {
                        is Resource.Success -> {
                            channelContext = channelContext?.copy(
                                blockedByMe = res.data.blockedByMe,
                                blockedByPartner = res.data.blockedByPartner
                            )
                            val targetUserId = partnerNumericIdState
                            if (reasonCode != null && targetUserId != null) {
                                repository.reportUser(targetUserId, reasonCode, comment)
                            }
                            showBlockDialog = false
                            Toast.makeText(
                                context,
                                resources.getString(R.string.chat_user_blocked_toast),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        is Resource.Error -> {
                            Toast.makeText(context, res.uiText.asString(context), Toast.LENGTH_SHORT).show()
                        }
                    }
                    isBlockingAction = false
                }
            }
        )
    }

    // Діалог дій над повідомленням (емоції, відповісти, редагувати, видалити)
    actionTargetMessage?.let { targetMsg ->
        val isMine = targetMsg.user.id == currentStreamUserId
        val isDeleted = targetMsg.deletedAt != null || targetMsg.type == "deleted"
        if (!isDeleted && !isBlocked) {
            AlertDialog(
                onDismissRequest = { actionTargetMessage = null },
                containerColor = DesertSand,
                shape = RoundedCornerShape(18.dp),
                title = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CHAT_REACTIONS.forEach { (type, emoji) ->
                            val alreadyMine = targetMsg.ownReactions.any { it.type == type }
                            Surface(
                                shape = CircleShape,
                                color = if (alreadyMine) OliveGreen.copy(alpha = 0.2f) else Color.White,
                                border = BorderStroke(
                                    1.dp,
                                    if (alreadyMine) OliveGreen else BorderSand
                                ),
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        actionTargetMessage = null
                                        coroutineScope.launch {
                                            val res = repository.toggleReaction(
                                                channelId = cleanChannelId,
                                                messageId = targetMsg.id,
                                                reactionType = type,
                                                alreadyMine = alreadyMine
                                            )
                                            if (res is Resource.Success) {
                                                syncChannelMessagesFromServer()
                                            }
                                        }
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(text = emoji, fontSize = 20.sp)
                                }
                            }
                        }
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ListItem(
                            headlineContent = {
                                Text(
                                    text = stringResource(R.string.chat_reply),
                                    fontFamily = Montserrat,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CharcoalDark
                                )
                            },
                            leadingContent = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Reply,
                                    contentDescription = null,
                                    tint = OliveGreen
                                )
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    editingMessage = null
                                    replyingToMessage = targetMsg
                                    actionTargetMessage = null
                                }
                        )

                        if (isMine && targetMsg.text.isNotBlank()) {
                            ListItem(
                                headlineContent = {
                                    Text(
                                        text = stringResource(R.string.chat_edit),
                                        fontFamily = Montserrat,
                                        fontWeight = FontWeight.SemiBold,
                                        color = CharcoalDark
                                    )
                                },
                                leadingContent = {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = null,
                                        tint = OliveGreen
                                    )
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        replyingToMessage = null
                                        editingMessage = targetMsg
                                        messageInput = targetMsg.text
                                        actionTargetMessage = null
                                    }
                            )
                        }

                        if (isMine) {
                            ListItem(
                                headlineContent = {
                                    Text(
                                        text = stringResource(R.string.common_delete),
                                        fontFamily = Montserrat,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                },
                                leadingContent = {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        val idToDelete = targetMsg.id
                                        actionTargetMessage = null
                                        coroutineScope.launch {
                                            when (val res = repository.deleteMessage(idToDelete)) {
                                                is Resource.Success -> {
                                                    messages = messages.map {
                                                        if (it.id == idToDelete) res.data else it
                                                    }
                                                }
                                                is Resource.Error -> {
                                                    Toast.makeText(context, res.uiText.asString(context), Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        }
                                    }
                            )
                        }
                    }
                },
                confirmButton = {}
            )
        } else {
            actionTargetMessage = null
        }
    }

    activeCallId?.let { callId ->
        VideoCallDialog(
            callId = callId,
            partnerName = partnerName,
            repository = repository,
            onDismiss = {
                activeCallId = null
                activeCallIds = activeCallIds - callId
            }
        )
    }

    fullScreenImageUrl?.let { imgUrl ->
        Dialog(
            onDismissRequest = { fullScreenImageUrl = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.95f))
            ) {
                SubcomposeAsyncImage(
                    model = imgUrl,
                    contentDescription = stringResource(R.string.chat_photo_cd),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                )
                IconButton(
                    onClick = { fullScreenImageUrl = null },
                    modifier = Modifier
                        .statusBarsPadding()
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                        .size(40.dp)
                        .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                ) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.common_close), tint = Color.White)
                }
            }
        }
    }

    Scaffold(
        containerColor = ChatRoomBg,
        topBar = {
            Surface(color = ChatHeaderBg, shadowElevation = 1.dp) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onNavigateBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.common_back),
                                tint = CharcoalDark
                            )
                        }

                        Box(modifier = Modifier.size(42.dp)) {
                            val headerInitial = partnerName.trim().take(1).uppercase().ifEmpty { "U" }
                            if (!partnerAvatarUrl.isNullOrBlank()) {
                                SubcomposeAsyncImage(
                                    model = partnerAvatarUrl,
                                    contentDescription = stringResource(R.string.common_avatar_named, partnerName),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape),
                                    error = {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(ChatRoomAvatarBg),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = headerInitial,
                                                fontFamily = Montserrat,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp,
                                                color = OliveGreen
                                            )
                                        }
                                    }
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(ChatRoomAvatarBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = headerInitial,
                                        fontFamily = Montserrat,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = OliveGreen
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(if (isPartnerOnline) OnlineIndicatorGreen else OfflineIndicatorGray)
                                    .border(2.dp, ChatHeaderBg, CircleShape)
                            )
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = partnerName,
                                fontFamily = Montserrat,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = CharcoalDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(
                                    if (isPartnerOnline) R.string.chat_online else R.string.chat_offline
                                ),
                                fontFamily = Montserrat,
                                fontSize = 12.sp,
                                fontWeight = if (isPartnerOnline) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isPartnerOnline) OnlineIndicatorGreen else DeepSage,
                                maxLines = 1
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(end = 6.dp)
                        ) {
                            val canCall = !isBlocked && !isStartingCall
                            Surface(
                                shape = CircleShape,
                                color = if (canCall) RadarOrange else BorderSand,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = canCall) {
                                        requestCallWithPermissions(joinCallId = null)
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (isStartingCall) {
                                        CircularProgressIndicator(
                                            color = Color.White,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Outlined.Videocam,
                                            contentDescription = stringResource(R.string.chat_video_call_cd),
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            val blockedByMe = channelContext?.blockedByMe == true
                            val blockTint = if (blockedByMe) OliveGreen else BlockConfirmRed
                            Surface(
                                shape = CircleShape,
                                color = Color.White,
                                border = BorderStroke(1.dp, blockTint),
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = channelContext != null) {
                                        if (!blockedByMe) {
                                            showBlockDialog = true
                                        } else {
                                            coroutineScope.launch {
                                                when (val res = repository.setBlocked(cleanChannelId, false)) {
                                                    is Resource.Success -> {
                                                        channelContext = channelContext?.copy(
                                                            blockedByMe = res.data.blockedByMe,
                                                            blockedByPartner = res.data.blockedByPartner
                                                        )
                                                        Toast.makeText(
                                                            context,
                                                            resources.getString(R.string.chat_user_unblocked_toast),
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    }
                                                    is Resource.Error -> {
                                                        Toast.makeText(context, res.uiText.asString(context), Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            }
                                        }
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.GppBad,
                                        contentDescription = stringResource(
                                            if (blockedByMe) R.string.chat_unblock_cd else R.string.chat_block_cd
                                        ),
                                        tint = blockTint,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    channelContext?.let { ctx ->
                        Surface(
                            color = SelectedRoleBg.copy(alpha = 0.9f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(
                                        if (ctx.type == "gathering") R.string.chat_subject_gathering
                                        else R.string.chat_subject_announcement,
                                        ctx.title
                                    ),
                                    fontFamily = Montserrat,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CharcoalDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable(enabled = ctx.available && ctx.type == "announcement") {
                                            onOpenAnnouncement(ctx.id)
                                        }
                                )
                                if (ctx.exactLocation != null) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = CircleShape,
                                        color = RadarOrange.copy(alpha = 0.14f),
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable {
                                                MapNavigationUtils.openExternalNavigation(
                                                    context = context,
                                                    destLat = ctx.exactLocation.latitude,
                                                    destLng = ctx.exactLocation.longitude,
                                                    label = ctx.title
                                                )
                                            }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.LocationOn,
                                                contentDescription = null,
                                                tint = RadarOrange,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = stringResource(R.string.chat_exact_address),
                                                fontFamily = Montserrat,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = RadarOrange
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = BorderSand.copy(alpha = 0.6f), thickness = 1.dp)
                }
            }
        },
        bottomBar = {
            Surface(
                color = ChatHeaderBg,
                shadowElevation = 4.dp,
                modifier = Modifier.imePadding()
            ) {
                if (isBlocked) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(
                                if (channelContext?.blockedByMe == true) R.string.chat_blocked_by_me_hint
                                else R.string.chat_blocked_by_partner_hint
                            ),
                            fontFamily = Montserrat,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                    ) {
                        val bannerMessage = editingMessage ?: replyingToMessage
                        if (bannerMessage != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(SelectedRoleBg)
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (editingMessage != null) Icons.Default.Edit else Icons.AutoMirrored.Filled.Reply,
                                    contentDescription = null,
                                    tint = OliveGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (editingMessage != null) {
                                            stringResource(R.string.chat_editing_message)
                                        } else {
                                            stringResource(
                                                R.string.chat_replying_to,
                                                bannerMessage.user.name.ifBlank { partnerName }
                                            )
                                        },
                                        fontFamily = Montserrat,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = OliveGreen
                                    )
                                    Text(
                                        text = bannerMessage.text.ifBlank {
                                            bannerMessage.attachments.firstOrNull()?.title
                                                ?: stringResource(R.string.chat_message_fallback)
                                        },
                                        fontFamily = Montserrat,
                                        fontSize = 12.sp,
                                        color = CharcoalDark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (editingMessage != null) messageInput = ""
                                        editingMessage = null
                                        replyingToMessage = null
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = stringResource(R.string.common_cancel),
                                        tint = CharcoalDark,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (editingMessage == null) {
                                IconButton(
                                    onClick = { attachmentPickerLauncher.launch("*/*") },
                                    enabled = !isUploadingAttachment && !isSending
                                ) {
                                    if (isUploadingAttachment) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp,
                                            color = OliveGreen
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.AttachFile,
                                            contentDescription = stringResource(R.string.chat_attach_cd),
                                            tint = OliveGreen
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = messageInput,
                                onValueChange = { messageInput = it },
                                textStyle = TextStyle(fontFamily = Montserrat, fontSize = 14.sp, color = CharcoalDark),
                                placeholder = {
                                    Text(
                                        text = stringResource(R.string.chat_input_placeholder),
                                        fontFamily = Montserrat,
                                        fontSize = 13.sp,
                                        color = PlaceholderSage
                                    )
                                },
                                maxLines = 4,
                                shape = CircleShape,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = Color.White,
                                    unfocusedContainerColor = Color.White,
                                    focusedBorderColor = OliveGreen,
                                    unfocusedBorderColor = Color.Transparent
                                ),
                                modifier = Modifier.weight(1f)
                            )

                            val canSend = messageInput.trim().isNotEmpty() && !isSending && !isUploadingAttachment
                            Surface(
                                shape = CircleShape,
                                color = if (canSend) OliveGreen else BorderSand,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = canSend) {
                                        val textToSend = messageInput.trim()
                                        if (textToSend.isEmpty()) return@clickable
                                        val targetEdit = editingMessage
                                        val targetReply = replyingToMessage
                                        coroutineScope.launch {
                                            isSending = true
                                            if (targetEdit != null) {
                                                when (val res = repository.editTextMessage(targetEdit.id, textToSend)) {
                                                    is Resource.Success -> {
                                                        messageInput = ""
                                                        editingMessage = null
                                                        messages = messages.map {
                                                            if (it.id == res.data.id) res.data else it
                                                        }
                                                    }
                                                    is Resource.Error -> {
                                                        Toast.makeText(context, res.uiText.asString(context), Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            } else {
                                                when (
                                                    val res = repository.sendTextMessage(
                                                        channelId = cleanChannelId,
                                                        text = textToSend,
                                                        quotedMessageId = targetReply?.id
                                                    )
                                                ) {
                                                    is Resource.Success -> {
                                                        messageInput = ""
                                                        replyingToMessage = null
                                                        if (messages.none { it.id == res.data.id }) {
                                                            messages = messages + res.data
                                                        }
                                                    }
                                                    is Resource.Error -> {
                                                        Toast.makeText(context, res.uiText.asString(context), Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            }
                                            isSending = false
                                        }
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (isSending) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = Color.White
                                        )
                                    } else {
                                        Icon(
                                            imageVector = if (editingMessage != null) Icons.Default.Check else Icons.AutoMirrored.Filled.Send,
                                            contentDescription = stringResource(R.string.chat_send_cd),
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                isLoading -> {
                    CircularProgressIndicator(
                        color = OliveGreen,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                errorMessage != null -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = errorMessage?.asString() ?: stringResource(R.string.chat_load_error),
                            fontFamily = Montserrat,
                            fontSize = 14.sp,
                            color = CharcoalDark
                        )
                    }
                }
                messages.isEmpty() -> {
                    Text(
                        text = stringResource(R.string.chat_empty_messages),
                        fontFamily = Montserrat,
                        fontSize = 13.sp,
                        color = DeepSage,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(32.dp)
                    )
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(messages, key = { it.id }) { msg ->
                            val isMine = msg.user.id == currentStreamUserId
                            val msgCreated = msg.createdAt
                            val isRead = isMine &&
                                    partnerLastReadAt != null &&
                                    msgCreated != null &&
                                    !partnerLastReadAt!!.before(msgCreated)

                            ChatMessageBubble(
                                message = msg,
                                isMine = isMine,
                                isRead = isRead,
                                isBlocked = isBlocked,
                                activeCallIds = activeCallIds,
                                onLongPress = {
                                    if (!isBlocked && msg.deletedAt == null && msg.type != "deleted") {
                                        actionTargetMessage = msg
                                    }
                                },
                                onReactionToggle = { type, alreadyMine ->
                                    if (!isBlocked) {
                                        coroutineScope.launch {
                                            val res = repository.toggleReaction(
                                                channelId = cleanChannelId,
                                                messageId = msg.id,
                                                reactionType = type,
                                                alreadyMine = alreadyMine
                                            )
                                            if (res is Resource.Success) {
                                                syncChannelMessagesFromServer()
                                            }
                                        }
                                    }
                                },
                                onJoinCallClick = { callId ->
                                    requestCallWithPermissions(joinCallId = callId)
                                },
                                onImageClick = { url -> fullScreenImageUrl = url },
                                onFileDownloadClick = { url ->
                                    try {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    } catch (_: Exception) {
                                        Toast.makeText(
                                            context,
                                            resources.getString(R.string.chat_open_file_error),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BlockUserDialog(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (reasonCode: String?, comment: String?) -> Unit
) {
    var selectedReason by remember { mutableStateOf<String?>(null) }
    var commentText by remember { mutableStateOf("") }

    val reasons = listOf(
        "Fraud" to stringResource(R.string.chat_reason_fraud),
        "Spam" to stringResource(R.string.chat_reason_spam),
        "OffensiveContent" to stringResource(R.string.chat_reason_offensive),
        "Other" to stringResource(R.string.chat_reason_other)
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = BlockDialogBg,
            border = BorderStroke(1.dp, BorderSand),
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.chat_block_dialog_title),
                        fontFamily = Montserrat,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = CharcoalDark,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismiss,
                        enabled = !isSubmitting,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.common_close),
                            tint = DeepSage,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.chat_block_dialog_hint),
                    fontFamily = Montserrat,
                    fontSize = 13.sp,
                    color = DeepSage,
                    lineHeight = 18.sp
                )

                Text(
                    text = buildAnnotatedString {
                        withStyle(
                            SpanStyle(
                                fontWeight = FontWeight.Bold,
                                color = CharcoalDark
                            )
                        ) {
                            append(stringResource(R.string.chat_block_reason_label))
                        }
                        append(" ")
                        withStyle(
                            SpanStyle(
                                fontWeight = FontWeight.Normal,
                                color = DeepSage
                            )
                        ) {
                            append(stringResource(R.string.chat_block_reason_optional))
                        }
                    },
                    fontFamily = Montserrat,
                    fontSize = 13.sp
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    reasons.forEach { (code, label) ->
                        val isSelected = selectedReason == code
                        Surface(
                            shape = CircleShape,
                            color = if (isSelected) BlockChipSelectedBg else Color.White,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isSelected) OliveGreen else BorderSand
                            ),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(enabled = !isSubmitting) {
                                    selectedReason = if (isSelected) null else code
                                    if (selectedReason != "Other") {
                                        commentText = ""
                                    }
                                }
                        ) {
                            Text(
                                text = label,
                                fontFamily = Montserrat,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                color = CharcoalDark,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                            )
                        }
                    }
                }

                if (selectedReason == "Other") {
                    OutlinedTextField(
                        value = commentText,
                        onValueChange = { if (it.length <= 500) commentText = it },
                        enabled = !isSubmitting,
                        textStyle = TextStyle(
                            fontFamily = Montserrat,
                            fontSize = 13.sp,
                            color = CharcoalDark
                        ),
                        placeholder = {
                            Text(
                                text = stringResource(R.string.chat_reason_comment_placeholder),
                                fontFamily = Montserrat,
                                fontSize = 13.sp,
                                color = PlaceholderSage
                            )
                        },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(22.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White,
                            focusedBorderColor = OliveGreen,
                            unfocusedBorderColor = BorderSand
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isSubmitting,
                        shape = CircleShape,
                        border = BorderStroke(1.2.dp, OliveGreen),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.White,
                            contentColor = OliveGreen
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.common_cancel),
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Button(
                        onClick = {
                            onConfirm(
                                selectedReason,
                                if (selectedReason == "Other") commentText else null
                            )
                        },
                        enabled = !isSubmitting,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BlockConfirmRed,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.chat_block_confirm_btn),
                                fontFamily = Montserrat,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatMessageBubble(
    message: Message,
    isMine: Boolean,
    isRead: Boolean,
    isBlocked: Boolean,
    activeCallIds: Set<String>,
    onLongPress: () -> Unit,
    onReactionToggle: (String, Boolean) -> Unit,
    onJoinCallClick: (String) -> Unit,
    onImageClick: (String) -> Unit,
    onFileDownloadClick: (String) -> Unit
) {
    val bubbleColor = if (isMine) OliveGreen else Color.White
    val textColor = if (isMine) Color.White else CharcoalDark
    val isDeleted = message.deletedAt != null || message.type == "deleted"
    val isEdited = message.messageTextUpdatedAt != null && !isDeleted

    val timeText = remember(message.createdAt) {
        val date = message.createdAt
        if (date != null) SimpleDateFormat("HH:mm", Locale.getDefault()).format(date) else ""
    }

    val reactionChips = remember(message.reactionCounts, message.ownReactions) {
        val ownTypes = message.ownReactions.map { it.type }.toSet()
        CHAT_REACTIONS.mapNotNull { (type, emoji) ->
            val count = message.reactionCounts[type] ?: 0
            if (count > 0) Triple(type, emoji, count to (type in ownTypes)) else null
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomStart = if (isMine) 20.dp else 4.dp,
                bottomEnd = if (isMine) 4.dp else 20.dp
            ),
            color = bubbleColor,
            shadowElevation = 1.dp,
            modifier = Modifier
                .widthIn(max = 285.dp)
                .combinedClickable(
                    onClick = { if (!isDeleted && !isBlocked) onLongPress() },
                    onLongClick = onLongPress
                )
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isDeleted) {
                    Text(
                        text = stringResource(R.string.chat_deleted_message),
                        fontFamily = Montserrat,
                        fontSize = 13.sp,
                        fontStyle = FontStyle.Italic,
                        color = if (isMine) Color.White.copy(alpha = 0.75f) else DeepSage
                    )
                } else {
                    message.replyTo?.let { quoted ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isMine) Color.White.copy(alpha = 0.16f) else DesertSand,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(28.dp)
                                        .background(RadarOrange, RoundedCornerShape(2.dp))
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = quoted.user.name.ifBlank { stringResource(R.string.common_user) },
                                        fontFamily = Montserrat,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isMine) Color.White else OliveGreen,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = quoted.text.ifBlank {
                                            quoted.attachments.firstOrNull()?.title
                                                ?: stringResource(R.string.chat_message_fallback)
                                        },
                                        fontFamily = Montserrat,
                                        fontSize = 12.sp,
                                        color = if (isMine) Color.White.copy(alpha = 0.85f) else CharcoalDark.copy(alpha = 0.8f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    message.attachments.forEach { attachment ->
                        MessageAttachmentItem(
                            attachment = attachment,
                            isMine = isMine,
                            isBlocked = isBlocked,
                            activeCallIds = activeCallIds,
                            onJoinCallClick = onJoinCallClick,
                            onImageClick = onImageClick,
                            onFileDownloadClick = onFileDownloadClick
                        )
                    }

                    if (message.text.isNotBlank()) {
                        Text(
                            text = message.text,
                            fontFamily = Montserrat,
                            fontSize = 14.sp,
                            color = textColor,
                            lineHeight = 19.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isEdited) {
                        Text(
                            text = stringResource(R.string.chat_edited),
                            fontFamily = Montserrat,
                            fontSize = 10.sp,
                            fontStyle = FontStyle.Italic,
                            color = if (isMine) Color.White.copy(alpha = 0.75f) else DeepSage
                        )
                    }
                    if (timeText.isNotEmpty()) {
                        Text(
                            text = timeText,
                            fontFamily = Montserrat,
                            fontSize = 10.sp,
                            color = if (isMine) Color.White.copy(alpha = 0.8f) else DeepSage
                        )
                    }
                    if (isMine && !isDeleted) {
                        Icon(
                            imageVector = if (isRead) Icons.Default.DoneAll else Icons.Default.Check,
                            contentDescription = stringResource(
                                if (isRead) R.string.chat_status_read else R.string.chat_status_sent
                            ),
                            tint = if (isRead) Color(0xFFB7F4C8) else Color.White.copy(alpha = 0.75f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        if (reactionChips.isNotEmpty() && !isDeleted) {
            Row(
                modifier = Modifier.padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                reactionChips.forEach { (type, emoji, countAndMine) ->
                    val (count, mine) = countAndMine
                    Surface(
                        shape = CircleShape,
                        color = if (mine) Color(0xFFEAF3E4) else Color.White,
                        border = BorderStroke(1.dp, if (mine) OliveGreen else BorderSand),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(enabled = !isBlocked) {
                                onReactionToggle(type, mine)
                            }
                    ) {
                        Text(
                            text = "$emoji $count",
                            fontFamily = Montserrat,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CharcoalDark,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageAttachmentItem(
    attachment: Attachment,
    isMine: Boolean,
    isBlocked: Boolean,
    activeCallIds: Set<String>,
    onJoinCallClick: (String) -> Unit,
    onImageClick: (String) -> Unit,
    onFileDownloadClick: (String) -> Unit
) {
    if (attachment.type == "call") {
        val callId = (
                attachment.extraData["call_id"]
                    ?: attachment.extraData["callId"]
                    ?: attachment.name
                )?.toString()?.trim()?.takeIf { it.isNotBlank() }

        val isCallStillActive = callId != null && callId in activeCallIds

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (isMine) Color.White.copy(alpha = 0.16f) else DesertSand,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(
                            if (!isCallStillActive) Color.Gray.copy(alpha = 0.2f)
                            else if (isMine) Color.White.copy(alpha = 0.2f)
                            else RadarOrange.copy(alpha = 0.15f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Videocam,
                        contentDescription = null,
                        tint = if (!isCallStillActive) {
                            if (isMine) Color.White.copy(alpha = 0.7f) else DeepSage
                        } else if (isMine) Color.White else RadarOrange,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = attachment.title?.takeIf { it.isNotBlank() } ?: stringResource(R.string.chat_call_title),
                        fontFamily = Montserrat,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isMine) Color.White else CharcoalDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!isCallStillActive) {
                        Text(
                            text = stringResource(R.string.chat_call_ended),
                            fontFamily = Montserrat,
                            fontSize = 11.sp,
                            color = if (isMine) Color.White.copy(alpha = 0.75f) else DeepSage
                        )
                    }
                }

                if (isCallStillActive) {
                    Button(
                        onClick = { if (callId != null) onJoinCallClick(callId) },
                        enabled = !isBlocked,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isMine) Color.White else RadarOrange,
                            contentColor = if (isMine) OliveGreen else Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.chat_call_join),
                            fontFamily = Montserrat,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        return
    }

    val targetUrl = attachment.imageUrl ?: attachment.assetUrl ?: return
    val isImage = attachment.type == "image" || (attachment.mimeType?.startsWith("image/") == true)

    if (isImage) {
        SubcomposeAsyncImage(
            model = targetUrl,
            contentDescription = attachment.name ?: stringResource(R.string.chat_image_fallback),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 120.dp, max = 210.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable { onImageClick(targetUrl) }
        )
    } else {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (isMine) Color.White.copy(alpha = 0.16f) else DesertSand,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onFileDownloadClick(targetUrl) }
        ) {
            Row(
                modifier = Modifier.padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Description,
                    contentDescription = null,
                    tint = if (isMine) Color.White else OliveGreen,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = attachment.title ?: attachment.name ?: stringResource(R.string.chat_document_fallback),
                    fontFamily = Montserrat,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (isMine) Color.White else CharcoalDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = stringResource(R.string.chat_download_cd),
                    tint = if (isMine) Color.White else DeepSage,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}