package org.bhargav.jansho.feature.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.bhargav.jansho.api.JanshoApi
import org.bhargav.jansho.api.ShopPartnerDto
import org.bhargav.jansho.api.ShopPartnerLedgerDto
import org.bhargav.jansho.api.ShopPartnerPayoutRequest
import org.bhargav.jansho.api.ShopPartnerRequest
import org.bhargav.jansho.api.ShopPartnerUpdateRequest
import org.bhargav.jansho.api.rethrowIfStructuredCancellation
import org.bhargav.jansho.designsystem.AppAlertDialog
import org.bhargav.jansho.designsystem.AppBottomSheet
import org.bhargav.jansho.designsystem.OtpStepController
import org.bhargav.jansho.designsystem.OtpStepSection
import org.bhargav.jansho.designsystem.OtpStepState
import org.bhargav.jansho.designsystem.OutlinedTextField
import org.bhargav.jansho.designsystem.SectionCard
import org.bhargav.jansho.domain.model.publicOrderNumber
import org.bhargav.jansho.feature.delivery.PartnerDocumentRow
import org.bhargav.jansho.i18n.UiText
import org.bhargav.jansho.i18n.asString
import org.bhargav.jansho.media.ImageSource
import org.bhargav.jansho.media.ImageUploadFeature
import org.bhargav.jansho.media.PhotoUploadUi
import org.bhargav.jansho.media.prepareImageForUpload
import org.bhargav.jansho.media.rememberImageSourceLauncher
import org.bhargav.jansho.platform.ImagePicker
import org.bhargav.jansho.platform.PhoneAuthGateway
import org.bhargav.jansho.platform.pickImageCatching
import org.bhargav.jansho.platform.toImagePickErrorText
import org.jetbrains.compose.resources.StringResource
import org.bhargav.jansho.printing.formatPrintDateTime
import org.bhargav.jansho.util.AppConstants
import org.bhargav.jansho.util.asMoney
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.bhargav.jansho.generated.resources.Res
import org.bhargav.jansho.generated.resources.action_back
import org.bhargav.jansho.generated.resources.action_cancel
import org.bhargav.jansho.generated.resources.action_next
import org.bhargav.jansho.generated.resources.action_save
import org.bhargav.jansho.generated.resources.action_send_otp
import org.bhargav.jansho.generated.resources.error_image_upload_failed
import org.bhargav.jansho.generated.resources.error_login_failed
import org.bhargav.jansho.generated.resources.error_photo_pick_failed
import org.bhargav.jansho.generated.resources.field_address
import org.bhargav.jansho.generated.resources.field_name
import org.bhargav.jansho.generated.resources.field_phone
import org.bhargav.jansho.generated.resources.field_vehicle_photo
import org.bhargav.jansho.generated.resources.field_vehicle_reg
import org.bhargav.jansho.generated.resources.field_vehicle_reg_optional
import org.bhargav.jansho.generated.resources.own_partner_add
import org.bhargav.jansho.generated.resources.own_partner_not_on_app
import org.bhargav.jansho.generated.resources.own_partner_on_app
import org.bhargav.jansho.generated.resources.partner_doc_dl
import org.bhargav.jansho.generated.resources.rider_doc_address_proof
import org.bhargav.jansho.generated.resources.rider_doc_photo
import org.bhargav.jansho.generated.resources.rider_docs_hint
import org.bhargav.jansho.generated.resources.rider_kyc_pending
import org.bhargav.jansho.generated.resources.rider_step_details
import org.bhargav.jansho.generated.resources.rider_step_documents
import org.bhargav.jansho.generated.resources.rider_step_progress
import org.bhargav.jansho.generated.resources.rider_step_verify
import org.bhargav.jansho.generated.resources.rider_step_vehicle
import org.bhargav.jansho.generated.resources.rider_verify_hint
import org.bhargav.jansho.generated.resources.rider_balance
import org.bhargav.jansho.generated.resources.rider_edit
import org.bhargav.jansho.generated.resources.rider_history
import org.bhargav.jansho.generated.resources.rider_ledger_earning
import org.bhargav.jansho.generated.resources.rider_ledger_empty
import org.bhargav.jansho.generated.resources.rider_ledger_payout
import org.bhargav.jansho.generated.resources.rider_ledger_returned
import org.bhargav.jansho.generated.resources.rider_ledger_title
import org.bhargav.jansho.generated.resources.rider_pay
import org.bhargav.jansho.generated.resources.rider_pay_amount
import org.bhargav.jansho.generated.resources.rider_pay_due
import org.bhargav.jansho.generated.resources.rider_pay_note
import org.bhargav.jansho.generated.resources.rider_pay_title
import org.bhargav.jansho.generated.resources.rider_rate_hint
import org.bhargav.jansho.generated.resources.rider_rate_label
import org.bhargav.jansho.generated.resources.rider_stats
import org.bhargav.jansho.generated.resources.rider_verify_add
import org.bhargav.jansho.generated.resources.riders_empty
import org.bhargav.jansho.generated.resources.riders_subtitle
import org.bhargav.jansho.generated.resources.riders_title

/** KYC photos collected when enrolling a rider; they become the rider's Partner app documents. */
enum class RiderDoc(val feature: ImageUploadFeature, val label: StringResource) {
    PHOTO(ImageUploadFeature.PARTNER_REGISTER_PROFILE, Res.string.rider_doc_photo),
    DL(ImageUploadFeature.PARTNER_REGISTER_DOCUMENT, Res.string.partner_doc_dl),
    VEHICLE(ImageUploadFeature.PARTNER_REGISTER_VEHICLE, Res.string.field_vehicle_photo),
    ADDRESS_PROOF(ImageUploadFeature.PARTNER_REGISTER_DOCUMENT, Res.string.rider_doc_address_proof),
}

data class RiderDraft(
    val id: String? = null,
    val name: String = "",
    val phone: String = "",
    val vehicleReg: String = "",
    val rate: String = "",
    val address: String = "",
    val step: Int = 0,
    val docs: Map<RiderDoc, String> = emptyMap(),
    val uploads: Map<RiderDoc, PhotoUploadUi> = emptyMap(),
) {
    val rateInr: Double? get() = rate.trim().ifBlank { "0" }.toDoubleOrNull()?.takeIf { it >= 0.0 }
    val valid: Boolean get() = name.trim().length >= 2 && rateInr != null
    private val detailsValid: Boolean
        get() = valid && phone.count { it.isDigit() } >= AppConstants.PHONE_LOCAL_DIGITS && address.isNotBlank()
    private val vehicleValid: Boolean get() = vehicleReg.trim().length >= MIN_VEHICLE_REG && rateInr != null
    private val docsValid: Boolean
        get() = RiderDoc.entries.all { !docs[it].isNullOrBlank() } && uploads.values.none { it.uploading }

    fun stepValid(step: Int = this.step): Boolean = when (step) {
        STEP_DETAILS -> detailsValid
        STEP_VEHICLE -> vehicleValid
        STEP_DOCUMENTS -> docsValid
        else -> detailsValid && vehicleValid && docsValid
    }
}

data class RiderPayDraft(val rider: ShopPartnerDto, val amount: String = "", val note: String = "")

data class ShopRidersUiState(
    val riders: List<ShopPartnerDto> = emptyList(),
    val loading: Boolean = false,
    val busy: Boolean = false,
    val error: UiText? = null,
    val draft: RiderDraft? = null,
    val pay: RiderPayDraft? = null,
    val ledger: ShopPartnerLedgerDto? = null,
    /** Rider enrolled by the last wizard run; consumed by callers that pick them straight away. */
    val added: ShopPartnerDto? = null,
)

/**
 * Shop's own riders: stepped KYC enrolment (details, vehicle, documents, OTP) that also creates their
 * Partner app login, fixed per-delivery pay, earnings and payouts.
 */
class ShopRidersViewModel(
    private val api: JanshoApi,
    phoneAuth: PhoneAuthGateway,
    private val imagePicker: ImagePicker,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ShopRidersUiState())
    val uiState: StateFlow<ShopRidersUiState> = _uiState.asStateFlow()
    val otp = OtpStepController(phoneAuth, viewModelScope)

    fun load() = launchSafe(loading = true) {
        val riders = api.shopPartners()
        _uiState.update { it.copy(riders = riders) }
    }

    fun startAdd() {
        otp.reset()
        _uiState.update { it.copy(draft = RiderDraft(), error = null) }
    }

    fun startEdit(rider: ShopPartnerDto) {
        otp.reset()
        val rate = rider.payoutPerDeliveryInr.takeIf { it > 0.0 }?.toString().orEmpty()
        _uiState.update { it.copy(draft = RiderDraft(rider.id, rider.name, rider.phone, rider.vehicleReg, rate), error = null) }
    }

    fun updateDraft(transform: (RiderDraft) -> RiderDraft) =
        _uiState.update { s -> s.copy(draft = s.draft?.let(transform), error = null) }

    fun cancelDraft() {
        otp.reset()
        docJobs.values.forEach { it.cancel() }
        docJobs.clear()
        _uiState.update { it.copy(draft = null, error = null) }
    }

    fun consumeAdded() = _uiState.update { it.copy(added = null) }

    fun nextStep() = updateDraft { d -> if (d.stepValid()) d.copy(step = (d.step + 1).coerceAtMost(STEP_VERIFY)) else d }

    fun previousStep() {
        otp.reset()
        updateDraft { it.copy(step = (it.step - 1).coerceAtLeast(STEP_DETAILS)) }
    }

    private val docJobs = mutableMapOf<RiderDoc, Job>()

    fun attachDoc(doc: RiderDoc, source: ImageSource) {
        docJobs[doc]?.cancel()
        docJobs[doc] = viewModelScope.launch {
            val picked = imagePicker.pickImageCatching(source).getOrElse { err ->
                _uiState.update { it.copy(error = err.toImagePickErrorText()) }
                return@launch
            } ?: return@launch
            setUpload(doc, PhotoUploadUi(uploading = true))
            val compressed = runCatching { prepareImageForUpload(picked) }.getOrElse {
                setUpload(doc, PhotoUploadUi(failed = true))
                _uiState.update { it.copy(error = UiText.res(Res.string.error_photo_pick_failed)) }
                return@launch
            }
            setUpload(doc, PhotoUploadUi(previewBytes = compressed.previewBytes, uploading = true))
            runCatching {
                api.uploadImage(
                    prefix = doc.feature.prefix,
                    fileName = compressed.displayName,
                    bytes = compressed.bytes,
                    contentType = compressed.mimeType,
                    thumbnailBytes = compressed.thumbnailBytes,
                ).url
            }.onSuccess { url ->
                updateDraft {
                    it.copy(docs = it.docs + (doc to url), uploads = it.uploads + (doc to PhotoUploadUi(previewBytes = compressed.previewBytes)))
                }
            }.onFailure { err ->
                err.rethrowIfStructuredCancellation()
                setUpload(doc, PhotoUploadUi(previewBytes = compressed.previewBytes, failed = true))
                _uiState.update { it.copy(error = UiText.res(Res.string.error_image_upload_failed)) }
            }
        }
    }

    private fun setUpload(doc: RiderDoc, upload: PhotoUploadUi) = updateDraft { it.copy(uploads = it.uploads + (doc to upload)) }

    /** Edits save directly; a new rider gets an OTP on their mobile on the last step and is enrolled on verify. */
    fun saveDraft() {
        val draft = _uiState.value.draft?.takeIf { it.valid } ?: return
        val rate = draft.rateInr ?: return
        if (draft.id != null) {
            launchSafe {
                val saved = api.updateShopPartner(draft.id, ShopPartnerUpdateRequest(draft.name.trim(), draft.vehicleReg.trim(), rate))
                _uiState.update { s -> s.copy(riders = s.riders.map { if (it.id == saved.id) saved else it }, draft = null) }
            }
            return
        }
        if (draft.step != STEP_VERIFY || !draft.stepValid()) return
        if (!otp.state.value.codeSent) {
            otp.send(draft.phone.filter { it.isDigit() }.takeLast(AppConstants.PHONE_LOCAL_DIGITS))
            return
        }
        otp.verify { phone, code, sessionId ->
            val added = api.addShopPartner(
                ShopPartnerRequest(
                    name = draft.name.trim(),
                    phone = phone,
                    vehicleReg = draft.vehicleReg.trim(),
                    otp = code,
                    sessionId = sessionId,
                    payoutPerDeliveryInr = rate,
                    address = draft.address.trim(),
                    profilePhotoUrl = draft.docs[RiderDoc.PHOTO].orEmpty(),
                    dlPhotoUrl = draft.docs[RiderDoc.DL].orEmpty(),
                    vehiclePhotoUrl = draft.docs[RiderDoc.VEHICLE].orEmpty(),
                    addressProofUrl = draft.docs[RiderDoc.ADDRESS_PROOF].orEmpty(),
                ),
            )
            _uiState.update { s -> s.copy(riders = (s.riders + added).sortedBy { it.name }, draft = null, added = added) }
        }
    }

    fun startPay(rider: ShopPartnerDto) = _uiState.update {
        it.copy(pay = RiderPayDraft(rider, amount = rider.balanceInr.takeIf { b -> b > 0.0 }?.toString().orEmpty()), error = null)
    }

    fun updatePay(transform: (RiderPayDraft) -> RiderPayDraft) =
        _uiState.update { s -> s.copy(pay = s.pay?.let(transform), error = null) }

    fun cancelPay() = _uiState.update { it.copy(pay = null, error = null) }

    fun confirmPay() {
        val pay = _uiState.value.pay ?: return
        val amount = pay.amount.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return
        launchSafe {
            val saved = api.payShopPartner(pay.rider.id, ShopPartnerPayoutRequest(amount, pay.note.trim()))
            _uiState.update { s -> s.copy(riders = s.riders.map { if (it.id == saved.id) saved else it }, pay = null) }
        }
    }

    fun openLedger(rider: ShopPartnerDto) = launchSafe {
        val ledger = api.shopPartnerLedger(rider.id)
        _uiState.update { it.copy(ledger = ledger) }
    }

    fun closeLedger() = _uiState.update { it.copy(ledger = null) }

    private fun launchSafe(loading: Boolean = false, block: suspend () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = loading || it.loading, busy = true, error = null) }
            runCatching { block() }.onFailure { e ->
                e.rethrowIfStructuredCancellation()
                val msg = e.message?.let { UiText.Plain(it) } ?: UiText.res(Res.string.error_login_failed)
                _uiState.update { it.copy(error = msg) }
            }
            _uiState.update { it.copy(loading = false, busy = false) }
        }
    }
}

fun LazyListScope.riderItems(shopId: String) {
    item(key = "shop_riders") { ShopRidersCard(shopId) }
}

@Composable
private fun ShopRidersCard(shopId: String) {
    val viewModel = koinViewModel<ShopRidersViewModel>()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.load() }
    SectionCard(
        title = stringResource(Res.string.riders_title),
        subtitle = stringResource(Res.string.riders_subtitle),
        modifier = Modifier.fillMaxWidth(),
        action = { Button(onClick = viewModel::startAdd) { Text(stringResource(Res.string.own_partner_add)) } },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (state.draft == null && state.pay == null) {
                state.error?.let { Text(it.asString(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
            if (state.riders.isEmpty() && !state.loading) {
                Text(stringResource(Res.string.riders_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            state.riders.forEachIndexed { index, rider ->
                if (index > 0) HorizontalDivider()
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(rider.name, fontWeight = FontWeight.SemiBold)
                    Text(
                        listOf(rider.phone, rider.vehicleReg).filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        stringResource(
                            when {
                                rider.profilePhotoUrl.isBlank() -> Res.string.rider_kyc_pending
                                rider.onPartnerApp -> Res.string.own_partner_on_app
                                else -> Res.string.own_partner_not_on_app
                            },
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (rider.profilePhotoUrl.isBlank()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        stringResource(Res.string.rider_stats, rider.payoutPerDeliveryInr.asMoney(), rider.deliveries),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        stringResource(Res.string.rider_balance, rider.earnedInr.asMoney(), rider.paidInr.asMoney(), rider.balanceInr.asMoney()),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (rider.balanceInr > 0.0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { viewModel.startEdit(rider) }) { Text(stringResource(Res.string.rider_edit)) }
                        TextButton(onClick = { viewModel.openLedger(rider) }) { Text(stringResource(Res.string.rider_history)) }
                        TextButton(onClick = { viewModel.startPay(rider) }, enabled = rider.balanceInr > 0.0) {
                            Text(stringResource(Res.string.rider_pay))
                        }
                    }
                }
            }
        }
    }
    state.draft?.let { RiderDraftSheet(it, state, viewModel) }
    state.pay?.let { RiderPayDialog(it, state, viewModel) }
    state.ledger?.let { RiderLedgerSheet(it, shopId, viewModel::closeLedger) }
}

/** Stand-alone enrolment wizard (e.g. from the assign-rider sheet); [onAdded] gets the new rider. */
@Composable
fun RiderEnrollSheet(onAdded: (ShopPartnerDto) -> Unit, onDismiss: () -> Unit) {
    val viewModel = koinViewModel<ShopRidersViewModel>()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.startAdd() }
    LaunchedEffect(state.added) {
        state.added?.let {
            viewModel.consumeAdded()
            onAdded(it)
        }
    }
    state.draft?.let {
        RiderDraftSheet(it, state, viewModel, onCancel = {
            viewModel.cancelDraft()
            onDismiss()
        })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RiderDraftSheet(
    draft: RiderDraft,
    state: ShopRidersUiState,
    viewModel: ShopRidersViewModel,
    onCancel: () -> Unit = viewModel::cancelDraft,
) {
    val otp by viewModel.otp.state.collectAsStateWithLifecycle()
    val isNew = draft.id == null
    AppBottomSheet(onDismissRequest = onCancel) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                stringResource(if (isNew) Res.string.own_partner_add else Res.string.rider_edit),
                style = MaterialTheme.typography.titleLarge,
            )
            if (isNew) {
                Text(
                    stringResource(Res.string.rider_step_progress, draft.step + 1, RIDER_STEPS, stringResource(stepTitle(draft.step))),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                LinearProgressIndicator(
                    progress = { (draft.step + 1f) / RIDER_STEPS },
                    modifier = Modifier.fillMaxWidth(),
                )
                when (draft.step) {
                    STEP_DETAILS -> RiderDetailsStep(draft, viewModel)
                    STEP_VEHICLE -> RiderVehicleFields(draft, viewModel, regRequired = true)
                    STEP_DOCUMENTS -> RiderDocumentsStep(draft, viewModel)
                    else -> RiderVerifyStep(draft, otp, viewModel)
                }
            } else {
                OutlinedTextField(
                    value = draft.name,
                    onValueChange = { v -> viewModel.updateDraft { it.copy(name = v) } },
                    label = { Text(stringResource(Res.string.field_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                RiderVehicleFields(draft, viewModel, regRequired = false)
            }
            (otp.error ?: state.error)?.let {
                Text(it.asString(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            val busy = state.busy || otp.busy
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isNew && draft.step > STEP_DETAILS) {
                    OutlinedButton(onClick = viewModel::previousStep, enabled = !busy, modifier = Modifier.weight(1f)) {
                        Text(stringResource(Res.string.action_back))
                    }
                } else {
                    OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                        Text(stringResource(Res.string.action_cancel))
                    }
                }
                when {
                    !isNew -> Button(onClick = viewModel::saveDraft, enabled = draft.valid && !busy, modifier = Modifier.weight(1f)) {
                        Text(stringResource(Res.string.action_save))
                    }
                    draft.step < STEP_VERIFY -> Button(onClick = viewModel::nextStep, enabled = draft.stepValid() && !busy, modifier = Modifier.weight(1f)) {
                        Text(stringResource(Res.string.action_next))
                    }
                    !otp.codeSent -> Button(onClick = viewModel::saveDraft, enabled = draft.stepValid() && !busy, modifier = Modifier.weight(1f)) {
                        Text(stringResource(Res.string.action_send_otp))
                    }
                }
            }
        }
    }
}

@Composable
private fun RiderDetailsStep(draft: RiderDraft, viewModel: ShopRidersViewModel) {
    OutlinedTextField(
        value = draft.phone,
        onValueChange = { v -> viewModel.updateDraft { it.copy(phone = v.filter(Char::isDigit).take(AppConstants.PHONE_LOCAL_DIGITS)) } },
        label = { Text(stringResource(Res.string.field_phone)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = draft.name,
        onValueChange = { v -> viewModel.updateDraft { it.copy(name = v) } },
        label = { Text(stringResource(Res.string.field_name)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = draft.address,
        onValueChange = { v -> viewModel.updateDraft { it.copy(address = v.take(MAX_RIDER_ADDRESS)) } },
        label = { Text(stringResource(Res.string.field_address)) },
        minLines = 2,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun RiderVehicleFields(draft: RiderDraft, viewModel: ShopRidersViewModel, regRequired: Boolean) {
    OutlinedTextField(
        value = draft.vehicleReg,
        onValueChange = { v -> viewModel.updateDraft { it.copy(vehicleReg = v.uppercase().filter { c -> c.isLetterOrDigit() }.take(12)) } },
        label = { Text(stringResource(if (regRequired) Res.string.field_vehicle_reg else Res.string.field_vehicle_reg_optional)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = draft.rate,
        onValueChange = { v -> viewModel.updateDraft { it.copy(rate = v.filter { c -> c.isDigit() || c == '.' }.take(7)) } },
        label = { Text(stringResource(Res.string.rider_rate_label)) },
        supportingText = { Text(stringResource(Res.string.rider_rate_hint)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun RiderDocumentsStep(draft: RiderDraft, viewModel: ShopRidersViewModel) {
    Text(
        stringResource(Res.string.rider_docs_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    RiderDoc.entries.forEach { doc ->
        val launch = rememberImageSourceLauncher(doc.feature) { viewModel.attachDoc(doc, it) }
        PartnerDocumentRow(
            label = stringResource(doc.label),
            imageUrl = draft.docs[doc].orEmpty(),
            onClick = launch,
            upload = draft.uploads[doc] ?: PhotoUploadUi(),
        )
    }
}

@Composable
private fun RiderVerifyStep(draft: RiderDraft, otp: OtpStepState, viewModel: ShopRidersViewModel) {
    Text(
        listOf(draft.name.trim(), draft.phone, draft.vehicleReg).filter { it.isNotBlank() }.joinToString(" · "),
        fontWeight = FontWeight.SemiBold,
    )
    Text(
        stringResource(Res.string.rider_verify_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (otp.codeSent) {
        OtpStepSection(
            state = otp,
            submitLabel = stringResource(Res.string.rider_verify_add),
            onCode = viewModel.otp::onCode,
            onResend = { viewModel.otp.send() },
            onSubmit = viewModel::saveDraft,
        )
    }
}

private fun stepTitle(step: Int): StringResource = when (step) {
    STEP_DETAILS -> Res.string.rider_step_details
    STEP_VEHICLE -> Res.string.rider_step_vehicle
    STEP_DOCUMENTS -> Res.string.rider_step_documents
    else -> Res.string.rider_step_verify
}

@Composable
private fun RiderPayDialog(pay: RiderPayDraft, state: ShopRidersUiState, viewModel: ShopRidersViewModel) {
    val amount = pay.amount.toDoubleOrNull()
    AppAlertDialog(
        onDismissRequest = viewModel::cancelPay,
        title = { Text(stringResource(Res.string.rider_pay_title, pay.rider.name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(Res.string.rider_pay_due, pay.rider.balanceInr.asMoney()), style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = pay.amount,
                    onValueChange = { v -> viewModel.updatePay { it.copy(amount = v.filter { c -> c.isDigit() || c == '.' }.take(9)) } },
                    label = { Text(stringResource(Res.string.rider_pay_amount)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = pay.note,
                    onValueChange = { v -> viewModel.updatePay { it.copy(note = v.take(200)) } },
                    label = { Text(stringResource(Res.string.rider_pay_note)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                state.error?.let { Text(it.asString(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(
                onClick = viewModel::confirmPay,
                enabled = !state.busy && amount != null && amount > 0.0 && amount <= pay.rider.balanceInr + 0.001,
            ) { Text(stringResource(Res.string.rider_pay)) }
        },
        dismissButton = { TextButton(onClick = viewModel::cancelPay) { Text(stringResource(Res.string.action_cancel)) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RiderLedgerSheet(ledger: ShopPartnerLedgerDto, shopId: String, onDismiss: () -> Unit) {
    AppBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(Res.string.rider_ledger_title, ledger.partner.name), style = MaterialTheme.typography.titleLarge)
            val p = ledger.partner
            Text(stringResource(Res.string.rider_balance, p.earnedInr.asMoney(), p.paidInr.asMoney(), p.balanceInr.asMoney()))
            if (ledger.entries.isEmpty()) {
                Text(stringResource(Res.string.rider_ledger_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                items(ledger.entries) { entry ->
                    val payout = entry.kind == LEDGER_PAYOUT
                    val number = entry.orderId?.let { publicOrderNumber(shopId, it) }.orEmpty()
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                when {
                                    payout -> stringResource(Res.string.rider_ledger_payout)
                                    entry.returned -> stringResource(Res.string.rider_ledger_returned, number)
                                    else -> stringResource(Res.string.rider_ledger_earning, number)
                                },
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                listOf(formatPrintDateTime(entry.atEpochMs), entry.note).filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            (if (payout) "−" else "+") + entry.amountInr.asMoney(),
                            color = if (payout) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

private const val LEDGER_PAYOUT = "PAYOUT"
private const val STEP_DETAILS = 0
private const val STEP_VEHICLE = 1
private const val STEP_DOCUMENTS = 2
private const val STEP_VERIFY = 3
private const val RIDER_STEPS = 4
private const val MIN_VEHICLE_REG = 6
private const val MAX_RIDER_ADDRESS = 500
