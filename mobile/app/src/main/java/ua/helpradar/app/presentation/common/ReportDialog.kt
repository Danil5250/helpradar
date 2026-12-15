package ua.helpradar.app.presentation.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import ua.helpradar.app.R
import ua.helpradar.app.ui.theme.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportTargetDialog(
    title: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (reasonCode: String, comment: String?) -> Unit
) {
    var selectedReason by remember { mutableStateOf<String?>(null) }
    var commentText by remember { mutableStateOf("") }

    val reasons = listOf(
        "Fraud" to stringResource(R.string.chat_reason_fraud),
        "Spam" to stringResource(R.string.chat_reason_spam),
        "OffensiveContent" to stringResource(R.string.chat_reason_offensive),
        "PersonalDataViolation" to stringResource(R.string.report_reason_personal_data),
        "Other" to stringResource(R.string.chat_reason_other)
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFFFAF8F2),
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
                        text = title,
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
                    text = stringResource(R.string.report_dialog_hint),
                    fontFamily = Montserrat,
                    fontSize = 13.sp,
                    color = DeepSage,
                    lineHeight = 18.sp
                )

                Text(
                    text = stringResource(R.string.report_reason_label),
                    fontFamily = Montserrat,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = CharcoalDark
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
                            color = if (isSelected) Color(0xFFE7E8D8) else Color.White,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isSelected) OliveGreen else BorderSand
                            ),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(enabled = !isSubmitting) {
                                    selectedReason = code
                                }
                        ) {
                            Text(
                                text = label,
                                fontFamily = Montserrat,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                color = CharcoalDark,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = CharcoalDark)) {
                            append(stringResource(R.string.report_comment_label))
                        }
                        append(" ")
                        withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = DeepSage)) {
                            append(stringResource(R.string.chat_block_reason_optional))
                        }
                    },
                    fontFamily = Montserrat,
                    fontSize = 13.sp
                )

                OutlinedTextField(
                    value = commentText,
                    onValueChange = { if (it.length <= 500) commentText = it },
                    enabled = !isSubmitting,
                    textStyle = TextStyle(fontFamily = Montserrat, fontSize = 13.sp, color = CharcoalDark),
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
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                        focusedBorderColor = OliveGreen,
                        unfocusedBorderColor = BorderSand
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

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
                            val reason = selectedReason ?: return@Button
                            onSubmit(reason, commentText)
                        },
                        enabled = !isSubmitting && selectedReason != null,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = OliveGreen,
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
                                text = stringResource(R.string.report_send_btn),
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