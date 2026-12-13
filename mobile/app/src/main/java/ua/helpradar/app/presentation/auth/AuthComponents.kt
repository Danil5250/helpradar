package ua.helpradar.app.presentation.auth

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import ua.helpradar.app.R
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ua.helpradar.app.ui.theme.*

internal val authTextFieldShape = RoundedCornerShape(12.dp)

@Composable
internal fun authTextFieldStyle() = TextStyle(
    fontFamily = Montserrat,
    fontSize = 15.sp,
    color = CharcoalDark
)

@Composable
internal fun authTextFieldColors(hasError: Boolean) = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = Color.White.copy(alpha = 0.8f),
    unfocusedContainerColor = Color.White.copy(alpha = 0.8f),
    disabledContainerColor = Color.White.copy(alpha = 0.5f),
    focusedBorderColor = if (hasError) MaterialTheme.colorScheme.error else OliveGreen,
    unfocusedBorderColor = if (hasError) MaterialTheme.colorScheme.error else DeepSage.copy(alpha = 0.6f),
    focusedTextColor = CharcoalDark,
    unfocusedTextColor = CharcoalDark,
    disabledTextColor = Color.Gray
)

@Composable
internal fun AuthHeader(
    @DrawableRes logoResId: Int,
    title: String,
    subtitle: String,
    subtitleHorizontalPadding: Dp = 16.dp
) {
    Image(
        painter = painterResource(id = logoResId),
        contentDescription = stringResource(R.string.app_logo_cd),
        modifier = Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(14.dp))
    )

    Spacer(modifier = Modifier.height(16.dp))

    Text(
        text = title,
        fontFamily = KharkivTone,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        color = CharcoalDark,
        textAlign = TextAlign.Center
    )

    Spacer(modifier = Modifier.height(6.dp))

    Text(
        text = subtitle,
        fontFamily = Montserrat,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = DeepSage,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = subtitleHorizontalPadding)
    )
}

@Composable
internal fun AuthLabel(text: String) {
    Text(
        text = text,
        fontFamily = Montserrat,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        color = CharcoalDark,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
    )
}

@Composable
internal fun AuthInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    errorMessage: String? = null,
    isPassword: Boolean = false,
    isPasswordVisible: Boolean = false,
    onTogglePassword: (() -> Unit)? = null,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = authTextFieldStyle(),
            placeholder = {
                Text(
                    text = placeholder,
                    fontFamily = Montserrat,
                    color = PlaceholderSage,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Normal
                )
            },
            singleLine = true,
            visualTransformation = if (isPassword && !isPasswordVisible) {
                PasswordVisualTransformation()
            } else {
                VisualTransformation.None
            },
            trailingIcon = if (isPassword && onTogglePassword != null) {
                {
                    IconButton(onClick = onTogglePassword) {
                        Icon(
                            imageVector = if (isPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            contentDescription = null,
                            tint = DeepSage
                        )
                    }
                }
            } else null,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            shape = authTextFieldShape,
            colors = authTextFieldColors(hasError = errorMessage != null),
            modifier = Modifier.fillMaxWidth()
        )
        if (errorMessage != null) {
            Text(
                text = errorMessage,
                fontFamily = Montserrat,
                color = MaterialTheme.colorScheme.error,
                fontSize = 12.sp,
                modifier = Modifier.padding(start = 6.dp, top = 2.dp)
            )
        }
    }
}

@Composable
internal fun AuthPrimaryButton(
    text: String,
    isLoading: Boolean,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = !isLoading,
        colors = ButtonDefaults.buttonColors(containerColor = OliveGreen),
        shape = CircleShape,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .shadow(elevation = 2.dp, shape = CircleShape)
    ) {
        if (isLoading) {
            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
        } else {
            Text(
                text = text,
                fontFamily = Montserrat,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
    }
}

@Composable
internal fun AuthSwitchPrompt(
    promptText: String,
    actionText: String,
    bottomPadding: Dp = 32.dp,
    onActionClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = bottomPadding),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = promptText,
            fontFamily = Montserrat,
            color = DeepSage,
            fontSize = 15.sp
        )
        TextButton(
            onClick = onActionClick,
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 12.dp),
            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        ) {
            Text(
                text = actionText,
                fontFamily = Montserrat,
                color = OliveGreen,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                textDecoration = TextDecoration.Underline
            )
        }
    }
}