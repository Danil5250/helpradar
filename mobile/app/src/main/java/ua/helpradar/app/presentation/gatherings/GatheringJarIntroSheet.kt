package ua.helpradar.app.presentation.gatherings

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ua.helpradar.app.R
import ua.helpradar.app.ui.theme.*

object GatheringJarIntroPrefs {
    private const val PREFS_NAME = "helpradar_gathering_intro"
    private const val KEY_PREFIX = "seen_jar_intro_user_"

    fun hasSeen(context: Context, userId: Int?): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = "$KEY_PREFIX${userId ?: "guest"}"
        return prefs.getBoolean(key, false)
    }

    fun markSeen(context: Context, userId: Int?) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = "$KEY_PREFIX${userId ?: "guest"}"
        prefs.edit().putBoolean(key, true).apply()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GatheringJarIntroBottomSheet(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.gathering_intro_title),
                        fontFamily = KharkivTone,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        color = CharcoalDark
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.gathering_intro_subtitle),
                        fontFamily = Montserrat,
                        fontSize = 13.sp,
                        color = DeepSage
                    )
                }

                TextButton(
                    onClick = onDismiss,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.common_close),
                        fontFamily = Montserrat,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = Color(0xFFB71C1C)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color.White,
                border = BorderStroke(1.dp, RadarOrange.copy(alpha = 0.75f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = stringResource(R.string.gathering_intro_card_title),
                        fontFamily = Montserrat,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = CharcoalDark,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = stringResource(R.string.gathering_intro_card_desc),
                        fontFamily = Montserrat,
                        fontSize = 13.sp,
                        color = DeepSage,
                        lineHeight = 19.sp
                    )

                    IntroStepCard(number = "1") {
                        Text(
                            text = buildAnnotatedString {
                                append(stringResource(R.string.gathering_intro_step_1_prefix))
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = CharcoalDark)) {
                                    append(stringResource(R.string.gathering_intro_step_1_bold))
                                }
                                append(stringResource(R.string.gathering_intro_step_1_suffix))
                            },
                            fontFamily = Montserrat,
                            fontSize = 13.sp,
                            color = CharcoalDark,
                            lineHeight = 19.sp
                        )
                    }

                    IntroStepCard(number = "2") {
                        Text(
                            text = buildAnnotatedString {
                                append(stringResource(R.string.gathering_intro_step_2_prefix))
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = CharcoalDark)) {
                                    append(stringResource(R.string.gathering_intro_step_2_url))
                                }
                            },
                            fontFamily = Montserrat,
                            fontSize = 13.sp,
                            color = CharcoalDark,
                            lineHeight = 19.sp
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFFFF4E5),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .fillMaxHeight()
                                    .background(RadarOrange)
                            )
                            Text(
                                text = stringResource(R.string.gathering_intro_warning),
                                fontFamily = Montserrat,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp,
                                color = Color(0xFF9C4A00),
                                lineHeight = 18.sp,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Button(
                        onClick = onConfirm,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RadarOrange,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.gathering_intro_confirm),
                            fontFamily = Montserrat,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IntroStepCard(
    number: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFFF3EFE6),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(OliveGreen),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = number,
                    fontFamily = Montserrat,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = Color.White
                )
            }
            Box(modifier = Modifier.weight(1f)) {
                content()
            }
        }
    }
}