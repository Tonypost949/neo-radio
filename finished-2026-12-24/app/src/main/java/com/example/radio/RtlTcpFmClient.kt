package com.example.radio

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.atan2

/**
 * Real `rtl_tcp` Wi-Fi / Local-Bridge SDR FM Receiver & Wideband FM (WBFM) Demodulator.
 *
 * Connects over TCP to an RTL-SDR dongle running `rtl_tcp` (on a PC/Raspberry Pi over Wi-Fi,
 * or on 127.0.0.1:1234 via a local Android USB-OTG RTL-SDR driver bridge).
 * - Sends standard 5-byte big-endian `rtl_tcp` control packets:
 *     0x01: Set center frequency in Hz (87.5–108.0 MHz)
 *     0x02: Set sample rate (240,000 Hz)
 *     0x03: Set gain mode (0 = auto)
 *     0x08: Set RTL2832U AGC mode (1 = enabled)
 * - Reads raw unsigned 8-bit I/Q byte pairs, runs a real polar-discriminator WBFM demodulator
 *   with 50us de-emphasis and decimation down to 22,050 Hz mono PCM, and streams real live FM
 *   audio directly into [onPcmFrame] (feeding NeoRadio's 31-band EQ, response lights, beat detector,
 *   visualizers, Song ID ring buffer, and live lyric transcription).
 */
class RtlTcpFmClient(
    private val scope: CoroutineScope,
    private val onPcmFrame: (FloatArray) -> Unit,
    private val onStatusChange: (connected: Boolean, message: String) -> Unit
) {
    private var readerJob: Job? = null
    @Volatile private var socket: Socket? = null
    @Volatile private var outputStream: DataOutputStream? = null

    fun connect(host: String, port: Int, initialFreqMhz: Double) {
        disconnect()
        val cleanHost = host.trim()
        if (cleanHost.isEmpty()) {
            onStatusChange(false, "Enter an rtl_tcp host IP (e.g. 192.168.1.100 or 127.0.0.1).")
            return
        }
        onStatusChange(false, "Connecting to rtl_tcp://$cleanHost:$port ...")
        readerJob = scope.launch(Dispatchers.IO) {
            try {
                val sock = Socket()
                sock.connect(InetSocketAddress(cleanHost, port.coerceIn(1, 65535)), 4500)
                sock.soTimeout = 5000
                socket = sock
                val out = DataOutputStream(sock.getOutputStream())
                outputStream = out
                val input = BufferedInputStream(sock.getInputStream(), 32768)

                // Read 12-byte RTL0 header ("RTL0" + tunerType + gainCount)
                val header = ByteArray(12)
                var readHeader = 0
                while (readHeader < 12) {
                    val n = input.read(header, readHeader, 12 - readHeader)
                    if (n < 0) throw IllegalStateException("rtl_tcp server closed during handshake")
                    readHeader += n
                }
                val magic = String(header, 0, 4, Charsets.US_ASCII)
                val tunerInfo = if (magic == "RTL0") "RTL0 handshake OK" else "Connected ($magic)"

                // Configure RTL-SDR for 240 kHz WBFM capture
                sendCommand(out, CMD_SET_SAMPLE_RATE, SDR_SAMPLE_RATE_HZ)
                sendCommand(out, CMD_SET_GAIN_MODE, 0) // Auto gain
                sendCommand(out, CMD_SET_AGC_MODE, 1)  // AGC on
                sendCommand(out, CMD_SET_FREQUENCY, (initialFreqMhz * 1_000_000.0).toInt())

                onStatusChange(true, "LIVE FM IQ ($tunerInfo) @ ${"%.1f".format(initialFreqMhz)} MHz")

                val iqBuf = ByteArray(IQ_CHUNK_BYTES)
                val pcmOut = FloatArray(PCM_FRAME_SAMPLES)
                var prevI = 0f
                var prevQ = 0f
                var deemphState = 0f
                var dcBlock = 0f
                var decAcc = 0f
                var decCount = 0
                var pcmIdx = 0
                // Decimation factor from 240,000 Hz IQ -> ~22,050 Hz audio (~11x)
                val decimation = 11
                val deemphAlpha = 0.22f

                while (isActive && !sock.isClosed) {
                    val n = input.read(iqBuf, 0, iqBuf.size)
                    if (n <= 0) break
                    var i = 0
                    while (i + 1 < n) {
                        val curI = ((iqBuf[i].toInt() and 0xFF) - 127.5f) / 127.5f
                        val curQ = ((iqBuf[i + 1].toInt() and 0xFF) - 127.5f) / 127.5f
                        i += 2

                        // Complex conjugate multiply: cur * conj(prev) -> instantaneous phase delta
                        val real = curI * prevI + curQ * prevQ
                        val imag = curQ * prevI - curI * prevQ
                        prevI = curI
                        prevQ = curQ

                        val instFreq = atan2(imag.toDouble(), real.toDouble()).toFloat() / PI.toFloat()
                        decAcc += instFreq
                        decCount++

                        if (decCount >= decimation) {
                            val avg = decAcc / decimation
                            decAcc = 0f
                            decCount = 0

                            // DC removal + 50us FM de-emphasis low-pass
                            dcBlock = dcBlock * 0.995f + avg * 0.005f
                            val centered = (avg - dcBlock) * 2.2f
                            deemphState += deemphAlpha * (centered - deemphState)

                            pcmOut[pcmIdx++] = deemphState.coerceIn(-1f, 1f)
                            if (pcmIdx >= pcmOut.size) {
                                onPcmFrame(pcmOut.copyOf())
                                pcmIdx = 0
                            }
                        }
                    }
                }
                onStatusChange(false, "rtl_tcp stream ended.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onStatusChange(false, "rtl_tcp connection error: ${e.message ?: "Host unreachable"}")
            } finally {
                closeSocketQuietly()
            }
        }
    }

    fun tuneFrequency(freqMhz: Double) {
        val out = outputStream ?: return
        val hz = (freqMhz.coerceIn(87.5, 108.0) * 1_000_000.0).toInt()
        scope.launch(Dispatchers.IO) {
            runCatching {
                sendCommand(out, CMD_SET_FREQUENCY, hz)
                onStatusChange(true, "LIVE FM IQ tuned @ ${"%.1f".format(freqMhz)} MHz")
            }
        }
    }

    fun disconnect() {
        readerJob?.cancel()
        readerJob = null
        closeSocketQuietly()
        onStatusChange(false, "Disconnected")
    }

    private fun closeSocketQuietly() {
        runCatching { outputStream?.close() }
        runCatching { socket?.close() }
        outputStream = null
        socket = null
    }

    private fun sendCommand(out: DataOutputStream, cmd: Byte, param: Int) {
        val buf = ByteBuffer.allocate(5).order(ByteOrder.BIG_ENDIAN)
        buf.put(cmd)
        buf.putInt(param)
        out.write(buf.array())
        out.flush()
    }

    companion object {
        private const val CMD_SET_FREQUENCY: Byte = 0x01
        private const val CMD_SET_SAMPLE_RATE: Byte = 0x02
        private const val CMD_SET_GAIN_MODE: Byte = 0x03
        private const val CMD_SET_AGC_MODE: Byte = 0x08
        private const val SDR_SAMPLE_RATE_HZ = 240_000
        private const val IQ_CHUNK_BYTES = 16_384
        private const val PCM_FRAME_SAMPLES = 512
    }
}
