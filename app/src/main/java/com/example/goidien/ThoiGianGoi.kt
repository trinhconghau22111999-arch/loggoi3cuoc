package com.example.goidien

import android.content.ContentProviderOperation
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.provider.CallLog
import android.widget.Toast
import java.io.File
import java.io.IOException

/**
 * Đặt thời lượng của cuộc gọi gần nhất mỗi số về 14s, lưu thời lượng gốc để khôi phục.
 * Dùng cho nút trong Cài đặt (bấm tay) và tự động theo « Gọi 3 cuộc 3 ».
 */
object ThoiGianGoi {
    private const val GIAY = 14L
    private const val TEN_FILE = "thoi_gian_goc.txt"
    private const val TEN_TAM = "thoi_gian_goc.tmp"
    private const val PREF = "xuong_app"
    private const val KHOA_TU_DONG = "thoi_gian_tu_dong"

    private fun fileGoc(ctx: Context) = File(ctx.filesDir, TEN_FILE)

    /** Đang ở trạng thái 14s (có bản lưu thời lượng gốc). */
    fun dangApDung(ctx: Context) = fileGoc(ctx).exists()

    private fun tuDong(ctx: Context) =
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getBoolean(KHOA_TU_DONG, false)

    private fun datTuDong(ctx: Context, v: Boolean) =
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putBoolean(KHOA_TU_DONG, v).apply()

    /** Chuẩn hoá số để so sánh: bỏ ký tự lạ, +84 thành 0. */
    private fun chuanSo(s: String): String {
        val so = s.filter { it.isDigit() || it in "+*#" }
        return if (so.startsWith("+84")) "0" + so.substring(3) else so
    }

    /**
     * Đặt 14s cho cuộc gọi gần nhất của mỗi số, lưu thời lượng gốc của đúng các dòng đó trước.
     * Trả về số cuộc đã đổi. Ném IOException nếu lỗi.
     */
    @Synchronized
    fun apDung(ctx: Context, tuDong: Boolean): Int {
        val resolver = ctx.contentResolver
        // Nhật ký đã sắp mới trước, nên lần đầu gặp mỗi số là cuộc gần nhất
        val daThay = HashSet<String>()
        val chon = ArrayList<Pair<Long, Long>>() // _ID, thời lượng gốc
        resolver.query(
            CallLog.Calls.CONTENT_URI,
            arrayOf(CallLog.Calls._ID, CallLog.Calls.NUMBER, CallLog.Calls.DURATION),
            null, null, CallLog.Calls.DATE + " DESC"
        )?.use { c ->
            while (c.moveToNext()) {
                val so = chuanSo(c.getString(1) ?: "")
                if (so.isEmpty() || !daThay.add(so)) continue
                chon.add(c.getLong(0) to c.getLong(2))
            }
        } ?: throw IOException("Không đọc được nhật ký cuộc gọi")
        if (chon.isEmpty()) throw IOException("Không có cuộc gọi nào để đặt")

        // Lưu xong mới được đổi: ghi ra file tạm rồi đổi tên, tránh file dở dang
        val tam = File(ctx.filesDir, TEN_TAM)
        tam.writeText(chon.joinToString("") { "${it.first} ${it.second}\n" })
        if (!tam.renameTo(fileGoc(ctx))) throw IOException("Không lưu được thời gian gốc")

        try {
            val ops = chon.map {
                ContentProviderOperation.newUpdate(CallLog.Calls.CONTENT_URI)
                    .withSelection("${CallLog.Calls._ID}=?", arrayOf(it.first.toString()))
                    .withValue(CallLog.Calls.DURATION, GIAY)
                    .build()
            }
            ops.chunked(400).forEach { resolver.applyBatch(CallLog.AUTHORITY, ArrayList(it)) }
        } catch (e: Exception) {
            runCatching { khoiPhuc(ctx) } // đổi dở thì trả lại như cũ
            throw e
        }
        datTuDong(ctx, tuDong)
        return chon.size
    }

    /** Ghi lại thời lượng gốc cho từng cuộc gọi theo _ID, rồi xoá bản lưu. */
    @Synchronized
    fun khoiPhuc(ctx: Context) {
        val f = fileGoc(ctx)
        if (!f.exists()) { // luồng khác vừa khôi phục xong: không còn gì để làm
            datTuDong(ctx, false)
            return
        }
        val ops = ArrayList<ContentProviderOperation>()
        f.forEachLine { dong ->
            val p = dong.split(' ')
            if (p.size == 2) {
                ops.add(
                    ContentProviderOperation.newUpdate(CallLog.Calls.CONTENT_URI)
                        .withSelection("${CallLog.Calls._ID}=?", arrayOf(p[0]))
                        .withValue(CallLog.Calls.DURATION, p[1].toLong())
                        .build()
                )
            }
        }
        ops.chunked(400).forEach { ctx.contentResolver.applyBatch(CallLog.AUTHORITY, ArrayList(it)) }
        f.delete()
        datTuDong(ctx, false)
    }

    /**
     * Chờ đến khi máy ghi cuộc gọi vừa kết thúc vào nhật ký (kiểm tra mỗi 100 ms, tối đa 3 giây).
     * Nếu đã có ngay thì không chờ.
     */
    private fun choGhiNhat(ctx: Context, thoiDiemCuoc: Long) {
        val han = System.currentTimeMillis() + 3000
        while (true) {
            val co = runCatching {
                ctx.contentResolver.query(
                    CallLog.Calls.CONTENT_URI,
                    arrayOf(CallLog.Calls._ID),
                    "${CallLog.Calls.DATE} >= ?",
                    arrayOf((thoiDiemCuoc - 5000).toString()),
                    null
                )?.use { it.count > 0 } ?: false
            }.getOrDefault(false)
            if (co || System.currentTimeMillis() > han) return
            Thread.sleep(100)
        }
    }

    /** Khi một chuỗi « 3 cuộc 3 » kết thúc: đặt 14s ngay khi nhật ký có cuộc gọi đó, lặp lại mỗi chuỗi. */
    fun tuDongDat(ctx: Context, thoiDiemCuoc: Long) {
        choGhiNhat(ctx, thoiDiemCuoc)
        if (dangApDung(ctx)) {
            // Còn bản lưu từ lần trước (kể cả đặt bằng tay): trả về gốc trước khi đặt lại, không lưu nhầm giá 14s
            try {
                khoiPhuc(ctx)
            } catch (e: Exception) {
                baoLoi(ctx, "Tự đặt 14s lỗi: ${e.message}")
                return
            }
        }
        try {
            apDung(ctx, true)
        } catch (e: Exception) {
            baoLoi(ctx, "Tự đặt 14s lỗi: ${e.message}")
        }
    }

    private fun baoLoi(ctx: Context, s: String) {
        Handler(Looper.getMainLooper()).post { Toast.makeText(ctx, s, Toast.LENGTH_LONG).show() }
    }

    /** Khi người dùng bấm gọi lần kế (chế độ đang bật): khôi phục 14s tự động về thời lượng gốc. */
    fun tuDongKhoiPhuc(ctx: Context) {
        // Chỉ khi « Gọi 3 cuộc 3 » đang bật: chế độ này quyết định trạng thái 14s
        if (!ctx.goiBaCuoc3 || !dangApDung(ctx)) return
        try {
            khoiPhuc(ctx)
        } catch (e: Exception) {
            baoLoi(ctx, "Khôi phục thời gian lỗi: ${e.message}")
        }
    }
}
