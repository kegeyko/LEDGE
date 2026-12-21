package com.ledge.app.protocol

import java.util.UUID
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

enum class RgbOrder(val label: String) {
    RGB("RGB"),
    RBG("RBG"),
    GRB("GRB"),
    GBR("GBR"),
    BRG("BRG"),
    BGR("BGR");

    fun remap(r: Int, g: Int, b: Int): Triple<Int, Int, Int> {
        val rr = r.coerceIn(0, 255)
        val gg = g.coerceIn(0, 255)
        val bb = b.coerceIn(0, 255)
        return when (this) {
            RGB -> Triple(rr, gg, bb)
            RBG -> Triple(rr, bb, gg)
            GRB -> Triple(gg, rr, bb)
            GBR -> Triple(gg, bb, rr)
            BRG -> Triple(bb, rr, gg)
            BGR -> Triple(bb, gg, rr)
        }
    }
}

data class HardwareEffect(
    val modeId: Int,
    val subType: Int,
    val name: String,
    val category: String
) {
    val key: String get() = "$subType:$modeId"
    val hexLabel: String get() = "0x%02X".format(modeId)
}

/**
 * Verified BLE protocol for MELK-OA10 / Magic Lantern / ELK-BLEDOM controllers.
 * Live-verified on MELK-OA10   34 (BE:69:D4:0C:20:0D):
 *   Service: 0000fff0-0000-1000-8000-00805f9b34fb
 *   Write:   0000fff3-0000-1000-8000-00805f9b34fb (write-without-response)
 *   Note:    Do NOT subscribe to fff4 before writing — WinRT/some firmware drops connection.
 */
object MelkProtocol {
    val SERVICE_UUID: UUID = UUID.fromString("0000fff0-0000-1000-8000-00805f9b34fb")
    val WRITE_CHAR_UUID: UUID = UUID.fromString("0000fff3-0000-1000-8000-00805f9b34fb")
    val NOTIFY_CHAR_UUID: UUID = UUID.fromString("0000fff4-0000-1000-8000-00805f9b34fb")

    private val LED_NAME_KEYWORDS = listOf(
        "MELK", "OA10", "OA21", "ELK", "BLEDOM", "BLEDDM",
        "LED", "LOTUS", "MAGIC", "BJ_", "RGB", "STRIP",
        "LAMP", "SP1", "SP6", "DMX", "TRIONES", "HAPPY"
    )

    fun isLikelyLedDevice(name: String?, serviceUuids: List<String>): Boolean {
        val upper = (name ?: "").uppercase()
        if (LED_NAME_KEYWORDS.any { upper.contains(it) }) return true
        return serviceUuids.any { it.lowercase().contains("fff0") }
    }

    fun powerOn(): ByteArray = byteArrayOf(
        0x7E, 0x04, 0x04, 0xF0.toByte(), 0x00, 0x01, 0xFF.toByte(), 0x00, 0xEF.toByte()
    )

    fun powerOff(): ByteArray = byteArrayOf(
        0x7E, 0x04, 0x04, 0x00, 0x00, 0x00, 0xFF.toByte(), 0x00, 0xEF.toByte()
    )

    fun setRgb(r: Int, g: Int, b: Int, order: RgbOrder = RgbOrder.RGB): ByteArray {
        val (c1, c2, c3) = order.remap(r, g, b)
        return byteArrayOf(
            0x7E, 0x07, 0x05, 0x03,
            c1.toByte(), c2.toByte(), c3.toByte(),
            0x10, 0xEF.toByte()
        )
    }

    fun setBrightness(percent: Int): ByteArray {
        val p = percent.coerceIn(0, 100)
        return byteArrayOf(
            0x7E, 0x04, 0x01, p.toByte(), 0x01,
            0xFF.toByte(), 0xFF.toByte(), 0x00, 0xEF.toByte()
        )
    }

    fun setSpeed(percent: Int): ByteArray {
        val p = percent.coerceIn(0, 100)
        return byteArrayOf(
            0x7E, 0x04, 0x02, p.toByte(),
            0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x00, 0xEF.toByte()
        )
    }

    /**
     * Triggers an onboard firmware effect.
     * subType: 0x03 (classic ELK/MELK modes 0x80–0x9C) or 0x06 (addressable symphony modes).
     */
    fun setEffect(modeId: Int, subType: Int = 0x03): ByteArray = byteArrayOf(
        0x7E, 0x05, 0x03,
        (modeId and 0xFF).toByte(),
        (subType and 0xFF).toByte(),
        0xFF.toByte(), 0xFF.toByte(), 0x00, 0xEF.toByte()
    )

    fun setExternalMic(enabled: Boolean): ByteArray = byteArrayOf(
        0x7E, 0x04, 0x07, (if (enabled) 1 else 0).toByte(),
        0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x00, 0xEF.toByte()
    )

    fun setExternalMicSensitivity(percent: Int): ByteArray {
        val p = percent.coerceIn(0, 100)
        return byteArrayOf(
            0x7E, 0x04, 0x06, p.toByte(),
            0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x00, 0xEF.toByte()
        )
    }

    /**
     * Converts color temperature (2000K warm candle .. 9000K cool daylight) to RGB.
     */
    fun kelvinToRgb(kelvin: Int): Triple<Int, Int, Int> {
        val temp = (kelvin.coerceIn(2000, 9000)) / 100.0
        val red = if (temp <= 66) {
            255.0
        } else {
            329.698727446 * (temp - 60.0).pow(-0.1332047592)
        }
        val green = if (temp <= 66) {
            99.4708025861 * ln(temp) - 161.1195681661
        } else {
            288.1221695283 * (temp - 60.0).pow(-0.0755148492)
        }
        val blue = when {
            temp >= 66 -> 255.0
            temp <= 19 -> 0.0
            else -> 138.5177312231 * ln(temp - 10.0) - 305.0447927307
        }
        return Triple(
            red.roundToInt().coerceIn(0, 255),
            green.roundToInt().coerceIn(0, 255),
            blue.roundToInt().coerceIn(0, 255)
        )
    }

    val hardwareEffects: List<HardwareEffect> = listOf(
        // Classic MELK/ELK effects (subType 0x03)
        HardwareEffect(0x80, 0x03, "Kırmızı Nefes", "Klasik"),
        HardwareEffect(0x81, 0x03, "Yeşil Nefes", "Klasik"),
        HardwareEffect(0x82, 0x03, "Mavi Nefes", "Klasik"),
        HardwareEffect(0x83, 0x03, "Sarı Nefes", "Klasik"),
        HardwareEffect(0x84, 0x03, "Camgöbeği Nefes", "Klasik"),
        HardwareEffect(0x85, 0x03, "Mor Nefes", "Klasik"),
        HardwareEffect(0x86, 0x03, "Beyaz Nefes", "Klasik"),
        HardwareEffect(0x87, 0x03, "3 Renk Geçiş", "Klasik"),
        HardwareEffect(0x88, 0x03, "7 Renk Geçiş", "Klasik"),
        HardwareEffect(0x89, 0x03, "3 Renk Atla", "Klasik"),
        HardwareEffect(0x8A, 0x03, "7 Renk Atla", "Klasik"),
        HardwareEffect(0x8B, 0x03, "Kırmızı/Yeşil", "Klasik"),
        HardwareEffect(0x8C, 0x03, "Kırmızı/Mavi", "Klasik"),
        HardwareEffect(0x8D, 0x03, "Yeşil/Mavi", "Klasik"),
        HardwareEffect(0x8E, 0x03, "7 Renk Flaş", "Strobe"),
        HardwareEffect(0x8F, 0x03, "Kırmızı Flaş", "Strobe"),
        HardwareEffect(0x90, 0x03, "Yeşil Flaş", "Strobe"),
        HardwareEffect(0x91, 0x03, "Mavi Flaş", "Strobe"),
        HardwareEffect(0x92, 0x03, "Sarı Flaş", "Strobe"),
        HardwareEffect(0x93, 0x03, "Camgöbeği Flaş", "Strobe"),
        HardwareEffect(0x94, 0x03, "Mor Flaş", "Strobe"),
        HardwareEffect(0x95, 0x03, "Beyaz Flaş", "Strobe"),
        HardwareEffect(0x96, 0x03, "7 Renk Akış", "Klasik"),
        HardwareEffect(0x97, 0x03, "Sıcak Geçiş", "Klasik"),
        HardwareEffect(0x98, 0x03, "Soğuk Geçiş", "Klasik"),
        HardwareEffect(0x9C, 0x03, "Neon Ritim", "Klasik"),

        // Addressable / Symphony presets (subType 0x06)
        HardwareEffect(0x01, 0x06, "Senfoni 01", "Adresli"),
        HardwareEffect(0x02, 0x06, "Senfoni 02", "Adresli"),
        HardwareEffect(0x03, 0x06, "Senfoni 03", "Adresli"),
        HardwareEffect(0x05, 0x06, "Gökkuşağı Akış", "Adresli"),
        HardwareEffect(0x08, 0x06, "Kuyruklu Yıldız", "Adresli"),
        HardwareEffect(0x0C, 0x06, "Meteor Yağmuru", "Adresli"),
        HardwareEffect(0x10, 0x06, "Dalga Efekti", "Adresli"),
        HardwareEffect(0x15, 0x06, "Renk Sıçrama", "Adresli")
    )

    fun toHexString(bytes: ByteArray): String =
        bytes.joinToString(" ") { "%02X".format(it) }
}
