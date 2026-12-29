package com.example.camera

import android.media.AudioRecord
import android.media.audiofx.NoiseSuppressor

object MicOptions {
    @Volatile var noiseSuppression: Boolean = false

    /** Memasang peredam bising bawaan HP pada mikrofon bila diaktifkan dan didukung. */
    fun apply(record: AudioRecord) {
        if (!noiseSuppression || !NoiseSuppressor.isAvailable()) return
        runCatching { NoiseSuppressor.create(record.audioSessionId)?.setEnabled(true) }
    }
}
