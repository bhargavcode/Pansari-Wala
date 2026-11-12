package org.bhargav.jansho.di

import org.bhargav.jansho.platform.AndroidDeviceLocation
import org.bhargav.jansho.platform.AndroidImagePicker
import org.bhargav.jansho.platform.AndroidOtpAppVerifier
import org.bhargav.jansho.platform.OtpAppVerifier
import org.bhargav.jansho.platform.AndroidRazorpayCheckout
import org.bhargav.jansho.platform.DeviceLocation
import org.bhargav.jansho.platform.ImagePicker
import org.bhargav.jansho.platform.AndroidTextTranslator
import org.bhargav.jansho.platform.TextTranslator
import org.bhargav.jansho.platform.PhoneAuthGateway
import org.bhargav.jansho.platform.RazorpayCheckout
import org.bhargav.jansho.platform.ServerPhoneAuthGateway
import org.bhargav.jansho.printer.AndroidPrinterTransports
import org.bhargav.jansho.printer.PrinterManager
import org.bhargav.jansho.printer.encoder.EscPosEncoder
import org.bhargav.jansho.printer.text.AndroidTextRasterizer
import org.bhargav.jansho.printing.external.ExternalPrintGateway
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.module

actual val platformModule: Module = module {
    single { AndroidDeviceLocation(androidContext()) }
    single<DeviceLocation> { get<AndroidDeviceLocation>() }
    single<OtpAppVerifier> { AndroidOtpAppVerifier(androidContext()) }
    single<PhoneAuthGateway> { ServerPhoneAuthGateway(get(), get()) }
    single<ImagePicker> { AndroidImagePicker() }
    single<org.bhargav.jansho.platform.PhoneAutofill> {
        org.bhargav.jansho.platform.AndroidPhoneAutofill(androidContext())
    }
    single<org.bhargav.jansho.platform.DocumentPicker> { org.bhargav.jansho.platform.AndroidDocumentPicker() }
    single<RazorpayCheckout> { AndroidRazorpayCheckout() }
    single<TextTranslator> { AndroidTextTranslator(androidContext()) }
    single {
        PrinterManager(
            transports = AndroidPrinterTransports.create(androidContext()),
            store = get(),
            encoder = EscPosEncoder(textRasterizer = AndroidTextRasterizer()),
        )
    }
    single { ExternalPrintGateway(androidContext(), get()) }
}
