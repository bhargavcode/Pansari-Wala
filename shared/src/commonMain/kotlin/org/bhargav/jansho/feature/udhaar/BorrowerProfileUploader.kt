package org.bhargav.jansho.feature.udhaar

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.bhargav.jansho.api.BorrowerUpdateRequest
import org.bhargav.jansho.api.JanshoApi
import org.bhargav.jansho.api.rethrowIfStructuredCancellation
import org.bhargav.jansho.media.CompressedImage
import org.bhargav.jansho.media.ImageUploadFeature

/**
 * Saves a new borrower's details (photo, address) captured at the POS udhaar step.
 * Runs outside the order screen's lifecycle so closing the bill does not cancel the upload.
 */
class BorrowerProfileUploader(private val api: JanshoApi) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun submit(phone: String, name: String, address: String, photo: CompressedImage?) {
        if (photo == null && address.isBlank() && name.isBlank()) return
        scope.launch {
            runCatching {
                val photoUrl = photo?.let {
                    api.uploadImage(
                        prefix = ImageUploadFeature.BORROWER_PHOTO.prefix,
                        fileName = it.displayName,
                        bytes = it.bytes,
                        contentType = it.mimeType,
                        thumbnailBytes = it.thumbnailBytes,
                    ).url
                }
                api.updateBorrower(
                    phone,
                    BorrowerUpdateRequest(name = name.trim(), address = address.trim(), photoUrl = photoUrl),
                )
            }.onFailure { it.rethrowIfStructuredCancellation() }
        }
    }
}
