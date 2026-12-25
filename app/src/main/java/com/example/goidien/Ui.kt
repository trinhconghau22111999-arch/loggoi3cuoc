package com.example.goidien

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.Color
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()

/** Chép số điện thoại vào bộ nhớ tạm, dùng khi nhấn giữ một số bất kỳ trong app. */
fun Context.chepSo(so: String) {
    if (so.isEmpty()) return
    val cb = getSystemService(android.content.ClipboardManager::class.java)
    cb.setPrimaryClip(android.content.ClipData.newPlainText("Số điện thoại", so))
    // Android 13 trở lên đã tự hiện thông báo đã chép, tự báo thêm sẽ chồng lên
    if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU) {
        android.widget.Toast.makeText(this, "Đã chép số $so", android.widget.Toast.LENGTH_SHORT).show()
    }
}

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
        background = khungNeon(mau, Color.argb(60, Color.red(mau), Color.green(mau), Color.blue(mau)))
    } else {
        background = khungNeon(NEON, NEN_PHIM)
    }
    setTextColor(CHU)
    stateListAnimator = null
    setOnClickListener { bam() }
}

/** Ô chia đều chiều ngang trong một hàng. */
fun Context.deu(cao: Int) = LinearLayout.LayoutParams(0, dp(cao), 1f).apply {
    setMargins(dp(4), dp(4), dp(4), dp(4))
}

// Đổi theo cài đặt, xem GiaoDien.kt
var NEN = Color.rgb(11, 15, 26)
var NEN_PHIM = Color.rgb(20, 27, 45)
var NEON = Color.rgb(0, 229, 255)
var CHU = Color.WHITE
var BONG = 1f // 0 trên nền trắng: bỏ hiệu ứng phát sáng
val XANH = Color.rgb(0, 230, 118)
val DO = Color.rgb(255, 61, 90)

/** Khung bo góc có viền phát sáng, nhấn vào thì loé lên. */
fun Context.khungNeon(vien: Int, nen: Int, bo: Int = 12): Drawable {
    val hinh = GradientDrawable().apply {
        setColor(nen)
        cornerRadius = dp(bo).toFloat()
        setStroke(dp(1), vien)
    }
    return RippleDrawable(ColorStateList.valueOf(mo(NEON, 110)), hinh, null)
}

/** Tiêu đề kiểu game: chữ in hoa, đậm, có hào quang. */
fun TextView.kieuTieuDe() {
    isAllCaps = true
    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    letterSpacing = 0.12f
    setTextColor(NEON)
    setShadowLayer((18f) * BONG, 0f, 0f, NEON)
}
