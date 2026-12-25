package com.example.goidien

import android.app.Activity
import android.app.AlertDialog
import android.widget.LinearLayout
import android.widget.ScrollView
import android.app.PendingIntent
import android.Manifest
import android.content.ContentProviderOperation
import android.content.ContentValues
import android.content.pm.PackageManager
import android.provider.CallLog
import android.widget.Toast
import android.content.Intent
import android.content.pm.PackageInstaller
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

private const val KHO = "trinhconghau22111999-arch/loggoi3cuoc"
private const val TRANG_TAI = "https://github.com/$KHO/releases/latest"
private const val LINK_APK = "https://github.com/$KHO/releases/latest/download/xuongapp.apk"
private const val VIEC_CAI = "com.example.goidien.KET_QUA_CAI"

/** Cài đặt: xem phiên bản, kiểm tra bản mới nhất và cập nhật đè lên. */
class CaiDatActivity : Activity() {

    private lateinit var trangThai: TextView
    private lateinit var nutCapNhat: Button
    private var linkApk: String? = null

    private val banDangDung by lazy { packageManager.getPackageInfo(packageName, 0).longVersionCode }

    override fun onCreate(savedInstanceState: Bundle?) {
        apGiaoDien()
        super.onCreate(savedInstanceState)
        val goc = cot().apply { setPadding(dp(16), dp(24), dp(16), dp(24)) }
        goc.addView(chu("Cài đặt", 26f).apply { kieuTieuDe() }, -1, -2)
        goc.addView(chu("Phiên bản đang dùng: $banDangDung", 18f), -1, -2)
        trangThai = chu("", 15f).apply { setTextColor(NEON) }
        goc.addView(trangThai, -1, -2)

        nutCapNhat = nut("Cập nhật", XANH) { capNhat() }
        goc.addView(nutCapNhat, -1, dp(60))

        fun khoang() = LinearLayout.LayoutParams(-1, dp(60)).apply { topMargin = dp(16) }
        goc.addView(nut(if (nenTrang) "Nền: Trắng" else "Nền: Đen") {
            nenTrang = !nenTrang
            recreate()
        }, khoang())
        goc.addView(nut("Đổi màu: ${CAC_MAU[mauDaChon].ten}") { chonMau() }, khoang())
        goc.addView(nut("Trang gọi: ${CAC_TRANG_GOI[trangGoi]}") { chonTrangGoi() }, khoang())
        goc.addView(chu("Xuống app", 20f).apply { kieuTieuDe() }, khoang())
        goc.addView(
            nut(if (goiBaCuoc) "Gọi 3 cuộc: Bật" else "Gọi 3 cuộc: Tắt", if (goiBaCuoc) DO else null) {
                val truoc = goiBaCuoc3
                goiBaCuoc = !goiBaCuoc
                if (goiBaCuoc) { goiBaCuoc2 = false; goiBaCuoc3 = false }
                doiTheoGoiBaCuoc3(truoc) { recreate() }
            }, khoang()
        )
        goc.addView(
            nut(if (goiBaCuoc2) "Gọi 3 cuộc 2: Bật" else "Gọi 3 cuộc 2: Tắt", if (goiBaCuoc2) DO else null) {
                val truoc = goiBaCuoc3
                goiBaCuoc2 = !goiBaCuoc2
                if (goiBaCuoc2) { goiBaCuoc = false; goiBaCuoc3 = false }
                doiTheoGoiBaCuoc3(truoc) { recreate() }
            }, khoang()
        )
        goc.addView(
            nut(if (goiBaCuoc3) "Gọi 3 cuộc 3: Bật" else "Gọi 3 cuộc 3: Tắt", if (goiBaCuoc3) DO else null) {
                if (!goiBaCuoc3 && !quyenGhi()) return@nut
                val truoc = goiBaCuoc3
                goiBaCuoc3 = !goiBaCuoc3
                if (goiBaCuoc3) { goiBaCuoc = false; goiBaCuoc2 = false }
                doiTheoGoiBaCuoc3(truoc) { recreate() }
            }, khoang()
        )
        val daDoi = fileGoc().exists()
        goc.addView(
            nut(if (daDoi) "Khôi phục thời gian gọi" else "Đặt thời gian gọi về 14s", if (daDoi) null else DO) {
                bamNutThoiGian { recreate() }
            }, khoang()
        )
        setContentView(ScrollView(this).apply { addView(goc) })
        kiemTra()
    }

    private fun fileGoc() = java.io.File(filesDir, "thoi_gian_goc.txt")

    /** Xin quyền ghi nhật ký cuộc gọi nếu chưa có. Trả về true nếu đã có quyền. */
    private fun quyenGhi(): Boolean {
        if (checkSelfPermission(Manifest.permission.WRITE_CALL_LOG) == PackageManager.PERMISSION_GRANTED) return true
        requestPermissions(arrayOf(Manifest.permission.WRITE_CALL_LOG), 7)
        Toast.makeText(this, "Cấp quyền ghi nhật ký cuộc gọi, rồi bấm lại", Toast.LENGTH_LONG).show()
        return false
    }

    /** Chuẩn hoá số để so sánh: bỏ ký tự lạ, +84 thành 0. */
    private fun chuanSo(s: String): String {
        val so = s.filter { it.isDigit() || it in "+*#" }
        return if (so.startsWith("+84")) "0" + so.substring(3) else so
    }

    /**
     * Chỉ đặt 14s cho cuộc gọi gần nhất của mỗi số. Lưu thời lượng gốc của đúng các dòng đó ra file trước.
     * xongThi(true) nếu được, false nếu lỗi.
     */
    private fun datThoiGianVe0(xongThi: (Boolean) -> Unit) {
        thread {
            var ok = false
            var thongBao: String
            try {
                // Nhật ký đã sắp mới trước, nên lần đầu gặp mỗi số là cuộc gần nhất
                val daThay = HashSet<String>()
                val chon = ArrayList<Pair<Long, Long>>() // _ID, thời lượng gốc
                contentResolver.query(
                    CallLog.Calls.CONTENT_URI,
                    arrayOf(CallLog.Calls._ID, CallLog.Calls.NUMBER, CallLog.Calls.DURATION),
                    null, null, CallLog.Calls.DATE + " DESC"
                )?.use { c ->
                    while (c.moveToNext()) {
                        val so = chuanSo(c.getString(1) ?: "")
                        if (so.isEmpty() || !daThay.add(so)) continue
                        chon.add(c.getLong(0) to c.getLong(2))
                    }
                } ?: throw java.io.IOException("Không đọc được nhật ký cuộc gọi")
                if (chon.isEmpty()) throw java.io.IOException("Không có cuộc gọi nào để đặt")

                // Lưu xong mới được đổi: ghi ra file tạm rồi đổi tên, tránh file dở dang
                val tam = java.io.File(filesDir, "thoi_gian_goc.tmp")
                tam.writeText(chon.joinToString("") { "${it.first} ${it.second}\n" })
                if (!tam.renameTo(fileGoc())) throw java.io.IOException("Không lưu được thời gian gốc")

                val ops = chon.map {
                    ContentProviderOperation.newUpdate(CallLog.Calls.CONTENT_URI)
                        .withSelection("${CallLog.Calls._ID}=?", arrayOf(it.first.toString()))
                        .withValue(CallLog.Calls.DURATION, 14L)
                        .build()
                }
                ops.chunked(400).forEach { contentResolver.applyBatch(CallLog.AUTHORITY, ArrayList(it)) }
                ok = true
                thongBao = "Đã đặt ${chon.size} cuộc gọi gần nhất của mỗi số về 14s"
            } catch (e: Exception) {
                fileGoc().delete() // chưa đổi gì thì bỏ bản lưu
                thongBao = "Chưa đặt được: ${e.message}"
            }
            runOnUiThread {
                Toast.makeText(this, thongBao, Toast.LENGTH_LONG).show()
                xongThi(ok)
            }
        }
    }

    /** Ghi lại DURATION gốc cho từng cuộc gọi theo _ID, rồi xoá file lưu. */
    private fun khoiPhucThoiGian(xongThi: (Boolean) -> Unit) {
        thread {
            var ok = false
            var thongBao: String
            try {
                val ops = ArrayList<ContentProviderOperation>()
                fileGoc().forEachLine { dong ->
                    val p = dong.split(' ')
                    if (p.size == 2) {
                        ops.add(
                            ContentProviderOperation.newUpdate(CallLog.Calls.CONTENT_URI)
                                .withSelection("${CallLog.Calls._ID}=?", arrayOf(p[0]))
                                .withValue(CallLog.Calls.DURATION, p[1].toLong())
                                .build()
                        )
                        if (ops.size >= 400) {
                            contentResolver.applyBatch(CallLog.AUTHORITY, ops)
                            ops.clear()
                        }
                    }
                }
                if (ops.isNotEmpty()) contentResolver.applyBatch(CallLog.AUTHORITY, ops)
                fileGoc().delete()
                ok = true
                thongBao = "Đã khôi phục thời gian các cuộc gọi"
            } catch (e: Exception) {
                thongBao = "Chưa khôi phục được: ${e.message}"
            }
            runOnUiThread {
                Toast.makeText(this, thongBao, Toast.LENGTH_LONG).show()
                xongThi(ok)
            }
        }
    }

    /** Có bản lưu nghĩa là đang ở trạng thái 14s: bấm thì khôi phục, không thì đặt 14s. */
    private fun bamNutThoiGian(xongThi: () -> Unit) {
        if (fileGoc().exists()) {
            khoiPhucThoiGian { xongThi() }
        } else if (quyenGhi()) {
            datThoiGianVe0 { xongThi() }
        }
    }

    /** « Gọi 3 cuộc 3 » kéo theo thời gian gọi: bật thì đặt 14s, tắt thì khôi phục. */
    private fun doiTheoGoiBaCuoc3(truoc: Boolean, xongThi: () -> Unit) {
        val sau = goiBaCuoc3
        when {
            !truoc && sau && !fileGoc().exists() -> datThoiGianVe0 { ok ->
                if (!ok) goiBaCuoc3 = false // không đặt được thì giữ nguyên trạng thái cũ
                xongThi()
            }
            truoc && !sau && fileGoc().exists() -> khoiPhucThoiGian { xongThi() }
            else -> xongThi()
        }
    }

    private fun chonTrangGoi() {
        AlertDialog.Builder(this)
            .setTitle("Trang gọi")
            .setSingleChoiceItems(CAC_TRANG_GOI.toTypedArray(), trangGoi) { hop, i ->
                trangGoi = i
                hop.dismiss()
                recreate()
            }
            .show()
    }

    private fun chonMau() {
        AlertDialog.Builder(this)
            .setTitle("Đổi màu")
            .setSingleChoiceItems(CAC_MAU.map { it.ten }.toTypedArray(), mauDaChon) { hop, i ->
                mauDaChon = i
                if (CAC_MAU[i].nenTrang == Color.BLACK) nenTrang = true // chữ đen cần nền trắng
                hop.dismiss()
                recreate()
            }
            .show()
    }

    private fun tai(url: String): InputStream {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 30000
        c.setRequestProperty("User-Agent", "xuong-app")
        if (c.responseCode != 200) throw java.io.IOException("Máy chủ trả về mã ${c.responseCode}")
        return c.inputStream
    }

    /** Trang /releases/latest chuyển hướng sang /releases/tag/vN, N là số phiên bản cao nhất. */
    private fun soMoiNhat(): Long {
        val c = URL(TRANG_TAI).openConnection() as HttpURLConnection
        c.instanceFollowRedirects = false
        c.connectTimeout = 15000
        c.readTimeout = 15000
        val dich = c.getHeaderField("Location")
        c.disconnect()
        return dich?.substringAfterLast("/tag/v", "")?.toLongOrNull()
            ?: throw java.io.IOException("Không đọc được trang tải về")
    }

    private fun choCapNhat(bat: Boolean) {
        nutCapNhat.isEnabled = bat
        nutCapNhat.alpha = if (bat) 1f else 0.4f
    }

    private fun kiemTra() {
        linkApk = null
        choCapNhat(false)
        trangThai.text = "Đang kiểm tra…"
        thread {
            try {
                val so = soMoiNhat()
                runOnUiThread {
                    if (so > banDangDung) {
                        linkApk = LINK_APK
                        choCapNhat(true)
                        trangThai.text = "Có bản mới, bấm Cập nhật"
                    } else {
                        trangThai.text = "Bạn đang dùng bản mới nhất"
                    }
                }
            } catch (e: Exception) {
                runOnUiThread { trangThai.text = "Không kiểm tra được: ${e.message}" }
            }
        }
    }

    private fun capNhat() {
        val link = linkApk ?: return
        if (!packageManager.canRequestPackageInstalls()) {
            trangThai.text = "Hãy bật cho phép cài ứng dụng, rồi quay lại bấm Cập nhật"
            startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
            return
        }
        choCapNhat(false)
        trangThai.text = "Đang tải bản mới…"
        thread {
            val cai = packageManager.packageInstaller
            var ma = -1
            try {
                val p = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
                p.setAppPackageName(packageName)
                ma = cai.createSession(p)
                cai.openSession(ma).use { phien ->
                    phien.openWrite("app.apk", 0, -1).use { ra ->
                        tai(link).use { it.copyTo(ra) }
                        phien.fsync(ra)
                    }
                    val co = PendingIntent.FLAG_UPDATE_CURRENT or
                        if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
                    val traVe = Intent(this, CaiDatActivity::class.java).setAction(VIEC_CAI)
                    phien.commit(PendingIntent.getActivity(this, ma, traVe, co).intentSender)
                }
            } catch (e: Exception) {
                if (ma != -1) runCatching { cai.abandonSession(ma) }
                runOnUiThread {
                    choCapNhat(true)
                    trangThai.text = "Tải không được: ${e.message}"
                }
            }
        }
    }

    // Android trả kết quả cài đặt về đây
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action != VIEC_CAI) return
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -999)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                trangThai.text = "Xác nhận cài đặt trên màn hình"
                @Suppress("DEPRECATION")
                intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)?.let { startActivity(it) }
            }
            PackageInstaller.STATUS_SUCCESS -> trangThai.text = "Đã cập nhật xong"
            else -> {
                choCapNhat(true)
                trangThai.text = "Chưa cài được: ${intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)}"
            }
        }
    }
}
