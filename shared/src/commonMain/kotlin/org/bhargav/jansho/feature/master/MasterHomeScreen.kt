package org.bhargav.jansho.feature.master

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.bhargav.jansho.api.ApiRuntime
import org.bhargav.jansho.data.local.AppPreferences
import org.bhargav.jansho.designsystem.JanshoScreen
import org.bhargav.jansho.domain.auth.AuthRepository
import org.bhargav.jansho.platform.MasterPortalWebView
import org.bhargav.jansho.util.AppConstants
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.bhargav.jansho.generated.resources.Res
import org.bhargav.jansho.generated.resources.action_logout
import org.bhargav.jansho.generated.resources.master_home_title

@Composable
fun MasterHomeScreen(
    onLoggedOut: () -> Unit,
    preferences: AppPreferences = koinInject(),
    authRepository: AuthRepository = koinInject(),
) {
    var token by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        token = preferences.getAccessToken()
        if (token.isNullOrBlank() || preferences.getRole() != AppConstants.Roles.ADMIN) {
            authRepository.logout()
            onLoggedOut()
        }
    }
    val access = token
    JanshoScreen {
        Column(Modifier.fillMaxSize()) {
            TextButton(
                onClick = {
                    scope.launch {
                        authRepository.logout()
                        onLoggedOut()
                    }
                },
                modifier = Modifier.padding(horizontal = 8.dp),
            ) {
                Text(stringResource(Res.string.action_logout))
            }
            Text(
                text = stringResource(Res.string.master_home_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            if (!access.isNullOrBlank()) {
                MasterPortalWebView(
                    url = masterPortalUrl(),
                    token = access,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                )
            }
        }
    }
}

internal fun masterPortalUrl(): String {
    val base = ApiRuntime.baseUrl
    return if (base.contains(AppConstants.DEV_API_HOST) || base.contains("localhost") || base.contains("127.0.0.1")) {
        AppConstants.MasterWeb.DEV_PORTAL_URL
    } else {
        AppConstants.MasterWeb.PROD_PORTAL_URL
    }
}

internal fun sanitizedMasterToken(token: String): String? {
    val trimmed = token.trim()
    if (!trimmed.startsWith(AppConstants.JWT_PREFIX)) return null
    if (trimmed.any { !(it.isLetterOrDigit() || it == '.' || it == '-' || it == '_') }) return null
    return trimmed
}
