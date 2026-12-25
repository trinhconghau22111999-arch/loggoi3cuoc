package com.example.goidien

import android.app.Activity
import android.os.Bundle
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.VideoProfile
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout

class GoiActivity : Activity() {

    private lateinit var goc: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        goc = cot().apply {
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(48), dp(16), dp(48))
        }
        setContentView(goc)
    }

    override fun onResume() {
        super.onResume()
        CuocGoiService.capNhat = { ve() }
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
        goc.removeAllViews()
        goc.addView(chu(call.details.handle?.schemeSpecificPart ?: "Số ẩn", 34f).apply { kieuTieuDe() })
        goc.addView(chu(trangThai(call.state), 18f))

        val h = hang()
        if (call.state == Call.STATE_RINGING) {
            h.addView(nut("Từ chối", DO) { call.reject(false, null) }, deu(72))
            h.addView(nut("Nghe", XANH) { call.answer(VideoProfile.STATE_AUDIO_ONLY) }, deu(72))
        } else {
            val am = CuocGoiService.dichVu?.callAudioState
            val tatMic = am?.isMuted == true
            val loa = am?.route == CallAudioState.ROUTE_SPEAKER
            val tuyChon = hang()
            tuyChon.addView(congTac("Tắt mic", tatMic) { CuocGoiService.dichVu?.setMuted(!tatMic) }, deu(64))
            tuyChon.addView(congTac("Loa ngoài", loa) {
                CuocGoiService.dichVu?.setAudioRoute(
                    if (loa) CallAudioState.ROUTE_WIRED_OR_EARPIECE else CallAudioState.ROUTE_SPEAKER
                )
            }, deu(64))
            goc.addView(tuyChon)
            h.addView(nut("Kết thúc", DO) { call.disconnect() }, deu(72))
        }
        goc.addView(h)
    }

    private fun congTac(nhan: String, bat: Boolean, bam: () -> Unit): Button =
        nut(if (bat) "$nhan ✓" else nhan) { bam() }

    private fun trangThai(s: Int) = when (s) {
        Call.STATE_RINGING -> "Đang đổ chuông"
        Call.STATE_DIALING, Call.STATE_CONNECTING -> "Đang gọi…"
        Call.STATE_ACTIVE -> "Đang nói chuyện"
        Call.STATE_HOLDING -> "Đang giữ máy"
        Call.STATE_DISCONNECTING, Call.STATE_DISCONNECTED -> "Đã kết thúc"
        else -> ""
    }
}
