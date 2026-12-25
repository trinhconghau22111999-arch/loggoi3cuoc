package com.example.goidien

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.util.TypedValue
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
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
    background = khungNeon(mo(NEON, 150), NEN_PHIM, 14)
    setPadding(0, dp(1), 0, 0)
    contentDescription = so.toString()

    // * và # không có chữ phụ nên vẽ một mình ở giữa phím
    if (so == '*' || so == '#') {
        addView(KyTuGiua(context, so.toString(), if (so == '*') 46f else 32f), LinearLayout.LayoutParams(-1, -1))
    } else addView(TextView(context).apply {
        text = so.toString()
        textSize = 30f
        setTextColor(CHU)
        typeface = android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
        setShadowLayer((14f) * BONG, 0f, 0f, NEON)
        includeFontPadding = false
        gravity = Gravity.CENTER
    }, LinearLayout.LayoutParams(-1, dp(38)))

    if (so == '1') {
        addView(ImageView(context).apply { setImageResource(R.drawable.ic_hop_thu); setColorFilter(NEON) },
            LinearLayout.LayoutParams(dp(20), dp(16)))
    } else if (so.isDigit()) {
        addView(TextView(context).apply {
            text = chuPhu[so].orEmpty()
            textSize = if (so == '0') 16f else 12f
            setTextColor(NEON)
            includeFontPadding = false
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(-1, dp(18)))
    }

    setOnClickListener { PhanHoi.phim(context, so); go(so.toString()) }
    if (so == '0') setOnLongClickListener { PhanHoi.phim(context, so); go("+"); true }
}

/** Canh theo đúng nét vẽ của ký tự, vì font thường đặt * và # lệch khỏi giữa dòng. */
private class KyTuGiua(context: Context, private val kyTu: String, co: Float) : View(context) {
    private val son = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, co, context.resources.displayMetrics)
        color = CHU
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        setShadowLayer((14f) * BONG, 0f, 0f, NEON)
    }
    private val khung = Rect()

    override fun onDraw(canvas: Canvas) {
        son.getTextBounds(kyTu, 0, kyTu.length, khung)
        canvas.drawText(kyTu, width / 2f - khung.exactCenterX(), height / 2f - khung.exactCenterY(), son)
    }
}

/** Nút gọi bo tròn màu xanh. 2 SIM thì chia hai nửa, mỗi nửa có số SIM. */
fun Context.nutGoiTron(soSim: Int, goi: (Int) -> Unit): View = hang().apply {
    background = GradientDrawable().apply {
        setColor(NEN_PHIM)
        cornerRadius = dp(30).toFloat()
    }
    clipToOutline = true

    fun nua(i: Int, mau: Int) = hang().apply {
        gravity = Gravity.CENTER
        background = RippleDrawable(
            ColorStateList.valueOf(Color.argb(70, 255, 255, 255)),
            GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                if (context.mauDaChon == 0) {
                    intArrayOf(if (i == 0) Color.rgb(0, 200, 83) else Color.rgb(0, 137, 123), mau)
                } else {
                    intArrayOf(toi(mau, 1.0f), toi(mau, 0.75f))
                }
            ), null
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
        setOnClickListener { PhanHoi.nutGoi(context); goi(i) }
    }

    val chinh = CAC_MAU[mauDaChon].nut
    val macDinh = mauDaChon == 0
    addView(nua(0, if (macDinh) Color.rgb(0, 184, 212) else toi(chinh, 0.85f)), LinearLayout.LayoutParams(0, -1, 7f))
    if (soSim >= 2) addView(nua(1, if (macDinh) Color.rgb(0, 96, 110) else toi(chinh, 0.55f)), LinearLayout.LayoutParams(0, -1, 5f))
}
