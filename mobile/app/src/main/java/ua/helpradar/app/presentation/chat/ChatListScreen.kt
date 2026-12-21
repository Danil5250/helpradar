package ua.helpradar.app.presentation.chat

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.SubcomposeAsyncImage
import io.getstream.chat.android.client.ChatClient
import io.getstream.chat.android.client.events.MessageDeletedEvent
import io.getstream.chat.android.client.events.MessageUpdatedEvent
import io.getstream.chat.android.client.events.NewMessageEvent
import io.getstream.chat.android.client.events.NotificationMessageNewEvent
import io.getstream.chat.android.client.events.UserPresenceChangedEvent
import io.getstream.chat.android.client.utils.observable.Disposable
import io.getstream.chat.android.models.Channel
import kotlinx.coroutines.launch
import ua.helpradar.app.R
import ua.helpradar.app.data.local.SessionManager
import ua.helpradar.app.data.network.ApiClient
import ua.helpradar.app.data.network.Resource
import ua.helpradar.app.data.repository.ChatRepository
import ua.helpradar.app.ui.theme.*
import ua.helpradar.app.util.UiText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ChatCardBg = Color(0xFFFFFEFA)
private val ChatCardBorder = Color(0xFFEBE8DD)
private val ChatAvatarBg = Color(0xFFDCE5D8)
private val ListOnlineGreen = Color(0xFF2E7D32)
private val ListOfflineGray = Color(0xFFA89F8B)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatListScreen(
    onNavigateBack: () -> Unit,
    onChannelClick: (String) -> Unit
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val repository = remember { ChatRepository() }

    var channels by remember { mutableStateOf<List<Channel>>(emptyList()) }
    var onlineOverrides by remember { mutableStateOf(emptyMap<String, Boolean>()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<UiText?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var unreadOnly by remember { mutableStateOf(false) }
    var channelToDelete by remember { mutableStateOf<Channel?>(null) }

    var isRefreshing by remember { mutableStateOf(false) }

    fun reloadChannels(showSpinner: Boolean = channels.isEmpty()) {
        if (isRefreshing) return
        coroutineScope.launch {
            isRefreshing = true
            if (showSpinner) isLoading = true
            errorMessage = null
            when (val res = repository.loadChannels(context, searchQuery, unreadOnly)) {
                is Resource.Success -> {
                    channels = res.data
                    isLoading = false
                }
                is Resource.Error -> {
                    if (channels.isEmpty()) {
                        errorMessage = res.uiText
                    }
                    isLoading = false
                }
            }
            isRefreshing = false
        }
    }

    LaunchedEffect(searchQuery, unreadOnly) {
        reloadChannels(showSpinner = channels.isEmpty())
    }

    DisposableEffect(lifecycleOwner) {
        var isFirstResume = true
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (isFirstResume) {
                    isFirstResume = false
                } else {
                    reloadChannels(showSpinner = false)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        var eventSubscription: Disposable? = null
        if (ChatClient.isInitialized) {
            eventSubscription = ChatClient.instance().subscribe { event ->
                when (event) {
                    is UserPresenceChangedEvent -> {
                        onlineOverrides = onlineOverrides + (event.user.id to event.user.online)
                    }
                    is NewMessageEvent,
                    is NotificationMessageNewEvent,
                    is MessageUpdatedEvent,
                    is MessageDeletedEvent -> {
                        reloadChannels(showSpinner = false)
                    }
                    else -> {}
                }
            }
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            eventSubscription?.dispose()
        }
    }

    channelToDelete?.let { targetChannel ->
        AlertDialog(
            onDismissRequest = { channelToDelete = null },
            title = {
                Text(stringResource(R.string.chat_delete_dialog_title), fontFamily = Montserrat, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    stringResource(R.string.chat_delete_dialog_text),
                    fontFamily = Montserrat,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val idToRemove = targetChannel.id
                        channelToDelete = null
                        coroutineScope.launch {
                            when (val res = repository.hideChannelForMe(idToRemove)) {
                                is Resource.Success -> {
                                    channels = channels.filterNot { it.id == idToRemove }
                                    Toast.makeText(context, resources.getString(R.string.chat_deleted_toast), Toast.LENGTH_SHORT).show()
                                }
                                is Resource.Error -> {
                                    Toast.makeText(context, res.uiText.asString(context), Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.common_delete), color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { channelToDelete = null }) {
                    Text(stringResource(R.string.common_cancel), color = CharcoalDark)
                }
            },
            containerColor = DesertSand,
            shape = RoundedCornerShape(16.dp)
        )
    }

    Scaffold(
        containerColor = DesertSand,
        topBar = {
            Surface(color = DesertSand, shadowElevation = 0.dp) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onNavigateBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.common_back),
                                tint = CharcoalDark
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.chat_title),
                            fontFamily = KharkivTone,
                            fontSize = 18.sp,
                            color = CharcoalDark
                        )
                    }
                    HorizontalDivider(color = BorderSand.copy(alpha = 0.6f), thickness = 1.dp)
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.chat_subtitle),
                fontFamily = Montserrat,
                fontSize = 14.sp,
                color = DeepSage
            )

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                textStyle = TextStyle(fontFamily = Montserrat, fontSize = 14.sp, color = CharcoalDark),
                placeholder = {
                    Text(
                        text = stringResource(R.string.chat_search_placeholder),
                        fontFamily = Montserrat,
                        fontSize = 14.sp,
                        color = PlaceholderSage
                    )
                },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null, tint = DeepSage)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.common_clear), tint = CharcoalDark)
                        }
                    }
                },
                singleLine = true,
                shape = CircleShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedBorderColor = OliveGreen,
                    unfocusedBorderColor = ChatCardBorder
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChatFilterPill(
                    text = stringResource(R.string.chat_filter_all),
                    selected = !unreadOnly,
                    onClick = { unreadOnly = false }
                )
                ChatFilterPill(
                    text = stringResource(R.string.chat_filter_unread),
                    selected = unreadOnly,
                    onClick = { unreadOnly = true }
                )
            }

            Text(
                text = stringResource(R.string.chat_recent_conversations),
                fontFamily = Montserrat,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = CharcoalDark
            )

            Box(modifier = Modifier.fillMaxSize()) {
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
                                text = errorMessage?.asString() ?: stringResource(R.string.details_load_error),
                                fontFamily = Montserrat,
                                fontSize = 14.sp,
                                color = CharcoalDark
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = { reloadChannels() },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = OliveGreen)
                            ) {
                                Text(stringResource(R.string.common_repeat), color = Color.White)
                            }
                        }
                    }
                    channels.isEmpty() -> {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Chat,
                                contentDescription = null,
                                tint = DeepSage,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = stringResource(
                                    if (unreadOnly) R.string.chat_empty_unread else R.string.chat_empty_all
                                ),
                                fontFamily = KharkivTone,
                                fontSize = 16.sp,
                                color = CharcoalDark
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.chat_empty_hint),
                                fontFamily = Montserrat,
                                fontSize = 13.sp,
                                color = DeepSage
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 16.dp)
                        ) {
                            items(channels, key = { it.id }) { channel ->
                                ChatChannelCard(
                                    channel = channel,
                                    onlineOverrides = onlineOverrides,
                                    repository = repository,
                                    onClick = { onChannelClick(channel.id) },
                                    onDeleteClick = { channelToDelete = channel }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatFilterPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = if (selected) OliveGreen else Color.White,
        border = BorderStroke(1.dp, if (selected) OliveGreen else ChatCardBorder),
        modifier = Modifier
            .height(34.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
            Text(
                text = text,
                fontFamily = Montserrat,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 12.sp,
                color = if (selected) Color.White else CharcoalDark
            )
        }
    }
}

@Composable
private fun ChatChannelCard(
    channel: Channel,
    onlineOverrides: Map<String, Boolean>,
    repository: ChatRepository,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val currentStreamUserId = SessionManager.currentUserId?.let { "user-$it" }
    val otherMember = channel.members.firstOrNull { it.user.id != currentStreamUserId }?.user
    val otherMsgUser = channel.messages.firstOrNull { it.user.id != currentStreamUserId }?.user
    val initialResolvedName = otherMember?.name?.takeIf { it.isNotBlank() }
        ?: otherMsgUser?.name?.takeIf { it.isNotBlank() }
        ?: channel.name.takeIf { it.isNotBlank() }
    val initialStreamAvatar = otherMember?.image?.takeIf { it.isNotBlank() }
        ?: otherMsgUser?.image?.takeIf { it.isNotBlank() }
    val initialSubjectInfo = remember(channel.id, channel.extraData) {
        val rawTitle = channel.extraData["subject_title"]?.toString()?.trim().orEmpty()
        val rawType = channel.extraData["subject_type"]?.toString()?.trim().orEmpty()
        if (rawTitle.isNotEmpty()) rawType to rawTitle else null
    }

    var partnerName by remember(channel.id, initialResolvedName) {
        mutableStateOf(initialResolvedName)
    }
    var partnerAvatarUrl by remember(channel.id, initialStreamAvatar) {
        mutableStateOf(initialStreamAvatar)
    }
    var subjectInfo by remember(channel.id, initialSubjectInfo) {
        mutableStateOf(initialSubjectInfo)
    }

    val partnerId = otherMember?.id ?: otherMsgUser?.id
    val isPartnerOnline = (partnerId?.let { onlineOverrides[it] }) ?: (otherMember?.online == true)

    @Suppress("DEPRECATION")
    val unreadCount = remember(channel.read, channel.unreadCount, currentStreamUserId) {
        val readStateCount = channel.read
            .firstOrNull { it.user.id == currentStreamUserId }
            ?.unreadMessages
        readStateCount ?: channel.unreadCount
    }

    LaunchedEffect(channel.id) {
        val cleanId = ChatRepository.stripChannelPrefix(channel.id)
        val parts = cleanId.split("-")
        val myId = SessionManager.currentUserId
        val partnerNumericId = parts.takeLast(2)
            .mapNotNull { it.toIntOrNull() }
            .firstOrNull { it != myId }
        if (partnerNumericId != null && (partnerName == null || partnerAvatarUrl == null)) {
            try {
                val profResp = ApiClient.profileService.getPublicProfile(partnerNumericId)
                if (profResp.isSuccessful) {
                    val profile = profResp.body()
                    if (partnerName == null) {
                        profile?.name?.takeIf { it.isNotBlank() }?.let { partnerName = it }
                    }
                    val rawAvatar = profile?.avatarUrl?.trim()
                    if (!rawAvatar.isNullOrBlank() && !rawAvatar.contains("default")) {
                        partnerAvatarUrl = if (rawAvatar.startsWith("http")) {
                            rawAvatar
                        } else {
                            "https://helpradar-abbbbf5bc2d0.herokuapp.com$rawAvatar"
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }
        if (subjectInfo == null) {
            val ctxRes = repository.getChannelContext(cleanId)
            if (ctxRes is Resource.Success) {
                val ctx = ctxRes.data
                if (ctx.title.isNotBlank()) {
                    subjectInfo = ctx.type to ctx.title
                }
            }
        }
    }

    val subjectLabel = subjectInfo?.let { (type, title) ->
        stringResource(
            if (type == "gathering") R.string.chat_subject_gathering else R.string.chat_subject_announcement,
            title
        )
    }
    val displayName = partnerName ?: stringResource(R.string.chat_partner_fallback)
    val initial = displayName.trim().take(1).uppercase().ifEmpty { "U" }

    val lastMsg = channel.messages.lastOrNull()
    val isLastDeleted = lastMsg != null && (lastMsg.deletedAt != null || lastMsg.type == "deleted")
    val hasCallAttachment = lastMsg?.attachments?.any { it.type == "call" } == true
    val lastText = when {
        lastMsg == null -> stringResource(R.string.chat_dialogue_created)
        isLastDeleted -> stringResource(R.string.chat_deleted_message)
        lastMsg.text.isNotBlank() -> lastMsg.text
        hasCallAttachment -> stringResource(R.string.chat_call_title)
        lastMsg.attachments.isNotEmpty() -> stringResource(R.string.chat_attachment_count, lastMsg.attachments.size)
        else -> stringResource(R.string.chat_message_fallback)
    }
    val timeLabel = remember(lastMsg?.createdAt, channel.lastMessageAt) {
        val date: Date? = lastMsg?.createdAt ?: channel.lastMessageAt
        if (date != null) {
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(date)
        } else ""
    }

    Card(
        shape = RoundedCornerShape(17.dp),
        colors = CardDefaults.cardColors(containerColor = ChatCardBg),
        border = BorderStroke(
            width = if (unreadCount > 0) 1.5.dp else 1.dp,
            color = if (unreadCount > 0) OliveGreen else ChatCardBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(17.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(50.dp)) {
                if (!partnerAvatarUrl.isNullOrBlank()) {
                    SubcomposeAsyncImage(
                        model = partnerAvatarUrl,
                        contentDescription = stringResource(R.string.common_avatar_named, displayName),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape),
                        error = {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(ChatAvatarBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = initial,
                                    fontFamily = Montserrat,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp,
                                    color = OliveGreen
                                )
                            }
                        }
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(ChatAvatarBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initial,
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = OliveGreen
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(13.dp)
                        .clip(CircleShape)
                        .background(if (isPartnerOnline) ListOnlineGreen else ListOfflineGray)
                        .border(2.dp, ChatCardBg, CircleShape)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = displayName,
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = CharcoalDark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Text(
                            text = stringResource(
                                if (isPartnerOnline) R.string.chat_online else R.string.chat_offline
                            ),
                            fontFamily = Montserrat,
                            fontSize = 11.sp,
                            fontWeight = if (isPartnerOnline) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isPartnerOnline) ListOnlineGreen else DeepSage,
                            maxLines = 1
                        )
                    }
                    if (timeLabel.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = timeLabel,
                            fontFamily = Montserrat,
                            fontSize = 11.sp,
                            color = if (unreadCount > 0) OliveGreen else DeepSage,
                            fontWeight = if (unreadCount > 0) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }

                subjectLabel?.let { label ->
                    Spacer(modifier = Modifier.height(3.dp))
                    Surface(
                        shape = CircleShape,
                        color = SelectedRoleBg.copy(alpha = 0.85f)
                    ) {
                        Text(
                            text = label,
                            fontFamily = Montserrat,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = OliveGreen,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = lastText,
                        fontFamily = Montserrat,
                        fontSize = 13.sp,
                        fontStyle = if (isLastDeleted) FontStyle.Italic else FontStyle.Normal,
                        fontWeight = if (unreadCount > 0 && !isLastDeleted) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (unreadCount > 0 && !isLastDeleted) CharcoalDark else CharcoalDark.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (unreadCount > 0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = RadarOrange
                        ) {
                            Text(
                                text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                                fontFamily = Montserrat,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = stringResource(R.string.chat_delete_cd),
                            tint = DeepSage,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}