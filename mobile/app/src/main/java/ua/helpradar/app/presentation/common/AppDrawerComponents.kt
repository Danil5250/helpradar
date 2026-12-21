package ua.helpradar.app.presentation.common

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import ua.helpradar.app.R
import ua.helpradar.app.ui.theme.BorderSand
import ua.helpradar.app.ui.theme.CharcoalDark
import ua.helpradar.app.ui.theme.DesertSand
import ua.helpradar.app.ui.theme.Montserrat
import ua.helpradar.app.ui.theme.OliveGreen
import kotlin.math.roundToInt

fun resolveFullAvatarUrl(rawUrl: String?): String? {
    val raw = rawUrl?.trim()
    return if (!raw.isNullOrBlank() && !raw.contains("default")) {
        if (raw.startsWith("http")) raw else "https://helpradar-abbbbf5bc2d0.herokuapp.com$raw"
    } else null
}

@Composable
fun AppNavigationDrawer(
    isOpen: Boolean,
    selectedItem: String,
    avatarUrl: String?,
    fallbackLetter: String,
    unreadChatCount: Int,
    onClose: () -> Unit,
    onMapClick: () -> Unit,
    onAnnouncementsClick: () -> Unit,
    onGatheringsClick: () -> Unit,
    onChatClick: () -> Unit,
    onProfileClick: () -> Unit,
    onSignOutClick: () -> Unit
) {
    val drawerProgress by animateFloatAsState(
        targetValue = if (isOpen) 1f else 0f,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "drawer_progress"
    )
    var currentSelection by remember(selectedItem) { mutableStateOf(selectedItem) }

    if (drawerProgress > 0f) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f * drawerProgress))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClose
                )
        )
        Box(
            modifier = Modifier
                .width(300.dp)
                .fillMaxHeight()
                .offset {
                    val drawerWidthPx = 300.dp.toPx()
                    IntOffset(
                        x = (-drawerWidthPx * (1f - drawerProgress)).roundToInt(),
                        y = 0
                    )
                }
                .clip(RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp))
                .background(DesertSand)
                .border(
                    width = 1.dp,
                    color = BorderSand,
                    shape = RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp)
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = onClose) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.nav_close_menu),
                            tint = CharcoalDark
                        )
                    }
                    Image(
                        painter = painterResource(id = R.drawable.logo_radar),
                        contentDescription = stringResource(R.string.app_logo_cd),
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    UserAvatarBadge(
                        avatarUrl = avatarUrl,
                        fallbackLetter = fallbackLetter,
                        onClick = {
                            onClose()
                            onProfileClick()
                        }
                    )
                }
                HorizontalDivider(color = BorderSand.copy(alpha = 0.5f), thickness = 1.dp)
                Spacer(modifier = Modifier.height(16.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DrawerItem(
                        icon = Icons.Default.LocationOn,
                        title = stringResource(R.string.nav_map),
                        isSelected = currentSelection == "Map",
                        onClick = {
                            currentSelection = "Map"
                            onClose()
                            onMapClick()
                        }
                    )
                    DrawerItem(
                        icon = Icons.Default.Search,
                        title = stringResource(R.string.nav_announcements),
                        isSelected = currentSelection == "Announcements",
                        onClick = {
                            currentSelection = "Announcements"
                            onClose()
                            onAnnouncementsClick()
                        }
                    )
                    DrawerItem(
                        icon = Icons.Default.Event,
                        title = stringResource(R.string.nav_gatherings),
                        isSelected = currentSelection == "Gatherings",
                        onClick = {
                            currentSelection = "Gatherings"
                            onClose()
                            onGatheringsClick()
                        }
                    )
                    DrawerItem(
                        icon = Icons.AutoMirrored.Filled.Chat,
                        title = stringResource(R.string.nav_chat),
                        isSelected = currentSelection == "Chat",
                        badgeCount = unreadChatCount,
                        onClick = {
                            currentSelection = "Chat"
                            onClose()
                            onChatClick()
                        }
                    )
                    DrawerItem(
                        icon = Icons.Default.Person,
                        title = stringResource(R.string.nav_profile),
                        isSelected = currentSelection == "Profile",
                        onClick = {
                            currentSelection = "Profile"
                            onClose()
                            onProfileClick()
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = BorderSand.copy(alpha = 0.5f), thickness = 1.dp)
                    Spacer(modifier = Modifier.height(6.dp))
                    DrawerLanguageSwitcher()
                    Spacer(modifier = Modifier.height(6.dp))
                    NavigationDrawerItem(
                        icon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.nav_sign_out),
                                fontFamily = Montserrat,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        selected = false,
                        onClick = {
                            onClose()
                            onSignOutClick()
                        },
                        colors = NavigationDrawerItemDefaults.colors(
                            unselectedContainerColor = Color.Transparent
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun UserAvatarBadge(
    avatarUrl: String?,
    fallbackLetter: String,
    size: Dp = 36.dp,
    fontSize: TextUnit = 13.sp,
    onClick: (() -> Unit)? = null
) {
    var isLoaded by remember(avatarUrl) { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(0xFFD5E0B5))
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
        contentAlignment = Alignment.Center
    ) {
        if (!isLoaded) {
            Text(
                text = fallbackLetter,
                fontFamily = Montserrat,
                fontWeight = FontWeight.Bold,
                color = OliveGreen,
                fontSize = fontSize
            )
        }
        if (avatarUrl != null) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = stringResource(R.string.common_avatar),
                contentScale = ContentScale.Crop,
                onSuccess = { isLoaded = true },
                onError = { isLoaded = false },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun DrawerItem(
    icon: ImageVector,
    title: String,
    isSelected: Boolean,
    badgeCount: Int = 0,
    onClick: () -> Unit
) {
    NavigationDrawerItem(
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isSelected) Color.White else CharcoalDark
            )
        },
        label = {
            Text(
                text = title,
                fontFamily = Montserrat,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) Color.White else CharcoalDark
            )
        },
        badge = if (badgeCount > 0) {
            {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF2563EB)
                ) {
                    Text(
                        text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                        fontFamily = Montserrat,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        } else null,
        selected = isSelected,
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        colors = NavigationDrawerItemDefaults.colors(
            selectedContainerColor = OliveGreen,
            unselectedContainerColor = Color.Transparent
        ),
        modifier = Modifier.height(48.dp)
    )
}