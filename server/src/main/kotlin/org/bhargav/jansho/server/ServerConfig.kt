package org.bhargav.jansho.server

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class ServerConfig(
    val port: Int,
    val jwtSecret: String,
    val jwtIssuer: String,
    val mongoUri: String,
    val mongoDbName: String,
    val razorpayKeyId: String,
    val razorpayKeySecret: String,
    val razorpayXAccountNumber: String,
    val defaultShopUpi: String,
    val firebaseProjectId: String,
    /** Firebase service-account JSON (inline or loaded from file) for FCM HTTP v1. Empty → push disabled. */
    val fcmServiceAccountJson: String,
    val devAuth: Boolean,
    /** Optional HTTP endpoint that accepts JSON `{ "phone": "10digits", "otp": "123456" }`. */
    val smsApiUrl: String,
    val smsApiToken: String,
    val passwordSalt: String,
    val adminUsername: String,
    val adminPassword: String,
    /** Asset backend id, see [org.bhargav.jansho.server.storage.StorageProvider]. */
    val storageProvider: String,
    /** Optional CDN / custom host for public object URLs (no trailing slash). Empty → backend default. */
    val assetPublicBaseUrl: String,
    /** Old public URL prefixes whose trailing path is an object key; inbound values are normalized to keys. */
    val legacyAssetBaseUrls: List<String>,
    val s3Bucket: String,
    val s3Region: String,
    val awsAccessKeyId: String,
    val awsSecretAccessKey: String,
    /** Firebase Web API key used for Identity Toolkit phone auth (send + verify OTP on the server). */
    val firebaseApiKey: String = "",
    val otpTtlSeconds: Int = 300,
    val otpResendCooldownSeconds: Int = 30,
    val otpMaxSendsPerHour: Int = 5,
    val otpMaxVerifyAttempts: Int = 5,
    val otpMaxRequestsPerIpPerHour: Int = 30,
    val cashfreeAppId: String = "",
    val cashfreeSecretKey: String = "",
    /** `sandbox` or `production`. */
    val cashfreeEnv: String = "sandbox",
    /** Public API origin (no trailing slash) Cashfree calls for webhooks / return page. */
    val publicApiBaseUrl: String = "",
    /** `dev` (current account) or `prod` (new account). Secrets stay in the environment. */
    val track: String = "dev",
    /** Atlas host only. Never the username or password. */
    val mongoHost: String = "",
) {
    val paymentsEnabled: Boolean get() = razorpayKeyId.isNotBlank() && razorpayKeySecret.isNotBlank()
    val cashfreeEnabled: Boolean get() = cashfreeAppId.isNotBlank() && cashfreeSecretKey.isNotBlank()

    companion object {
        const val DEFAULT_PASSWORD_SALT = "jansho-local-salt"
        /** Public client key from the dev project's google-services.json. Not a server secret. */
        private const val DEFAULT_FIREBASE_API_KEY = "AIzaSyAl57ptCoK3uqJd-mPfulwdoa_cHQIo0ZE"
        private const val DEV_ATLAS_USER = "pansariwala"
        private const val DEV_ATLAS_HOST = "pansariwala.nl9gm4j.mongodb.net"
        private const val DEV_ATLAS_APP = "pansariwala"
        private const val PROD_ATLAS_HOST = "jansho.ek6od3a.mongodb.net"
        private const val PROD_ATLAS_USER = "janshomaster_db_user"
        private const val DEV_JWT_PLACEHOLDER = "dev-only-change-me-use-64-random-bytes"

        fun fromEnv(): ServerConfig {
            val prod = env("APP_ENV", "dev").equals("prod", ignoreCase = true)
            val mongo = mongoFromEnv(prod)
            return ServerConfig(
            port = env("PORT", "8080").toInt(),
            jwtSecret = jwtSecret(prod),
            jwtIssuer = env("JWT_ISSUER", "jansho"),
            mongoUri = mongo.uri,
            mongoDbName = env("MONGODB_DB", "jansho"),
            razorpayKeyId = env("RAZORPAY_KEY_ID", ""),
            razorpayKeySecret = env("RAZORPAY_KEY_SECRET", ""),
            razorpayXAccountNumber = env("RAZORPAYX_ACCOUNT_NUMBER", ""),
            defaultShopUpi = env("RAZORPAY_TEST_UPI", "success@razorpay"),
            firebaseProjectId = firebaseProjectId(prod),
            fcmServiceAccountJson = fcmServiceAccountFromEnv(),
            devAuth = env("AUTH_DEV_MODE", "false").toBooleanStrict(),
            smsApiUrl = env("SMS_API_URL", ""),
            smsApiToken = env("SMS_API_TOKEN", ""),
            passwordSalt = env("PASSWORD_SALT", DEFAULT_PASSWORD_SALT),
            adminUsername = env("ADMIN_USERNAME", "bhargav"),
            adminPassword = env("ADMIN_PASSWORD", ""),
            storageProvider = env("STORAGE_PROVIDER", "s3"),
            assetPublicBaseUrl = env("ASSET_PUBLIC_BASE_URL", env("S3_PUBLIC_BASE_URL", "")),
            legacyAssetBaseUrls = env(
                "LEGACY_ASSET_BASE_URLS",
                "https://api.jansho.com/uploads,https://dev.api.jansho.com/uploads,https://jansho-assets.s3.ap-south-1.amazonaws.com,https://pansariwala-assets.s3.ap-south-1.amazonaws.com",
            )
                .split(',')
                .map { it.trim() }
                .filter { it.isNotBlank() },
            s3Bucket = env("S3_BUCKET", if (prod) "jansho-assets" else "pansariwala-assets"),
            s3Region = env("AWS_REGION", "ap-south-1"),
            awsAccessKeyId = env("AWS_ACCESS_KEY_ID", ""),
            awsSecretAccessKey = env("AWS_SECRET_ACCESS_KEY", ""),
            firebaseApiKey = firebaseApiKey(prod),
            otpTtlSeconds = env("OTP_TTL_SECONDS", "300").toInt(),
            otpResendCooldownSeconds = env("OTP_RESEND_COOLDOWN_SECONDS", "30").toInt(),
            otpMaxSendsPerHour = env("OTP_MAX_SENDS_PER_HOUR", "5").toInt(),
            otpMaxVerifyAttempts = env("OTP_MAX_VERIFY_ATTEMPTS", "5").toInt(),
            otpMaxRequestsPerIpPerHour = env("OTP_MAX_REQUESTS_PER_IP_PER_HOUR", "30").toInt(),
            cashfreeAppId = env("CASHFREE_APP_ID", ""),
            cashfreeSecretKey = env("CASHFREE_SECRET_KEY", ""),
            cashfreeEnv = env("CASHFREE_ENV", "sandbox"),
            publicApiBaseUrl = env(
                "PUBLIC_API_BASE_URL",
                if (prod) "https://api.jansho.com" else "https://dev.api.jansho.com",
            ).trimEnd('/'),
            track = if (prod) "prod" else "dev",
            mongoHost = mongo.host,
        )
        }

        private data class MongoTarget(val uri: String, val host: String)

        private fun mongoFromEnv(prod: Boolean): MongoTarget {
            System.getenv("MONGODB_URI")?.takeIf { it.isNotBlank() }?.let { uri ->
                val host = hostOf(uri)
                if (prod && host.contains(DEV_ATLAS_HOST)) {
                    error("APP_ENV=prod cannot use the dev Atlas host $DEV_ATLAS_HOST")
                }
                if (!prod && host.contains(PROD_ATLAS_HOST)) {
                    error("The dev server cannot use the production Atlas host $PROD_ATLAS_HOST")
                }
                return MongoTarget(uri, host)
            }
            if (prod) {
                val user = env("MONGODB_USER", PROD_ATLAS_USER)
                val password = env("MONGODB_PASSWORD", "")
                if (password.isBlank()) {
                    error(
                        "Production requires MONGODB_URI or MONGODB_PASSWORD for $user@$PROD_ATLAS_HOST. " +
                            "Do not reuse the dev database.",
                    )
                }
                val encoded = URLEncoder.encode(password, StandardCharsets.UTF_8).replace("+", "%20")
                val uri = "mongodb+srv://$user:$encoded@$PROD_ATLAS_HOST/?appName=jansho"
                return MongoTarget(uri, PROD_ATLAS_HOST)
            }
            val password = System.getenv("MONGODB_PASSWORD")?.takeIf { it.isNotBlank() }
                ?: error("Set MONGODB_URI or MONGODB_PASSWORD for Atlas cluster pansariwala")
            val encoded = URLEncoder.encode(password, StandardCharsets.UTF_8).replace("+", "%20")
            val uri = "mongodb+srv://$DEV_ATLAS_USER:$encoded@$DEV_ATLAS_HOST/?appName=$DEV_ATLAS_APP"
            return MongoTarget(uri, DEV_ATLAS_HOST)
        }

        private fun jwtSecret(prod: Boolean): String {
            val secret = env("JWT_SECRET", if (prod) "" else DEV_JWT_PLACEHOLDER)
            if (prod && (secret.length < 32 || secret == DEV_JWT_PLACEHOLDER)) {
                error("Set a unique JWT_SECRET of at least 32 characters on the production server.")
            }
            return secret
        }

        private fun firebaseProjectId(prod: Boolean): String {
            val id = env("FIREBASE_PROJECT_ID", if (prod) "" else "jansho-dev")
            if (prod && id.isBlank()) {
                error("Set FIREBASE_PROJECT_ID to the ProdApps Firebase project. Dev stays on project jansho-dev.")
            }
            return id
        }

        private fun firebaseApiKey(prod: Boolean): String {
            val key = env("FIREBASE_API_KEY", if (prod) "" else DEFAULT_FIREBASE_API_KEY)
            if (prod && key.isBlank()) {
                error("Set FIREBASE_API_KEY from the ProdApps google-services.json on the production server only.")
            }
            return key
        }

        private fun hostOf(uri: String): String =
            uri.substringAfter("://").substringAfter("@").substringBefore("/").substringBefore("?")

        private fun fcmServiceAccountFromEnv(): String {
            env("FCM_SERVICE_ACCOUNT_JSON", "").takeIf { it.isNotBlank() }?.let { return it.trim().trimStart('\uFEFF') }
            val path = env("FCM_SERVICE_ACCOUNT_FILE", env("GOOGLE_APPLICATION_CREDENTIALS", ""))
            if (path.isBlank()) return ""
            val file = java.io.File(path)
            return runCatching {
                if (!file.isFile) {
                    println("FCM file missing: $path")
                    ""
                } else {
                    file.readText().trim().trimStart('\uFEFF')
                }
            }.onFailure { println("FCM file unreadable: ${it.message}") }.getOrDefault("")
        }

        private fun env(key: String, default: String): String =
            System.getenv(key)?.takeIf { it.isNotBlank() } ?: default
    }
}
