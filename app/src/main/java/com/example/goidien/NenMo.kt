package com.example.goidien

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.drawable.Drawable

/** Nền tối có các mảng màu mờ loang (xanh dương, nâu hồng). */
class NenMo : Drawable() {

    private val son = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)

    override fun draw(c: Canvas) {
        val r = bounds.width().toFloat()
        val d = bounds.height().toFloat()
        c.drawColor(Color.rgb(18, 18, 28))
        fun mang(x: Float, y: Float, bk: Float, mau: Int) {
            val trong = Color.argb(0, Color.red(mau), Color.green(mau), Color.blue(mau))
            son.shader = RadialGradient(x * r, y * d, bk * r, mau, trong, Shader.TileMode.CLAMP)
            c.drawRect(bounds, son)
        }
        mang(1.05f, 0.33f, 0.75f, Color.argb(230, 92, 122, 165))
        mang(0.85f, 0.55f, 0.90f, Color.argb(240, 40, 50, 125))
        mang(0.05f, 0.45f, 0.70f, Color.argb(200, 130, 100, 100))
        mang(1.00f, 0.75f, 0.60f, Color.argb(200, 95, 135, 175))
        mang(0.60f, 0.90f, 0.65f, Color.argb(220, 160, 120, 95))
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.OPAQUE
}
