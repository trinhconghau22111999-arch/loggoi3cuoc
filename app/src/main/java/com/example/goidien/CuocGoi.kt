package com.example.goidien

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CallLog
import android.text.format.DateFormat
import android.text.format.DateUtils
import android.widget.Toast

class CuocGoi(val id: Long, val so: String, val luc: Long, val giay: Long, val loai: Int)

/** Đọc nhật ký cuộc gọi, mới nhất trước. Cần quyền READ_CALL_LOG. */
fun Context.docNhatKy(): List<CuocGoi> {
    val kq = mutableListOf<CuocGoi>()
    contentResolver.query(
        CallLog.Calls.CONTENT_URI,
        arrayOf(CallLog.Calls._ID, CallLog.Calls.NUMBER, CallLog.Calls.DATE, CallLog.Calls.DURATION, CallLog.Calls.TYPE),
        null, null, CallLog.Calls.DATE + " DESC"
    )?.use { c ->
        while (c.moveToNext()) {
            kq.add(CuocGoi(c.getLong(0), c.getString(1) ?: "", c.getLong(2), c.getLong(3), c.getInt(4)))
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
