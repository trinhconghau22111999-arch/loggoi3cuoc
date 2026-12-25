package com.example.goidien

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View

/** Cột dọc A-Z, rồi # (tên bắt đầu bằng số) và & (ký tự khác). Chạm hoặc kéo để nhảy tới. */
class ThanhChuCai(context: Context, private val chon: (Int) -> Unit, private val tha: () -> Unit) : View(context) {

    companion object {
        val MUC = ('A'..'Z').map { it.toString() } + listOf("#", "&")
    }

    private val son = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }

    override fun onDraw(canvas: Canvas) {
        val cao = height.toFloat() / MUC.size
        son.color = NEON
        son.textSize = minOf(cao * 0.8f, context.dp(14).toFloat())
        MUC.forEachIndexed { i, chu ->
            canvas.drawText(chu, width / 2f, cao * i + cao / 2 - (son.ascent() + son.descent()) / 2, son)
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                parent.requestDisallowInterceptTouchEvent(true) // không để vuốt trang chen vào
                if (height > 0) chon((e.y * MUC.size / height).toInt().coerceIn(0, MUC.lastIndex))
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> tha()
        }
        return true
    }
}
