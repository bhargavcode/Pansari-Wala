package org.bhargav.jansho.domain.auth

data class Session(
    val accessToken: String,
    val refreshToken: String?,
    val userId: String,
    val shopId: String?,
    val displayName: String?,
)

data class LoginCredentials(
    val identifier: String,
    val password: String,
)

data class MasterOtpProof(
    val playIntegrityToken: String? = null,
    val recaptchaToken: String? = null,
    val androidPackage: String? = null,
    val androidCertSha1: String? = null,
)

sealed interface PosLoginResult {
    data class SignedIn(val session: Session) : PosLoginResult
    data object MasterProofRequired : PosLoginResult
    data class MasterOtpRequired(
        val challengeId: String,
        val sessionId: String,
        val maskedPhone: String,
        val resendAfterSec: Int,
    ) : PosLoginResult
}

interface AuthRepository {
    suspend fun hasSession(): Boolean
    suspend fun login(credentials: LoginCredentials): Result<Session>
    suspend fun posLogin(credentials: LoginCredentials, allowMaster: Boolean): Result<PosLoginResult>
    suspend fun startMasterOtp(
        credentials: LoginCredentials,
        proof: MasterOtpProof,
    ): Result<PosLoginResult.MasterOtpRequired>
    suspend fun resendMasterOtp(
        challengeId: String,
        proof: MasterOtpProof,
    ): Result<PosLoginResult.MasterOtpRequired>
    suspend fun verifyMasterOtp(challengeId: String, otp: String): Result<Session>
    suspend fun logout()
}
