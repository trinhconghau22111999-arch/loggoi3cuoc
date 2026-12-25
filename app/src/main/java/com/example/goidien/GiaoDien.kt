package com.example.goidien

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable

/** Một màu chủ đạo: bản sáng dùng trên nền đen, bản đậm dùng trên nền trắng cho dễ đọc. */
class MauChon(val ten: String, val nenDen: Int, val nenTrang: Int, val kieu: Int, val nut: Int = nenDen)

val CAC_MAU = listOf(
    // Màu đầu tiên là màu mặc định, giữ đúng như giao diện cũ
    MauChon("Xanh lá (hiện tại)", Color.rgb(0, 229, 255), Color.rgb(0, 131, 143), R.style.MauMacDinh),
    MauChon("Xanh dương", Color.rgb(68, 138, 255), Color.rgb(21, 101, 192), R.style.MauXanhDuong),
    MauChon("Vàng", Color.rgb(255, 214, 0), Color.rgb(161, 120, 0), R.style.MauVang),
    MauChon("Hồng", Color.rgb(255, 92, 160), Color.rgb(216, 27, 96), R.style.MauHong),
    MauChon("Cam", Color.rgb(255, 145, 0), Color.rgb(216, 80, 0), R.style.MauCam),
    MauChon("Tím", Color.rgb(199, 125, 255), Color.rgb(123, 31, 162), R.style.MauTim),
    MauChon("Nâu", Color.rgb(188, 140, 110), Color.rgb(121, 85, 72), R.style.MauNau),
    // Trên nền đen thì chữ đen không thấy được, nên dùng xám nhạt
    MauChon("Đen", Color.rgb(200, 200, 200), Color.BLACK, R.style.MauDen, Color.rgb(75, 75, 75))
)

private fun Context.luu() = getSharedPreferences("giao_dien", Context.MODE_PRIVATE)

var Context.nenTrang: Boolean
    get() = luu().getBoolean("nen_trang", false)
    set(v) = luu().edit().putBoolean("nen_trang", v).apply()

var Context.mauDaChon: Int
    get() = luu().getInt("mau", 0).coerceIn(0, CAC_MAU.lastIndex)
    set(v) = luu().edit().putInt("mau", v).apply()

val CAC_TRANG_GOI = listOf("Mẫu 1 (mặc định)", "Mẫu 2 - xanh sáng", "Mẫu 3 - xám mờ")

var Context.trangGoi: Int
    get() = luu().getInt("trang_goi", 0).coerceIn(0, CAC_TRANG_GOI.lastIndex)
    set(v) = luu().edit().putInt("trang_goi", v).apply()

/** Mã để màn hình đang mở biết giao diện đã đổi. */
fun Context.maGiaoDien() = mauDaChon * 2 + if (nenTrang) 1 else 0

/** Gọi trong onCreate, trước khi dựng giao diện. */
fun Activity.apGiaoDien() {
    val trang = nenTrang
    val mau = CAC_MAU[mauDaChon]
    NEN = if (trang) Color.WHITE else Color.rgb(11, 15, 26)
    NEN_PHIM = if (trang) Color.rgb(238, 241, 246) else Color.rgb(20, 27, 45)
    CHU = if (trang) Color.rgb(20, 27, 45) else Color.WHITE
    BONG = if (trang) 0f else 1f
    NEON = if (trang) mau.nenTrang else mau.nenDen
    setTheme(if (trang) R.style.GiaoDienSang else R.style.GiaoDienGame)
    theme.applyStyle(mau.kieu, true)
    window.setBackgroundDrawable(ColorDrawable(NEN))
}

fun mo(mau: Int, doMo: Int) = Color.argb(doMo, Color.red(mau), Color.green(mau), Color.blue(mau))

fun toi(mau: Int, tiLe: Float) = Color.rgb(
    (Color.red(mau) * tiLe).toInt(), (Color.green(mau) * tiLe).toInt(), (Color.blue(mau) * tiLe).toInt()
)
