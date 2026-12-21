package ua.helpradar.app.presentation.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.getstream.video.android.compose.theme.VideoTheme
import io.getstream.video.android.compose.ui.components.video.VideoRenderer
import io.getstream.video.android.core.Call
import io.getstream.video.android.core.StreamVideo
import io.getstream.video.android.core.StreamVideoBuilder
import io.getstream.video.android.model.User
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.helpradar.app.R
import ua.helpradar.app.data.local.SessionManager
import ua.helpradar.app.data.network.Resource
import ua.helpradar.app.data.repository.ChatRepository
import ua.helpradar.app.ui.theme.CharcoalDark
import ua.helpradar.app.ui.theme.Montserrat
import ua.helpradar.app.ui.theme.OliveGreen
import ua.helpradar.app.ui.theme.RadarOrange

@Composable
fun VideoCallDialog(
    callId: String,
    partnerName: String,
    repository: ChatRepository,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeCall by remember { mutableStateOf<Call?>(null) }
    var isConnecting by remember { mutableStateOf(true) }
    var isClosing by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    val failedFallback = stringResource(R.string.chat_call_failed)
    val userFallback = stringResource(R.string.common_user)

    fun cleanupCall(callToLeave: Call?) {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            if (callToLeave != null) {
                runCatching { callToLeave.camera.setEnabled(false) }
                runCatching { callToLeave.microphone.setEnabled(false) }
                runCatching { callToLeave.leave() }
            }
            runCatching { StreamVideo.removeClient() }
        }
    }

    val leaveAndDismiss: () -> Unit = {
        if (!isClosing) {
            isClosing = true
            val callToLeave = activeCall
            activeCall = null
            cleanupCall(callToLeave)
            onDismiss()
        }
    }

    LaunchedEffect(callId) {
        isConnecting = true
        errorText = null
        when (val sessionRes = repository.fetchChatSession()) {
            is Resource.Success -> {
                val session = sessionRes.data
                try {
                    val call = withContext(Dispatchers.IO) {
                        runCatching { StreamVideo.removeClient() }
                        val videoClient = StreamVideoBuilder(
                            context = context.applicationContext,
                            apiKey = session.apiKey,
                            user = User(
                                id = session.userId,
                                name = SessionManager.currentUserName.ifBlank { userFallback }
                            ),
                            token = session.token
                        ).build()

                        val roomCall = videoClient.call(type = "default", id = callId)
                        roomCall.join(create = true).getOrThrow()
                        // На емуляторі камера або мікрофон можуть бути недоступні — не валимо дзвінок
                        runCatching { roomCall.microphone.setEnabled(true) }
                        runCatching { roomCall.camera.setEnabled(true) }
                        roomCall
                    }
                    activeCall = call
                } catch (e: Exception) {
                    errorText = e.localizedMessage?.takeIf { it.isNotBlank() } ?: failedFallback
                } finally {
                    isConnecting = false
                }
            }
            is Resource.Error -> {
                errorText = failedFallback
                isConnecting = false
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            val callToLeave = activeCall
            activeCall = null
            if (callToLeave != null) {
                cleanupCall(callToLeave)
            }
        }
    }

    Dialog(
        onDismissRequest = leaveAndDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        VideoTheme {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CharcoalDark)
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                val call = activeCall
                if (call != null) {
                    val remoteParticipants by call.state.remoteParticipants.collectAsState()
                    val me by call.state.me.collectAsState()
                    val micEnabled by call.microphone.isEnabled.collectAsState()
                    val cameraEnabled by call.camera.isEnabled.collectAsState()
                    val remote = remoteParticipants.firstOrNull()

                    if (remote != null) {
                        val remoteVideo by remote.video.collectAsState()
                        if (remoteVideo != null) {
                            VideoRenderer(
                                call = call,
                                video = remoteVideo,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.chat_call_camera_off),
                                    fontFamily = Montserrat,
                                    fontSize = 15.sp,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.chat_call_waiting, partnerName),
                                fontFamily = Montserrat,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.45f),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 16.dp)
                    ) {
                        Text(
                            text = if (remote != null) {
                                stringResource(R.string.chat_call_connected, partnerName)
                            } else {
                                partnerName
                            },
                            fontFamily = Montserrat,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }

                    val localVideoState = me?.video?.collectAsState()?.value
                    if (cameraEnabled && localVideoState != null) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 16.dp, bottom = 104.dp)
                                .width(112.dp)
                                .height(164.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .border(1.5.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                                .background(Color.Black)
                        ) {
                            VideoRenderer(
                                call = call,
                                video = localVideoState,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledIconButton(
                            onClick = {
                                scope.launch(Dispatchers.IO) {
                                    runCatching { call.microphone.setEnabled(!micEnabled) }
                                }
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = if (micEnabled) OliveGreen else Color.White.copy(alpha = 0.2f),
                                contentColor = Color.White
                            ),
                            modifier = Modifier.size(54.dp)
                        ) {
                            Icon(
                                imageVector = if (micEnabled) Icons.Default.Mic else Icons.Default.MicOff,
                                contentDescription = stringResource(R.string.chat_call_mic_toggle_cd)
                            )
                        }

                        FilledIconButton(
                            onClick = {
                                scope.launch(Dispatchers.IO) {
                                    runCatching { call.camera.setEnabled(!cameraEnabled) }
                                }
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = if (cameraEnabled) OliveGreen else Color.White.copy(alpha = 0.2f),
                                contentColor = Color.White
                            ),
                            modifier = Modifier.size(54.dp)
                        ) {
                            Icon(
                                imageVector = if (cameraEnabled) Icons.Default.Videocam else Icons.Default.VideocamOff,
                                contentDescription = stringResource(R.string.chat_call_camera_toggle_cd)
                            )
                        }

                        FilledIconButton(
                            onClick = leaveAndDismiss,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = Color(0xFFDC2626),
                                contentColor = Color.White
                            ),
                            modifier = Modifier.size(58.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CallEnd,
                                contentDescription = stringResource(R.string.chat_call_leave_cd)
                            )
                        }
                    }
                } else if (isConnecting) {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = RadarOrange)
                        Text(
                            text = stringResource(R.string.chat_call_waiting, partnerName),
                            fontFamily = Montserrat,
                            fontSize = 14.sp,
                            color = Color.White
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = errorText ?: failedFallback,
                            fontFamily = Montserrat,
                            fontSize = 14.sp,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = leaveAndDismiss,
                            colors = ButtonDefaults.buttonColors(containerColor = RadarOrange),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.common_close),
                                fontFamily = Montserrat,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}