package io.github.xororz.localdream.data.model

import java.io.File

data class CustomModelLayout(
    val isNpu: Boolean = false,
    val isSdxl: Boolean = false,
    val isAnima: Boolean = false,
    val ditKind: String = "",
)

object ModelScanRules {
    fun classifyCustomModel(modelDir: File, ditSupported: Boolean): CustomModelLayout? {
        val finishedFile = File(modelDir, "finished")
        val npuCustomFile = File(modelDir, "npucustom")
        val sdxlFile = File(modelDir, "SDXL")
        val animaFile = File(modelDir, "ANIMA")
        val zImageFile = File(modelDir, "ZIMAGE")
        val kleinFile = File(modelDir, "KLEIN")
        val qwenImage21File = File(modelDir, "QWEN_IMAGE_2_1")
        val krea2TurboFile = File(modelDir, "KREA_2_TURBO")

        return when {
            zImageFile.exists() && ditSupported ->
                CustomModelLayout(isNpu = true, ditKind = "zimage")

            kleinFile.exists() && ditSupported ->
                CustomModelLayout(isNpu = true, ditKind = "klein")

            qwenImage21File.exists() && ditSupported ->
                CustomModelLayout(isNpu = true, ditKind = "qwen21")

            krea2TurboFile.exists() && ditSupported ->
                CustomModelLayout(isNpu = true, ditKind = "krea2turbo")

            animaFile.exists() ->
                CustomModelLayout(isNpu = true, isAnima = true)

            sdxlFile.exists() ->
                CustomModelLayout(isNpu = !File(modelDir, "unet.mnn").exists(), isSdxl = true)

            finishedFile.exists() ->
                CustomModelLayout(isNpu = false)

            npuCustomFile.exists() ->
                CustomModelLayout(isNpu = true)

            else -> null
        }
    }
}
