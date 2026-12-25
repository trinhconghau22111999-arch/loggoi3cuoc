package com.example.goidien

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CallLog
import android.text.format.DateFormat
import android.text.format.DateUtils
import android.widget.Toast
import kotlin.math.abs

class CuocGoi(val id: Long, val so: String, val luc: Long, val giay: Long, val loai: Int)

// Số người dùng đã nhập để gọi, lưu theo lúc bắt đầu cuộc gọi. Nhật ký hiện đúng số này thay vì số máy ghi lại.
private const val TEN_LUU_SO = "lich_su_so"
private const val TEN_KHOA_SO = "ds"
private const val SAI_LECH_MS = 120_000L
private const val GIOI_HAN_SO = 300

/** Ghi lại số đã nhập cho cuộc gọi đi bắt đầu lúc [luc]. */
fun Context.luuSoNhap(luc: Long, soNhap: String) {
    val p = getSharedPreferences(TEN_LUU_SO, Context.MODE_PRIVATE)
    val ds = HashSet(p.getStringSet(TEN_KHOA_SO, emptySet()) ?: emptySet())
    ds.add("$luc|$soNhap")
    val giu = ds.sortedByDescending { it.substringBefore('|').toLongOrNull() ?: 0L }.take(GIOI_HAN_SO)
    p.edit().putStringSet(TEN_KHOA_SO, giu.toSet()).apply()
}

/** Số đã nhập cho cuộc gọi đi gần nhất với [luc] và trùng số [so], nếu có. */
private fun Context.soNhapKhop(luc: Long, so: String): String? {
    val ds = getSharedPreferences(TEN_LUU_SO, Context.MODE_PRIVATE)
        .getStringSet(TEN_KHOA_SO, null) ?: return null
    return ds.mapNotNull { s ->
        val t = s.substringBefore('|').toLongOrNull() ?: return@mapNotNull null
        val nhap = s.substringAfter('|')
        if (abs(t - luc) <= SAI_LECH_MS && cungSo(nhap, so)) Pair(abs(t - luc), nhap) else null
    }.minByOrNull { it.first }?.second
}

/** Đọc nhật ký cuộc gọi, mới nhất trước. Cuộc gọi đi hiện số đã nhập. Cần quyền READ_CALL_LOG. */
fun Context.docNhatKy(): List<CuocGoi> {
    val kq = mutableListOf<CuocGoi>()
    contentResolver.query(
        CallLog.Calls.CONTENT_URI,
        arrayOf(CallLog.Calls._ID, CallLog.Calls.NUMBER, CallLog.Calls.DATE, CallLog.Calls.DURATION, CallLog.Calls.TYPE),
        null, null, CallLog.Calls.DATE + " DESC"
    )?.use { c ->
        while (c.moveToNext()) {
            val so = c.getString(1) ?: ""
            val luc = c.getLong(2)
            val loai = c.getInt(4)
            val hien = if (loai == CallLog.Calls.OUTGOING_TYPE && so.isNotEmpty()) soNhapKhop(luc, so) ?: so else so
            kq.add(CuocGoi(c.getLong(0), hien, luc, c.getLong(3), loai))
        }
    }
    return kq
}

fun cungSo(a: String, b: String): Boolean {
    fun chuan(s: String): String {
        val so = s.filter { it.isDigit() || it in "+*#" }
        return if (so.startsWith("+84")) "0" + so.substring(3) else so
    }
    return chuan(a) == chuan(b)
}

/** "Hôm nay 18:00", "Hôm qua 18:00" hoặc "23/12 18:00". */
fun thoiGian(luc: Long): String {
    val ngay = when {
        DateUtils.isToday(luc) -> "Hôm nay"
        DateUtils.isToday(luc + DateUtils.DAY_IN_MILLIS) -> "Hôm qua"
        else -> DateFormat.format("dd/MM", luc).toString()
    }
    return "$ngay ${DateFormat.format("HH:mm", luc)}"
}

fun Context.nhanTin(so: String) {
    try {
        startActivity(Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", so, null)))
    } catch (e: android.content.ActivityNotFoundException) {
        Toast.makeText(this, "Máy không có app nhắn tin", Toast.LENGTH_SHORT).show()
    }
}
