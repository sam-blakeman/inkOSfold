package com.github.gezimos.inkos.helper.device

import android.os.Build

object DeviceHelper {

    fun isMuditaKompakt(): Boolean {
        return Build.BRAND.equals("Mudita", ignoreCase = true) ||
               Build.MODEL.equals("Kompakt", ignoreCase = true) ||
               Build.DEVICE.equals("Kompakt", ignoreCase = true) ||
               Build.PRODUCT.equals("Kompakt", ignoreCase = true)
    }

    fun isEinkDevice(): Boolean {
        if (isMuditaKompakt()) return true

        val brand = Build.BRAND.lowercase()
        val manufacturer = Build.MANUFACTURER.lowercase()
        val model = Build.MODEL.lowercase()

        return when {
            // Onyx Boox
            manufacturer == "onyx" || brand == "boox" -> true
            // Hisense A-series e-ink phones
            manufacturer == "hisense" && model.startsWith("a") -> true
            // Bigme
            manufacturer == "bigme" || brand == "bigme" -> true
            // Dasung
            manufacturer == "dasung" || brand == "dasung" -> true
            // HiBreak
            manufacturer == "hibreak" || brand == "hibreak" -> true
            // Vivwoods
            manufacturer == "vivwoods" || brand == "vivwoods" -> true
            // Minimal Phone
            brand == "minimal" || model.contains("minimal phone") -> true
            // TCL NXTPAPER (e-ink-like)
            manufacturer == "tcl" && model.contains("nxtpaper") -> true
            // Xiaomi InkPalm
            manufacturer == "xiaomi" && model.contains("inkpalm") -> true
            else -> false
        }
    }

    fun isDpadDevice(): Boolean {
        if (isMuditaKompakt()) return true

        val brand = Build.BRAND.lowercase()
        val manufacturer = Build.MANUFACTURER.lowercase()
        val model = Build.MODEL.lowercase()

        return when {
            // Cat S22 Flip
            (brand == "cat" || manufacturer == "cat") && model.contains("s22") -> true
            // Doov
            manufacturer == "doov" || brand == "doov" -> true
            // Duoqin / Qin (F21 Pro, F22 Pro, etc.)
            manufacturer == "duoqin" || brand == "duoqin" -> true
            manufacturer == "qin" || brand == "qin" || model.startsWith("qin ") || model.startsWith("f21") || model.startsWith("f22") -> true
            // TCL Flip
            manufacturer == "tcl" && model.contains("flip") -> true
            // Dumber Mini / Dumbphone Factory
            brand == "dumber" || model.contains("dumber") -> true
            else -> false
        }
    }

    fun isQwertyDevice(): Boolean {
        val brand = Build.BRAND.lowercase()
        val manufacturer = Build.MANUFACTURER.lowercase()
        val model = Build.MODEL.lowercase()

        return when {
            // Unihertz Titan / Titan Pocket / Titan Slim / Titan 2
            (manufacturer == "unihertz" || brand == "unihertz") && model.contains("titan") -> true
            // Clicks Communicator
            manufacturer == "clicks" || brand == "clicks" || model.contains("clicks communicator") -> true
            // Minimal PH-1
            (brand == "minimal" || manufacturer == "minimal") && model.contains("ph-1") -> true
            model.contains("ph-1") && (brand.contains("minimal") || manufacturer.contains("minimal")) -> true
            // Zinwa Q25 / Q26 / Q27
            manufacturer == "zinwa" || brand == "zinwa" -> true
            model.startsWith("q25") || model.startsWith("q26") || model.startsWith("q27") -> true
            // BlackBerry Passport / Key series (Key2, KeyOne, Key2 LE)
            manufacturer == "blackberry" || brand == "blackberry" -> true
            model.contains("passport") -> true
            model.startsWith("key") && (brand.contains("bb") || manufacturer.contains("tcl") || manufacturer.contains("blackberry")) -> true
            else -> false
        }
    }

    fun isHonorDevice(): Boolean {
        return Build.MANUFACTURER.equals("HONOR", ignoreCase = true) ||
               Build.BRAND.equals("HONOR", ignoreCase = true)
    }

    fun isHonorMagicVSeries(): Boolean {
        if (!isHonorDevice()) return false
        val model = Build.MODEL.lowercase()
        val device = Build.DEVICE.lowercase()
        val product = Build.PRODUCT.lowercase()
        return model.contains("magic v") ||
               model.contains("magic vs") ||
               device.contains("magicv") ||
               product.contains("magicv")
    }

    fun isMagicOS(): Boolean {
        if (isHonorDevice()) return true
        return try {
            val clazz = Class.forName("android.os.SystemProperties")
            val get = clazz.getMethod("get", String::class.java, String::class.java)
            val version = get.invoke(null, "ro.build.version.magic", "") as? String
            version?.isNotBlank() == true
        } catch (_: Exception) {
            false
        }
    }
}
