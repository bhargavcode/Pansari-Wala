package org.bhargav.jansho.api

import kotlinx.coroutines.flow.Flow
import org.bhargav.jansho.domain.model.PaymentIntent
import org.bhargav.jansho.domain.model.CustomerProfile
import org.bhargav.jansho.domain.model.DeliveryOffer
import org.bhargav.jansho.domain.model.MarketplaceShop
import org.bhargav.jansho.domain.model.MoneyTxn
import org.bhargav.jansho.domain.model.Order
import org.bhargav.jansho.domain.model.OrderStatus
import org.bhargav.jansho.domain.model.PartnerDashboard
import org.bhargav.jansho.domain.model.PartnerEarnings
import org.bhargav.jansho.domain.model.PartnerProfile
import org.bhargav.jansho.domain.model.Product
import org.bhargav.jansho.domain.model.ShopOffer

interface JanshoApi {
    /** Best-effort connection pre-warm; never throws. */
    suspend fun warmUp() {}

    suspend fun publicConfig(): PublicConfigDto

    /** Language saved for this device, or null when the device has not chosen one. */
    suspend fun deviceLanguage(deviceId: String): String?

    suspend fun saveDeviceLanguage(deviceId: String, language: String)

    suspend fun shopLogin(username: String, password: String): TokenResponse
    suspend fun posLogin(username: String, password: String, allowMaster: Boolean): PosLoginResponse
    suspend fun verifyPosPhoneOtp(phone: String, otp: String, sessionId: String?): PosPhoneOtpStatus
    suspend fun selectPosPhoneRole(ticket: String, role: String): TokenResponse
    suspend fun startPosMasterOtp(request: PosMasterOtpStartRequest): PosMasterOtpChallengeDto
    suspend fun resendPosMasterOtp(request: PosMasterOtpResendRequest): PosMasterOtpChallengeDto
    suspend fun verifyPosMasterOtp(challengeId: String, otp: String): TokenResponse
    suspend fun loginWithFirebase(idToken: String): TokenResponse
    suspend fun requestOtp(request: OtpRequest): OtpSessionResponse
    suspend fun otpConfig(): OtpConfigDto
    suspend fun verifyOtp(phone: String, otp: String, sessionId: String?): TokenResponse
    suspend fun updateProfile(
        name: String,
        address: String,
        locality: String?,
        lat: Double?,
        lng: Double?,
    ): CustomerProfile
    suspend fun saveAddress(line: String, locality: String, lat: Double, lng: Double): CustomerProfile
    suspend fun selectAddress(addressId: String): CustomerProfile
    suspend fun updateCustomerLocation(lat: Double, lng: Double)
    suspend fun me(): CustomerProfile
    suspend fun updateProfilePhoto(imageUrl: String): CustomerProfile
    /** Moves the account to [phone]; [otp] / [sessionId] come from an OTP sent to that number. */
    suspend fun changePhone(phone: String, otp: String, sessionId: String): CustomerProfile
    /** Paid orders in [fromMs, toMs) with category-tagged lines. */
    suspend fun mySpend(fromMs: Long, toMs: Long): SpendReportDto
    /** Udhaar owed across shops, matched by the account's mobile number. */
    suspend fun myCredit(): MyCreditSummaryDto
    suspend fun myCreditShop(shopId: String): MyCreditShopDetailDto
    suspend fun startCreditRepayment(shopId: String, amount: Double): MyRepayResponse
    suspend fun reportCreditRepayment(shopId: String, txnId: String, success: Boolean): CreditTxnDto
    suspend fun requestAccountDeletion(): CustomerProfile
    suspend fun cancelAccountDeletion(): CustomerProfile

    suspend fun nearbyShops(lat: Double, lng: Double, radiusKm: Double, query: String): List<MarketplaceShop>
    suspend fun sponsoredShops(lat: Double, lng: Double): List<MarketplaceShop>
    suspend fun productAlternatives(shopId: String, query: String, lat: Double, lng: Double): List<ProductAlternativeDto>
    suspend fun matchCart(shopId: String, body: CartMatchRequest): List<CartMatchLineDto>
    suspend fun sponsorSlot(): SponsorSlotDto
    suspend fun sponsorCheckout(body: SponsorBookRequest): SponsorCheckoutDto
    suspend fun confirmSponsor(body: SponsorConfirmRequest): SponsorSlotDto
    suspend fun shopCatalog(shopId: String): List<Product>
    suspend fun shopInfo(shopId: String, lat: Double, lng: Double): MarketplaceShop
    suspend fun catalogSections(
        shopId: String,
        query: String,
        previewSize: Int,
    ): List<org.bhargav.jansho.domain.model.CatalogSection>
    suspend fun catalogPage(
        shopId: String,
        categoryId: String?,
        query: String,
        page: Int,
        pageSize: Int,
        inStockOnly: Boolean = false,
    ): org.bhargav.jansho.domain.model.ProductPage
    suspend fun shopProductDetail(shopId: String, productId: String): org.bhargav.jansho.domain.model.ProductDetail
    suspend fun masterCategories(): List<MasterCategoryDto>
    suspend fun shopTypes(): List<ShopTypeOptionDto>

    /** Shop onboarding: every call except [verifyShopRegistration] uses the registrant [token]. */
    suspend fun verifyShopRegistration(phone: String, otp: String, sessionId: String?): ShopRegistrationSessionDto
    suspend fun registrationDraft(token: String): ShopRegistrationDraftDto
    suspend fun saveRegistrationDraft(token: String, draft: ShopRegistrationDraftDto): ShopRegistrationDraftDto
    suspend fun registrationShopTypes(token: String): List<ShopTypeOptionDto>
    suspend fun registrationUsernameAvailable(token: String, username: String): UsernameAvailabilityDto
    suspend fun submitShopRegistration(token: String, body: ShopRegistrationSubmit): ShopRegistrationResultDto
    /** Platform master catalog; [query] matches name, Hindi name, brand or exact barcode. */
    suspend fun masterProductPage(
        query: String,
        categoryId: String?,
        page: Int,
        pageSize: Int,
        shopTypeId: String? = null,
        subcategoryId: String? = null,
        /** Any of these root categories; used when neither [categoryId] nor [shopTypeId] is set. */
        categoryIds: List<String> = emptyList(),
    ): MasterProductPageDto
    suspend fun shopRatings(shopId: String): List<org.bhargav.jansho.domain.model.ShopReview>
    suspend fun shopOffers(shopId: String): List<ShopOffer>
    suspend fun quote(request: QuoteRequest): QuoteDto
    /** Non-payment readiness check (profile, cart, stock). Call before Razorpay. */
    suspend fun validateOrder(request: PlaceOrderRequest)
    suspend fun createRazorpayOrder(shopId: String, amountPaise: Long): RazorpayOrderDto
    suspend fun verifyPayment(request: VerifyPaymentRequest): Boolean
    suspend fun placeOrder(request: PlaceOrderRequest): Order
    suspend fun myOrders(): List<Order>
    suspend fun myOrdersPage(page: Int, pageSize: Int): OrderPage
    suspend fun order(orderId: String): Order
    /** DIRECT_UPI / CASHFREE checkout: starts (or retries, via [PlaceOrderRequest.retryIntentId]) a payment. */
    suspend fun createPaymentIntent(request: PlaceOrderRequest): PaymentIntent
    suspend fun paymentIntent(intentId: String): PaymentIntent
    /** Recent checkouts that did not become an order (pending, failed, refunded), newest first. */
    suspend fun myPaymentIntents(): List<PaymentIntent>
    /** Re-checks the gateway (CASHFREE); returns the latest state. */
    suspend fun refreshPaymentIntent(intentId: String): PaymentIntent
    /** DIRECT_UPI: customer reports the UPI reference for the shop to match. */
    suspend fun submitPaymentUtr(intentId: String, utr: String): PaymentIntent
    /** Live state over `/ws/payments/{id}`; completes when the socket closes (callers fall back to polling). */
    fun paymentIntentUpdates(intentId: String): Flow<PaymentIntent>
    /** Shop: DIRECT_UPI payments waiting for confirmation. */
    suspend fun shopPaymentIntents(): List<PaymentIntent>
    suspend fun confirmShopPayment(intentId: String): PaymentIntent
    suspend fun rejectShopPayment(intentId: String): PaymentIntent
    suspend fun myTransactions(): List<MoneyTxn>
    suspend fun rateOrder(orderId: String, stars: Int, comment: String?): Order

    suspend fun shopOnlineOrders(fromMs: Long? = null, toMs: Long? = null): List<Order>
    /** [statuses] empty → every status. */
    suspend fun shopOnlineOrdersPage(statuses: List<OrderStatus>, query: String, page: Int, pageSize: Int): OrderPage
    suspend fun shopPaymentInfo(): ShopPaymentInfoDto
    suspend fun registerPushToken(token: String, platform: String, deviceId: String)
    suspend fun unregisterPushToken(token: String)
    /** Tells the server which app build this signed-in principal runs (Master "users by version"). */
    suspend fun reportAppInstall(request: AppInstallRequest)
    suspend fun reportIssue(request: IssueReportCreate): IssueReportDto
    /** [status] null → every status; otherwise `OPEN` / `RESOLVED`. */
    suspend fun myIssues(status: String?): List<IssueReportDto>
    suspend fun acceptOrder(orderId: String): Order
    suspend fun rejectOrder(orderId: String, rejectedProductIds: List<String>, reason: String?): Order
    suspend fun setOrderStatus(orderId: String, status: String): Order
    suspend fun requestDelivery(orderId: String, packedProductIds: List<String>): DeliveryOffer
    suspend fun startSelfDelivery(orderId: String, packedProductIds: List<String>): Order
    suspend fun completeSelfDelivery(orderId: String, otp: String): Order
    suspend fun markReadyForPickup(orderId: String): Order
    suspend fun acceptReturn(orderId: String, reason: String? = null): Order
    suspend fun shopPartners(): List<ShopPartnerDto>
    suspend fun addShopPartner(request: ShopPartnerRequest): ShopPartnerDto
    suspend fun updateShopPartner(id: String, request: ShopPartnerUpdateRequest): ShopPartnerDto
    suspend fun payShopPartner(id: String, request: ShopPartnerPayoutRequest): ShopPartnerDto
    suspend fun shopPartnerLedger(id: String): ShopPartnerLedgerDto
    suspend fun removeShopPartner(id: String)
    suspend fun assignShopPartner(orderId: String, shopPartnerId: String, packedProductIds: List<String>): Order
    suspend fun cancelShopOrder(orderId: String, reason: String?): Order

    suspend fun editShopOrder(order: Order): Order

    suspend fun shopProfile(): ShopProfileDto
    suspend fun updateShopProfile(patch: ShopProfilePatch): ShopProfileDto
    suspend fun updateShopUpi(upiId: String, otp: String, sessionId: String): ShopProfileDto
    suspend fun resetShopPassword(username: String, phone: String, otp: String, sessionId: String, newPassword: String)
    suspend fun changeShopPassword(currentPassword: String, newPassword: String)
    /** Root categories the shop sells with its customer-catalog order (priority numbers or by name). */
    suspend fun shopCategoryOrder(): ShopCategoryOrderDto
    suspend fun updateShopCategoryOrder(body: ShopCategoryOrderDto): ShopCategoryOrderDto
    /** Udhaar report for [fromMs, toMs); [tzOffsetMin] buckets the day chart in local time. */
    suspend fun borrowerReport(
        fromMs: Long,
        toMs: Long,
        tzOffsetMin: Int,
        query: String,
        sort: String,
        page: Int,
        size: Int,
    ): BorrowerReportDto
    /** [type] = CREDIT / REPAYMENT filters rows; a non-null [page] returns one page of [size] rows. */
    suspend fun borrowerDetail(phone: String, type: String? = null, page: Int? = null, size: Int? = null): BorrowerDetailDto
    suspend fun updateBorrower(phone: String, body: BorrowerUpdateRequest): BorrowerDto
    suspend fun recordRepayment(phone: String, body: RepaymentRequest): CreditTxnDto
    /** Short https link that opens a UPI payment of [amount] to this shop. */
    suspend fun createPayLink(phone: String, amount: Double): PayLinkDto
    suspend fun shopStaff(): List<ShopStaffDto>
    suspend fun saveShopStaff(staffId: String?, body: ShopStaffUpsert): ShopStaffDto
    suspend fun staffUsernameAvailability(username: String): UsernameAvailabilityDto
    /** [partner] = delivery partner account; otherwise the signed-in admin's shop. */
    suspend fun accountClosureStatus(partner: Boolean): AccountDeletionDto
    suspend fun requestAccountClosure(partner: Boolean): AccountDeletionDto
    suspend fun cancelAccountClosure(partner: Boolean): AccountDeletionDto
    suspend fun deleteShopStaff(staffId: String)
    /** [all] includes inactive/expired offers (needs OFFERS permission); otherwise live offers for billing. */
    suspend fun shopManagedOffers(all: Boolean): List<ShopOfferDto>
    suspend fun saveShopOffer(offerId: String?, body: ShopOfferDto): ShopOfferDto
    suspend fun deleteShopOffer(offerId: String)
    suspend fun shopOwnRatings(): List<org.bhargav.jansho.domain.model.ShopReview>
    suspend fun replyToRating(orderId: String, reply: String): org.bhargav.jansho.domain.model.ShopReview
    suspend fun shopVisitors(fromEpochMs: Long?, toEpochMs: Long?): VisitorStatsDto

    suspend fun shopSubscription(): ShopSubscriptionDto
    suspend fun subscriptionCheckout(request: SubscriptionCheckoutRequest): SubscriptionCheckoutDto
    suspend fun confirmSubscription(request: SubscriptionConfirmRequest): ShopSubscriptionDto
    suspend fun commissionSummary(fromEpochMs: Long?, toEpochMs: Long?): CommissionSummaryDto
    /** [day] is `yyyy-MM-dd` in shop time. */
    suspend fun commissionDay(day: String): CommissionDayOrdersDto

    suspend fun registerPartner(request: PartnerRegisterRequest): OtpSessionResponse
    suspend fun partnerProfile(): PartnerProfile
    suspend fun updatePartnerProfilePhoto(profilePhotoUrl: String)
    suspend fun partnerDashboard(fromEpochMs: Long, toEpochMs: Long): PartnerDashboard
    suspend fun partnerEarnings(fromMs: Long? = null, toMs: Long? = null): PartnerEarnings
    suspend fun setPartnerOnline(online: Boolean)
    suspend fun updatePartnerLocation(lat: Double, lng: Double)
    suspend fun incomingOffer(): DeliveryOffer?
    suspend fun availableOffers(): List<DeliveryOffer>
    suspend fun acceptOffer(offerId: String): DeliveryOffer
    suspend fun rejectOffer(offerId: String): DeliveryOffer
    suspend fun partnerJob(orderId: String): Order
    suspend fun acceptedJobs(): List<Order>
    suspend fun deliveredJobs(fromEpochMs: Long, toEpochMs: Long): List<Order>
    suspend fun cancelPickup(orderId: String): Order
    suspend fun arrivedAtStore(orderId: String): Order
    suspend fun verifyBags(orderId: String, photoOne: String = "", photoTwo: String = ""): Order
    suspend fun submitPickup(orderId: String, photoOne: String, photoTwo: String): Order
    suspend fun arrivedAtCustomer(orderId: String): Order
    suspend fun returnToShop(orderId: String, reason: String?): Order
    suspend fun deliverOrder(orderId: String, otp: String): Order
    suspend fun rateCustomer(orderId: String, stars: Int, comment: String?): Order
    /** Shop staff: partner ratings of [customerId]; [stars] empty → all. */
    suspend fun customerRatings(customerId: String, stars: Set<Int>, page: Int, size: Int): CustomerRatingPageDto

    suspend fun pullSync(): SyncPullResponse
    suspend fun pushSync(request: SyncPushRequest): SyncPushResponse
    suspend fun syncOrders(since: Long, afterId: String, limit: Int): SyncOrdersPage

    /**
     * Multipart file upload to S3 (or local) URL. Prefix must be an allowed S3 prefix.
     * When [thumbnailBytes] is sent, the server stores both JPEGs as-is (client already compressed).
     */
    suspend fun uploadImage(
        prefix: String,
        fileName: String,
        bytes: ByteArray,
        contentType: String,
        thumbnailBytes: ByteArray? = null,
    ): UploadResultDto

    /** Pre-auth upload for partner/user onboarding photos (partners/ and users/ prefixes only). */
    suspend fun uploadImageGuest(
        prefix: String,
        fileName: String,
        bytes: ByteArray,
        contentType: String,
        thumbnailBytes: ByteArray? = null,
    ): UploadResultDto

    /** Products + variants / stock from an .xlsx, .xls or .csv sheet; [dryRun] only validates. */
    suspend fun importShopProducts(fileName: String, bytes: ByteArray, dryRun: Boolean): ProductImportReportDto

    /** Absolute one-time download URL of this shop's products as a sheet. */
    suspend fun shopProductsExportUrl(): String

    /** Public sample sheet showing products with variants. */
    val productTemplateUrl: String

    suspend fun engagementTouch(body: EngageTouchRequest)
    suspend fun engagementTouchGuest(body: EngageTouchRequest)
    suspend fun engagementBoot(app: String): EngageBootDto
    suspend fun engagementFlashSeen(id: String)
}
