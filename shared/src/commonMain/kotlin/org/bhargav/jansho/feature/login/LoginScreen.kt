package org.bhargav.jansho.feature.login

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import org.bhargav.jansho.designsystem.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import org.bhargav.jansho.designsystem.JanshoScreen
import org.bhargav.jansho.designsystem.OtpCodeField
import org.bhargav.jansho.designsystem.ResendOtpButton
import org.bhargav.jansho.designsystem.WindowWidthClass
import org.bhargav.jansho.designsystem.handleErrorBannerAction
import org.bhargav.jansho.i18n.asString
import org.bhargav.jansho.ui.toErrorBanner
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.bhargav.jansho.generated.resources.Res
import org.bhargav.jansho.generated.resources.action_hide
import org.bhargav.jansho.generated.resources.action_show
import org.bhargav.jansho.generated.resources.app_name
import org.bhargav.jansho.generated.resources.app_tagline_login
import org.bhargav.jansho.generated.resources.login_register_prompt
import org.bhargav.jansho.generated.resources.login_register_shop
import org.bhargav.jansho.generated.resources.login_forgot_password
import org.bhargav.jansho.generated.resources.login_password
import org.bhargav.jansho.generated.resources.login_sign_in
import org.bhargav.jansho.generated.resources.login_subtitle
import org.bhargav.jansho.generated.resources.login_username
import org.bhargav.jansho.generated.resources.login_master_disable
import org.bhargav.jansho.generated.resources.login_master_enable
import org.bhargav.jansho.generated.resources.login_master_enabled
import org.bhargav.jansho.util.AppConstants
import org.bhargav.jansho.generated.resources.login_master_otp_cancel
import org.bhargav.jansho.generated.resources.login_master_otp_submit
import org.bhargav.jansho.generated.resources.login_master_otp_title
import org.bhargav.jansho.generated.resources.login_welcome
import org.bhargav.jansho.generated.resources.otp_sent_to

@Composable
fun LoginScreen(
    onLoginSuccess: () -> Unit,
    onMasterLoginSuccess: () -> Unit = onLoginSuccess,
    onRegisterShop: () -> Unit = {},
    viewModel: LoginViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val event by viewModel.events.collectAsState()

    LaunchedEffect(event) {
        when (event) {
            LoginEvent.Success -> {
                viewModel.consumeEvent()
                onLoginSuccess()
            }
            LoginEvent.MasterSuccess -> {
                viewModel.consumeEvent()
                onMasterLoginSuccess()
            }
            null -> Unit
        }
    }

    JanshoScreen(
        error = uiState.errorMessage.toErrorBanner(retryable = true),
        onErrorAction = {
            handleErrorBannerAction(it, onRetry = viewModel::onLoginClick, onDismiss = viewModel::dismissError)
        },
        isLoading = uiState.isLoading,
    ) {
    if (uiState.showForgotPassword) {
        ForgotPasswordSheet(
            initialUsername = uiState.identifier,
            onDismiss = viewModel::dismissForgotPassword,
            onDone = viewModel::onPasswordReset,
        )
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val widthClass = when {
            maxWidth < 600.dp -> WindowWidthClass.Compact
            maxWidth < 840.dp -> WindowWidthClass.Medium
            else -> WindowWidthClass.Expanded
        }
        when (widthClass) {
            WindowWidthClass.Compact, WindowWidthClass.Medium -> {
                LoginFormColumn(
                    uiState = uiState,
                    viewModel = viewModel,
                    onRegisterShop = onRegisterShop,
                    paneModifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(24.dp),
                )
            }
            WindowWidthClass.Expanded -> {
                Row(Modifier.fillMaxSize()) {
                    BrandPane(
                        paneModifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    LoginFormColumn(
                        uiState = uiState,
                        viewModel = viewModel,
                        onRegisterShop = onRegisterShop,
                        paneModifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.background)
                            .padding(48.dp),
                    )
                }
            }
        }
    }
    }
}

@Composable
private fun BrandPane(paneModifier: Modifier) {
    Box(
        modifier = paneModifier.background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp),
        ) {
            Text(
                text = stringResource(Res.string.app_name),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                text = stringResource(Res.string.app_tagline_login),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}

@Composable
private fun LoginFormColumn(
    uiState: LoginUiState,
    viewModel: LoginViewModel,
    onRegisterShop: () -> Unit,
    paneModifier: Modifier,
) {
    Column(
        modifier = paneModifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(),
        ) {
            Text(
                text = stringResource(Res.string.login_welcome),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(Res.string.login_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
            )

            if (uiState.masterLoginEnabled) {
                Text(
                    text = stringResource(Res.string.login_master_enabled),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(
                        if (uiState.masterLoginEnabled) Res.string.login_master_disable
                        else Res.string.login_master_enable,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                )
                Switch(
                    checked = uiState.masterLoginEnabled,
                    onCheckedChange = viewModel::onMasterLoginEnabledChange,
                    enabled = !uiState.isLoading && !uiState.masterOtp,
                )
            }

            if (uiState.masterOtp) {
                Text(
                    text = stringResource(Res.string.login_master_otp_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(Res.string.otp_sent_to, uiState.maskedPhone),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
                )
                OtpCodeField(
                    value = uiState.otpCode,
                    onValueChange = viewModel::onOtpChange,
                    enabled = !uiState.isLoading,
                    onDone = viewModel::onLoginClick,
                )
                ResendOtpButton(
                    resendInSec = uiState.resendInSec,
                    loading = uiState.isLoading,
                    onClick = viewModel::onResendMasterOtp,
                    modifier = Modifier.align(Alignment.End),
                )
                Button(
                    onClick = viewModel::onLoginClick,
                    enabled = !uiState.isLoading && uiState.otpCode.length == AppConstants.OTP_LENGTH,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                ) {
                    if (uiState.isLoading) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(22.dp),
                        )
                    } else {
                        Text(stringResource(Res.string.login_master_otp_submit))
                    }
                }
                TextButton(
                    onClick = viewModel::onCancelMasterOtp,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text(stringResource(Res.string.login_master_otp_cancel))
                }
            } else {
            OutlinedTextField(
                value = uiState.identifier,
                onValueChange = viewModel::onIdentifierChange,
                label = { Text(stringResource(Res.string.login_username)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next,
                ),
            )
            Box(modifier = Modifier.height(16.dp))
            OutlinedTextField(
                value = uiState.password,
                onValueChange = viewModel::onPasswordChange,
                label = { Text(stringResource(Res.string.login_password)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                visualTransformation = if (uiState.isPasswordVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    TextButton(onClick = viewModel::onTogglePasswordVisibility) {
                        Text(
                            stringResource(
                                if (uiState.isPasswordVisible) Res.string.action_hide
                                else Res.string.action_show,
                            ),
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = { viewModel.onLoginClick() },
                ),
            )

            TextButton(
                onClick = viewModel::onForgotPasswordClick,
                modifier = Modifier.align(Alignment.End),
            ) {
                Text(stringResource(Res.string.login_forgot_password))
            }
            uiState.notice?.let {
                Text(it.asString(), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
            }

            Button(
                onClick = viewModel::onLoginClick,
                enabled = !uiState.isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                if (uiState.isLoading) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                } else {
                    Text(stringResource(Res.string.login_sign_in))
                }
            }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(Res.string.login_register_prompt),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onRegisterShop) {
                    Text(stringResource(Res.string.login_register_shop), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
