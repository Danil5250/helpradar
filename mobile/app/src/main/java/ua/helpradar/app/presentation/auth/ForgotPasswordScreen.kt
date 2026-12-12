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
import androidx.compose.ui.res.stringResource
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
                title = stringResource(R.string.auth_forgot_title),
                subtitle = if (state.isSubmitted) {
                    stringResource(R.string.auth_forgot_subtitle_sent)
                } else {
                    stringResource(R.string.auth_forgot_subtitle)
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
                        text = state.successMessage?.asString()
                            ?: stringResource(R.string.auth_forgot_check_inbox),
                        fontFamily = Montserrat,
                        color = CharcoalDark,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(16.dp)
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                AuthPrimaryButton(
                    text = stringResource(R.string.auth_forgot_back_to_login),
                    isLoading = false,
                    onClick = onNavigateBackToLogin
                )
            } else {
                AuthLabel(stringResource(R.string.auth_email_label))
                AuthInputField(
                    value = state.email,
                    onValueChange = viewModel::onEmailChange,
                    placeholder = stringResource(R.string.auth_email_placeholder),
                    keyboardType = KeyboardType.Email,
                    errorMessage = state.emailError?.asString()
                )

                state.generalError?.let {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = it.asString(),
                        fontFamily = Montserrat,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                AuthPrimaryButton(
                    text = stringResource(R.string.auth_forgot_send_link),
                    isLoading = state.isLoading,
                    onClick = viewModel::submitForgotPassword
                )

                Spacer(modifier = Modifier.height(22.dp))

                AuthSwitchPrompt(
                    promptText = stringResource(R.string.auth_forgot_remembered_prompt),
                    actionText = stringResource(R.string.auth_login_button),
                    bottomPadding = 32.dp,
                    onActionClick = onNavigateBackToLogin
                )
            }
        }
    }
}
