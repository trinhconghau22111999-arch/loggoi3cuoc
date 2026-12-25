package com.example.goidien

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.VibrationEffect
import android.os.Vibrator

/** Rung và kêu khi bấm phím số, nút gọi. */
object PhanHoi {
    private var may: ToneGenerator? = null

    fun phim(ctx: Context, so: Char) = rungVaKeu(
        ctx, when (so) {
            '*' -> ToneGenerator.TONE_DTMF_S
            '#' -> ToneGenerator.TONE_DTMF_P
            else -> ToneGenerator.TONE_DTMF_0 + so.digitToInt()
        }
    )

    fun nutGoi(ctx: Context) = rungVaKeu(ctx, ToneGenerator.TONE_PROP_BEEP)

    private fun rungVaKeu(ctx: Context, am: Int) {
        ctx.getSystemService(Vibrator::class.java)
            ?.vibrate(VibrationEffect.createOneShot(40, VibrationEffect.DEFAULT_AMPLITUDE))
        // Máy đang để im lặng hoặc chế độ rung thì không phát tiếng
        if (ctx.getSystemService(AudioManager::class.java).ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        try {
            val m = may ?: ToneGenerator(AudioManager.STREAM_DTMF, 80).also { may = it }
            m.startTone(am, 120)
        } catch (e: RuntimeException) {
            may = null // máy không tạo được bộ phát âm: bỏ qua tiếng, vẫn rung
        }
    }
}
