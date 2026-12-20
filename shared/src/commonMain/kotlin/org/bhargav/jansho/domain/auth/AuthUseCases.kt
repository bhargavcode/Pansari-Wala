package org.bhargav.jansho.domain.auth

class LoginUseCase(
    private val authRepository: AuthRepository,
) {
    suspend operator fun invoke(credentials: LoginCredentials): Result<Session> {
        val identifier = credentials.identifier.trim()
        val password = credentials.password.trim()
        if (identifier.isBlank() || password.length < 4) {
            return Result.failure(
                IllegalArgumentException("Enter a valid phone/email and password (min 4 chars)."),
            )
        }
        return authRepository.login(LoginCredentials(identifier, password))
    }

    suspend fun pos(credentials: LoginCredentials, allowMaster: Boolean): Result<org.bhargav.jansho.domain.auth.PosLoginResult> {
        val identifier = credentials.identifier.trim()
        val password = credentials.password.trim()
        if (identifier.isBlank() || password.length < 4) {
            return Result.failure(
                IllegalArgumentException("Enter a valid phone/email and password (min 4 chars)."),
            )
        }
        return authRepository.posLogin(LoginCredentials(identifier, password), allowMaster)
    }
}

class ObserveSessionUseCase(
    private val authRepository: AuthRepository,
) {
    suspend fun hasSession(): Boolean = authRepository.hasSession()
}
