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

data class BoxSwatch(
    val name: String,
    val r: Int,
    val g: Int,
    val b: Int,
    val isOff: Boolean = false
) {
    val colorInt: Int
        get() = if (isOff) 0xFF000000.toInt()
        else (0xFF shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)
}

/**
 * Official 8 categories of the 213 built-in addressable multi-color modes on MELK-OA10
 * (verified from Lotus Lamp X / E1Achieve.java: `7E 07 03 [00..D4] FF FF FF 00 EF`).
 */
enum class SymphonyCategory(val label: String, val modeIds: List<Int>) {
    BASIC("Temel", listOf(0, 1, 2) + (77..88).toList() + (181..212).toList()),
    TRANS("Geçiş", (3..22).toList()),
    TAIL("Kuyruklu", (23..38).toList()),
    WATER("Akan Su", (39..56).toList()),
    CURTAIN("Perde", (57..76).toList()),
    RUN("İleri Akış", (89..141 step 2).toList() + (167..179 step 2).toList()),
    RUNBACK("Geri Akış", (90..142 step 2).toList() + (168..180 step 2).toList()),
    FLOW("Nefes Akış", (143..166).toList())
}

data class SymphonyPreset(val modeId: Int, val label: String)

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

    /**
     * Official MELK-OA10 213-mode addressable multi-color animation command (0..212 / 0x00..0xD4).
     * Packet: `7E 07 03 [mode] FF FF FF 00 EF`
     */
    fun setSymphonyMode(modeId: Int): ByteArray = byteArrayOf(
        0x7E, 0x07, 0x03,
        modeId.coerceIn(0, 212).toByte(),
        0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x00, 0xEF.toByte()
    )

    /**
     * Experimental frame freeze / hold command using speed byte 0x80.
     * Freezes multi-color addressable animations on the current frame; send setSpeed(0..100) to resume.
     */
    fun freezeAnimation(): ByteArray = byteArrayOf(
        0x7E, 0x04, 0x02, 0x80.toByte(),
        0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x00, 0xEF.toByte()
    )

    val symphonyQuickPresets: List<SymphonyPreset> = listOf(
        SymphonyPreset(0, "Otomatik Döngü"),
        SymphonyPreset(1, "7 Renk Sihirli"),
        SymphonyPreset(25, "Kuyruklu Yıldız"),
        SymphonyPreset(42, "Akan Su"),
        SymphonyPreset(60, "Perde Açılış"),
        SymphonyPreset(89, "İleri 7 Renk"),
        SymphonyPreset(138, "Geri 7 Renk"),
        SymphonyPreset(143, "Renk Akışı")
    )

    fun describeSymphonyMode(modeId: Int): String {
        val m = modeId.coerceIn(0, 212)
        symphonyQuickPresets.firstOrNull { it.modeId == m }?.let { return it.label }
        val cat = SymphonyCategory.entries.firstOrNull { m in it.modeIds }
        if (cat != null) {
            val pos = cat.modeIds.indexOf(m) + 1
            return "${cat.label} #$pos"
        }
        return "Çok Renkli Mod #${m + 1}"
    }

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

    val boxPalette: List<BoxSwatch> = listOf(
        BoxSwatch("Kırmızı", 255, 24, 38),
        BoxSwatch("Mercan", 255, 86, 72),
        BoxSwatch("Turuncu", 255, 128, 0),
        BoxSwatch("Altın", 255, 190, 20),
        BoxSwatch("Sarı", 255, 238, 0),
        BoxSwatch("Limon", 168, 255, 0),
        BoxSwatch("Yeşil", 0, 230, 80),
        BoxSwatch("Zümrüt", 0, 196, 130),
        BoxSwatch("Turkuaz", 0, 224, 200),
        BoxSwatch("Camgöbeği", 0, 229, 255),
        BoxSwatch("Gökyüzü", 32, 160, 255),
        BoxSwatch("Mavi", 28, 82, 255),
        BoxSwatch("Lacivert", 68, 42, 245),
        BoxSwatch("Mor", 148, 52, 255),
        BoxSwatch("Eflatun", 204, 42, 255),
        BoxSwatch("Pembe", 255, 32, 148),
        BoxSwatch("Sıcak Beyaz", 255, 210, 150),
        BoxSwatch("Soğuk Beyaz", 210, 235, 255),
        BoxSwatch("Tam Beyaz", 255, 255, 255),
        BoxSwatch("Kapalı", 0, 0, 0, isOff = true)
    )

    /**
     * Returns a human-readable Turkish description for any MELK-OA10 mode byte (0x00..0xFF)
     * so the Effect Explorer shows friendly names instead of raw hex codes.
     */
    fun describeMode(modeId: Int, subType: Int): String {
        val m = modeId and 0xFF
        hardwareEffects.firstOrNull { it.modeId == m && it.subType == subType }?.let {
            return it.name
        }
        return if (subType == 0x06) {
            when (m) {
                0x00 -> "Otomatik Senfoni Döngüsü"
                in 0x01..0x1F -> "Gökkuşağı Akış #${m}"
                in 0x20..0x3F -> "Kuyruklu Yıldız & Takip #${m - 0x1F}"
                in 0x40..0x5F -> "Dalga & Perde Geçişi #${m - 0x3F}"
                in 0x60..0x7F -> "İki Renkli Sıçrama #${m - 0x5F}"
                in 0x80..0x9F -> "Meteor & Kıvılcım #${m - 0x7F}"
                in 0xA0..0xBF -> "Ters Akış & Çarpışma #${m - 0x9F}"
                in 0xC0..0xDF -> "Parti & Strobe Senfoni #${m - 0xBF}"
                else -> "Özel Adresli Desen #${m - 0xDF}"
            }
        } else {
            when (m) {
                in 0x00..0x2F -> "Sabit / Yumuşak Tema #${m + 1}"
                in 0x30..0x5F -> "Kademeli Renk Akışı #${m - 0x2F}"
                in 0x60..0x7F -> "Ritim & Nefes Varyasyonu #${m - 0x5F}"
                in 0x80..0x9F -> "Klasik Dinamik Efekt #${m - 0x7F}"
                in 0xA0..0xBF -> "Karma Renk Geçişi #${m - 0x9F}"
                in 0xC0..0xDF -> "Hızlı Flaş & Parti #${m - 0xBF}"
                else -> "Genişletilmiş Mod #${m - 0xDF}"
            }
        }
    }

    /**
     * Computes clean segment-count button options from the total LED count:
     * exact positive divisors in 2..totalLeds, always including totalLeds itself.
     * For 100 LEDs this produces [2, 4, 5, 10, 20, 25, 50, 100].
     * Falls back to useful presets when totalLeds is prime / has very few divisors.
     */
    fun computeSegmentOptions(totalLeds: Int): List<Int> {
        val total = totalLeds.coerceIn(6, 150)
        val exact = (2..total).filter { total % it == 0 }
        if (exact.size < 3) {
            return (listOf(2, 5, 10, total).filter { it <= total }).distinct().sorted()
        }
        if (exact.size <= 8) return exact
        // Prefer >= 4 when there are plenty of clean divisors
        val candidates = exact.filter { it >= 4 }.ifEmpty { exact }
        if (candidates.size <= 8) return candidates
        val half = if (total % 2 == 0) total / 2 else null
        val picked = mutableSetOf<Int>()
        picked.add(candidates.first())
        picked.add(total)
        if (half != null && half in candidates) picked.add(half)
        val step = (candidates.size - 1).toFloat() / 7f
        var i = 0
        while (picked.size < 8 && i < 8) {
            val idx = (i * step).roundToInt().coerceIn(0, candidates.lastIndex)
            picked.add(candidates[idx])
            i++
        }
        for (c in candidates) {
            if (picked.size >= 8) break
            picked.add(c)
        }
        return picked.toList().sorted()
    }

    /**
     * Attempts to parse a hardware-reported LED/pixel count from a raw characteristic read.
     * Explicitly ignores the known static KBGRV01 firmware banner on MELK-OA10 fff3
     * (`7E 08 82 00 00 00 01 00 EF ... "KBGRV01"`) so we never report a bogus value.
     */
    fun parseReportedLedCount(bytes: ByteArray): Int? {
        if (bytes.size < 9) return null
        val ascii = runCatching { String(bytes, Charsets.US_ASCII) }.getOrDefault("")
        if (ascii.contains("KBGRV01")) return null
        val b0 = bytes[0].toInt() and 0xFF
        val b2 = bytes[2].toInt() and 0xFF
        val b8 = bytes[8].toInt() and 0xFF
        if (b0 != 0x7E || b8 != 0xEF) return null
        // Exclude timer/status banner command 0x82 and standard write echoes
        if (b2 == 0x82 || b2 == 0x04 || b2 == 0x05 || b2 == 0x01 || b2 == 0x02 || b2 == 0x03) {
            return null
        }
        // Only accept explicit pixel-count query responses if a firmware variant returns one
        val count = ((bytes[3].toInt() and 0xFF) shl 8) or (bytes[4].toInt() and 0xFF)
        return count.takeIf { it in 6..300 }
    }

    fun toHexString(bytes: ByteArray): String =
        bytes.joinToString(" ") { "%02X".format(it) }
}
