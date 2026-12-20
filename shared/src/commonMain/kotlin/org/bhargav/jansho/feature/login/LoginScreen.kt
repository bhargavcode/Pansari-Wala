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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.unit.dp
import org.bhargav.jansho.designsystem.JanshoScreen
import org.bhargav.jansho.designsystem.OtpCodeField
import org.bhargav.jansho.designsystem.OutlinedTextField
import org.bhargav.jansho.designsystem.ResendOtpButton
import org.bhargav.jansho.designsystem.WindowWidthClass
import org.bhargav.jansho.designsystem.handleErrorBannerAction
import org.bhargav.jansho.ui.toErrorBanner
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.bhargav.jansho.generated.resources.Res
import org.bhargav.jansho.generated.resources.action_verify_otp
import org.bhargav.jansho.generated.resources.app_name
import org.bhargav.jansho.generated.resources.app_tagline_login
import org.bhargav.jansho.generated.resources.login_as_master
import org.bhargav.jansho.generated.resources.login_as_pos
import org.bhargav.jansho.generated.resources.login_master_otp_cancel
import org.bhargav.jansho.generated.resources.login_phone
import org.bhargav.jansho.generated.resources.login_proceed
import org.bhargav.jansho.generated.resources.login_register_prompt
import org.bhargav.jansho.generated.resources.login_register_shop
import org.bhargav.jansho.generated.resources.login_send_otp
import org.bhargav.jansho.generated.resources.login_sign_in_as
import org.bhargav.jansho.generated.resources.login_subtitle
import org.bhargav.jansho.generated.resources.login_welcome
import org.bhargav.jansho.generated.resources.otp_sent_to
import org.bhargav.jansho.util.AppConstants

@OptIn(ExperimentalMaterial3Api::class)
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
            LoginEvent.Register -> {
                viewModel.consumeEvent()
                onRegisterShop()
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
        if (uiState.showRoleSheet) {
            ModalBottomSheet(onDismissRequest = viewModel::dismissRoleSheet) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(Res.string.login_sign_in_as),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = uiState.signInAsMaster, onCheckedChange = viewModel::onSignInAsMaster)
                        Text(stringResource(Res.string.login_as_master))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = uiState.signInAsPos, onCheckedChange = viewModel::onSignInAsPos)
                        Text(stringResource(Res.string.login_as_pos))
                    }
                    Button(
                        onClick = viewModel::onLoginClick,
                        enabled = !uiState.isLoading && (uiState.signInAsMaster || uiState.signInAsPos),
                        modifier = Modifier.fillMaxWidth().height(52.dp).padding(bottom = 16.dp),
                    ) {
                        Text(stringResource(Res.string.login_proceed))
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

            if (uiState.otpSent) {
                Text(
                    text = stringResource(Res.string.otp_sent_to, uiState.maskedPhone),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(bottom = 16.dp),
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
                    onClick = viewModel::onResendOtp,
                    modifier = Modifier.align(Alignment.End),
                )
                Button(
                    onClick = viewModel::onLoginClick,
                    enabled = !uiState.isLoading && uiState.otpCode.length == AppConstants.OTP_LENGTH,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    if (uiState.isLoading) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(22.dp),
                        )
                    } else {
                        Text(stringResource(Res.string.action_verify_otp))
                    }
                }
                TextButton(
                    onClick = viewModel::onCancelOtp,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text(stringResource(Res.string.login_master_otp_cancel))
                }
            } else {
                OutlinedTextField(
                    value = uiState.phone,
                    onValueChange = viewModel::onPhoneChange,
                    label = { Text(stringResource(Res.string.login_phone)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { viewModel.onLoginClick() }),
                )
                Button(
                    onClick = viewModel::onLoginClick,
                    enabled = !uiState.isLoading,
                    modifier = Modifier.fillMaxWidth().height(52.dp).padding(top = 16.dp),
                ) {
                    if (uiState.isLoading) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(22.dp),
                        )
                    } else {
                        Text(stringResource(Res.string.login_send_otp))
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
