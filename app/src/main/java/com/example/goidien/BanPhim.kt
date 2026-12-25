package com.example.goidien

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

private val chuPhu = mapOf(
    '2' to "ABC", '3' to "DEF", '4' to "GHI", '5' to "JKL", '6' to "MNO",
    '7' to "PQRS", '8' to "TUV", '9' to "WXYZ", '0' to "+"
)

/** Một phím: số to, chữ nhỏ bên dưới, không có nền. Giữ phím 0 để gõ dấu +. */
fun Context.phim(so: Char, go: (String) -> Unit): View = cot().apply {
    gravity = Gravity.CENTER_HORIZONTAL
    val hieuUng = TypedValue()
    theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, hieuUng, true)
    setBackgroundResource(hieuUng.resourceId)
    contentDescription = so.toString()

    addView(TextView(context).apply {
        text = so.toString()
        textSize = if (so == '*') 40f else 30f
        setTextColor(Color.BLACK)
        includeFontPadding = false
        gravity = Gravity.CENTER
    }, LinearLayout.LayoutParams(-1, dp(38)))

    if (so == '1') {
        addView(ImageView(context).apply { setImageResource(R.drawable.ic_hop_thu) },
            LinearLayout.LayoutParams(dp(20), dp(16)))
    } else {
        addView(TextView(context).apply {
            text = chuPhu[so].orEmpty()
            textSize = if (so == '0') 16f else 12f
            setTextColor(Color.GRAY)
            includeFontPadding = false
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(-1, dp(18)))
    }

    setOnClickListener { go(so.toString()) }
    if (so == '0') setOnLongClickListener { go("+"); true }
}

/** Nút gọi bo tròn màu xanh. 2 SIM thì chia hai nửa, mỗi nửa có số SIM. */
fun Context.nutGoiTron(soSim: Int, goi: (Int) -> Unit): View = hang().apply {
    background = GradientDrawable().apply {
        setColor(Color.rgb(39, 198, 111))
        cornerRadius = dp(30).toFloat()
    }
    clipToOutline = true

    fun nua(i: Int, mau: Int) = hang().apply {
        gravity = Gravity.CENTER
        background = RippleDrawable(
            ColorStateList.valueOf(Color.argb(70, 255, 255, 255)),
            android.graphics.drawable.ColorDrawable(mau), null
        )
        contentDescription = if (soSim >= 2) "Gọi SIM ${i + 1}" else "Gọi"
        addView(ImageView(context).apply { setImageResource(R.drawable.ic_goi) },
            LinearLayout.LayoutParams(dp(30), dp(30)))
        if (soSim >= 2) {
            addView(TextView(context).apply {
                text = "${i + 1}"
                textSize = 13f
                setTextColor(Color.WHITE)
            }, LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = dp(20) })
        }
        setOnClickListener { goi(i) }
    }

    addView(nua(0, Color.rgb(39, 198, 111)), LinearLayout.LayoutParams(0, -1, 7f))
    if (soSim >= 2) addView(nua(1, Color.rgb(28, 185, 97)), LinearLayout.LayoutParams(0, -1, 5f))
}
