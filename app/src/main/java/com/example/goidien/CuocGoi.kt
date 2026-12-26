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

// Số thật sự được quay và số hiện trên màn hình lúc gọi, lưu theo lúc bắt đầu cuộc gọi.
// Nhật ký hiện đúng số đã hiện trên màn hình lúc đó, thay vì số máy ghi lại (khớp qua số thật sự được quay).
private const val TEN_LUU_SO = "lich_su_so"
private const val TEN_KHOA_SO = "ds"
private const val SAI_LECH_MS = 120_000L
private const val GIOI_HAN_SO = 300

/** Ghi lại, cho cuộc gọi đi bắt đầu lúc [luc]: [soThat] là số thật sự được quay, [hienThi] là số đã hiện lúc gọi. */
fun Context.luuSoNhap(luc: Long, soThat: String, hienThi: String) {
    val p = getSharedPreferences(TEN_LUU_SO, Context.MODE_PRIVATE)
    val ds = HashSet(p.getStringSet(TEN_KHOA_SO, emptySet()) ?: emptySet())
    ds.add("$luc|$soThat|$hienThi")
    val giu = ds.sortedByDescending { it.substringBefore('|').toLongOrNull() ?: 0L }.take(GIOI_HAN_SO)
    p.edit().putStringSet(TEN_KHOA_SO, giu.toSet()).apply()
}

private class GhiSo(val t: Long, val soThat: String, val hienThi: String)

/** Đọc toàn bộ ghi số đã lưu một lần, sắp theo thời gian để tra nhanh. */
private fun Context.docGhiSo(): List<GhiSo> =
    (getSharedPreferences(TEN_LUU_SO, Context.MODE_PRIVATE).getStringSet(TEN_KHOA_SO, null) ?: emptySet())
        .mapNotNull { s ->
            val p = s.split('|', limit = 3)
            if (p.size < 3) return@mapNotNull null
            val t = p[0].toLongOrNull() ?: return@mapNotNull null
            GhiSo(t, p[1], p[2])
        }
        .sortedBy { it.t }

/** Số đã hiện lúc gọi cho cuộc đi có thời điểm [luc] và số [so]: tra nhị phân theo khoảng thời gian. */
private fun List<GhiSo>.soHienKhop(luc: Long, so: String): String? {
    var lo = 0
    var hi = size
    val tu = luc - SAI_LECH_MS
    while (lo < hi) {
        val mid = (lo + hi) ushr 1
        if (this[mid].t < tu) lo = mid + 1 else hi = mid
    }
    var tot: GhiSo? = null
    var lechTot = Long.MAX_VALUE
    var i = lo
    while (i < size && this[i].t <= luc + SAI_LECH_MS) {
        val g = this[i]
        if (cungSo(g.soThat, so)) {
            val lech = abs(g.t - luc)
            if (lech < lechTot) {
                lechTot = lech
                tot = g
            }
        }
        i++
    }
    return tot?.hienThi
}

/** Đọc nhật ký cuộc gọi, mới nhất trước. Cuộc gọi đi hiện số đã nhập. Cần quyền READ_CALL_LOG. */
fun Context.docNhatKy(): List<CuocGoi> {
    val kq = mutableListOf<CuocGoi>()
    val ghiSo = docGhiSo() // đọc một lần cho cả danh sách, không đọc lại cho từng dòng
    contentResolver.query(
        CallLog.Calls.CONTENT_URI,
        arrayOf(CallLog.Calls._ID, CallLog.Calls.NUMBER, CallLog.Calls.DATE, CallLog.Calls.DURATION, CallLog.Calls.TYPE),
        null, null, CallLog.Calls.DATE + " DESC"
    )?.use { c ->
        while (c.moveToNext()) {
            val so = c.getString(1) ?: ""
            val luc = c.getLong(2)
            val loai = c.getInt(4)
            val hien = if (loai == CallLog.Calls.OUTGOING_TYPE && so.isNotEmpty()) ghiSo.soHienKhop(luc, so) ?: so else so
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

fun Context.nhanTin(so: String, noiDung: String = "") {
    try {
        val y = Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", so, null))
        if (noiDung.isNotEmpty()) y.putExtra("sms_body", noiDung)
        startActivity(y)
    } catch (e: android.content.ActivityNotFoundException) {
        Toast.makeText(this, "Máy không có app nhắn tin", Toast.LENGTH_SHORT).show()
    }
}
