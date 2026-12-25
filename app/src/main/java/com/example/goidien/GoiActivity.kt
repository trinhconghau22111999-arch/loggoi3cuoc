package com.example.goidien

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.widget.EditText
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.os.SystemClock
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.PhoneAccount
import android.telecom.TelecomManager
import android.telecom.VideoProfile
import android.view.Gravity
import android.view.View
import android.widget.Chronometer
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Space
import android.widget.TextView
import android.widget.Toast

class GoiActivity : Activity() {

    private lateinit var goc: LinearLayout
    private var hienBanSo = false
    private var soDaBam = ""
    private var mauChu = Color.WHITE // mẫu 2 nền sáng nên dùng chữ tối
    private var kieu = 0 // 0, 1, 2 = trang gọi mẫu 1, 2, 3
    private var loaCho: Boolean? = null // trạng thái loa vừa bấm, hiện ngay không chờ hệ thống
    private var daVe: List<Any?>? = null
    private val boCho = Runnable {
        loaCho = null
        ve()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.statusBarColor = Color.rgb(18, 18, 28)
        window.navigationBarColor = Color.rgb(18, 18, 28)
        goc = cot().apply {
            gravity = Gravity.CENTER_HORIZONTAL
            background = NenMo()
            setPadding(dp(12), dp(32), dp(12), dp(32))
        }
        setContentView(goc)
    }

    override fun onStart() {
        super.onStart()
        CuocGoiService.trangGoiDangMo = true
        CuocGoiService.dichVu?.veThanh()
    }

    override fun onStop() {
        super.onStop()
        CuocGoiService.trangGoiDangMo = false
        CuocGoiService.dichVu?.veThanh()
    }

    override fun onResume() {
        super.onResume()
        CuocGoiService.capNhat = { ve() }
        daVe = null // tên danh bạ có thể vừa đổi
        ve()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) CuocGoiService.capNhat = null
    }

    private fun ve() {
        val call = CuocGoiService.cuocGoi?.takeIf { it.state != Call.STATE_DISCONNECTED }
        if (call == null) {
            if (GoiLai.dangCho || GoiLai2.dangCho || GoiLai3.dangCho) return veCho()
            finish()
            return
        }
        val am = CuocGoiService.dichVu?.callAudioState
        val loaThat = am?.route == CallAudioState.ROUTE_SPEAKER
        if (loaCho == loaThat) loaCho = null
        val loa = loaCho ?: loaThat
        // Không có gì đổi thì giữ nguyên nút, dựng lại giữa lúc đang chạm sẽ mất cú bấm
        kieu = trangGoi
        val nay = listOf(
            kieu, am?.route, am?.supportedRouteMask,
            call, call.state, call.details.connectTimeMillis, call.details.callCapabilities,
            call.details.handle, call.details.accountHandle, am?.isMuted, loa, hienBanSo, soDaBam
        )
        if (nay == daVe) return
        daVe = nay
        goc.removeAllViews()
        apNen()
        // Cuộc gọi đi: luôn hiện đúng số đã nhập trước khi bấm gọi. Cuộc gọi đến: số của người gọi.
        val soThat = if (call.details.callDirection == Call.Details.DIRECTION_OUTGOING &&
            CuocGoiService.soDaGoi.isNotEmpty()
        ) CuocGoiService.soDaGoi else call.details.handle?.schemeSpecificPart
        val so = soThat ?: "Số ẩn"

        // Dòng tên phía trên số; chưa lưu danh bạ thì để trống
        val ten = soThat?.let { timTenDanhBa(it).joinToString(" / ") }.orEmpty()
        val dongTen = chuGoi(ten, 26f).apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        val nuoc = if (soThat != null && soThat.length >= 9 &&
            (soThat.startsWith("0") || soThat.startsWith("+84"))
        ) "Việt Nam" else ""
        when (kieu) {
            1 -> {
                veTrangThai(call, 16f)
                goc.addView(View(this), LinearLayout.LayoutParams(-1, dp(24)))
                goc.addView(dongTen, -1, -2)
                goc.addView(chuGoi(so, 38f).apply { setTypeface(null, Typeface.BOLD) }, -1, -2)
                goc.addView(chuGoi(nuoc, 15f).apply { setPadding(0, 0, 0, 0) }, -1, -2)
            }
            2 -> {
                goc.addView(dongTen, -1, -2)
                goc.addView(chuGoi(tachSo(so), 36f), -1, -2)
                goc.addView(chuGoi(nuoc, 15f).apply { setPadding(0, 0, 0, 0) }, -1, -2)
                veTrangThai(call, 15f)
            }
            else -> {
                goc.addView(dongTen, -1, -2)
                goc.addView(chuGoi(so, 40f), -1, -2)
                soSim(call)?.let { n ->
                    goc.addView(chuGoi("$n", 12f).apply {
                        setPadding(dp(6), 0, dp(6), 0)
                        background = GradientDrawable().apply {
                            setStroke(dp(1), Color.LTGRAY)
                            cornerRadius = dp(3).toFloat()
                        }
                    }, LinearLayout.LayoutParams(-2, -2))
                }
                veTrangThai(call, 20f)
            }
        }

        // Đẩy các nút xuống nửa dưới màn hình
        goc.addView(View(this), LinearLayout.LayoutParams(-1, 0, 1f))

        if (call.state == Call.STATE_RINGING) {
            goc.addView(hangNut(
                tron(R.drawable.ic_ket_thuc, "Từ chối", nen = DO) { call.reject(false, null) },
                tron(R.drawable.ic_goi, "Nghe", nen = XANH) { call.answer(VideoProfile.STATE_AUDIO_ONLY) }
            ))
            return
        }

        val tatMic = am?.isMuted == true
        val dangGiu = call.state == Call.STATE_HOLDING
        val giuDuoc = dangGiu ||
            (call.state == Call.STATE_ACTIVE && call.details.can(Call.Details.CAPABILITY_HOLD))

        if (kieu != 0) {
            val nutLoa = tron(R.drawable.ic_loa_to, if (kieu == 1) "Loa" else "Loa ngoài", bat = loa) {
                loaCho = !loa
                goc.removeCallbacks(boCho)
                goc.postDelayed(boCho, 2000)
                CuocGoiService.dichVu?.setAudioRoute(
                    if (loa) CallAudioState.ROUTE_WIRED_OR_EARPIECE else CallAudioState.ROUTE_SPEAKER
                )
                ve()
            }
            val nutMic = tron(
                if (tatMic) R.drawable.ic_tat_mic else R.drawable.ic_mic,
                if (kieu == 1) "Tắt âm" else "Tắt tiếng", bat = tatMic
            ) { CuocGoiService.dichVu?.setMuted(!tatMic) }
            val nutPhim = tron(R.drawable.ic_ban_so, "Bàn phím", bat = hienBanSo) {
                hienBanSo = !hienBanSo
                ve()
            }
            val nutKetThuc = tron(R.drawable.ic_ket_thuc, if (kieu == 1) "" else "Kết thúc", nen = DO) {
                call.disconnect()
            }
            if (kieu == 1) veMau2(call, am, nutLoa, nutMic, nutPhim, nutKetThuc)
            else veMau3(call, so, nutLoa, nutMic, nutPhim, nutKetThuc)
            return
        }

        if (hienBanSo) veBanSo(call) else {
            goc.addView(hangNut(
                tron(R.drawable.ic_ghi_am, "Bắt đầu ghi âm", mo = true) {
                    bao("Android không cho app bên ngoài ghi âm cuộc gọi")
                },
                tron(if (tatMic) R.drawable.ic_tat_mic else R.drawable.ic_mic, "Im lặng", bat = tatMic) {
                    CuocGoiService.dichVu?.setMuted(!tatMic)
                },
                tron(R.drawable.ic_giu, "Giữ", bat = dangGiu, mo = !giuDuoc) {
                    if (dangGiu) call.unhold() else if (giuDuoc) call.hold()
                }
            ))
            goc.addView(hangNut(
                tron(R.drawable.ic_chong_on, "Chống ồn", mo = true) {
                    bao("Chống ồn do máy tự điều khiển, app không bật tắt được")
                },
                tron(R.drawable.ic_them_goi, "Thêm cuộc gọi", mo = call.state != Call.STATE_ACTIVE) {
                    if (call.state == Call.STATE_ACTIVE) moBanPhim()
                },
                tron(R.drawable.ic_them, "Thêm") { menuThem(so) }
            ))
        }

        goc.addView(hangNut(
            tron(if (loa) R.drawable.ic_loa else R.drawable.ic_tai_nghe, "Loa ngoài", bat = loa) {
                loaCho = !loa
                goc.removeCallbacks(boCho)
                goc.postDelayed(boCho, 2000) // hệ thống không đổi được thì trả về trạng thái thật
                CuocGoiService.dichVu?.setAudioRoute(
                    if (loa) CallAudioState.ROUTE_WIRED_OR_EARPIECE else CallAudioState.ROUTE_SPEAKER
                )
                ve()
            },
            tron(R.drawable.ic_ket_thuc, "Kết thúc", nen = DO) { call.disconnect() },
            tron(R.drawable.ic_ban_so, "Bàn phím", bat = hienBanSo) {
                hienBanSo = !hienBanSo
                ve()
            }
        ))
    }

    /** Mẫu 2: các nút nằm trong một khung bo tròn mờ. */
    private fun veMau2(call: Call, am: CallAudioState?, loa: View, mic: View, phim: View, ketThuc: View) {
        val khung = cot().apply {
            setPadding(dp(8), dp(12), dp(8), dp(12))
            background = GradientDrawable().apply {
                setColor(Color.argb(105, 255, 255, 255))
                cornerRadius = dp(28).toFloat()
            }
        }
        val coBt = am != null && am.supportedRouteMask and CallAudioState.ROUTE_BLUETOOTH != 0
        val dangBt = am?.route == CallAudioState.ROUTE_BLUETOOTH
        if (hienBanSo) veBanSo(call, khung) else {
            khung.addView(hangNut(
                tron(R.drawable.ic_ghi_am, "Ghi", mo = true) {
                    bao("Android không cho app bên ngoài ghi âm cuộc gọi")
                },
                tron(R.drawable.ic_video, "Gọi video", mo = true) { bao("App chưa hỗ trợ gọi video") },
                tron(R.drawable.ic_bluetooth, "Bluetooth", bat = dangBt, mo = !coBt) {
                    if (coBt) CuocGoiService.dichVu?.setAudioRoute(
                        if (dangBt) CallAudioState.ROUTE_WIRED_OR_EARPIECE else CallAudioState.ROUTE_BLUETOOTH
                    ) else bao("Chưa kết nối tai nghe Bluetooth")
                }
            ))
        }
        khung.addView(hangNut(loa, mic, phim))
        khung.addView(hangNut(Space(this), ketThuc, Space(this)))
        goc.addView(khung, -1, -2)
    }

    /** Mẫu 3: lưới nút tròn mờ ba hàng. */
    private fun veMau3(call: Call, so: String, loa: View, mic: View, phim: View, ketThuc: View) {
        if (hienBanSo) veBanSo(call) else {
            goc.addView(hangNut(
                tron(R.drawable.ic_ghi_am, "Ghi", mo = true) {
                    bao("Android không cho app bên ngoài ghi âm cuộc gọi")
                },
                tron(R.drawable.ic_tro_ly, "Trợ lý cuộc gọi AI", mo = true) { bao("App chưa có trợ lý AI") },
                tron(R.drawable.ic_them_goi, "Thêm cuộc gọi", mo = call.state != Call.STATE_ACTIVE) {
                    if (call.state == Call.STATE_ACTIVE) moBanPhim()
                }
            ))
            goc.addView(hangNut(
                tron(R.drawable.ic_ghi_chu, "Ghi chú") { ghiChu(so) },
                mic,
                tron(R.drawable.ic_them, "Thêm") { menuThem(so) }
            ))
        }
        goc.addView(hangNut(phim, ketThuc, loa))
    }

    /** Ghi chú riêng cho từng số, lưu trong máy. */
    private fun ghiChu(so: String) {
        val kho = getSharedPreferences("ghi_chu", MODE_PRIVATE)
        val o = EditText(this).apply {
            setText(kho.getString(so, ""))
            hint = "Nội dung ghi chú"
        }
        AlertDialog.Builder(this)
            .setTitle("Ghi chú cho $so")
            .setView(o)
            .setPositiveButton("Lưu") { _, _ -> kho.edit().putString(so, o.text.toString()).apply() }
            .setNegativeButton("Huỷ", null)
            .show()
    }

    /** Màn hình nghỉ giữa hai cuộc, có nút dừng. */
    private fun veCho() {
        daVe = null
        mauChu = Color.WHITE
        goc.removeAllViews()
        goc.background = NenMo()
        goc.addView(View(this), LinearLayout.LayoutParams(-1, 0, 1f))
        val soCuoc = (when {
            GoiLai3.dangChay -> GoiLai3.lan
            GoiLai2.dangChay -> GoiLai2.lan
            else -> GoiLai.lan
        }) + 1
        val tongCuoc = when {
            GoiLai3.dangChay -> GoiLai3.TONG
            GoiLai2.dangChay -> GoiLai2.TONG
            else -> GoiLai.TONG
        }
        goc.addView(chuGoi("Không bắt máy. Đang gọi cuộc $soCuoc/$tongCuoc…", 20f), -1, -2)
        goc.addView(View(this), LinearLayout.LayoutParams(-1, 0, 1f))
        goc.addView(hangNut(tron(R.drawable.ic_ket_thuc, "Dừng gọi", nen = DO) {
            GoiLai.dung()
            GoiLai2.dung()
            GoiLai3.dung()
            finish()
        }))
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (GoiLai.dangCho || GoiLai2.dangCho || GoiLai3.dangCho) {
            GoiLai.dung()
            GoiLai2.dung()
            GoiLai3.dung()
        }
        super.onBackPressed()
    }

    private fun veTrangThai(call: Call, co: Float) {
        if (call.state == Call.STATE_ACTIVE && call.details.connectTimeMillis > 0) {
            goc.addView(Chronometer(this).apply {
                base = SystemClock.elapsedRealtime() -
                    (System.currentTimeMillis() - call.details.connectTimeMillis)
                textSize = co
                setTextColor(mauChu)
                setPadding(0, dp(10), 0, 0)
                start()
            }, LinearLayout.LayoutParams(-2, -2))
        } else {
            val dem = when {
                GoiLai3.dangChay -> "Cuộc ${GoiLai3.lan}/${GoiLai3.TONG} • "
                GoiLai2.dangChay -> "Cuộc ${GoiLai2.lan}/${GoiLai2.TONG} • "
                GoiLai.dangChay -> "Cuộc ${GoiLai.lan}/${GoiLai.TONG} • "
                else -> ""
            }
            goc.addView(chuGoi(dem + trangThai(call.state), co), -1, -2)
        }
    }

    /** Nền và màu chữ theo trang gọi đã chọn. */
    @Suppress("DEPRECATION")
    private fun apNen() {
        mauChu = if (kieu == 1) Color.rgb(15, 25, 50) else Color.WHITE
        fun loang(vararg mau: Int) = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, mau)
        goc.background = when (kieu) {
            1 -> loang(Color.rgb(190, 208, 230), Color.rgb(60, 160, 240), Color.rgb(20, 60, 215))
            2 -> loang(Color.rgb(128, 135, 162), Color.rgb(78, 80, 98), Color.rgb(122, 134, 165))
            else -> NenMo()
        }
        window.statusBarColor = when (kieu) {
            1 -> Color.rgb(190, 208, 230)
            2 -> Color.rgb(128, 135, 162)
            else -> Color.rgb(18, 18, 28)
        }
        window.navigationBarColor = when (kieu) {
            1 -> Color.rgb(20, 60, 215)
            2 -> Color.rgb(122, 134, 165)
            else -> Color.rgb(18, 18, 28)
        }
        window.decorView.systemUiVisibility = if (kieu == 1) View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR else 0
    }

    /** 0965257030 -> 0965 257 030 */
    private fun tachSo(so: String) =
        if (so.length == 10 && so.all { it.isDigit() }) "${so.take(4)} ${so.substring(4, 7)} ${so.substring(7)}" else so

    /** Bàn phím gửi âm phím trong cuộc gọi (bấm 1, 2... khi gọi tổng đài). */
    private fun veBanSo(call: Call, vao: LinearLayout = goc) {
        vao.addView(chuGoi(soDaBam, 26f), -1, -2)
        for (dong in listOf("123", "456", "789", "*0#")) {
            val h = hang()
            for (k in dong) {
                h.addView(chuGoi(k.toString(), 28f).apply {
                    setOnClickListener {
                        call.playDtmfTone(k)
                        postDelayed({ call.stopDtmfTone() }, 200)
                        soDaBam += k
                        ve()
                    }
                }, LinearLayout.LayoutParams(0, dp(58), 1f))
            }
            vao.addView(h)
        }
    }

    private fun chuGoi(noiDung: String, co: Float): TextView = chu(noiDung, co).apply {
        setTextColor(mauChu)
        gravity = Gravity.CENTER
    }

    /** Một nút tròn trong suốt kèm chữ bên dưới. bat = đang bật (nền trắng), mo = bị mờ. */
    private fun tron(
        hinh: Int, nhan: String, bat: Boolean = false, mo: Boolean = false,
        nen: Int? = null, bam: () -> Unit
    ): View = cot().apply {
        gravity = Gravity.CENTER_HORIZONTAL
        val vong = FrameLayout(context).apply {
            val hinhTron = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(nen ?: if (bat) Color.WHITE else Color.argb(if (kieu == 1) 0 else 28, 255, 255, 255))
                if (nen == null && kieu != 1) setStroke(dp(1), Color.argb(60, 255, 255, 255))
            }
            background = RippleDrawable(ColorStateList.valueOf(Color.argb(80, 255, 255, 255)), hinhTron, null)
            contentDescription = nhan
            addView(ImageView(context).apply {
                setImageResource(hinh)
                imageTintList = ColorStateList.valueOf(if (bat) Color.rgb(20, 20, 40) else if (nen != null) Color.WHITE else mauChu)
            }, FrameLayout.LayoutParams(dp(32), dp(32), Gravity.CENTER))
            setOnClickListener { bam() }
        }
        addView(vong, LinearLayout.LayoutParams(dp(72), dp(72)))
        addView(chuGoi(nhan, 13f).apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }, LinearLayout.LayoutParams(-1, -2))
        if (mo) alpha = 0.35f
    }

    private fun hangNut(vararg nut: View) = hang().apply {
        setPadding(0, dp(6), 0, dp(6))
        for (n in nut) addView(n, LinearLayout.LayoutParams(0, -2, 1f))
    }

    /** SIM đang dùng cho cuộc gọi: 1, 2 hoặc null nếu không biết. */
    private fun soSim(call: Call): Int? {
        if (checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) return null
        val tm = getSystemService(TelecomManager::class.java)
        val ds = tm.callCapablePhoneAccounts.filter {
            tm.getPhoneAccount(it)?.hasCapabilities(PhoneAccount.CAPABILITY_SIM_SUBSCRIPTION) == true
        }
        val i = ds.indexOf(call.details.accountHandle)
        return if (i >= 0) i + 1 else null
    }

    private fun moBanPhim() {
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun menuThem(so: String) {
        AlertDialog.Builder(this)
            .setItems(arrayOf("Nhắn tin cho số này", "Mở bàn phím và danh bạ")) { _, i ->
                if (i == 0) nhanTin(so) else moBanPhim()
            }
            .show()
    }

    private fun bao(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun trangThai(s: Int) = when (s) {
        Call.STATE_RINGING -> "Cuộc gọi đến"
        Call.STATE_DIALING, Call.STATE_CONNECTING -> "Đang gọi ..."
        Call.STATE_ACTIVE -> "Đang nói chuyện"
        Call.STATE_HOLDING -> "Đang giữ máy"
        Call.STATE_DISCONNECTING, Call.STATE_DISCONNECTED -> "Đã kết thúc"
        else -> ""
    }
}
