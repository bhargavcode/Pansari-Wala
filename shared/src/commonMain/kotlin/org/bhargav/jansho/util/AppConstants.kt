package org.bhargav.jansho.util

object AppConstants {
    const val DEFAULT_LANGUAGE: String = "en"
    const val DEMO_SHOP_ID: String = "shop_1"
    const val IOS_APPLE_LANGUAGES_KEY: String = "AppleLanguages"

    const val DEFAULT_SEARCH_RADIUS_KM: Double = 20.0
    /** Sponsored list positions. 1 is the first card and the highest charge. */
    const val SPONSOR_MIN_POSITION: Int = 1
    const val SPONSOR_MAX_POSITION: Int = 50
    const val SPONSOR_DEFAULT_RADIUS_KM: Double = 15.0
    const val SPONSOR_MIN_RADIUS_KM: Double = 1.0
    const val SPONSOR_MAX_RADIUS_KM: Double = 50.0
    const val SPONSOR_DEFAULT_DAYS: Int = 7
    const val SPONSOR_MAX_DAYS: Int = 30
    /** Fallback when the server's public config is unreachable; admin overrides it in master settings. */
    const val MIN_SEARCH_RADIUS_KM: Double = 1.0
    const val MAX_SEARCH_RADIUS_KM: Double = 50.0
    const val SEARCH_RADIUS_STEP_KM: Double = 1.0

    /** Products shown per category on the shop home before "Show more". */
    const val CATALOG_PREVIEW_PER_CATEGORY: Int = 5
    /** Page size for the category product list (server caps at 50). */
    const val CATALOG_PAGE_SIZE: Int = 10
    /** Catalog section key for products without a master category; must match the server. */
    const val UNCATEGORIZED_CATEGORY_ID: String = "uncategorized"
    /** Master catalog waits this long for the shop's own type before listing every type. */
    const val SHOP_TYPE_LOOKUP_TIMEOUT_MS: Long = 4_000L
    /** Devices whose shorter side is below this (dp) are phones; at or above are tablets. */
    const val PHONE_MAX_SHORTEST_SIDE_DP = 600
    /** In-app floating keyboard zoom range and step for the +/- buttons. */
    const val KEYBOARD_SCALE_MIN: Float = 0.6f
    const val KEYBOARD_SCALE_MAX: Float = 1.6f
    const val KEYBOARD_SCALE_STEP: Float = 0.1f
    /** Recently picked shop types kept for LIFO ordering on the user app. */
    const val RECENT_CATEGORIES_MAX: Int = 20
    const val LIST_PAGE_SIZE: Int = 20
    /** Server-side page size for order lists (server caps at 20). */
    const val ORDER_PAGE_SIZE: Int = 20
    const val ORDER_SEARCH_DEBOUNCE_MS: Long = 350L
    const val LIST_PREFETCH_DISTANCE: Int = 5
    /** Start loading the next page when this many items remain below the viewport. */
    const val CATALOG_PREFETCH_DISTANCE: Int = 3
    const val CATALOG_SEARCH_DEBOUNCE_MS: Long = 350L
    /** Master catalog page size for the POS "Add from master" screen. */
    const val MASTER_PAGE_SIZE: Int = 30
    const val INVENTORY_SEARCH_DEBOUNCE_MS: Long = 300L
    /** One-tap stock in/out steps on the product detail screen. */
    val INVENTORY_QUICK_STEPS: List<Double> = listOf(1.0, 5.0, 10.0, 25.0)
    /** In-app review: ask after this many completed bills / orders, at most once per [REVIEW_COOLDOWN_DAYS]. */
    const val REVIEW_EVENTS_BEFORE_ASK = 5
    const val REVIEW_COOLDOWN_DAYS = 90L
    /** Store update check runs at most once per this many hours. */
    const val UPDATE_CHECK_INTERVAL_HOURS = 12L
    /** Products expiring within this many days are flagged and listed under the expiry filter. */
    const val EXPIRY_ALERT_DAYS = 30L
    const val UDHAAR_REMIND_DEFAULT_DAYS = 7
    /** Matches the server limit on a custom staff role name. */
    const val STAFF_ROLE_TITLE_MAX = 40
    const val UDHAAR_REMIND_DEFAULT_MIN_INR = 100.0
    /** Reminder interval choices (days) shown in shop settings. */
    val UDHAAR_REMIND_DAY_OPTIONS = listOf(1, 3, 7, 15, 30)
    val UDHAAR_REMIND_MIN_OPTIONS = listOf(50.0, 100.0, 500.0, 1000.0)

    /** Product / inventory spreadsheet import-export. */
    object ProductSheet {
        const val TEMPLATE_PATH = "files/product-template.xlsx"
        const val MIME_XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        /** Pickers accept these; the server reads .xlsx, .xls and .csv. */
        val PICKER_MIME_TYPES: List<String> = listOf(
            MIME_XLSX,
            "application/vnd.ms-excel",
            "text/csv",
            "text/comma-separated-values",
            "application/octet-stream",
        )
        const val PICKER_EXTENSIONS = ".xlsx,.xls,.csv"
    }

    /** Loose (khula) quantity rules when a product/variant doesn't define its own. */
    object LooseQty {
        /** kg / litre step (50 g / 50 ml). */
        const val STEP_BASE_UNIT: Double = 0.05
        const val STEP_GRAM: Double = 50.0
        const val DEFAULT_BASE_UNIT: Double = 1.0
        const val DEFAULT_GRAM: Double = 100.0
        val QUICK_PICKS_BASE_UNIT: List<Double> = listOf(0.1, 0.25, 0.5, 1.0, 2.0, 5.0)
        val QUICK_PICKS_GRAM: List<Double> = listOf(50.0, 100.0, 250.0, 500.0)
        /** Below 1 kg / 1 litre, show grams / millilitres. */
        const val SUB_UNIT_FACTOR: Double = 1000.0
        const val EPSILON: Double = 1e-6
    }

    const val PLATFORM_FEE_INR: Double = 10.0
    const val DELIVERY_BASE_PER_KM_INR: Double = 8.0
    const val DELIVERY_SURCHARGE_RATIO: Double = 0.30

    const val DELIVERY_MODE_PARTNER: String = "PARTNER"
    const val DELIVERY_MODE_SELF: String = "SELF"
    const val DEFAULT_MAP_LAT: Double = 28.6139
    const val DEFAULT_MAP_LNG: Double = 77.2090
    const val GOOGLE_MAPS_API_KEY: String = "AIzaSyCd8M0FflE0xOkx_Yy3LwHAHR6CyY0JpRI"
    const val GOOGLE_DIRECTIONS_URL: String = "https://maps.googleapis.com/maps/api/directions/json"
    const val GOOGLE_PLACES_AUTOCOMPLETE_URL: String = "https://maps.googleapis.com/maps/api/place/autocomplete/json"
    const val GOOGLE_PLACES_DETAILS_URL: String = "https://maps.googleapis.com/maps/api/place/details/json"
    const val GOOGLE_GEOCODE_URL: String = "https://maps.googleapis.com/maps/api/geocode/json"
    const val NOMINATIM_SEARCH_URL: String = "https://nominatim.openstreetmap.org/search"
    const val NOMINATIM_REVERSE_URL: String = "https://nominatim.openstreetmap.org/reverse"
    const val NOMINATIM_LOOKUP_URL: String = "https://nominatim.openstreetmap.org/lookup"
    const val NOMINATIM_USER_AGENT: String = "Jansho/1.0 (https://jansho.com)"
    const val NOMINATIM_PLACE_PREFIX: String = "nom:"
    const val PHOTON_SEARCH_URL: String = "https://photon.komoot.io/api/"
    const val PHOTON_REVERSE_URL: String = "https://photon.komoot.io/reverse"
    const val INDIA_PHOTON_BBOX: String = "68.1,6.5,97.4,35.7"
    const val PLACE_SEARCH_DEBOUNCE_MS: Long = 350L
    /** Must not exceed the server's MAX_RATING_REPLY. */
    const val RATING_COMMENT_MAX_CHARS: Int = 500
    const val CUSTOMER_RATINGS_PAGE_SIZE: Int = 20
    /** Offer titles listed on a shop card before the "Show all" link. */
    const val SHOP_CARD_TOP_OFFERS: Int = 3
    const val DEFAULT_SHOP_DELIVERY_RADIUS_KM: Double = 20.0
    const val PARTNER_MAP_ROUTE_COLOR: Long = 0xFF0D7377
    const val PARTNER_MAP_ROUTE_WIDTH: Float = 12f
    /** Side length (metres) of the area shown around a single map pin. */
    const val PARTNER_MAP_DEFAULT_SPAN_M: Double = 2_000.0

    const val THANK_YOU_DELAY_MS: Long = 800L
    const val DELIVERY_RING_TIMEOUT_MS: Long = 15 * 60_000L
    const val PARTNER_OFFER_ACCEPT_MS: Long = 15_000L
    /** Retry backoff for registering the FCM token with the server, and for fetching the device token. */
    const val PUSH_REGISTER_RETRY_MS: Long = 15_000L
    /** Idle wait while partner is offline / logged out before rechecking socket duty. */
    const val PARTNER_OFFER_SOCKET_IDLE_MS: Long = 3_000L
    /** Backoff after a delivery WebSocket disconnect before reconnect. */
    const val PARTNER_OFFER_SOCKET_RETRY_MS: Long = 3_000L
    const val LOCATION_FETCH_TIMEOUT_MS: Long = 15_000L
    /** Browser retry without high accuracy (Wi-Fi / IP fix) after a GPS-grade fix timed out or was unavailable. */
    const val LOCATION_COARSE_TIMEOUT_MS: Long = 30_000L
    /** Cached OS fixes older than this are ignored (a stale fix from another city hides nearby shops). */
    const val LOCATION_MAX_AGE_MS: Long = 10 * 60_000L
    /** Map picker zoom when centred on a known point vs. the default city. */
    const val MAP_PICKER_PIN_ZOOM: Int = 17
    const val MAP_PICKER_CITY_ZOOM: Int = 12
    /** Partner GPS push to server (foreground + background). */
    const val PARTNER_LOCATION_UPDATE_MS: Long = 2 * 60_000L
    const val PARTNER_RING_RADIUS_KM: Double = 8.0
    const val ARRIVAL_PROXIMITY_RADIUS_M: Double = 100.0
    const val ARRIVAL_PROXIMITY_POLL_MS: Long = 4_000L
    /** Route maps: how often to re-read partner GPS, and the move needed before re-routing. */
    const val PARTNER_ROUTE_REFRESH_MS: Long = 20_000L
    const val PARTNER_ROUTE_REFRESH_MOVE_M: Double = 75.0
    /** DEV ONLY — used by DevTripleTapUnlock; remove with that helper. */
    const val DEV_ARRIVAL_UNLOCK_TAPS: Int = 3
    const val DEV_ARRIVAL_UNLOCK_WINDOW_MS: Long = 2_000L
    const val RECENT_ORDERS_CARD_LIMIT: Int = 3
    /** More tab spend card window, ending today. */
    const val SPEND_SUMMARY_DAYS: Int = 30

    const val PRINTER_SETTINGS_KEY: String = "pref_printer_settings"
    const val PRINT_SAMPLE_LABEL_LIMIT: Int = 3

    const val DELIVERY_OTP_LENGTH: Int = 4
    const val PUBLIC_ORDER_CODE_LENGTH: Int = 8
    const val REPORT_PAGE_SIZE: Int = 20

    /** Return-to-shop reason codes stored in the order's cancel reason (server `RETURN_REASON_*`). */
    object ReturnReason {
        const val CUSTOMER_UNREACHABLE: String = "CUSTOMER_UNREACHABLE"
        const val CUSTOMER_NOT_RESPONDING: String = "CUSTOMER_NOT_RESPONDING"
        const val MAX_LENGTH: Int = 200
        /** How often the partner's return screen re-checks for shop verification. */
        const val POLL_MS: Long = 10_000L
    }

    object PartnerProgress {
        const val TO_STORE: String = "TO_STORE"
        const val AT_STORE: String = "AT_STORE"
        const val CAPTURE: String = "CAPTURE"
        const val TO_CUSTOMER: String = "TO_CUSTOMER"
        const val AT_CUSTOMER: String = "AT_CUSTOMER"
    }
    const val JWT_PREFIX: String = "eyJ"
    const val DEFAULT_API_PORT: Int = 8080
    const val PUBLIC_DOMAIN: String = "jansho.com"
    const val WEB_BASE_URL: String = "https://jansho.com"
    const val WEB_LANDING_PATH: String = "/"
    /** Quiet time after the last exit `popstate` before falling back to the landing page. */
    const val WEB_EXIT_SETTLE_MS: Long = 700L
    /** Back presses the web app absorbs between two user interactions (each interaction tops guards up). */
    const val WEB_BACK_GUARDS: Int = 5
    const val DEV_API_HOST: String = "dev.api.jansho.com"
    const val PROD_API_HOST: String = "api.jansho.com"
    /** Dev track. Android `dev`, iOS `JanshoTrack=dev`. Firebase project `jansho-dev`. */
    const val DEV_API_BASE_URL: String = "https://dev.api.jansho.com"
    /** Prod track. Android `prod`, iOS `JanshoTrack=prod`, and the jansho.com web app. Firebase project `jansho`. */
    const val PROD_API_BASE_URL: String = "https://api.jansho.com"
    const val API_HOST: String = DEV_API_HOST
    /** Shared default is dev so an unconfigured client cannot reach production. */
    const val API_BASE_URL: String = DEV_API_BASE_URL
    const val DEFAULT_API_BASE_URL: String = API_BASE_URL
    const val IOS_API_BASE_URL: String = API_BASE_URL
    /** Retired hosts; any base URL pointing here is replaced by the dev API. */
    val LEGACY_API_HOSTS: List<String> = listOf(
        "35.172.232.196",
        "52.1.25.27",
        "api.pansariwala.shop",
        "16.4.81.103",
    )
    const val API_HEALTH_PATH: String = "health"

    /** App language sent on every API call; the server answers names and messages in it. */
    const val APP_LANGUAGE_HEADER: String = "X-App-Language"
    const val BRAND_TAGLINE: String = "Apka apna market"
    const val PLAY_STORE_USER_URL: String =
        "https://play.google.com/store/apps/details?id=org.bhargav.jansho.user"
    const val PLAY_STORE_DELIVERY_URL: String =
        "https://play.google.com/store/apps/details?id=org.bhargav.jansho.delivery"
    const val APP_STORE_USER_URL: String = "https://apps.apple.com/app/id000000000"
    const val APP_STORE_DELIVERY_URL: String = "https://apps.apple.com/app/id000000001"
    const val S3_BUCKET: String = "jansho-assets"
    const val S3_BUCKET_DEV: String = "pansariwala-assets"
    const val S3_REGION: String = "ap-south-1"
    object S3Prefix {
        const val MASTER_PRODUCT_IMAGES: String = "master/product-images/"
        const val MASTER_SHOP_IMAGES: String = "master/shop-images/"
        const val MASTER_SHOP_VERIFICATION: String = "master/shop-verification/"
        const val USERS_USER_IMAGE: String = "users/user-image/"
        const val USERS_VEHICLE_IMAGE: String = "users/vehicle-image/"
        const val USERS_USER_IDS: String = "users/user-ids/"
        const val PARTNERS_USER_IMAGE: String = "partners/user-image/"
        const val PARTNERS_VEHICLE_IMAGE: String = "partners/vehicle-image/"
        const val PARTNERS_USER_IDS: String = "partners/user-ids/"
        const val SHOPS_DELIVERY_PACKETS: String = "shops/delivery-packets/"
        const val SHOPS_SHOP: String = "shops/shop/"
        const val SHOPS_PRODUCT_IMAGES: String = "shops/product-images/"
        const val SHOPS_BORROWERS: String = "shops/borrowers/"
    }
    /** Allowed S3 key prefixes for authenticated multipart uploads. */
    val ALLOWED_UPLOAD_PREFIXES: Set<String> = setOf(
        S3Prefix.MASTER_PRODUCT_IMAGES,
        S3Prefix.MASTER_SHOP_IMAGES,
        S3Prefix.MASTER_SHOP_VERIFICATION,
        S3Prefix.USERS_USER_IMAGE,
        S3Prefix.USERS_VEHICLE_IMAGE,
        S3Prefix.USERS_USER_IDS,
        S3Prefix.PARTNERS_USER_IMAGE,
        S3Prefix.PARTNERS_VEHICLE_IMAGE,
        S3Prefix.PARTNERS_USER_IDS,
        S3Prefix.SHOPS_DELIVERY_PACKETS,
        S3Prefix.SHOPS_SHOP,
        S3Prefix.SHOPS_PRODUCT_IMAGES,
        S3Prefix.SHOPS_BORROWERS,
    )
    /** Show a gentle "still working" note once a call has been open this long. */
    const val SLOW_NOTICE_MS: Long = 4_000L
    const val HTTP_CONNECT_TIMEOUT_MS: Long = 10_000L
    const val HTTP_REQUEST_TIMEOUT_MS: Long = 12_000L
    const val HTTP_SOCKET_TIMEOUT_MS: Long = 12_000L
    const val HTTP_EXTERNAL_TIMEOUT_MS: Long = 5_000L
    const val HTTP_UPLOAD_TIMEOUT_MS: Long = 60_000L
    const val HTTP_LOG_TAG: String = "JanshoHttp"
    const val REMOTE_LOGIN_TIMEOUT_MS: Long = 15_000L
    /** POS bills uploaded in one silent sync request. */
    const val OFFLINE_SYNC_BATCH: Int = 25
    /** First retry after a failed silent sync; doubles up to [OFFLINE_SYNC_RETRY_MAX_MS]. */
    const val OFFLINE_SYNC_RETRY_MS: Long = 1_000L
    const val OFFLINE_SYNC_RETRY_MAX_MS: Long = 60_000L
    /** Safety sweep so a missed wake still uploads every pending bill. */
    const val OFFLINE_SYNC_FALLBACK_MS: Long = 20_000L
    /** Bills per page when pulling other devices' sales. */
    const val SYNC_PULL_PAGE_SIZE: Int = 200
    /** Background pull of other devices' bills while the POS is open. */
    const val SYNC_PULL_INTERVAL_MS: Long = 60_000L
    /** Full catalog refresh (stock from other devices) while the POS is open. */
    const val SYNC_CATALOG_INTERVAL_MS: Long = 5 * 60_000L
    const val SYNC_ORDERS_CURSOR_KEY_PREFIX: String = "orders_cursor_"
    const val DEFAULT_PHONE_COUNTRY_CODE: String = "+91"
    const val PHONE_LOCAL_DIGITS: Int = 10
    /** Server may fail over across several SMS providers before answering. */
    const val OTP_REQUEST_TIMEOUT_MS: Long = 30_000L
    const val OTP_DEFAULT_TTL_SEC: Int = 300
    const val OTP_DEFAULT_RESEND_SEC: Int = 30
    const val OTP_LENGTH: Int = 6
    val UPI_ID_REGEX = Regex("^[A-Za-z0-9._-]{2,256}@[A-Za-z][A-Za-z0-9.-]{1,63}$")
    const val OTP_COUNTDOWN_TICK_MS: Long = 1_000L
    /** How long the OTP status card stays up for success/info and for failures. */
    const val OTP_STATUS_INFO_MS: Long = 4_000L
    const val OTP_STATUS_ERROR_MS: Long = 8_000L
    const val OTP_MODE_DEV: String = "dev"
    const val OTP_MODE_FIREBASE: String = "firebase"
    /** Firebase Cloud project number (`project_number` in google-services.json) for Play Integrity. */
    const val FIREBASE_PROJECT_NUMBER: Long = 562526054499L
    /** WhatsApp-style: high visual quality JPEG after downscale. */
    const val PHOTO_JPEG_QUALITY: Int = 82
    const val PHOTO_JPEG_QUALITY_MIN: Int = 55
    const val PHOTO_MAX_EDGE_PX: Int = 1600
    /** Soft cap after compress (~1MB camera shot → ~100KB). */
    const val PHOTO_TARGET_MAX_BYTES: Int = 100_000
    /** Aim for ~90% size reduction vs original when original is large. */
    const val PHOTO_TARGET_RATIO: Double = 0.10
    const val PHOTO_MAX_PRODUCT_IMAGES: Int = 4
    const val PHOTO_THUMB_EDGE_PX: Int = 256
    const val PHOTO_THUMB_JPEG_QUALITY: Int = 75
    /** Decoded-bitmap memory budget (ARGB bytes); entries are evicted LRU past this. */
    const val IMAGE_MEMORY_CACHE_BYTES: Long = 96L * 1024 * 1024
    const val IMAGE_DISK_CACHE_BYTES: Long = 150L * 1024 * 1024
    const val IMAGE_DISK_CACHE_DIR: String = "image_cache"
    /** API route that re-serves remote images with CORS headers (web clients). */
    const val IMAGE_PROXY_PATH: String = "/media/image"
    /** WhatsApp click-to-chat; append the phone in international format without "+". */
    const val WHATSAPP_CHAT_URL: String = "https://wa.me/"
    /** Shop online-order rules; mirror the server defaults for shops that never saved them. */
    const val DEFAULT_SHOP_MIN_ORDER_INR: Double = 200.0
    const val DEFAULT_SHOP_FREE_DELIVERY_ABOVE_INR: Double = 500.0
    const val CART_SAVE_DEBOUNCE_MS: Long = 400L
    const val IMAGE_CAROUSEL_INTERVAL_MS: Long = 2_000L
    const val UPLOAD_AUTO_RETRY_COUNT: Int = 1
    const val UPLOAD_MAX_RAW_BYTES: Int = 12_000_000

    object Prefs {
        const val SEARCH_RADIUS_KM: String = "pref_search_radius_km"
        const val NOTIFICATION_PROMPT_SHOWN: String = "pref_notification_prompt_shown"
        const val GUIDE_SEEN: String = "pref_guide_seen"
        const val CUSTOMER_PHONE: String = "pref_customer_phone"
        const val CUSTOMER_NAME: String = "pref_customer_name"
        const val CUSTOMER_ADDRESS: String = "pref_customer_address"
        const val PARTNER_ID: String = "pref_partner_id"
        const val CACHED_PARTNER_PROFILE: String = "pref_cached_partner_profile"
        const val CACHED_CUSTOMER_PROFILE: String = "pref_cached_customer_profile"
        const val SAVED_CART: String = "pref_saved_cart"
        /** Home shop filter shared by Market and More (comma-separated [ShopType.apiValue]s). */
        const val SHOP_FILTER_TYPES: String = "pref_shop_filter_types"
        const val SHOP_FILTER_SORT: String = "pref_shop_filter_sort"
        const val ROLE: String = "pref_auth_role"
        const val FCM_TOKEN: String = "pref_fcm_token"
        const val FCM_TOKEN_USER_ID: String = "pref_fcm_token_user_id"
        const val DEVICE_ID: String = "pref_device_id"
        const val PROFILE_COMPLETE: String = "pref_profile_complete"
        /** POS login screen: master credentials allowed after a shop miss. Default on. */
        const val POS_MASTER_LOGIN: String = "pref_pos_master_login"
        const val NOTIFY_OFFERS: String = "pref_notify_offers"
        const val NOTIFY_DELIVERY: String = "pref_notify_delivery"
        const val SHOP_UPI_ID: String = "pref_shop_upi_id"
        const val SHOP_NAME: String = "pref_shop_name"
        const val UDHAAR_REMINDER_TEMPLATE: String = "pref_udhaar_reminder_template"
        const val RECENT_SHOP_TYPES: String = "pref_recent_shop_types"
        const val SHOP_STAFF_ROLE: String = "pref_shop_staff_role"
        const val SHOP_PERMISSIONS: String = "pref_shop_permissions"
        const val SHOP_ROLE_TITLE: String = "pref_shop_role_title"
        const val SHOP_FEATURES: String = "pref_shop_features"
        const val SCANNER_SETTINGS: String = "pref_scanner_settings"
        const val VOICE_AUTO_ADD: String = "pref_voice_auto_add"
        const val FLOATING_KEYBOARD: String = "pref_floating_keyboard"
        const val FLOATING_KEYBOARD_DOCKED: String = "pref_floating_keyboard_docked"
        const val FLOATING_KEYBOARD_SCALE: String = "pref_floating_keyboard_scale"
        const val FLOATING_KEYBOARD_WIDTH_SCALE: String = "pref_floating_keyboard_width_scale"
        const val FLOATING_KEYBOARD_HEIGHT_SCALE: String = "pref_floating_keyboard_height_scale"
        /** True after the device picked an app language (English counts). */
        const val LANGUAGE_CHOSEN: String = "pref_language_chosen"
        const val REVIEW_EVENT_COUNT: String = "pref_review_event_count"
        const val REVIEW_ASKED_AT: String = "pref_review_asked_at"
        const val UPDATE_CHECKED_AT: String = "pref_update_checked_at"
        /** Suffixed with the shop id so each shop keeps its own supplier list on a shared device. */
        const val SUPPLIER_BOOK_PREFIX: String = "pref_supplier_book_"
        /** Unsaved add/edit product form (JSON [ProductFormDraft]); one draft per device. */
        const val PRODUCT_FORM_DRAFT: String = "pref_product_form_draft"
        const val WEATHER_CACHE: String = "pref_weather_cache"
        const val WEATHER_CHECKED_AT: String = "pref_weather_checked_at"
        const val WEATHER_NOTIFIED: String = "pref_weather_notified"
    }

    object Weather {
        const val CHECK_INTERVAL_MS: Long = 6L * 60L * 60L * 1000L
        const val FETCH_TIMEOUT_MS: Long = 8_000L
        const val COLD_C: Double = 12.0
        const val HOT_C: Double = 38.0
        const val CACHE_LIMIT: Int = 8
        const val NAME_LIMIT: Int = 3
    }

    object OrderLine {
        const val RETURNED: String = "RETURNED"
        const val ADDED: String = "ADDED"
        const val REPLACED: String = "REPLACED"
        /** Stored on an online order the server cancelled because it was still open after a day. */
        const val AUTO_CANCEL: String = "AUTO_24H"
        const val AUTO_CANCEL_MS: Long = 24L * 60L * 60L * 1000L
    }

    object Voice {
        /** Fallback when the app language has not been read yet. */
        const val PRIMARY_LOCALE: String = "hi-IN"
        /** Also recognised where the platform supports it, so English product names come through. */
        const val SECONDARY_LOCALE: String = "en-IN"
    }

    object Roles {
        const val SHOP: String = "SHOP"
        const val CUSTOMER: String = "CUSTOMER"
        const val PARTNER: String = "PARTNER"
        const val ADMIN: String = "ADMIN"
    }

    object JwtClaim {
        const val ROLE: String = "role"
        const val SUBJECT_TYPE: String = "sub_type"
    }

    object Notification {
        const val CHANNEL_ORDERS: String = "orders"
        const val CHANNEL_DELIVERY: String = "delivery"
        const val CHANNEL_LOCATION: String = "partner_location"
        const val LOCATION_SERVICE_ID: Int = 42_081
        const val TYPE_ORDER: String = "order"
        const val TYPE_ONLINE_ORDER: String = "online_order"
        const val TYPE_DELIVERY_OFFER: String = "delivery_offer"
        /** Customer payment result; the notification's order id field carries the payment transaction id. */
        const val TYPE_PAYMENT: String = "payment"
        /** Shop: DIRECT_UPI payment waiting for confirmation (opens online orders). */
        const val TYPE_PAYMENT_CONFIRM: String = "payment_confirm"
        /** Reminder to finish self-service shop registration. */
        const val TYPE_REGISTRATION: String = "registration"
        /** Customer left items in the cart. [ShopNotification.orderId] is the shop id. */
        const val TYPE_CART: String = "cart"
        /** Customer or partner left onboarding unfinished. */
        const val TYPE_ONBOARD: String = "onboard"
        /** Master campaign or flash. [ShopNotification.orderId] is `action|shopId`. */
        const val TYPE_ENGAGE: String = "engage"
        /** Udhaar due reminder; the notification's order id field carries the shop id. */
        const val TYPE_UDHAAR: String = "udhaar"
        /** Automatic supplier restock request; opens the suppliers screen. */
        const val TYPE_SUPPLY: String = "supply"
        /** Sale left items low or out of stock. [ShopNotification.orderId] is the product id when only one item is low. */
        const val TYPE_LOW_STOCK: String = "low_stock"
        /** Minimum gap between automatic restock requests for the same product. */
        const val SUPPLY_AUTO_COOLDOWN_MS: Long = MILLIS_PER_DAY
        /** Local weather nudge. [ShopNotification.orderId] is `shop|shopId` or `home`. */
        const val TYPE_WEATHER: String = "weather"
        /** iOS local notification userInfo keys, read back when the user taps the alert. */
        const val USER_INFO_TYPE: String = "notificationType"
        const val USER_INFO_ORDER_ID: String = "orderId"
    }

    /** User app deep links; the server's Cashfree return page opens `jansho://payment/<intentId>`. */
    object DeepLink {
        const val SCHEME: String = "jansho"
        /** Pre-rebrand scheme, still accepted from older checkout pages. */
        const val LEGACY_SCHEME: String = "jansho"
        const val HOST_PAYMENT: String = "payment"
    }

    /** FCM data payload contract with the server (`PushService`). */
    object Push {
        const val EVENT_ORDER_UPDATE: String = "ORDER_UPDATE"
        const val EVENT_DELIVERY_OFFER: String = "DELIVERY_OFFER"
        const val ALERT_DELIVERY_OFFER: String = "DELIVERY_OFFER"
        const val KEY_OFFER_ID: String = "offerId"
        const val KEY_PAYOUT: String = "payout"
        const val ALERT_ORDER_NEW: String = "ORDER_NEW"
        const val ALERT_PARTNER_TIMEOUT: String = "PARTNER_TIMEOUT"
        const val ALERT_ACCEPTED: String = "ACCEPTED"
        const val ALERT_ON_THE_WAY: String = "ON_THE_WAY"
        const val ALERT_DELIVERED: String = "DELIVERED"
        const val ALERT_CANCELLED: String = "CANCELLED"
        const val ALERT_RETURNING: String = "RETURNING_TO_SHOP"
        const val ALERT_RETURNED: String = "RETURNED_TO_SHOP"
        const val ALERT_RETURN_VERIFY: String = "RETURN_VERIFY"
        const val ALERT_READY_FOR_PICKUP: String = "READY_FOR_PICKUP"
        const val KEY_PREFIX_STATUS: String = "ORDER_STATUS"
        const val KEY_EVENT: String = "event"
        const val KEY_ORDER_ID: String = "orderId"
        const val KEY_STATUS: String = "status"
        const val KEY_ALERT: String = "alert"
        const val KEY_SHOP_NAME: String = "shopName"
        const val KEY_CUSTOMER_NAME: String = "customerName"
        const val PLATFORM_ANDROID: String = "android"
        const val PLATFORM_IOS: String = "ios"
        const val EVENT_ISSUE_UPDATE: String = "ISSUE_UPDATE"
        const val ALERT_ISSUE_RESOLVED: String = "ISSUE_RESOLVED"
        const val KEY_ISSUE_ID: String = "issueId"
        const val KEY_FEATURE: String = "feature"
        const val KEY_FIXED_IN: String = "fixedIn"
        const val EVENT_PAYMENT_UPDATE: String = "PAYMENT_UPDATE"
        const val EVENT_PAYMENT_CONFIRM: String = "PAYMENT_CONFIRM"
        const val KEY_INTENT_ID: String = "intentId"
        const val KEY_AMOUNT: String = "amount"
        /** Sent to a device that left shop onboarding unfinished (no session on that device yet). */
        const val EVENT_REGISTRATION_REMINDER: String = "REGISTRATION_REMINDER"
        /** Automatic udhaar due reminder for a customer-app borrower. */
        const val EVENT_UDHAAR_REMINDER: String = "UDHAAR_REMINDER"
        const val KEY_SHOP_ID: String = "shopId"
        const val EVENT_ENGAGEMENT: String = "ENGAGEMENT"
        const val ALERT_CART_NUDGE: String = "CART_NUDGE"
        const val ALERT_ONBOARD_NUDGE: String = "ONBOARD_NUDGE"
        const val ALERT_CAMPAIGN: String = "CAMPAIGN"
        const val KEY_TARGET: String = "target"
        const val KEY_IMAGE: String = "imageUrl"
        const val KEY_TITLE: String = "title"
        const val KEY_BODY: String = "body"
        const val KEY_PUSH_KEY: String = "key"
    }

    /** In-app issue reports and build tracking (server `SupportService`). */
    object Support {
        const val PLATFORM_WEB: String = "web"
        const val WEB_VERSION: String = "web"
        const val STATUS_OPEN: String = "OPEN"
        const val STATUS_RESOLVED: String = "RESOLVED"
        const val ATTACHMENT_PREFIX: String = "issues/attachments"
        const val MAX_ATTACHMENTS: Int = 4
        const val MAX_DESCRIPTION: Int = 2_000
        const val INSTALL_RETRY_MS: Long = 30_000L
        const val NOTIFICATION_TYPE: String = "issue"
    }

    object PosPayment {
        const val CASH: String = "CASH"
        const val UPI: String = "UPI"
        const val CARD: String = "CARD"
        /** Goods on credit; the bill needs the borrower's mobile number. */
        const val UDHAAR: String = "UDHAAR"
        const val UPI_CURRENCY: String = "INR"
    }

    /** Mirrors the server's `CreditService` ledger values. */
    object Udhaar {
        const val SORT_OUTSTANDING: String = "OUTSTANDING"
        const val SORT_NAME: String = "NAME"
        const val SORT_RECENT: String = "RECENT"
        const val SORT_CREDIT: String = "CREDIT"
        const val TYPE_CREDIT: String = "CREDIT"
        const val TYPE_REPAYMENT: String = "REPAYMENT"
        /** Placeholders in the payment reminder template; kept verbatim in every translation. */
        const val TOKEN_NAME: String = "{name}"
        const val TOKEN_AMOUNT: String = "{amount}"
        const val TOKEN_DUE: String = "{due}"
        const val TOKEN_SHOP: String = "{shop}"
        const val TOKEN_LINK: String = "{link}"
        const val STATUS_SUCCESS: String = "SUCCESS"
        const val STATUS_PENDING: String = "PENDING"
        const val STATUS_FAILED: String = "FAILED"
        const val SOURCE_USER_APP: String = "USER_APP"
        const val GATEWAY_CASHFREE: String = "CASHFREE"
        const val GATEWAY_UPI_DIRECT: String = "UPI_DIRECT"
        const val PAGE_SIZE: Int = 20
    }

    /** Mirrors the server's `PaymentMode` / `PaymentMethod`. */
    object Payment {
        const val MODE_DIRECT_UPI: String = "DIRECT_UPI"
        const val MODE_CASHFREE: String = "CASHFREE"
        /** Sent in quotes so the server offers DIRECT_UPI / CASHFREE; older apps get RAZORPAY. */
        const val FLOW_INTENT: Int = 2
        const val MODE_RAZORPAY: String = "RAZORPAY"
        /** `Order.paymentMethod` for self-collection paid at the counter. */
        const val METHOD_PAY_AT_SHOP: String = "PAY_AT_SHOP"
        const val METHOD_UPI_DIRECT: String = "UPI_DIRECT"
        const val METHOD_CASHFREE: String = "CASHFREE"
        const val UTR_MIN_LENGTH: Int = 6
        const val UTR_MAX_LENGTH: Int = 35
        /** Server caps the payment window at 5 minutes; drives the countdown ring. */
        const val WINDOW_MAX_SECONDS: Long = 5 * 60L
        /** Polling fallback while the payment WebSocket is down. */
        const val POLL_MS: Long = 4_000L
        /** CASHFREE: how often the waiting screen asks the server to re-check the gateway. */
        const val GATEWAY_CHECK_MS: Long = 10_000L
        const val SOCKET_RETRY_MS: Long = 3_000L
        const val COUNTDOWN_TICK_MS: Long = 1_000L
        /** Server `PaymentIntentDoc.failureReason` values. */
        const val REASON_NOT_RECEIVED: String = "PAYMENT_NOT_RECEIVED"
        const val REASON_SHOP_NOT_RECEIVED: String = "SHOP_NOT_RECEIVED"
        const val REASON_OUT_OF_STOCK: String = "OUT_OF_STOCK"
    }

    object Razorpay {
        const val MERCHANT_NAME: String = "Jansho"
        const val CURRENCY: String = "INR"
        const val DEV_KEY_ID: String = "rzp_test_dev"
        const val TEST_KEY_PREFIX: String = "rzp_test_"
        const val TEST_UPI_VPA: String = "success@razorpay"
        const val DEV_PAYMENT_ID: String = "pay_dev"
        const val DEV_SIGNATURE: String = "dev"
        const val DEV_ORDER_PREFIX: String = "order_dev_"
        const val ERROR_CANCELLED: String = "razorpay_cancelled"
        const val ERROR_UNAVAILABLE: String = "razorpay_unavailable"
        const val ERROR_FAILED: String = "razorpay_failed"
    }

    object Checkout {
        const val ERROR_PROFILE: String = "Complete your profile"
        const val ERROR_EMPTY_CART: String = "Cart is empty"
        const val ERROR_MISSING_QUOTE: String = "Missing quote"
        const val ERROR_OUT_OF_RANGE: String = "Out of shop delivery range"
        const val ERROR_ADDRESS_REQUIRED: String = "Address is required"
    }

    object MasterWeb {
        const val TOKEN_STORAGE_KEY: String = "master_admin_token"
        const val REMEMBER_USER_KEY: String = "master_admin_username"
        const val LOGIN_PATH: String = "/auth/admin/login"
        const val PORTAL_PATH: String = "/master"
        const val DEV_PORTAL_URL: String = "https://dev.api.jansho.com/master"
        const val PROD_PORTAL_URL: String = "https://jansho.com/master"
        const val POS_LOGIN_PATH: String = "/auth/pos/login"
        const val POS_MASTER_START_PATH: String = "/auth/pos/master/start"
        const val POS_MASTER_RESEND_PATH: String = "/auth/pos/master/resend"
        const val POS_MASTER_VERIFY_PATH: String = "/auth/pos/master/verify"
        const val KIND_SHOP: String = "SHOP"
        const val KIND_MASTER_PROOF: String = "MASTER_PROOF_REQUIRED"
        const val KIND_MASTER_OTP: String = "MASTER_OTP"
        /** Admin lists can be large; still bounded so the UI never spins forever. */
        const val REQUEST_TIMEOUT_MS: Long = 30_000L
        const val CONNECT_TIMEOUT_MS: Long = 10_000L
        const val SESSION_CHECK_INTERVAL_MS: Long = 60_000L
        const val SIDEBAR_WIDTH_DP: Int = 248
        const val COMPACT_BREAKPOINT_DP: Int = 840
        const val THEME_MODE_KEY: String = "master_theme_mode"
        const val CUSTOM_THEME_KEY: String = "master_custom_theme"
        const val CONTENT_PADDING_DP: Int = 24
        const val CARD_RADIUS_DP: Int = 16
    }

    /** Server error code when password login is locked after repeated failures. */
    const val LOGIN_LOCKED_CODE: String = "LOGIN_LOCKED"

    /** Minimum POS login password length (server `MIN_SHOP_PASSWORD`). */
    const val MIN_SHOP_PASSWORD: Int = 4

    /** Self-service shop onboarding (server `ShopRegistrationService`). */
    object ShopRegistration {
        const val CONGRATS_DURATION_MS: Long = 3_000L
        const val MIN_PASSWORD: Int = 8
        const val USERNAME_CHECK_DEBOUNCE_MS: Long = 400L
        const val DEFAULT_COUNTRY: String = "India"
        const val ZIP_LENGTH: Int = 6
        /** Shown to the user; must match the server's tolerance between the GPS fix and the shop pin. */
        const val LOCATION_TOLERANCE_KM: Int = 1
        const val DEFAULT_OPEN: String = "09:00"
        const val DEFAULT_CLOSE: String = "21:00"
        val WEEK_DAYS: List<String> = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
        const val CODE_ALREADY_REGISTERED: String = "REG_ALREADY_REGISTERED"
        const val CODE_LOCATION_UNVERIFIED: String = "REG_LOCATION_UNVERIFIED"
        const val CODE_WEAK_PASSWORD: String = "REG_WEAK_PASSWORD"
    }

    /** Browser POS (`/pos`): sessions are tab-scoped and end after inactivity. */
    object PosWeb {
        const val IDLE_TIMEOUT_MS: Long = 30 * 60_000L
        const val IDLE_CHECK_INTERVAL_MS: Long = 30_000L
        const val SESSION_CHECK_INTERVAL_MS: Long = 60_000L
    }

    /** Trailing characters of an order id shown as `#ABCD1234`. */
    const val ORDER_SHORT_ID_LENGTH: Int = 8

    object ShopFeature {
        const val VOICE_SEARCH: String = "voiceSearch"
        const val BARCODE_SEARCH: String = "barcodeSearch"
        const val REPORT_GENERATION: String = "reportGeneration"
        const val ONLINE_ORDERS: String = "onlineOrders"
        const val INVENTORY_ALERTS: String = "inventoryAlerts"
        const val BARCODE_SCANNER: String = "barcodeScanner"
    }

    object DateFilter {
        const val TODAY: String = "TODAY"
        const val YESTERDAY: String = "YESTERDAY"
        const val WEEKLY: String = "WEEKLY"
        const val MONTHLY: String = "MONTHLY"
        const val YEARLY: String = "YEARLY"
        const val CUSTOM: String = "CUSTOM"
    }

    object VehicleType {
        const val SCOOTY: String = "SCOOTY"
        const val E_RIKSHAW: String = "E_RIKSHAW"
        const val BIKE: String = "BIKE"
        const val TEMPO: String = "TEMPO"
        const val VAN: String = "VAN"
    }
}
