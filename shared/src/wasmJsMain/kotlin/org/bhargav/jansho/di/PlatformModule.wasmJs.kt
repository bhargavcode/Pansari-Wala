package org.bhargav.jansho.di

import org.bhargav.jansho.printer.transport.browser.browserPrinterTransports
import org.bhargav.jansho.platform.DeviceLocation
import org.bhargav.jansho.platform.WasmJsDeviceLocation
import org.bhargav.jansho.platform.ImagePicker
import org.bhargav.jansho.platform.NoOpRazorpayCheckout
import org.bhargav.jansho.platform.OtpAppVerifier
import org.bhargav.jansho.platform.PhoneAuthGateway
import org.bhargav.jansho.platform.WebOtpAppVerifier
import org.bhargav.jansho.platform.RazorpayCheckout
import org.bhargav.jansho.platform.ServerPhoneAuthGateway
import org.bhargav.jansho.platform.WasmJsImagePicker
import org.bhargav.jansho.printer.PrinterManager
import org.koin.core.module.Module
import org.koin.dsl.module

actual val platformModule: Module = module {
    single<DeviceLocation> { WasmJsDeviceLocation() }
    single<OtpAppVerifier> { WebOtpAppVerifier() }
    single<PhoneAuthGateway> { ServerPhoneAuthGateway(get(), get()) }
    single<ImagePicker> { WasmJsImagePicker() }
    single<org.bhargav.jansho.platform.PhoneAutofill> { org.bhargav.jansho.platform.NoPhoneAutofill() }
    single<org.bhargav.jansho.platform.DocumentPicker> { org.bhargav.jansho.platform.WasmJsDocumentPicker() }
    single<RazorpayCheckout> { NoOpRazorpayCheckout() }
    single<org.bhargav.jansho.platform.TextTranslator> { org.bhargav.jansho.platform.NoTextTranslator }
    single { PrinterManager(browserPrinterTransports(), get()) }
}
