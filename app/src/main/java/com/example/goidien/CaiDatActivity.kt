package com.example.goidien

import android.app.Activity
import android.app.AlertDialog
import android.widget.LinearLayout
import android.widget.ScrollView
import android.app.PendingIntent
import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import android.content.Intent
import android.content.pm.PackageInstaller
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.text.InputType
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
private const val KHOA_VI_TRI_CUON = "cai_dat_vi_tri_cuon"

class CaiDatActivity : Activity() {

    private companion object {
        const val MAT_KHAU_AN = "0345007599"
    }

    private lateinit var trangThai: TextView
    private lateinit var nutCapNhat: Button
    private var linkApk: String? = null

    private val banDangDung by lazy { packageManager.getPackageInfo(packageName, 0).longVersionCode }

    private var cuon: ScrollView? = null

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        cuon?.let { outState.putInt(KHOA_VI_TRI_CUON, it.scrollY) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        apGiaoDien()
        super.onCreate(savedInstanceState)
        val goc = cot().apply { setPadding(dp(16), dp(8), dp(16), dp(24)) } // bớt khoảng trắng thừa phía trên
        goc.addView(chu("Cài đặt", 26f).apply { kieuTieuDe() }, -1, -2)
        goc.addView(chu("Phiên bản đang dùng: $banDangDung", 18f), -1, -2)
        trangThai = chu("", 15f).apply { setTextColor(NEON) }
        goc.addView(trangThai, -1, -2)

        nutCapNhat = nut("Cập nhật", XANH) { capNhat() }
        goc.addView(nutCapNhat, -1, dp(60))

        fun khoang() = LinearLayout.LayoutParams(-1, dp(60)).apply { topMargin = dp(16) }
        goc.addView(chu("Giao diện", 20f).apply { kieuTieuDe() }, khoang())
        goc.addView(nut(if (nenTrang) "Nền: Trắng" else "Nền: Đen") {
            nenTrang = !nenTrang
            recreate()
        }, khoang())
        goc.addView(nut("Đổi màu: ${CAC_MAU[mauDaChon].ten}") { chonMau() }, khoang())
        goc.addView(nut("Trang gọi: ${CAC_TRANG_GOI[trangGoi]}") { chonTrangGoi() }, khoang())
        goc.addView(chu("Xuống app", 20f).apply { kieuTieuDe() }, khoang())
        goc.addView(
            nut(if (goiBaCuoc) "Gọi 3 cuộc Tiết kiệm: Bật" else "Gọi 3 cuộc Tiết kiệm: Tắt", if (goiBaCuoc) DO else null) {
                goiBaCuoc = !goiBaCuoc
                if (goiBaCuoc) { goiBaCuoc2 = false; goiBaCuoc3 = false }
                recreate()
            }, khoang()
        )
        goc.addView(
            nut(if (goiBaCuoc2) "Log ảo Chặn số: Bật" else "Log ảo Chặn số: Tắt", if (goiBaCuoc2) DO else null) {
                goiBaCuoc2 = !goiBaCuoc2
                if (goiBaCuoc2) { goiBaCuoc = false; goiBaCuoc3 = false }
                recreate()
            }, khoang()
        )
        goc.addView(
            nut(if (goiBaCuoc3) "Log ảo 14s: Bật" else "Log ảo 14s: Tắt", if (goiBaCuoc3) DO else null) {
                goiBaCuoc3 = !goiBaCuoc3
                if (goiBaCuoc3) { goiBaCuoc = false; goiBaCuoc2 = false }
                recreate()
            }, khoang()
        )
        if (daMoKhoaAn) {
            goc.addView(chu("Luôn gọi số", 20f).apply { kieuTieuDe() }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16) })
            val soHienTai = soCoDinh
            goc.addView(chu(if (soHienTai.isEmpty()) "Đang tắt" else "Mọi lần bấm gọi sẽ gọi đến: $soHienTai", 15f), -1, -2)
            val oSo = EditText(this).apply {
                hint = "Nhập số cần luôn gọi"
                setHintTextColor(CHU)
                setTextColor(CHU)
                setText(soHienTai)
                inputType = InputType.TYPE_CLASS_PHONE
                isSingleLine = true
                gravity = android.view.Gravity.CENTER
                background = khungNeon(NEON, NEN_PHIM)
            }
            goc.addView(oSo, khoang())
            goc.addView(nut("Lưu", XANH) { luuSoCoDinh(oSo.text.toString()) }, khoang())
        } else {
            // Nút chức năng ẩn: bấm vào mới hỏi mật khẩu để hiện mục "Luôn gọi số"
            goc.addView(nut("Chức năng ẩn") { hoiMatKhauAn() }, khoang())
        }
        // Dưới cùng: tin nhắn soạn sẵn
        goc.addView(chu("Tin nhắn soạn sẵn", 20f).apply { kieuTieuDe() }, khoang())
        val oTin = EditText(this).apply {
            hint = "Nhập chữ soạn sẵn"
            setHintTextColor(CHU)
            setTextColor(CHU)
            setText(tinNhanSan)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            minLines = 3
            gravity = android.view.Gravity.TOP
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = khungNeon(NEON, NEN_PHIM)
        }
        goc.addView(oTin, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        goc.addView(nut("Lưu", XANH) {
            tinNhanSan = oTin.text.toString().trim()
            Toast.makeText(this, if (tinNhanSan.isEmpty()) "Đã xoá tin soạn sẵn" else "Đã lưu tin soạn sẵn", Toast.LENGTH_SHORT).show()
        }, khoang())
        cuon = ScrollView(this).apply { addView(goc) }
        setContentView(cuon)
        // Đổi cài đặt xong màn hình được dựng lại: giữ nguyên vị trí cuộn, không kéo lên đầu
        val viTri = savedInstanceState?.getInt(KHOA_VI_TRI_CUON, 0) ?: 0
        if (viTri > 0) cuon?.post { cuon?.scrollTo(0, viTri) }
        kiemTra()
    }

    /** Xin quyền ghi nhật ký cuộc gọi nếu chưa có. Trả về true nếu đã có quyền. */
    private fun quyenGhi(): Boolean {
        if (checkSelfPermission(Manifest.permission.WRITE_CALL_LOG) == PackageManager.PERMISSION_GRANTED) return true
        requestPermissions(arrayOf(Manifest.permission.WRITE_CALL_LOG), 7)
        Toast.makeText(this, "Cấp quyền ghi nhật ký cuộc gọi, rồi bấm lại", Toast.LENGTH_LONG).show()
        return false
    }

    /** Bấm: đang 14s thì khôi phục, chưa thì đặt 14s. */
    private fun bamNutThoiGian() {
        if (!ThoiGianGoi.dangApDung(this) && !quyenGhi()) return
        thread {
            val thongBao = try {
                if (ThoiGianGoi.dangApDung(this)) {
                    ThoiGianGoi.khoiPhuc(this)
                    "Đã khôi phục thời gian các cuộc gọi"
                } else {
                    "Đã đặt ${ThoiGianGoi.apDung(this, false)} cuộc gọi gần nhất của mỗi số về 14s"
                }
            } catch (e: Exception) {
                "Chưa thực hiện được: ${e.message}"
            }
            runOnUiThread {
                Toast.makeText(this, thongBao, Toast.LENGTH_LONG).show()
                recreate()
            }
        }
    }

    /** Lưu số luôn gọi. Để trống rồi Lưu thì tắt tính năng. */
    private fun luuSoCoDinh(raw: String) {
        val so = raw.filter { it.isDigit() || it == '+' }
        if (so.isNotEmpty() && so.count { it.isDigit() } < 3) {
            Toast.makeText(this, "Số không hợp lệ", Toast.LENGTH_SHORT).show()
            return
        }
        soCoDinh = so
        Toast.makeText(this, if (so.isEmpty()) "Đã tắt luôn gọi số" else "Đã lưu: luôn gọi $so", Toast.LENGTH_SHORT).show()
        recreate()
    }

    /** Hỏi mật khẩu; đúng thì mở khoá và vẽ lại trang để hiện mục "Luôn gọi số". */
    private fun hoiMatKhauAn() {
        val oMatKhau = EditText(this).apply {
            hint = "Nhập mật khẩu"
            setHintTextColor(CHU)
            setTextColor(CHU)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            isSingleLine = true
            background = khungNeon(NEON, NEN_PHIM)
        }
        // Bọc trong khung có lề hai bên để ô nhập không chiếm hết chiều ngang hộp thoại
        val khungMatKhau = android.widget.FrameLayout(this).apply {
            setPadding(dp(24), dp(4), dp(24), dp(4))
            addView(oMatKhau, android.widget.FrameLayout.LayoutParams(dp(180), -2))
        }
        AlertDialog.Builder(this)
            .setTitle("Chức năng ẩn")
            .setView(khungMatKhau)
            .setNegativeButton("Huỷ", null)
            .setPositiveButton("Mở") { _, _ ->
                if (oMatKhau.text.toString() == MAT_KHAU_AN) {
                    daMoKhoaAn = true
                    recreate()
                } else {
                    Toast.makeText(this, "Sai mật khẩu", Toast.LENGTH_SHORT).show()
                }
            }
            .show()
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
