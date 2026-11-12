package org.bhargav.jansho.printing

import org.bhargav.jansho.data.local.SessionStore
import org.bhargav.jansho.printer.PrinterSettingsCodec
import org.bhargav.jansho.printer.PrinterSettingsStore
import org.bhargav.jansho.printer.model.PrinterSettings
import org.bhargav.jansho.util.AppConstants

class SessionPrinterSettingsStore(
    private val store: SessionStore,
) : PrinterSettingsStore {
    override suspend fun load(): PrinterSettings? =
        PrinterSettingsCodec.decode(store.getString(AppConstants.PRINTER_SETTINGS_KEY))

    override suspend fun save(settings: PrinterSettings) {
        store.putStrings(mapOf(AppConstants.PRINTER_SETTINGS_KEY to PrinterSettingsCodec.encode(settings)))
    }
}
