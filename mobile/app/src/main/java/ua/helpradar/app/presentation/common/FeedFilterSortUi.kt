package ua.helpradar.app.presentation.common

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ua.helpradar.app.R
import ua.helpradar.app.data.network.dto.CategoryDto
import ua.helpradar.app.ui.theme.*
import ua.helpradar.app.util.CategoryLocalization
import kotlin.math.roundToInt

private val CommonInactiveTabText = Color(0xFF849084)
private val SegmentedTrackBg = Color(0xFFEDF1EB)

@Composable
fun ScreenTopBar(
    title: String,
    unreadChatCount: Int,
    avatarUrl: String?,
    fallbackLetter: String,
    onMenuClick: () -> Unit,
    onProfileClick: () -> Unit
) {
    Surface(color = DesertSand, shadowElevation = 0.dp) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(onClick = onMenuClick) {
                        Box(contentAlignment = Alignment.TopEnd) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = stringResource(R.string.common_menu),
                                tint = OliveGreen
                            )
                            if (unreadChatCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .offset(x = 2.dp, y = (-2).dp)
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF2563EB))
                                        .border(1.5.dp, DesertSand, CircleShape)
                                )
                            }
                        }
                    }
                    Text(
                        text = title,
                        fontFamily = Montserrat,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = OliveGreen
                    )
                }
                UserAvatarBadge(
                    avatarUrl = avatarUrl,
                    fallbackLetter = fallbackLetter,
                    onClick = onProfileClick
                )
            }
            HorizontalDivider(color = BorderSand.copy(alpha = 0.6f), thickness = 1.dp)
        }
    }
}

@Composable
fun FeedSearchField(
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        textStyle = TextStyle(
            fontFamily = Montserrat,
            fontSize = 14.sp,
            color = CharcoalDark
        ),
        placeholder = {
            Text(
                text = placeholder,
                fontFamily = Montserrat,
                color = PlaceholderSage,
                fontSize = 14.sp
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = CommonInactiveTabText
            )
        },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Color.White,
            unfocusedContainerColor = Color.White,
            focusedBorderColor = OliveGreen,
            unfocusedBorderColor = Color.Transparent
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    )
}

@Composable
fun UrgentOptionCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFFBFCFA),
        border = BorderStroke(1.dp, RadarOrange.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = CheckboxDefaults.colors(checkedColor = RadarOrange)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    fontFamily = Montserrat,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = RadarOrange
                )
                Text(
                    text = subtitle,
                    fontFamily = Montserrat,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    color = RadarOrange.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
fun SegmentedTabsRow(
    tabs: List<Pair<String, Boolean>>,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = SegmentedTrackBg,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(43.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { index, (label, isSelected) ->
                SegmentedTabItem(
                    label = label,
                    isSelected = isSelected,
                    modifier = Modifier.weight(1f),
                    onClick = { onTabSelected(index) }
                )
            }
        }
    }
}

@Composable
fun SegmentedTabItem(
    label: String,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isSelected) OliveGreen else Color.Transparent,
        shadowElevation = if (isSelected) 2.dp else 0.dp,
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 6.dp)
        ) {
            Text(
                text = label,
                fontFamily = Montserrat,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = if (isSelected) Color.White else CommonInactiveTabText,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun <T> FilterAndSortBar(
    activeFiltersCount: Int,
    onOpenFilters: () -> Unit,
    sortOptions: List<T>,
    selectedSort: T,
    isNonDefaultSort: Boolean,
    sortLabelProvider: @Composable (T) -> String,
    onSortSelected: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    var isSortMenuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val hasActiveFilters = activeFiltersCount > 0
        Surface(
            shape = RoundedCornerShape(11.dp),
            color = if (hasActiveFilters) Color(0xFFEEF2E0) else Color.White,
            border = BorderStroke(1.dp, if (hasActiveFilters) OliveGreen else BorderSand),
            modifier = Modifier
                .weight(1f)
                .height(42.dp)
                .clip(RoundedCornerShape(11.dp))
                .clickable { onOpenFilters() }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = null,
                    tint = if (hasActiveFilters) OliveGreen else CharcoalDark,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.filter_title),
                    fontFamily = Montserrat,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = if (hasActiveFilters) OliveGreen else CharcoalDark
                )
                if (hasActiveFilters) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(shape = CircleShape, color = OliveGreen) {
                        Text(
                            text = activeFiltersCount.toString(),
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            Surface(
                shape = RoundedCornerShape(11.dp),
                color = if (isNonDefaultSort) Color(0xFFEEF2E0) else Color.White,
                border = BorderStroke(1.dp, if (isNonDefaultSort) OliveGreen else BorderSand),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .clickable { isSortMenuExpanded = true }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Sort,
                        contentDescription = null,
                        tint = if (isNonDefaultSort) OliveGreen else CharcoalDark,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isNonDefaultSort) sortLabelProvider(selectedSort) else stringResource(R.string.sort_label),
                        fontFamily = Montserrat,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = if (isNonDefaultSort) OliveGreen else CharcoalDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = if (isNonDefaultSort) OliveGreen else DeepSage,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            DropdownMenu(
                expanded = isSortMenuExpanded,
                onDismissRequest = { isSortMenuExpanded = false }
            ) {
                sortOptions.forEach { option ->
                    val selected = selectedSort == option
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = sortLabelProvider(option),
                                fontFamily = Montserrat,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 13.sp,
                                color = if (selected) OliveGreen else CharcoalDark
                            )
                        },
                        trailingIcon = if (selected) {
                            {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = OliveGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else null,
                        onClick = {
                            isSortMenuExpanded = false
                            onSortSelected(option)
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RightFilterDrawer(
    isOpen: Boolean,
    ownItemsLabel: String,
    onlyMine: Boolean,
    onOnlyMineChange: (Boolean) -> Unit,
    categories: List<CategoryDto>,
    selectedCategory: String?,
    onCategoryChange: (String?) -> Unit,
    onReset: () -> Unit,
    onApply: () -> Unit,
    onDismiss: () -> Unit,
    extraContent: (@Composable ColumnScope.() -> Unit)? = null
) {
    val progress by animateFloatAsState(
        targetValue = if (isOpen) 1f else 0f,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "right_filter_drawer_progress"
    )
    if (progress <= 0f) return

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f * progress))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(315.dp)
                .fillMaxHeight()
                .offset {
                    IntOffset(
                        x = (315.dp.toPx() * (1f - progress)).roundToInt(),
                        y = 0
                    )
                }
                .clip(RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp))
                .background(DesertSand)
                .border(1.dp, BorderSand, RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            tint = OliveGreen,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.filter_title),
                            fontFamily = KharkivTone,
                            fontSize = 19.sp,
                            color = CharcoalDark
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.filter_close_cd), tint = CharcoalDark)
                    }
                }

                HorizontalDivider(color = BorderSand.copy(alpha = 0.6f), thickness = 1.dp)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.filter_authorship),
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = CharcoalDark
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (onlyMine) Color(0xFFEEF2E0) else Color.White,
                            border = BorderStroke(1.dp, if (onlyMine) OliveGreen else BorderSand),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onOnlyMineChange(!onlyMine) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        tint = if (onlyMine) OliveGreen else DeepSage,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = ownItemsLabel,
                                        fontFamily = Montserrat,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        color = CharcoalDark
                                    )
                                }
                                Checkbox(
                                    checked = onlyMine,
                                    onCheckedChange = onOnlyMineChange,
                                    colors = CheckboxDefaults.colors(checkedColor = OliveGreen)
                                )
                            }
                        }
                    }

                    extraContent?.invoke(this)

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.filter_category),
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = CharcoalDark
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterPillChip(
                                text = stringResource(R.string.filter_all_categories),
                                selected = selectedCategory == null,
                                onClick = { onCategoryChange(null) }
                            )
                            categories.forEach { category ->
                                val isSelected = selectedCategory == category.name
                                FilterPillChip(
                                    text = CategoryLocalization.localize(category.name, category.id),
                                    selected = isSelected,
                                    onClick = { onCategoryChange(if (isSelected) null else category.name) }
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = BorderSand.copy(alpha = 0.6f), thickness = 1.dp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onReset,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, BorderSand),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.filter_reset),
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = CharcoalDark
                        )
                    }
                    Button(
                        onClick = onApply,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = OliveGreen),
                        modifier = Modifier
                            .weight(1.2f)
                            .height(44.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.filter_apply),
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FilterPillChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = if (selected) OliveGreen else Color.White,
        border = BorderStroke(1.dp, if (selected) OliveGreen else BorderSand),
        modifier = Modifier
            .height(34.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp)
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