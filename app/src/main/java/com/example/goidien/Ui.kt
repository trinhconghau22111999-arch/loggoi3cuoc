package com.example.goidien

import android.content.Context
import android.graphics.Color
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()

fun Context.cot() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

fun Context.hang() = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

fun Context.chu(noiDung: String, co: Float) = TextView(this).apply {
    text = noiDung
    textSize = co
    textAlignment = View.TEXT_ALIGNMENT_CENTER
    setPadding(dp(8), dp(8), dp(8), dp(8))
}

fun Context.nut(nhan: String, mau: Int? = null, bam: () -> Unit) = Button(this).apply {
    text = nhan
    isAllCaps = false
    textSize = 18f
    if (mau != null) {
        setBackgroundColor(mau)
        setTextColor(Color.WHITE)
    }
    setOnClickListener { bam() }
}

/** Ô chia đều chiều ngang trong một hàng. */
fun Context.deu(cao: Int) = LinearLayout.LayoutParams(0, dp(cao), 1f).apply {
    setMargins(dp(4), dp(4), dp(4), dp(4))
}

val XANH = Color.rgb(46, 125, 50)
val DO = Color.rgb(198, 40, 40)
