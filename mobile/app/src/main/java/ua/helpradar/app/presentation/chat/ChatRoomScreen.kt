package ua.helpradar.app.presentation.chat

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.SubcomposeAsyncImage
import io.getstream.chat.android.client.ChatClient
import io.getstream.chat.android.client.events.NewMessageEvent
import io.getstream.chat.android.client.utils.observable.Disposable
import io.getstream.chat.android.models.Attachment
import io.getstream.chat.android.models.Message
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import ua.helpradar.app.data.local.SessionManager
import ua.helpradar.app.data.network.ApiClient
import ua.helpradar.app.data.network.Resource
import ua.helpradar.app.data.network.dto.ChatContextResponse
import ua.helpradar.app.data.repository.ChatRepository
import ua.helpradar.app.ui.theme.*
import ua.helpradar.app.util.MapNavigationUtils
import java.text.SimpleDateFormat
import java.util.Locale

private val ChatRoomBg = Color(0xFFF2F2F2)
private val ChatHeaderBg = Color(0xFFF3F1E8)
private val ChatRoomAvatarBg = Color(0xFFDCE5D8)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatRoomScreen(
    channelId: String,
    onNavigateBack: () -> Unit,
    onOpenAnnouncement: (Int) -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val repository = remember { ChatRepository() }
    val listState = rememberLazyListState()

    var channelContext by remember { mutableStateOf<ChatContextResponse?>(null) }
    var partnerName by remember { mutableStateOf("Чат") }
    var partnerAvatarUrl by remember { mutableStateOf<String?>(null) }
    var messages by remember { mutableStateOf<List<Message>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var messageInput by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var isUploadingAttachment by remember { mutableStateOf(false) }
    var fullScreenImageUrl by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val currentStreamUserId = SessionManager.currentUserId?.let { "user-$it" }
    val cleanChannelId = remember(channelId) {
        ChatRepository.stripChannelPrefix(channelId)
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
                var resolvedName = otherMemberUser?.name?.takeIf { it.isNotBlank() }
                    ?: otherMsgUser?.name?.takeIf { it.isNotBlank() }
                var resolvedAvatar = otherMemberUser?.image?.takeIf { it.isNotBlank() }
                    ?: otherMsgUser?.image?.takeIf { it.isNotBlank() }
                val parts = cleanChannelId.split("-")
                val myId = SessionManager.currentUserId
                val partnerNumericId = parts.takeLast(2)
                    .mapNotNull { it.toIntOrNull() }
                    .firstOrNull { it != myId }
                if (partnerNumericId != null && (resolvedName == null || resolvedAvatar == null)) {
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
                partnerName = resolvedName ?: "Співрозмовник"
                partnerAvatarUrl = resolvedAvatar
                messages = ch.messages
                isLoading = false
            }
            is Resource.Error -> {
                errorMessage = chRes.message
                isLoading = false
            }
            else -> {}
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    DisposableEffect(cleanChannelId) {
        var sub: Disposable? = null
        if (ChatClient.isInitialized) {
            val channelClient = ChatClient.instance().channel(ChatRepository.CHANNEL_TYPE, cleanChannelId)
            sub = channelClient.subscribe { event ->
                if (event is NewMessageEvent) {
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
            }
        }
        onDispose {
            sub?.dispose()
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
                        Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                    }
                    else -> {}
                }
                isUploadingAttachment = false
            }
        }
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
                    contentDescription = "Фото з чату",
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
                    Icon(Icons.Default.Close, contentDescription = "Закрити", tint = Color.White)
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = {
                Text("Видалити чат?", fontFamily = Montserrat, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "Діалог та історію повідомлень буде видалено лише у вас. У співрозмовника чат залишиться.",
                    fontFamily = Montserrat,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        coroutineScope.launch {
                            when (val res = repository.hideChannelForMe(cleanChannelId)) {
                                is Resource.Success -> {
                                    Toast.makeText(context, "Чат видалено у вас", Toast.LENGTH_SHORT).show()
                                    onNavigateBack()
                                }
                                is Resource.Error -> {
                                    Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Видалити", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Скасувати", color = CharcoalDark)
                }
            },
            containerColor = DesertSand,
            shape = RoundedCornerShape(16.dp)
        )
    }

    val isBlocked = channelContext?.blockedByMe == true || channelContext?.blockedByPartner == true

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
                                contentDescription = "Назад",
                                tint = CharcoalDark
                            )
                        }

                        val headerInitial = partnerName.trim().take(1).uppercase().ifEmpty { "U" }
                        if (!partnerAvatarUrl.isNullOrBlank()) {
                            SubcomposeAsyncImage(
                                model = partnerAvatarUrl,
                                contentDescription = "Аватар $partnerName",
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
                            channelContext?.let { ctx ->
                                Text(
                                    text = ctx.title,
                                    fontFamily = Montserrat,
                                    fontSize = 12.sp,
                                    color = DeepSage,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Круглі кнопки дій у шапці (блокування/розблокування та видалення)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(end = 4.dp)
                        ) {
                            if (channelContext != null) {
                                val blockedByMe = channelContext?.blockedByMe == true
                                val blockTint = if (blockedByMe) OliveGreen else MaterialTheme.colorScheme.error
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White,
                                    border = BorderStroke(1.dp, blockTint),
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            coroutineScope.launch {
                                                when (val res = repository.setBlocked(cleanChannelId, !blockedByMe)) {
                                                    is Resource.Success -> {
                                                        channelContext = channelContext?.copy(
                                                            blockedByMe = res.data.blockedByMe,
                                                            blockedByPartner = res.data.blockedByPartner
                                                        )
                                                        Toast.makeText(
                                                            context,
                                                            if (!blockedByMe) "Користувача заблоковано" else "Користувача розблоковано",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    }
                                                    is Resource.Error -> {
                                                        Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                                    }
                                                    else -> {}
                                                }
                                            }
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Block,
                                            contentDescription = if (blockedByMe) "Розблокувати" else "Заблокувати",
                                            tint = blockTint,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            Surface(
                                shape = CircleShape,
                                color = Color.White,
                                border = BorderStroke(1.dp, BorderSand),
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .clickable { showDeleteConfirm = true }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Видалити чат",
                                        tint = DeepSage,
                                        modifier = Modifier.size(18.dp)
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
                                    text = if (ctx.type == "gathering") "Збір: ${ctx.title}" else "Оголошення: ${ctx.title}",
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
                                                text = "Точна адреса",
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
                            text = if (channelContext?.blockedByMe == true)
                                "Ви заблокували цього користувача. Натисніть іконку блокування зверху, щоб розблокувати."
                            else
                                "Ви не можете надсилати повідомлення цьому користувачу.",
                            fontFamily = Montserrat,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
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
                                    contentDescription = "Прикріпити файл або фото",
                                    tint = OliveGreen
                                )
                            }
                        }

                        OutlinedTextField(
                            value = messageInput,
                            onValueChange = { messageInput = it },
                            textStyle = TextStyle(fontFamily = Montserrat, fontSize = 14.sp, color = CharcoalDark),
                            placeholder = {
                                Text(
                                    text = "Напишіть повідомлення...",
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
                                    coroutineScope.launch {
                                        isSending = true
                                        when (val res = repository.sendTextMessage(cleanChannelId, textToSend)) {
                                            is Resource.Success -> {
                                                messageInput = ""
                                                if (messages.none { it.id == res.data.id }) {
                                                    messages = messages + res.data
                                                }
                                            }
                                            is Resource.Error -> {
                                                Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                            }
                                            else -> {}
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
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "Надіслати",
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
                            text = errorMessage ?: "Помилка завантаження чату",
                            fontFamily = Montserrat,
                            fontSize = 14.sp,
                            color = CharcoalDark
                        )
                    }
                }
                messages.isEmpty() -> {
                    Text(
                        text = "Повідомлень поки немає. Напишіть першим, щоб узгодити деталі допомоги!",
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
                            ChatMessageBubble(
                                message = msg,
                                isMine = isMine,
                                onImageClick = { url -> fullScreenImageUrl = url },
                                onFileDownloadClick = { url ->
                                    try {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    } catch (_: Exception) {
                                        Toast.makeText(context, "Не вдалося відкрити файл", Toast.LENGTH_SHORT).show()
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

@Composable
private fun ChatMessageBubble(
    message: Message,
    isMine: Boolean,
    onImageClick: (String) -> Unit,
    onFileDownloadClick: (String) -> Unit
) {
    val bubbleColor = if (isMine) OliveGreen else Color.White
    val textColor = if (isMine) Color.White else CharcoalDark
    val timeText = remember(message.createdAt) {
        val date = message.createdAt
        if (date != null) SimpleDateFormat("HH:mm", Locale.getDefault()).format(date) else ""
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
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
            modifier = Modifier.widthIn(max = 285.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                message.attachments.forEach { attachment ->
                    MessageAttachmentItem(
                        attachment = attachment,
                        isMine = isMine,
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
                if (timeText.isNotEmpty()) {
                    Text(
                        text = timeText,
                        fontFamily = Montserrat,
                        fontSize = 10.sp,
                        color = if (isMine) Color.White.copy(alpha = 0.8f) else DeepSage,
                        modifier = Modifier.align(Alignment.End)
                    )
                }
            }
        }
    }
}

@Composable
private fun MessageAttachmentItem(
    attachment: Attachment,
    isMine: Boolean,
    onImageClick: (String) -> Unit,
    onFileDownloadClick: (String) -> Unit
) {
    val targetUrl = attachment.imageUrl ?: attachment.assetUrl ?: return
    val isImage = attachment.type == "image" || (attachment.mimeType?.startsWith("image/") == true)

    if (isImage) {
        SubcomposeAsyncImage(
            model = targetUrl,
            contentDescription = attachment.name ?: "Зображення",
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
                    text = attachment.title ?: attachment.name ?: "Документ",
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
                    contentDescription = "Завантажити",
                    tint = if (isMine) Color.White else DeepSage,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}