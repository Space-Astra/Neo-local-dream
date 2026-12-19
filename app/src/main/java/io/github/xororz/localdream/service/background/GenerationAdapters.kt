package io.github.xororz.localdream.service.background

import android.content.Intent

internal class IntentGenerationReader(private val intent: Intent?) : GenerationIntentReader {
    override fun getStringExtra(key: String): String? = intent?.getStringExtra(key)

    override fun getIntExtra(key: String, defaultValue: Int): Int = intent?.getIntExtra(key, defaultValue) ?: defaultValue

    override fun getFloatExtra(key: String, defaultValue: Float): Float = intent?.getFloatExtra(key, defaultValue) ?: defaultValue

    override fun getLongExtra(key: String, defaultValue: Long): Long = intent?.getLongExtra(key, defaultValue) ?: defaultValue

    override fun getBooleanExtra(key: String, defaultValue: Boolean): Boolean = intent?.getBooleanExtra(key, defaultValue) ?: defaultValue

    override fun hasExtra(key: String): Boolean = intent?.hasExtra(key) ?: false
}
