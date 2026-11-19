package org.bhargav.jansho.server.dto

import kotlinx.serialization.Serializable

@Serializable
data class SponsorBookRequest(
    val position: Int = 1,
    val radiusKm: Double = 15.0,
    val days: Int = 7,
)

@Serializable
data class SponsorSlotDto(
    val active: Boolean = false,
    val shopId: String = "",
    val shopName: String = "",
    val category: String = "",
    val position: Int = 0,
    val radiusKm: Double = 0.0,
    val chargeInr: Int = 0,
    val expiresAt: Long = 0,
    /** Master price for place 1. Each later place costs [stepDownInr] less. */
    val maxChargeInr: Double = 0.0,
    val stepDownInr: Double = 0.0,
    val minDays: Int = 1,
    val maxDays: Int = 30,
)

@Serializable
data class SponsorCheckoutDto(
    val requiresPayment: Boolean = false,
    val razorpayOrderId: String = "",
    val amountPaise: Long = 0,
    val currency: String = "INR",
    val keyId: String = "",
    val chargeInr: Int = 0,
    val slot: SponsorSlotDto? = null,
)

@Serializable
data class SponsorConfirmRequest(
    val razorpayOrderId: String,
    val razorpayPaymentId: String,
    val razorpaySignature: String,
)

@Serializable
data class CartMatchLineRequest(
    val name: String,
    val quantity: Double = 1.0,
    val masterProductId: String = "",
)

@Serializable
data class CartMatchRequest(val lines: List<CartMatchLineRequest> = emptyList())

@Serializable
data class CartMatchLineDto(
    val name: String,
    val quantity: Double,
    val available: Boolean,
    val product: ProductDto? = null,
)

@Serializable
data class ProductAlternativeDto(
    val shopName: String,
    val shopImageUrl: String = "",
    val distanceKm: Double,
    val price: Double,
    val sponsored: Boolean = false,
    val product: ProductDto,
)
