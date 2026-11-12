package org.bhargav.jansho.di

import org.bhargav.jansho.platform.DeviceLocation
import org.bhargav.jansho.platform.IosDeviceLocation
import org.bhargav.jansho.platform.ImagePicker
import org.bhargav.jansho.platform.IosImagePicker
import org.bhargav.jansho.platform.IosOtpAppVerifier
import org.bhargav.jansho.platform.OtpAppVerifier
import org.bhargav.jansho.platform.IosRazorpayCheckout
import org.bhargav.jansho.platform.PhoneAuthGateway
import org.bhargav.jansho.platform.RazorpayCheckout
import org.bhargav.jansho.platform.ServerPhoneAuthGateway
import org.bhargav.jansho.printer.IosPrinterTransports
import org.bhargav.jansho.printer.PrinterManager
import org.bhargav.jansho.printer.encoder.EscPosEncoder
import org.bhargav.jansho.printer.text.IosTextRasterizer
import org.koin.core.module.Module
import org.koin.dsl.module

actual val platformModule: Module = module {
    single<DeviceLocation> { IosDeviceLocation() }
    single<OtpAppVerifier> { IosOtpAppVerifier() }
    single<PhoneAuthGateway> { ServerPhoneAuthGateway(get(), get()) }
    single<ImagePicker> { IosImagePicker() }
    single<org.bhargav.jansho.platform.PhoneAutofill> { org.bhargav.jansho.platform.NoPhoneAutofill() }
    single<org.bhargav.jansho.platform.DocumentPicker> { org.bhargav.jansho.platform.IosDocumentPicker() }
    single<RazorpayCheckout> { IosRazorpayCheckout() }
    single<org.bhargav.jansho.platform.TextTranslator> { org.bhargav.jansho.platform.IosTextTranslator() }
    single {
        PrinterManager(
            transports = IosPrinterTransports.create(),
            store = get(),
            encoder = EscPosEncoder(textRasterizer = IosTextRasterizer()),
        )
    }
}
