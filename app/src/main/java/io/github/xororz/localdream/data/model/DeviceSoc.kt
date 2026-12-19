package io.github.xororz.localdream.data.model

import android.os.Build

object DeviceSoc {
    fun current(): String = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Build.SOC_MODEL
    } else {
        "CPU"
    }
}
