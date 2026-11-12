package org.bhargav.jansho.printer

import org.bhargav.jansho.printer.transport.PrinterTransport
import org.bhargav.jansho.printer.transport.bluetooth.BlePrinterTransport
import org.bhargav.jansho.printer.transport.network.NetworkPrinterTransport

object IosPrinterTransports {
    fun create(): List<PrinterTransport> = listOf(
        BlePrinterTransport(),
        NetworkPrinterTransport(),
    )
}
