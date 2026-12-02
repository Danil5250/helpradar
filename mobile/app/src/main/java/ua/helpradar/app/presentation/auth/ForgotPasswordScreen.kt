package ua.helpradar.app.presentation.auth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.helpradar.app.R
import ua.helpradar.app.ui.theme.*

@Composable
fun ForgotPasswordScreen(
    viewModel: ForgotPasswordViewModel = viewModel(),
    onNavigateBackToLogin: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    Scaffold(
        containerColor = DesertSand
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(32.dp))

            AuthHeader(
                logoResId = R.drawable.logo_radar,
                title = "Відновлення пароля",
                subtitle = if (state.isSubmitted) {
                    "Інструкції надіслано на вказану пошту"
                } else {
                    "Введіть адресу електронної пошти, пов'язану з вашим акаунтом, щоб отримати посилання для скидання пароля"
                },
                subtitleHorizontalPadding = 8.dp
            )

            Spacer(modifier = Modifier.height(28.dp))

            if (state.isSubmitted) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = state.successMessage ?: "Перевірте поштову скриньку.",
                        fontFamily = Montserrat,
                        color = CharcoalDark,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(16.dp)
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                AuthPrimaryButton(
                    text = "Повернутися до входу",
                    isLoading = false,
                    onClick = onNavigateBackToLogin
                )
            } else {
                AuthLabel("Електронна пошта")
                AuthInputField(
                    value = state.email,
                    onValueChange = viewModel::onEmailChange,
                    placeholder = "you@example.com",
                    keyboardType = KeyboardType.Email,
                    errorMessage = state.emailError
                )

                state.generalError?.let {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = it,
                        fontFamily = Montserrat,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                AuthPrimaryButton(
                    text = "Надіслати посилання",
                    isLoading = state.isLoading,
                    onClick = viewModel::submitForgotPassword
                )

                Spacer(modifier = Modifier.height(22.dp))

                AuthSwitchPrompt(
                    promptText = "Згадали пароль? ",
                    actionText = "Увійти",
                    bottomPadding = 32.dp,
                    onActionClick = onNavigateBackToLogin
                )
            }
        }
    }
}