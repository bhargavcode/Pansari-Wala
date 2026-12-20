package org.bhargav.jansho.media

import org.bhargav.jansho.media.ImageSource.CAMERA
import org.bhargav.jansho.media.ImageSource.GALLERY
import org.bhargav.jansho.util.AppConstants

enum class ImageSource { CAMERA, GALLERY }

/**
 * Per-feature image upload options. Edit [sources] to control what the user is offered:
 * one source opens that picker directly; two or more show a camera/gallery chooser sheet.
 */
enum class ImageUploadFeature(
    val prefix: String,
    val sources: List<ImageSource>,
) {
    PARTNER_REGISTER_PROFILE(AppConstants.S3Prefix.PARTNERS_USER_IMAGE, listOf(CAMERA)),
    PARTNER_REGISTER_DOCUMENT(AppConstants.S3Prefix.PARTNERS_USER_IDS, listOf(CAMERA)),
    PARTNER_REGISTER_VEHICLE(AppConstants.S3Prefix.PARTNERS_VEHICLE_IMAGE, listOf(CAMERA)),
    PARTNER_PROFILE_PHOTO(AppConstants.S3Prefix.PARTNERS_USER_IMAGE, listOf(CAMERA, GALLERY)),
    USER_PROFILE_PHOTO(AppConstants.S3Prefix.USERS_USER_IMAGE, listOf(CAMERA, GALLERY)),
    DELIVERY_PACKET(AppConstants.S3Prefix.SHOPS_DELIVERY_PACKETS, listOf(CAMERA)),
    INVENTORY_PRODUCT(AppConstants.S3Prefix.SHOPS_PRODUCT_IMAGES, listOf(CAMERA, GALLERY)),
    MASTER_PRODUCT(AppConstants.S3Prefix.MASTER_PRODUCT_IMAGES, listOf(CAMERA, GALLERY)),
    SHOP_PHOTO(AppConstants.S3Prefix.SHOPS_SHOP, listOf(CAMERA, GALLERY)),
    BORROWER_PHOTO(AppConstants.S3Prefix.SHOPS_BORROWERS, listOf(CAMERA)),
    ISSUE_ATTACHMENT(AppConstants.Support.ATTACHMENT_PREFIX, listOf(CAMERA, GALLERY)),
    ;

    init {
        require(sources.isNotEmpty()) { "$name must allow at least one image source" }
    }
}
