package org.bhargav.jansho.feature.master

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.launch
import org.bhargav.jansho.data.local.AppPreferences
import org.bhargav.jansho.domain.auth.AuthRepository
import org.bhargav.jansho.master.MasterAdminApp
import org.bhargav.jansho.util.AppConstants
import org.koin.compose.koinInject

internal fun sanitizedMasterToken(token: String): String? {
    val trimmed = token.trim()
    if (!trimmed.startsWith(AppConstants.JWT_PREFIX)) return null
    if (trimmed.any { !(it.isLetterOrDigit() || it == '.' || it == '-' || it == '_') }) return null
    return trimmed
}

@Composable
fun MasterHomeScreen(
    onLoggedOut: () -> Unit,
    preferences: AppPreferences = koinInject(),
    authRepository: AuthRepository = koinInject(),
) {
    var token by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        val access = preferences.getAccessToken()
        if (access.isNullOrBlank() || preferences.getRole() != AppConstants.Roles.ADMIN) {
            authRepository.logout()
            onLoggedOut()
        } else {
            token = access
        }
    }
    val access = token ?: return
    MasterAdminApp(
        sessionToken = access,
        onLeave = {
            scope.launch {
                authRepository.logout()
                onLoggedOut()
            }
        },
        modifier = Modifier.fillMaxSize(),
    )
}
