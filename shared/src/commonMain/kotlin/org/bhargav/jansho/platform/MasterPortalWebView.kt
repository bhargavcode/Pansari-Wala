package org.bhargav.jansho.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Loads the master portal and injects the admin JWT into web storage. */
@Composable
expect fun MasterPortalWebView(
    url: String,
    token: String,
    modifier: Modifier = Modifier,
)
