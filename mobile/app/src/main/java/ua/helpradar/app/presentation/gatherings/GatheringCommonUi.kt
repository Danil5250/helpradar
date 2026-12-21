package ua.helpradar.app.presentation.gatherings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.SubcomposeAsyncImage
import ua.helpradar.app.R
import ua.helpradar.app.data.model.GatheringItem
import ua.helpradar.app.data.model.GatheringPhoto
import ua.helpradar.app.data.model.GatheringStatus
import ua.helpradar.app.ui.theme.BorderSand
import ua.helpradar.app.ui.theme.CharcoalDark
import ua.helpradar.app.ui.theme.DeepSage
import ua.helpradar.app.ui.theme.Montserrat
import ua.helpradar.app.ui.theme.OliveGreen
import ua.helpradar.app.ui.theme.RadarOrange
import ua.helpradar.app.util.StatusLocalization
import java.util.Locale
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import ua.helpradar.app.data.network.Resource
import ua.helpradar.app.data.repository.ChatRepository

@Composable
fun OnResumeEffect(onResume: () -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnResume by rememberUpdatedState(onResume)
    var hasResumedOnce by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (!hasResumedOnce) hasResumedOnce = true
                else currentOnResume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}

fun formatGatheringAmount(amount: Int): String =
    String.format(Locale.forLanguageTag("uk"), "%,d", amount).replace(',', ' ')

fun userInitials(name: String, fallback: String = "U"): String {
    val parts = name.trim().split("\\s+".toRegex()).filter { it.isNotEmpty() }
    return when {
        parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
        parts.size == 1 -> parts[0].take(2).uppercase(Locale.getDefault())
        else -> fallback
    }
}

@Composable
fun GatheringStatusBadge(
    status: GatheringStatus,
    showIndicator: Boolean = false
) {
    val label = StatusLocalization.gatheringStatus(status)
    val (backgroundColor, foregroundColor) = when (status) {
        GatheringStatus.URGENT -> Color(0xFFFFF0E5) to RadarOrange
        GatheringStatus.ACTIVE -> Color(0xFFEAF3E4) to OliveGreen
        GatheringStatus.NEARLY_DONE -> Color(0xFFFFF4E5) to RadarOrange
        GatheringStatus.COMPLETED -> Color(0xFFEEEEEE) to CharcoalDark
    }

    Surface(
        shape = RoundedCornerShape(if (showIndicator) 12.dp else 10.dp),
        color = backgroundColor,
        modifier = Modifier.wrapContentWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (showIndicator) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(foregroundColor)
                )
            }
            Text(
                text = label,
                fontFamily = Montserrat,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                color = foregroundColor
            )
        }
    }
}

@Composable
fun GatheringProgressSection(
    item: GatheringItem,
    modifier: Modifier = Modifier,
    showPercentage: Boolean = true,
    amountFontSize: TextUnit = 16.sp
) {
    val progressColor = if (
        item.status == GatheringStatus.URGENT || item.status == GatheringStatus.NEARLY_DONE
    ) RadarOrange else OliveGreen

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "${formatGatheringAmount(item.totalCollected)} ₴ ",
                    fontFamily = Montserrat,
                    fontWeight = FontWeight.Bold,
                    fontSize = amountFontSize,
                    color = CharcoalDark
                )
                Text(
                    text = stringResource(R.string.gatherings_progress_of, formatGatheringAmount(item.targetAmount)),
                    fontFamily = Montserrat,
                    fontSize = 12.sp,
                    color = DeepSage
                )
            }
            if (showPercentage) {
                Text(
                    text = "${item.progressPercentage}%",
                    fontFamily = Montserrat,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = progressColor
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { item.progressPercentage / 100f },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = progressColor,
            trackColor = Color(0xFFE5E7EB),
            drawStopIndicator = {}
        )
    }
}

@Composable
fun GatheringPhotoPickerSection(
    existingPhotos: List<GatheringPhoto>,
    selectedPhotos: List<Uri>,
    enabled: Boolean,
    error: String?,
    onAddClick: () -> Unit,
    onRemoveExisting: (Int) -> Unit,
    onRemoveSelected: (Uri) -> Unit
) {
    val photoCount = existingPhotos.size + selectedPhotos.size
    val tileShape = RoundedCornerShape(12.dp)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = stringResource(R.string.common_photos_counter, photoCount),
            fontFamily = Montserrat,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = CharcoalDark
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (photoCount < 5) {
                Surface(
                    onClick = onAddClick,
                    enabled = enabled,
                    shape = tileShape,
                    color = Color(0xFFFAFAFA),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (error != null) MaterialTheme.colorScheme.error else BorderSand
                    ),
                    modifier = Modifier.size(84.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddPhotoAlternate,
                            contentDescription = stringResource(R.string.common_add_photo),
                            tint = if (enabled) OliveGreen else DeepSage.copy(alpha = 0.5f),
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.common_add),
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            color = if (enabled) OliveGreen else DeepSage.copy(alpha = 0.5f)
                        )
                    }
                }
            }

            existingPhotos.forEach { photo ->
                GatheringPhotoTile(
                    model = photo.url.toGatheringPhotoUrl(),
                    contentDescription = stringResource(R.string.gatherings_photo_cd),
                    enabled = enabled,
                    onRemove = { onRemoveExisting(photo.id) }
                )
            }

            selectedPhotos.forEach { uri ->
                GatheringPhotoTile(
                    model = uri,
                    contentDescription = stringResource(R.string.common_selected_photo),
                    enabled = enabled,
                    onRemove = { onRemoveSelected(uri) }
                )
            }
        }
        error?.let {
            Text(
                text = it,
                fontFamily = Montserrat,
                color = MaterialTheme.colorScheme.error,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun GatheringPhotoTile(
    model: Any,
    contentDescription: String,
    enabled: Boolean,
    onRemove: () -> Unit
) {
    val tileShape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .size(84.dp)
            .clip(tileShape)
            .border(1.dp, BorderSand, tileShape)
    ) {
        SubcomposeAsyncImage(
            model = model,
            contentDescription = contentDescription,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        IconButton(
            onClick = onRemove,
            enabled = enabled,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(22.dp)
                .background(CharcoalDark.copy(alpha = 0.65f), CircleShape)
        ) {
            Icon(
                Icons.Default.Close,
                contentDescription = stringResource(R.string.common_remove_photo),
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

private fun String.toGatheringPhotoUrl(): String =
    if (startsWith("http")) this else "https://helpradar-abbbbf5bc2d0.herokuapp.com$this"

@Composable
fun GatheringJarLinkRow(
    jarUrl: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 12.sp,
    iconButtonSize: Dp = 36.dp,
    iconSize: Dp = 16.dp
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val jarCopiedMessage = stringResource(R.string.gatherings_jar_copied)

    val fullJarUrl = remember(jarUrl) {
        if (jarUrl.startsWith("http://") || jarUrl.startsWith("https://")) {
            jarUrl
        } else {
            "https://$jarUrl"
        }
    }
    val displayJarUrl = remember(jarUrl) {
        jarUrl.removePrefix("https://").removePrefix("http://")
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        IconButton(
            onClick = {
                clipboardManager.setText(AnnotatedString(fullJarUrl))
                Toast.makeText(context, jarCopiedMessage, Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.size(iconButtonSize)
        ) {
            Icon(
                imageVector = Icons.Default.ContentCopy,
                contentDescription = stringResource(R.string.gatherings_copy_jar_cd),
                tint = DeepSage,
                modifier = Modifier.size(iconSize)
            )
        }

        Text(
            text = displayJarUrl,
            fontFamily = Montserrat,
            fontSize = fontSize,
            color = DeepSage,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(6.dp))
                .clickable {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(fullJarUrl)))
                }
                .padding(vertical = 4.dp)
        )
    }
}

@Composable
fun GatheringAskButton(
    gatheringId: Int,
    authorId: Int,
    chatRepository: ChatRepository,
    onOpenChat: (String) -> Unit,
    modifier: Modifier = Modifier,
    showIcon: Boolean = false
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var isOpeningChat by remember { mutableStateOf(false) }

    OutlinedButton(
        onClick = {
            if (isOpeningChat || authorId <= 0) return@OutlinedButton
            coroutineScope.launch {
                isOpeningChat = true
                when (
                    val res = chatRepository.openDialogue(
                        gatheringId = gatheringId,
                        otherUserId = authorId
                    )
                ) {
                    is Resource.Success -> onOpenChat(res.data)
                    is Resource.Error -> Toast.makeText(
                        context,
                        res.uiText.asString(context),
                        Toast.LENGTH_SHORT
                    ).show()
                }
                isOpeningChat = false
            }
        },
        enabled = !isOpeningChat,
        shape = CircleShape,
        border = BorderStroke(1.2.dp, OliveGreen),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = OliveGreen),
        contentPadding = PaddingValues(horizontal = 10.dp),
        modifier = modifier
    ) {
        if (isOpeningChat) {
            CircularProgressIndicator(
                color = OliveGreen,
                strokeWidth = 2.dp,
                modifier = Modifier.size(16.dp)
            )
        } else {
            if (showIcon) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Chat,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = stringResource(R.string.gatherings_ask),
                fontFamily = Montserrat,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = OliveGreen,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}