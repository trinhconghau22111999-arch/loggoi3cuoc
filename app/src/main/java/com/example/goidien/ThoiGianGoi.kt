package com.example.goidien

import android.content.ContentProviderOperation
import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.provider.CallLog
import android.widget.Toast
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean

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

    // Luồng riêng để xử lý nhật ký, không chạy trên luồng giao diện
    private val luongNhatKy = HandlerThread("thoi-gian-goi").apply { start() }
    private val handler = Handler(luongNhatKy.looper)

    /** Có dòng nhật ký của cuộc gọi kết thúc tại thời điểm tu chưa? (một truy vấn, không dò lặp) */
    private fun coGhiNhat(ctx: Context, tu: Long): Boolean = runCatching {
        ctx.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            arrayOf(CallLog.Calls._ID),
            "${CallLog.Calls.DATE} >= ?",
            arrayOf((tu - 5000).toString()),
            null
        )?.use { it.count > 0 } ?: false
    }.getOrDefault(false)

    /**
     * Một lần chờ ghi nhật ký: không dò theo thời gian, mà đợi chính sự thay đổi của nhật ký.
     * Có dòng mới thì đặt 14s ngay. Nếu máy không ghi gì trong 10 giây thì vẫn đặt để không bị kẹt.
     */
    private class ChoGhi(val ctx: Context, val tu: Long) {
        val daXong = AtomicBoolean(false)
        lateinit var quanSat: ContentObserver
        val hetHan = Runnable { ketThuc() }

        fun batDau() {
            quanSat = object : ContentObserver(handler) {
                override fun onChange(selfChange: Boolean) {
                    if (coGhiNhat(ctx, tu)) ketThuc()
                }
            }
            ctx.contentResolver.registerContentObserver(CallLog.Calls.CONTENT_URI, true, quanSat)
            if (coGhiNhat(ctx, tu)) ketThuc() else handler.postDelayed(hetHan, 10_000)
        }

        fun ketThuc() {
            if (!daXong.compareAndSet(false, true)) return
            ctx.contentResolver.unregisterContentObserver(quanSat)
            handler.removeCallbacks(hetHan)
            apDungNgam(ctx)
        }
    }

    /** Khi một chuỗi « 3 cuộc 3 » kết thúc: đặt 14s ngay khi nhật ký thay đổi, lặp lại mỗi chuỗi. */
    fun tuDongDat(ctx: Context, thoiDiemCuoc: Long) {
        val app = ctx.applicationContext
        handler.post { ChoGhi(app, thoiDiemCuoc).batDau() }
    }

    /** Đặt 14s: nếu còn bản lưu cũ thì khôi phục trước, để không lưu nhầm giá 14s làm giá gốc. */
    private fun apDungNgam(ctx: Context) {
        if (dangApDung(ctx)) {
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
