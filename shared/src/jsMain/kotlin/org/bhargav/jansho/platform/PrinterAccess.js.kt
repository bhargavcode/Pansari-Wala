package org.bhargav.jansho.platform

import androidx.compose.runtime.Composable

@Composable
actual fun rememberPrinterAccessRequester(onResult: (granted: Boolean) -> Unit): PrinterAccessRequester =
    NoOpPrinterAccessRequester
