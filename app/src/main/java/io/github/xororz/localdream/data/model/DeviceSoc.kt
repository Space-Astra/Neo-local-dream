package io.github.xororz.localdream.data.model

import android.os.Build

object DeviceSoc {
    /**
     * Build.SOC_MODEL is the primary source, but some HyperOS/ROM builds leave it
     * empty or report a codename; fall back to hardware/board and finally return
     * the raw SoC string so non-Qualcomm devices still fail the gate cleanly.
     */
    fun current(): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return "CPU"
        val raw = Build.SOC_MODEL
        SocRules.canonicalSocModel(raw)?.let { return it }
        val fallbacks = listOf(Build.HARDWARE, Build.BOARD)
        return fallbacks.firstNotNullOfOrNull { SocRules.canonicalSocModel(it) } ?: raw
    }
}
