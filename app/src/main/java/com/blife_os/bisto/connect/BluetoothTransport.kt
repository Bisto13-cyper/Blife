package com.blife_os.bisto.connect

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.blife_os.bisto.core.Blr
import com.blife_os.bisto.core.TransferWire
import java.io.DataInputStream
import java.io.OutputStream
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Bluetooth Classic, which is the whole transport (spec 9.2).
 *
 * No sockets over Wi-Fi, no hotspot, no INTERNET permission: one phone opens a server socket on the
 * app's own service record, the other connects to it, and the two exchange length-prefixed frames.
 * Discovery is limited to what the phone can already see or is already paired with, and the scan
 * permission is declared `neverForLocation`, so asking to look for a nearby phone never turns into
 * asking for his location.
 */
object BluetoothPermissions {

    /** What the page must ask for on this Android version, before it touches Bluetooth. */
    fun required(): Array<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_ADVERTISE
        )
    } else {
        // Before Android 12 the Bluetooth permissions are granted at install; there is nothing to
        // ask for, and location is not needed for a paired device either.
        emptyArray()
    }

    fun granted(context: Context): Boolean = required().all { permission ->
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    /** Which one is missing, so the page can say what it is for instead of a generic refusal. */
    fun missing(context: Context): List<String> = required().filter { permission ->
        ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED
    }
}

/**
 * One live link. Frames arrive on a reading thread and are handed to [onFrame]; the class closes
 * quietly, because a phone walking out of range is an ordinary end, not a crash.
 */
@SuppressLint("MissingPermission")
class BluetoothLink(
    private val socket: BluetoothSocket,
    private val onFrame: (ByteArray) -> Unit,
    private val onClosed: (String?) -> Unit
) {
    private val input = DataInputStream(socket.inputStream)
    private val output: OutputStream = socket.outputStream
    private val running = AtomicBoolean(true)

    val peerName: String
        get() = runCatching { socket.remoteDevice?.name ?: "" }.getOrDefault("")

    fun start() {
        Thread {
            try {
                while (running.get()) {
                    val length = input.readInt()
                    if (length <= 0 || length > MAX_FRAME) {
                        onClosed("the other phone sent something this app cannot read")
                        break
                    }
                    val body = ByteArray(length)
                    input.readFully(body)
                    onFrame(body)
                }
            } catch (error: Exception) {
                if (running.get()) onClosed(error.message ?: "the link ended")
            } finally {
                close()
            }
        }.apply { isDaemon = true; name = "blife-bluetooth-read" }.start()
    }

    @Synchronized
    fun send(message: TransferWire.Message): Boolean = runCatching {
        val frame = TransferWire.encode(message)
        output.write(frame)
        output.flush()
        true
    }.getOrDefault(false)

    @Synchronized
    fun close() {
        if (!running.getAndSet(false)) return
        runCatching { socket.close() }
        onClosed(null)
    }

    companion object {
        /** A frame bigger than this is not a message of ours; refusing it keeps a bad peer cheap. */
        const val MAX_FRAME = 32 * 1024 * 1024
    }
}

/**
 * The two ways a session starts: wait for the other phone, or go and find it.
 *
 * Nothing here talks to a server or the internet. A session is one socket, held for as long as the
 * transfer lasts and closed the moment it is done or he disconnects.
 */
class BluetoothTransport(private val context: Context) {

    private val uuid: UUID = UUID.fromString(TransferWire.SERVICE_UUID)
    private var server: BluetoothServerSocket? = null
    private var link: BluetoothLink? = null

    private val manager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager

    val adapter: BluetoothAdapter? get() = manager?.adapter

    fun supported(): Boolean = adapter != null

    fun enabled(): Boolean = adapter?.isEnabled == true

    /** Turning Bluetooth on is a user action; it still needs the connect permission to ask. */
    @SuppressLint("MissingPermission")
    fun requestEnable(): Boolean = runCatching {
        if (!BluetoothPermissions.granted(context)) return false
        adapter?.enable() == true
    }.getOrDefault(false)

    /** A phone's name, read behind the permission check rather than at the call site. */
    @SuppressLint("MissingPermission")
    fun nameOf(device: BluetoothDevice): String = runCatching {
        if (!BluetoothPermissions.granted(context)) return device.address
        device.name ?: device.address
    }.getOrDefault(device.address)

    /** Phones this one already knows: no scan, no location, no discovery. */
    @SuppressLint("MissingPermission")
    fun paired(): List<BluetoothDevice> =
        if (BluetoothPermissions.granted(context) && enabled()) {
            runCatching { adapter?.bondedDevices?.toList().orEmpty() }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

    /** Waits for the other phone to connect. The server socket closes as soon as one does. */
    @SuppressLint("MissingPermission")
    fun host(
        onFrame: (ByteArray) -> Unit,
        onClosed: (String?) -> Unit,
        onListening: () -> Unit
    ): Boolean {
        if (!BluetoothPermissions.granted(context) || !enabled()) return false
        val bluetooth = adapter ?: return false
        return runCatching {
            val socket = bluetooth.listenUsingRfcommWithServiceRecord(TransferWire.SERVICE_NAME, uuid)
            server = socket
            onListening()
            Thread {
                try {
                    val accepted = socket.accept()
                    runCatching { socket.close() }
                    server = null
                    attach(accepted, onFrame, onClosed)
                } catch (error: Exception) {
                    runCatching { socket.close() }
                    server = null
                    onClosed(error.message ?: "the session was closed")
                }
            }.apply { isDaemon = true; name = "blife-bluetooth-accept" }.start()
            true
        }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    fun connectTo(device: BluetoothDevice, onFrame: (ByteArray) -> Unit, onClosed: (String?) -> Unit): Boolean {
        if (!BluetoothPermissions.granted(context) || !enabled()) return false
        return runCatching {
            Thread {
                try {
                    val socket = device.createRfcommSocketToServiceRecord(uuid)
                    runCatching { adapter?.cancelDiscovery() }
                    socket.connect()
                    attach(socket, onFrame, onClosed)
                } catch (error: Exception) {
                    onClosed(error.message ?: "the phone could not be reached")
                }
            }.apply { isDaemon = true; name = "blife-bluetooth-connect" }.start()
            true
        }.getOrDefault(false)
    }

    private fun attach(socket: BluetoothSocket, onFrame: (ByteArray) -> Unit, onClosed: (String?) -> Unit) {
        val live = BluetoothLink(socket, onFrame, onClosed)
        link = live
        live.start()
    }

    fun send(message: TransferWire.Message): Boolean = link?.send(message) == true

    fun peerName(): String = link?.peerName.orEmpty()

    fun close() {
        runCatching { server?.close() }
        server = null
        link?.close()
        link = null
    }

    /** A frame's type without decoding the whole message, for the log and the state machine. */
    fun typeOf(frame: ByteArray): Int? = TransferWire.typeOf(frame)

    /** Only used by the package reader: a body is a length-prefixed blob. */
    fun bodyOf(frame: ByteArray): ByteArray? = runCatching {
        val reader = Blr.Reader(frame)
        reader.int()
        val length = reader.int()
        reader.take(length)
    }.getOrNull()
}
