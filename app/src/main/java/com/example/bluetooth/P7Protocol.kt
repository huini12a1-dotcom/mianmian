package com.example.bluetooth

import android.util.Log

object P7Protocol {
    private const val TAG = "P7Protocol"

    const val MAGIC0 = 0x77.toByte()
    const val MAGIC1 = 0xCC.toByte()
    const val FCS0 = 0x00.toByte()
    const val FCS1 = 0x00.toByte()

    // Command Message IDs
    const val MSG_ID_HANDSHAKE: Byte = 0x50.toByte()
    const val MSG_ID_GET_INFO: Byte = 0x00.toByte()
    const val MSG_ID_GET_WAVELENGTH: Byte = 0x61.toByte()
    const val MSG_ID_MEASURE: Byte = 0x60.toByte()
    const val MSG_ID_KEYWORD_ERROR: Byte = 0xF0.toByte()
    const val MSG_ID_KEY_PRESS: Byte = 0x10.toByte()

    val WAVELENGTHS = listOf(
        410, 435, 460, 485, 510, 535, 560, 585, 610,
        645, 680, 705, 730, 760, 810, 860, 900, 940
    )

    val WHITEBOARD_COEFFICIENTS = mapOf(
        410 to 0.984, 435 to 0.985, 460 to 0.986, 485 to 0.987,
        510 to 0.987, 535 to 0.987, 560 to 0.988, 585 to 0.988,
        610 to 0.988, 645 to 0.988, 680 to 0.988, 705 to 0.988,
        730 to 0.988, 760 to 0.987, 810 to 0.987, 860 to 0.988,
        900 to 0.988, 940 to 0.987
    )

    /**
     * Builds a complete data packet based on P7_link protocol.
     */
    fun buildPacket(msgId: Byte, payload: ByteArray = ByteArray(0)): ByteArray {
        val len = payload.size
        val len0 = (len and 0xFF).toByte()
        val len1 = ((len shr 8) and 0xFF).toByte()

        val header = byteArrayOf(
            MAGIC0,
            MAGIC1,
            len0,
            len1,
            0xFF.toByte(), // extern0
            0xFF.toByte(), // extern1
            0x01.toByte(), // sysid
            0xA0.toByte(), // compid
            msgId
        )

        val dataBeforeChecksum = header + payload

        var sum = 0
        for (b in dataBeforeChecksum) {
            sum += b.toInt() and 0xFF
        }
        val checksum = (sum and 0xFF).toByte()

        return dataBeforeChecksum + byteArrayOf(checksum, FCS0, FCS1)
    }

    /**
     * Formulates Handshake command (0x50)
     * terminalType: 0 = Null terminator (\0), 1 = None, 2 = \r\n, 3 = \n
     */
    fun getHandshakeCommand(key: String, terminalType: Int = 0): ByteArray {
        val keyBytes = key.toByteArray(Charsets.US_ASCII)
        val suffix = when (terminalType) {
            0 -> byteArrayOf(0x00.toByte()) // \0 (C-string compatibility)
            1 -> byteArrayOf()             // None (Raw text)
            2 -> byteArrayOf(0x0D.toByte(), 0x0A.toByte()) // \r\n (CRLF)
            3 -> byteArrayOf(0x0A.toByte()) // \n (LF)
            else -> byteArrayOf()
        }
        val payload = keyBytes + suffix
        return buildPacket(MSG_ID_HANDSHAKE, payload)
    }

    /**
     * Formulates Get Device Info command (0x00)
     */
    fun getDeviceInfoCommand(): ByteArray {
        return buildPacket(MSG_ID_GET_INFO)
    }

    /**
     * Formulates Get Wavelength command (0x61)
     */
    fun getWavelengthCommand(): ByteArray {
        val payload = ByteArray(12) { 0xFF.toByte() }
        return buildPacket(MSG_ID_GET_WAVELENGTH, payload)
    }

    /**
     * Formulates Calibration measurement command (0x60, light on)
     */
    fun getWhiteboardCalibrationCommand(): ByteArray {
        val payload = ByteArray(12) { 0xFF.toByte() }
        payload[0] = 0x01.toByte() // Light source enabled
        payload[1] = 0x01.toByte() // Auto integration
        payload[2] = 0x01.toByte() // Calibration mode
        payload[3] = 0x00.toByte()
        return buildPacket(MSG_ID_MEASURE, payload)
    }

    /**
     * Formulates Dark Current calibration command (0x60, light off)
     */
    fun getDarkCurrentCalibrationCommand(): ByteArray {
        val payload = ByteArray(12) { 0xFF.toByte() }
        payload[0] = 0x00.toByte() // Light source disabled
        payload[1] = 0x01.toByte() // Auto integration
        payload[2] = 0x02.toByte() // Sample measurement
        payload[3] = 0x00.toByte()
        return buildPacket(MSG_ID_MEASURE, payload)
    }

    /**
     * Formulates Cotton/Sample measurement command (0x60, light on)
     */
    fun getSampleMeasurementCommand(): ByteArray {
        val payload = ByteArray(12) { 0xFF.toByte() }
        payload[0] = 0x01.toByte() // Light source enabled
        payload[1] = 0x01.toByte() // Auto integration
        payload[2] = 0x02.toByte() // Sample measurement
        payload[3] = 0x00.toByte()
        return buildPacket(MSG_ID_MEASURE, payload)
    }

    /**
     * Parsing result data structure.
     */
    sealed class ParseResult {
        data class HandshakeResponse(val success: Boolean) : ParseResult()
        data class DeviceInfoResponse(
            val model: String,
            val serialNumber: String,
            val mcuVersion: String,
            val hardwareVersion: String
        ) : ParseResult()
        data class WavelengthResponse(val wavelengths: List<Int>) : ParseResult()
        data class MeasurementResponse(
            val isCalibration: Boolean,
            val isDarkCurrent: Boolean,
            val dataPoints: List<Int> // intensities for each band
        ) : ParseResult()
        data class ErrorResponse(val errorCode: Int, val description: String) : ParseResult()
        data class KeyPressHandled(val keyType: Byte) : ParseResult()
        object ChecksumError : ParseResult()
        object InvalidFormat : ParseResult()
    }

    /**
     * Parses a received packet.
     */
    fun parsePacket(bytes: ByteArray): ParseResult {
        if (bytes.size < 12) {
            return ParseResult.InvalidFormat
        }

        // Verify start bytes
        if (bytes[0] != MAGIC0 || bytes[1] != MAGIC1) {
            return ParseResult.InvalidFormat
        }

        // Verify end bytes (lenient check to support custom MCU implementations or serial formats, e.g. CRLF suffixes)
        val tail0 = bytes[bytes.size - 2]
        val tail1 = bytes[bytes.size - 1]
        val isStandardTail = (tail0 == FCS0 && tail1 == FCS1) || (tail0 == 0x0D.toByte() && tail1 == 0x0A.toByte())
        if (!isStandardTail) {
            Log.w(TAG, "Notice: Tail signature mismatch (${tail0.toInt() and 0xFF}, ${tail1.toInt() and 0xFF}); relying on packet checksum.")
        }

        // Parse length of payload
        val len0 = bytes[2].toInt() and 0xFF
        val len1 = bytes[3].toInt() and 0xFF
        val payloadLen = len0 or (len1 shl 8)

        if (bytes.size != 12 + payloadLen) {
            Log.w(TAG, "Expected size ${12 + payloadLen} but got ${bytes.size}")
            return ParseResult.InvalidFormat
        }

        // Verify Checksum
        val checksumIndex = 8 + payloadLen + 1
        val receivedChecksum = bytes[checksumIndex]
        var sum = 0
        for (i in 0 until checksumIndex) {
            sum += bytes[i].toInt() and 0xFF
        }
        val computedChecksum = (sum and 0xFF).toByte()

        if (receivedChecksum != computedChecksum) {
            Log.e(TAG, "Checksum mismatch! Received ${receivedChecksum.toInt() and 0xFF}, computed ${computedChecksum.toInt() and 0xFF}")
            return ParseResult.ChecksumError
        }

        val msgId = bytes[8]
        val payload = bytes.copyOfRange(9, 9 + payloadLen)

        return when (msgId) {
            MSG_ID_HANDSHAKE -> {
                if (payload.isNotEmpty()) {
                    ParseResult.HandshakeResponse(payload[0] == 0x01.toByte())
                } else {
                    ParseResult.InvalidFormat
                }
            }
            MSG_ID_GET_INFO -> {
                if (payload.size >= 16) {
                    val model = String(payload.copyOfRange(0, 4), Charsets.US_ASCII).trim()
                    val sn = String(payload.copyOfRange(4, 8), Charsets.US_ASCII).trim()
                    // Extract versions (Little Endian bytes to version string)
                    val mcuVer = "${payload[11].toInt() and 0xFF}.${payload[10].toInt() and 0xFF}.${payload[9].toInt() and 0xFF}.${payload[8].toInt() and 0xFF}"
                    val hwVer = "${payload[15].toInt() and 0xFF}.${payload[14].toInt() and 0xFF}.${payload[13].toInt() and 0xFF}.${payload[12].toInt() and 0xFF}"
                    ParseResult.DeviceInfoResponse(model, sn, mcuVer, hwVer)
                } else {
                    ParseResult.InvalidFormat
                }
            }
            MSG_ID_GET_WAVELENGTH -> {
                // Parse List of wavelengths (uint16 little endian)
                val totalValues = payloadLen / 2
                val wavelengths = mutableListOf<Int>()
                for (i in 0 until totalValues) {
                    val b0 = payload[i * 2].toInt() and 0xFF
                    val b1 = payload[i * 2 + 1].toInt() and 0xFF
                    val wl = b0 or (b1 shl 8)
                    wavelengths.add(wl)
                }
                ParseResult.WavelengthResponse(wavelengths)
            }
            MSG_ID_MEASURE -> {
                // Returns header payload (12 bytes) + 16 bit measurement records
                if (payload.size >= 12) {
                    val isLightOn = payload[0] == 0x01.toByte()
                    val mode = payload[2].toInt() and 0xFF // 01 calibration, 02 sample measure

                    val isCalibration = mode == 0x01
                    val isDarkCurrent = !isLightOn && mode == 0x02

                    val measurementPayloadSize = payload.size - 12
                    val totalRecords = measurementPayloadSize / 2
                    val intensities = mutableListOf<Int>()

                    for (i in 0 until totalRecords) {
                        val offset = 12 + i * 2
                        val b0 = payload[offset].toInt() and 0xFF
                        val b1 = payload[offset + 1].toInt() and 0xFF
                        intensities.add(b0 or (b1 shl 8))
                    }
                    ParseResult.MeasurementResponse(isCalibration, isDarkCurrent, intensities)
                } else {
                    ParseResult.InvalidFormat
                }
            }
            MSG_ID_KEY_PRESS -> {
                if (payload.isNotEmpty()) {
                    ParseResult.KeyPressHandled(payload[0])
                } else {
                    ParseResult.InvalidFormat
                }
            }
            MSG_ID_KEYWORD_ERROR -> {
                if (payload.size >= 4) {
                    val code0 = payload[0].toInt() and 0xFF
                    val code1 = payload[1].toInt() and 0xFF
                    val errCode = code0 or (code1 shl 8)
                    val desc = when (errCode) {
                        0x0007 -> "KEY Verification Failed"
                        0x0002 -> "Auto-integration Whiteboard Calibration Failed"
                        else -> "Unknown device error"
                    }
                    ParseResult.ErrorResponse(errCode, desc)
                } else {
                    ParseResult.InvalidFormat
                }
            }
            else -> ParseResult.InvalidFormat
        }
    }

    /**
     * Core formula to compute reflectance for a target band.
     * 公式: 反射率 = (采集样品数据 + 暗电流采集) / (白板定标数据 - 暗电流采集) * 白板系数
     */
    fun calculateReflectance(
        wavelength: Int,
        sampleVal: Double,
        darkVal: Double,
        whiteboardVal: Double,
        useLiteralFormula: Boolean = true
    ): Double {
        val coeff = WHITEBOARD_COEFFICIENTS[wavelength] ?: 1.0
        val denominator = whiteboardVal - darkVal
        if (denominator == 0.0) return 0.0

        return if (useLiteralFormula) {
            // Literal user requested formula: (sampleVal + darkVal) / (whiteboardVal - darkVal) * coeff
            ((sampleVal + darkVal) / denominator) * coeff
        } else {
            // Standard subtraction spectroscopy formula: (sampleVal - darkVal) / (whiteboardVal - darkVal) * coeff
            val numerator = sampleVal - darkVal
            (numerator / denominator) * coeff
        }
    }
}
