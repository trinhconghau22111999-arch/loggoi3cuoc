package com.example.goidien

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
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
import android.widget.TextView
import android.widget.Toast

class GoiActivity : Activity() {

    private lateinit var goc: LinearLayout
    private var hienBanSo = false
    private var soDaBam = ""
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
        val call = CuocGoiService.cuocGoi
        if (call == null) {
            finish()
            return
        }
        val am = CuocGoiService.dichVu?.callAudioState
        val loaThat = am?.route == CallAudioState.ROUTE_SPEAKER
        if (loaCho == loaThat) loaCho = null
        val loa = loaCho ?: loaThat
        // Không có gì đổi thì giữ nguyên nút, dựng lại giữa lúc đang chạm sẽ mất cú bấm
        val nay = listOf(
            call, call.state, call.details.connectTimeMillis, call.details.callCapabilities,
            call.details.handle, call.details.accountHandle, am?.isMuted, loa, hienBanSo, soDaBam
        )
        if (nay == daVe) return
        daVe = nay
        goc.removeAllViews()
        val so = call.details.handle?.schemeSpecificPart ?: "Số ẩn"

        // Dòng tên phía trên số; chưa lưu danh bạ thì để trống
        val ten = call.details.handle?.schemeSpecificPart?.let { timTenDanhBa(it).joinToString(" / ") }.orEmpty()
        goc.addView(chuTrang(ten, 26f).apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }, -1, -2)
        goc.addView(chuTrang(so, 40f), -1, -2)
        soSim(call)?.let { n ->
            goc.addView(chuTrang("$n", 12f).apply {
                setPadding(dp(6), 0, dp(6), 0)
                background = GradientDrawable().apply {
                    setStroke(dp(1), Color.LTGRAY)
                    cornerRadius = dp(3).toFloat()
                }
            }, LinearLayout.LayoutParams(-2, -2))
        }
        if (call.state == Call.STATE_ACTIVE && call.details.connectTimeMillis > 0) {
            goc.addView(Chronometer(this).apply {
                base = SystemClock.elapsedRealtime() -
                    (System.currentTimeMillis() - call.details.connectTimeMillis)
                textSize = 20f
                setTextColor(Color.WHITE)
                setPadding(0, dp(10), 0, 0)
                start()
            }, LinearLayout.LayoutParams(-2, -2))
        } else {
            goc.addView(chuTrang(trangThai(call.state), 20f), -1, -2)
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

    /** Bàn phím gửi âm phím trong cuộc gọi (bấm 1, 2... khi gọi tổng đài). */
    private fun veBanSo(call: Call) {
        goc.addView(chuTrang(soDaBam, 26f), -1, -2)
        for (dong in listOf("123", "456", "789", "*0#")) {
            val h = hang()
            for (k in dong) {
                h.addView(chuTrang(k.toString(), 28f).apply {
                    setOnClickListener {
                        call.playDtmfTone(k)
                        postDelayed({ call.stopDtmfTone() }, 200)
                        soDaBam += k
                        ve()
                    }
                }, LinearLayout.LayoutParams(0, dp(58), 1f))
            }
            goc.addView(h)
        }
    }

    private fun chuTrang(noiDung: String, co: Float): TextView = chu(noiDung, co).apply {
        setTextColor(Color.WHITE)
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
                setColor(nen ?: if (bat) Color.WHITE else Color.argb(28, 255, 255, 255))
                if (nen == null) setStroke(dp(1), Color.argb(60, 255, 255, 255))
            }
            background = RippleDrawable(ColorStateList.valueOf(Color.argb(80, 255, 255, 255)), hinhTron, null)
            contentDescription = nhan
            addView(ImageView(context).apply {
                setImageResource(hinh)
                imageTintList = ColorStateList.valueOf(if (bat) Color.rgb(20, 20, 40) else Color.WHITE)
            }, FrameLayout.LayoutParams(dp(32), dp(32), Gravity.CENTER))
            setOnClickListener { bam() }
        }
        addView(vong, LinearLayout.LayoutParams(dp(72), dp(72)))
        addView(chuTrang(nhan, 13f).apply {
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
