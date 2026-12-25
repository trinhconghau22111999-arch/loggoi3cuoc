package com.example.goidien

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.telecom.Call
import android.telecom.DisconnectCause
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.widget.Toast

var Context.goiBaCuoc3: Boolean
    get() = getSharedPreferences("xuong_app", Context.MODE_PRIVATE).getBoolean("goi_3_cuoc_3", false)
    set(v) = getSharedPreferences("xuong_app", Context.MODE_PRIVATE).edit().putBoolean("goi_3_cuoc_3", v).apply()

/** Thời gian đổ chuông trước khi tự ngắt trong "Log ảo 14s": 100ms (mặc định) hoặc 400ms. */
var Context.doChuongMs: Long
    get() = getSharedPreferences("xuong_app", Context.MODE_PRIVATE).getLong("do_chuong_ms", 100L)
    set(v) = getSharedPreferences("xuong_app", Context.MODE_PRIVATE).edit().putLong("do_chuong_ms", v).apply()

/**
 * [Bản 3] Gọi tối đa 2 cuộc thật, mỗi cuộc để đổ chuông một khoảng ngắn kể từ lúc bấm gọi (xem [Context.doChuongMs]),
 * cuộc trước kết thúc thì gọi lại ngay (sau 50 ms).
 * Dừng ngay khi bên kia bắt máy, người dùng tự cúp, gặp lỗi mạng hoặc có cuộc gọi khác.
 */
@SuppressLint("StaticFieldLeak", "MissingPermission") // chỉ giữ applicationContext
object GoiLai3 {
    const val TONG = 2
    private const val NGHI = 50L

    var lan = 0
        private set
    var dangCho = false // đang nghỉ giữa hai cuộc
        private set
    val dangChay get() = lan > 0

    private var so = ""
    private var hienThi = ""
    private var sim: PhoneAccountHandle? = null
    private var app: Context? = null
    private var cuoc: Call? = null
    private var appTuCat = false
    private var lucGoi = 0L // thời điểm bấm gọi, đếm 5 giây từ đây
    private val may = Handler(Looper.getMainLooper())

    private val hetChuong = Runnable {
        cuoc?.let {
            appTuCat = true
            it.disconnect()
        }
    }
    private val goiTiep = Runnable {
        dangCho = false
        goi()
    }

    fun batDau(ctx: Context, soGoi: String, simGoi: PhoneAccountHandle?, hienThiGoi: String = soGoi) {
        dung()
        app = ctx.applicationContext
        so = soGoi
        hienThi = hienThiGoi
        sim = simGoi
        goi()
    }

    fun dung() {
        may.removeCallbacks(hetChuong)
        may.removeCallbacks(goiTiep)
        lan = 0
        dangCho = false
        cuoc = null
    }

    private fun goi() {
        val ctx = app ?: return
        lan++
        appTuCat = false
        lucGoi = SystemClock.elapsedRealtime()
        val tuyChon = Bundle()
        sim?.let { tuyChon.putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, it) }
        CuocGoiService.nhoSo(so, hienThi)
        try {
            ctx.getSystemService(TelecomManager::class.java).placeCall(Uri.fromParts("tel", so, null), tuyChon)
        } catch (e: SecurityException) {
            dung()
        }
    }

    fun themCuoc(call: Call) {
        if (!dangChay) return
        val cuaMinh = cuoc == null && !dangCho && call.state != Call.STATE_RINGING &&
            cungSo(call.details.handle?.schemeSpecificPart.orEmpty(), so)
        if (!cuaMinh) return dung()
        cuoc = call
        val doChuong = app?.doChuongMs ?: 100L
        val conLai = (doChuong - (SystemClock.elapsedRealtime() - lucGoi)).coerceAtLeast(0L)
        may.postDelayed(hetChuong, conLai)
    }

    fun doiTrangThai(call: Call, state: Int) {
        if (call == cuoc && state == Call.STATE_ACTIVE) dung() // đã bắt máy
    }

    fun boCuoc(call: Call) {
        if (call != cuoc) return
        may.removeCallbacks(hetChuong)
        cuoc = null
        val lyDo = call.details.disconnectCause.code
        val tuCup = lyDo == DisconnectCause.LOCAL && !appTuCat
        if (tuCup || lyDo == DisconnectCause.ERROR) return dung()
        if (lan >= TONG) {
            app?.let { Toast.makeText(it, "Đã gọi đủ $TONG cuộc, không ai bắt máy", Toast.LENGTH_LONG).show() }
            return dung()
        }
        dangCho = true
        may.postDelayed(goiTiep, NGHI)
    }
}
