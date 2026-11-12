package org.bhargav.jansho.feature.printer

import androidx.compose.runtime.Composable
import org.bhargav.jansho.i18n.UiText
import org.bhargav.jansho.printer.model.PrinterConnectionState
import org.bhargav.jansho.printer.model.PrinterConnectionType
import org.bhargav.jansho.printer.model.PrinterError
import org.bhargav.jansho.printer.model.PrinterException
import org.bhargav.jansho.printing.NothingToPrintException
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.bhargav.jansho.generated.resources.Res
import org.bhargav.jansho.generated.resources.printer_error_bluetooth_off
import org.bhargav.jansho.generated.resources.printer_error_connection_failed
import org.bhargav.jansho.generated.resources.printer_error_connection_lost
import org.bhargav.jansho.generated.resources.printer_error_no_network
import org.bhargav.jansho.generated.resources.printer_error_not_connected
import org.bhargav.jansho.generated.resources.printer_error_not_found
import org.bhargav.jansho.generated.resources.printer_error_nothing_to_print
import org.bhargav.jansho.generated.resources.printer_error_permission
import org.bhargav.jansho.generated.resources.printer_error_timeout
import org.bhargav.jansho.generated.resources.printer_error_unsupported
import org.bhargav.jansho.generated.resources.printer_error_write_failed
import org.bhargav.jansho.generated.resources.printer_status_connected
import org.bhargav.jansho.generated.resources.printer_status_connecting
import org.bhargav.jansho.generated.resources.printer_status_disconnected
import org.bhargav.jansho.generated.resources.printer_type_ble
import org.bhargav.jansho.generated.resources.printer_type_bluetooth
import org.bhargav.jansho.generated.resources.printer_type_network
import org.bhargav.jansho.generated.resources.printer_type_usb

val PrinterError.messageRes: StringResource
    get() = when (this) {
        PrinterError.PERMISSION_DENIED -> Res.string.printer_error_permission
        PrinterError.BLUETOOTH_OFF -> Res.string.printer_error_bluetooth_off
        PrinterError.NO_NETWORK -> Res.string.printer_error_no_network
        PrinterError.UNSUPPORTED -> Res.string.printer_error_unsupported
        PrinterError.NOT_FOUND -> Res.string.printer_error_not_found
        PrinterError.CONNECTION_FAILED -> Res.string.printer_error_connection_failed
        PrinterError.CONNECTION_LOST -> Res.string.printer_error_connection_lost
        PrinterError.WRITE_FAILED -> Res.string.printer_error_write_failed
        PrinterError.NOT_CONNECTED -> Res.string.printer_error_not_connected
        PrinterError.TIMEOUT -> Res.string.printer_error_timeout
    }

val PrinterConnectionType.labelRes: StringResource
    get() = when (this) {
        PrinterConnectionType.BLUETOOTH -> Res.string.printer_type_bluetooth
        PrinterConnectionType.BLE -> Res.string.printer_type_ble
        PrinterConnectionType.NETWORK -> Res.string.printer_type_network
        PrinterConnectionType.USB -> Res.string.printer_type_usb
    }

@Composable
fun PrinterConnectionState.statusLabel(): String = stringResource(
    when (this) {
        is PrinterConnectionState.Connected -> Res.string.printer_status_connected
        is PrinterConnectionState.Connecting -> Res.string.printer_status_connecting
        else -> Res.string.printer_status_disconnected
    },
)

fun Throwable.toPrintMessage(): UiText = when (this) {
    is NothingToPrintException -> UiText.res(Res.string.printer_error_nothing_to_print)
    is PrinterException -> UiText.res(error.messageRes)
    else -> UiText.res(Res.string.printer_error_connection_failed)
}

suspend fun UiText.resolve(): String = when (this) {
    is UiText.Plain -> value
    is UiText.Res -> if (args.isEmpty()) getString(id) else getString(id, *args.toTypedArray())
}
