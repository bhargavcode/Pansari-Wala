package org.bhargav.jansho.feature.delivery

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import org.bhargav.jansho.designsystem.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.bhargav.jansho.designsystem.OnboardingFormCard
import org.bhargav.jansho.designsystem.OnboardingHero
import org.bhargav.jansho.designsystem.OnboardingHighlight
import org.bhargav.jansho.designsystem.OtpCodeField
import org.bhargav.jansho.designsystem.JanshoLinkButton
import org.bhargav.jansho.designsystem.JanshoScreen
import org.bhargav.jansho.designsystem.ResendOtpButton
import org.bhargav.jansho.designsystem.handleErrorBannerAction
import org.bhargav.jansho.i18n.UiText
import org.bhargav.jansho.i18n.asString
import org.bhargav.jansho.media.PhotoUploadUi
import org.bhargav.jansho.media.rememberImageSourceLauncher
import org.bhargav.jansho.platform.LocationPermissionDeniedDialog
import org.bhargav.jansho.platform.OtpAutofillEffect
import org.bhargav.jansho.platform.PhoneNumberHintEffect
import org.bhargav.jansho.platform.RequestLocationPermission
import org.bhargav.jansho.platform.openAppLocationSettings
import org.bhargav.jansho.ui.toErrorBanner
import org.bhargav.jansho.util.AppConstants
import org.jetbrains.compose.resources.stringResource
import org.bhargav.jansho.generated.resources.Res
import org.bhargav.jansho.generated.resources.action_continue
import org.bhargav.jansho.generated.resources.action_use_current_location
import org.bhargav.jansho.generated.resources.action_verify_otp
import org.bhargav.jansho.generated.resources.field_address
import org.bhargav.jansho.generated.resources.field_email
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import org.bhargav.jansho.generated.resources.field_locality
import org.bhargav.jansho.generated.resources.reg_country
import org.bhargav.jansho.generated.resources.reg_state
import org.bhargav.jansho.generated.resources.reg_zip
import org.bhargav.jansho.generated.resources.field_name
import org.bhargav.jansho.generated.resources.field_phone
import org.bhargav.jansho.generated.resources.field_place_search
import org.bhargav.jansho.generated.resources.field_vehicle_photo
import org.bhargav.jansho.generated.resources.field_vehicle_reg
import org.bhargav.jansho.generated.resources.hint_address_pick_place
import org.bhargav.jansho.generated.resources.hint_vehicle_photo
import org.bhargav.jansho.generated.resources.onboarding_otp_heading
import org.bhargav.jansho.generated.resources.onboarding_phone_heading
import org.bhargav.jansho.generated.resources.onboarding_phone_subheading
import org.bhargav.jansho.generated.resources.onboarding_step_of
import org.bhargav.jansho.generated.resources.partner_action_login
import org.bhargav.jansho.generated.resources.partner_action_sign_up
import org.bhargav.jansho.generated.resources.partner_doc_dl
import org.bhargav.jansho.generated.resources.partner_doc_id
import org.bhargav.jansho.generated.resources.partner_login_prompt
import org.bhargav.jansho.generated.resources.partner_onboarding_highlight_earn
import org.bhargav.jansho.generated.resources.partner_onboarding_highlight_flexible
import org.bhargav.jansho.generated.resources.partner_onboarding_highlight_nearby
import org.bhargav.jansho.generated.resources.partner_onboarding_tagline
import org.bhargav.jansho.generated.resources.partner_onboarding_title
import org.bhargav.jansho.generated.resources.partner_profile_pic
import org.bhargav.jansho.generated.resources.partner_register_step_address
import org.bhargav.jansho.generated.resources.partner_register_step_details
import org.bhargav.jansho.generated.resources.partner_register_step_vehicle
import org.bhargav.jansho.generated.resources.partner_register_title
import org.bhargav.jansho.generated.resources.partner_signup_join
import org.bhargav.jansho.generated.resources.partner_verification_status

private const val REGISTER_FORM_STEPS = 3

@Composable
fun PartnerLoginScreen(
    onOtpSent: () -> Unit,
    onSignUp: () -> Unit,
    viewModel: PartnerLoginViewModel,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    JanshoScreen(
        error = state.error.toErrorBanner(),
        onErrorAction = {
            handleErrorBannerAction(it, onRetry = { viewModel.sendOtp(onOtpSent) }, onDismiss = viewModel::dismissError)
        },
        isLoading = state.loading,
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            OnboardingHero(
                title = stringResource(Res.string.partner_onboarding_title),
                tagline = stringResource(Res.string.partner_onboarding_tagline),
                heroEmoji = "🛵",
                floatingEmojis = listOf("📦", "📍", "💰", "🛍️", "⏱️", "🏪"),
                highlights = listOf(
                    OnboardingHighlight("💰", stringResource(Res.string.partner_onboarding_highlight_earn)),
                    OnboardingHighlight("⏰", stringResource(Res.string.partner_onboarding_highlight_flexible)),
                    OnboardingHighlight("📍", stringResource(Res.string.partner_onboarding_highlight_nearby)),
                ),
                startColor = MaterialTheme.colorScheme.primary,
                endColor = lerp(MaterialTheme.colorScheme.primary, Color.Black, 0.35f),
            )
            OnboardingFormCard {
                Text(
                    stringResource(Res.string.onboarding_phone_heading),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    stringResource(Res.string.onboarding_phone_subheading),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                PhoneNumberHintEffect(state.phone, viewModel::setPhone)
                OutlinedTextField(
                    value = state.phone,
                    onValueChange = viewModel::setPhone,
                    label = { Text(stringResource(Res.string.field_phone)) },
                    leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                )
                PartnerPrimaryButton(
                    text = stringResource(Res.string.partner_action_login),
                    onClick = { viewModel.sendOtp(onOtpSent) },
                    enabled = !state.loading && state.phone.length >= 10,
                )
                JanshoLinkButton(onClick = onSignUp, enabled = !state.loading, text = stringResource(Res.string.partner_signup_join))
            }
        }
    }
}

@Composable
fun PartnerLoginOtpScreen(
    onVerified: () -> Unit,
    onBack: () -> Unit,
    viewModel: PartnerLoginViewModel,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    OtpAutofillEffect(key = state.hint) { code ->
        viewModel.setOtp(code)
        viewModel.verify(onVerified)
    }
    PartnerOtpContent(
        hint = state.hint,
        otp = state.otp,
        loading = state.loading,
        resendInSec = state.resendInSec,
        error = state.error,
        onOtpChange = viewModel::setOtp,
        onVerify = { viewModel.verify(onVerified) },
        onResend = { viewModel.sendOtp() },
        onDismissError = viewModel::dismissError,
        onBack = onBack,
    )
}

@Composable
fun PartnerRegisterDetailsScreen(
    onNext: () -> Unit,
    onSignIn: () -> Unit,
    onBack: () -> Unit,
    viewModel: PartnerRegisterViewModel,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val attachProfile = rememberImageSourceLauncher(RegisterPhoto.PROFILE.feature) {
        viewModel.attachPhoto(RegisterPhoto.PROFILE, it)
    }
    RegisterStepScaffold(
        step = 1,
        stepTitle = stringResource(Res.string.partner_register_step_details),
        error = state.error,
        loading = state.loading,
        onDismissError = viewModel::dismissError,
        onBack = onBack,
    ) {
        val profileUpload = state.photoUploads[RegisterPhoto.PROFILE] ?: PhotoUploadUi()
        PartnerProfileCircle(
            imageUrl = state.profilePhoto,
            onClick = attachProfile,
            modifier = Modifier.align(Alignment.CenterHorizontally),
            showEditBadge = true,
            uploading = profileUpload.uploading,
            localPreviewBytes = profileUpload.previewBytes,
        )
        Text(
            stringResource(Res.string.partner_profile_pic),
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodySmall,
        )
        OutlinedTextField(state.name, viewModel::setName, label = { Text(stringResource(Res.string.field_name)) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(state.email, viewModel::setEmail, label = { Text(stringResource(Res.string.field_email)) }, modifier = Modifier.fillMaxWidth())
        PhoneNumberHintEffect(state.phone, viewModel::setPhone)
        OutlinedTextField(state.phone, viewModel::setPhone, label = { Text(stringResource(Res.string.field_phone)) }, modifier = Modifier.fillMaxWidth())
        PartnerPrimaryButton(
            text = stringResource(Res.string.action_continue),
            onClick = { viewModel.continueFromDetails(onNext) },
            enabled = !state.loading,
        )
        JanshoLinkButton(onClick = onSignIn, enabled = !state.loading, text = stringResource(Res.string.partner_login_prompt))
    }
}

@Composable
fun PartnerRegisterAddressScreen(
    onNext: () -> Unit,
    onBack: () -> Unit,
    viewModel: PartnerRegisterViewModel,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    RequestLocationPermission(
        trigger = state.requestLocationPermission,
        onConsumed = viewModel::consumeLocationPermissionRequest,
        onResult = viewModel::onLocationPermissionResult,
    )
    LocationPermissionDeniedDialog(
        visible = state.showLocationDeniedDialog,
        onRetry = viewModel::retryLocationPermission,
        onOpenSettings = {
            openAppLocationSettings()
            viewModel.dismissLocationDeniedDialog()
        },
        onDismiss = viewModel::dismissLocationDeniedDialog,
    )
    RegisterStepScaffold(
        step = 2,
        stepTitle = stringResource(Res.string.partner_register_step_address),
        error = state.error,
        loading = state.loading,
        onDismissError = viewModel::dismissError,
        onBack = onBack,
    ) {
        OutlinedTextField(
            value = state.placeQuery,
            onValueChange = viewModel::setPlaceQuery,
            label = { Text(stringResource(Res.string.field_place_search)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        state.predictions.forEach { prediction ->
            Text(
                prediction.description,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { viewModel.selectPlace(prediction.placeId) }
                    .padding(vertical = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        OutlinedTextField(
            value = state.address,
            onValueChange = viewModel::setAddress,
            label = { Text(stringResource(Res.string.field_address)) },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
        )
        OutlinedTextField(
            value = state.locality,
            onValueChange = viewModel::setLocality,
            label = { Text(stringResource(Res.string.field_locality)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = state.stateName,
                onValueChange = viewModel::setStateName,
                label = { Text(stringResource(Res.string.reg_state)) },
                modifier = Modifier.weight(1f),
                singleLine = true,
            )
            OutlinedTextField(
                value = state.pin,
                onValueChange = viewModel::setPin,
                label = { Text(stringResource(Res.string.reg_zip)) },
                modifier = Modifier.weight(1f),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        }
        OutlinedTextField(
            value = state.country,
            onValueChange = viewModel::setCountry,
            label = { Text(stringResource(Res.string.reg_country)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        Text(
            stringResource(Res.string.hint_address_pick_place),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = viewModel::requestLocationForAddress, enabled = !state.loading) {
            Text(stringResource(Res.string.action_use_current_location))
        }
        PartnerPrimaryButton(
            text = stringResource(Res.string.action_continue),
            onClick = { viewModel.continueFromAddress(onNext) },
            enabled = !state.loading,
        )
    }
}

@Composable
fun PartnerRegisterVehicleScreen(
    onOtpSent: () -> Unit,
    onBack: () -> Unit,
    viewModel: PartnerRegisterViewModel,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val attachDl = rememberImageSourceLauncher(RegisterPhoto.DL.feature) { viewModel.attachPhoto(RegisterPhoto.DL, it) }
    val attachVehicle = rememberImageSourceLauncher(RegisterPhoto.VEHICLE.feature) {
        viewModel.attachPhoto(RegisterPhoto.VEHICLE, it)
    }
    val attachId = rememberImageSourceLauncher(RegisterPhoto.ID.feature) { viewModel.attachPhoto(RegisterPhoto.ID, it) }
    RegisterStepScaffold(
        step = 3,
        stepTitle = stringResource(Res.string.partner_register_step_vehicle),
        error = state.error,
        loading = state.loading,
        onDismissError = viewModel::dismissError,
        onRetry = { viewModel.save(onOtpSent) },
        onBack = onBack,
    ) {
        OutlinedTextField(state.vehicleReg, viewModel::setVehicleReg, label = { Text(stringResource(Res.string.field_vehicle_reg)) }, modifier = Modifier.fillMaxWidth())
        PartnerDocumentRow(
            stringResource(Res.string.partner_doc_dl),
            state.dlPhoto,
            attachDl,
            upload = state.photoUploads[RegisterPhoto.DL] ?: PhotoUploadUi(),
        )
        Text(
            stringResource(Res.string.hint_vehicle_photo),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
        PartnerDocumentRow(
            stringResource(Res.string.field_vehicle_photo),
            state.vehiclePhoto,
            attachVehicle,
            upload = state.photoUploads[RegisterPhoto.VEHICLE] ?: PhotoUploadUi(),
        )
        PartnerDocumentRow(
            stringResource(Res.string.partner_doc_id),
            state.idPhoto,
            attachId,
            upload = state.photoUploads[RegisterPhoto.ID] ?: PhotoUploadUi(),
        )
        Text(stringResource(Res.string.partner_verification_status), fontWeight = FontWeight.SemiBold)
        PartnerVerificationBadge(verified = false)
        PartnerPrimaryButton(
            text = stringResource(Res.string.partner_action_sign_up),
            onClick = { viewModel.save(onOtpSent) },
            enabled = !state.loading,
        )
    }
}

@Composable
fun PartnerRegisterOtpScreen(
    onVerified: () -> Unit,
    onBack: () -> Unit,
    viewModel: PartnerRegisterViewModel,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    OtpAutofillEffect(key = state.hint) { code ->
        viewModel.setOtp(code)
        viewModel.verify(onVerified)
    }
    PartnerOtpContent(
        hint = state.hint,
        otp = state.otp,
        loading = state.loading,
        resendInSec = state.resendInSec,
        error = state.error,
        onOtpChange = viewModel::setOtp,
        onVerify = { viewModel.verify(onVerified) },
        onResend = { viewModel.save() },
        onDismissError = viewModel::dismissError,
        onBack = onBack,
    )
}

@Composable
private fun RegisterStepScaffold(
    step: Int,
    stepTitle: String,
    error: UiText?,
    loading: Boolean,
    onDismissError: () -> Unit,
    onBack: () -> Unit,
    onRetry: () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    JanshoScreen(
        topBar = { PartnerTopBar(title = stringResource(Res.string.partner_register_title), onBack = onBack) },
        error = error.toErrorBanner(),
        onErrorAction = { handleErrorBannerAction(it, onRetry = onRetry, onDismiss = onDismissError) },
        isLoading = loading,
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                stringResource(Res.string.onboarding_step_of, step, REGISTER_FORM_STEPS, stepTitle),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            content()
        }
    }
}

@Composable
private fun PartnerOtpContent(
    hint: UiText?,
    otp: String,
    loading: Boolean,
    resendInSec: Int,
    error: UiText?,
    onOtpChange: (String) -> Unit,
    onVerify: () -> Unit,
    onResend: () -> Unit,
    onDismissError: () -> Unit,
    onBack: () -> Unit,
) {
    JanshoScreen(
        topBar = { PartnerTopBar(title = stringResource(Res.string.onboarding_otp_heading), onBack = onBack) },
        error = error.toErrorBanner(),
        onErrorAction = { handleErrorBannerAction(it, onRetry = onResend, onDismiss = onDismissError) },
        isLoading = loading,
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            hint?.let {
                Text(it.asString(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OtpCodeField(value = otp, onValueChange = onOtpChange, enabled = !loading, onDone = onVerify)
            PartnerPrimaryButton(
                text = stringResource(Res.string.action_verify_otp),
                onClick = onVerify,
                enabled = !loading && otp.length == AppConstants.OTP_LENGTH,
            )
            ResendOtpButton(resendInSec = resendInSec, loading = loading, onClick = onResend)
        }
    }
}
