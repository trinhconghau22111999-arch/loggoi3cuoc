package com.example.goidien

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.SystemClock
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService

class CuocGoiService : InCallService() {

    companion object {
        var dichVu: CuocGoiService? = null
        var cuocGoi: Call? = null
        var capNhat: (() -> Unit)? = null
        var trangGoiDangMo = false
        var luotCuoc = 0L // tăng mỗi khi có cuộc gọi mới, để biết có cuộc mới chen vào không
        var thoiDiemCuoc = 0L // lúc cuộc gọi gần nhất được thêm vào
        var soDaGoi = "" // số thật sự được quay (để khớp lại với cuộc gọi và nhật ký)
            private set
        var soHienThi = "" // số hiện trên màn hình: luôn là số đã gõ, bất kể Số luôn gọi có bật hay không
            private set
        private var choGan = false // soDaGoi/soHienThi chưa được gắn vào cuộc nào
        private var lucBam = 0L
        private val soCuaCuoc = HashMap<Call, String>() // số để hiển thị, theo từng cuộc

        /** Gọi ngay trước placeCall. soGoi: số thật sự được quay. hienThi: số hiện lên màn hình (mặc định giống soGoi). */
        fun nhoSo(soGoi: String, hienThi: String = soGoi) {
            soDaGoi = soGoi
            soHienThi = hienThi
            choGan = true
            lucBam = SystemClock.elapsedRealtime()
        }

        /** Số để hiển thị: số app đã gọi; cuộc đến hoặc gọi từ app khác thì lấy số hệ thống. */
        fun soHien(call: Call): String? = soCuaCuoc[call] ?: call.details.handle?.schemeSpecificPart
    }

    private val thanhNoi by lazy { ThanhNoi(this) }

    /** Chỉ hiện thanh nổi khi đang có cuộc gọi mà không đứng ở trang gọi. */
    fun veThanh() {
        val call = cuocGoi
        if (call == null || trangGoiDangMo || call.state == Call.STATE_RINGING ||
            call.state == Call.STATE_DISCONNECTING || call.state == Call.STATE_DISCONNECTED
        ) thanhNoi.an() else thanhNoi.hien(call)
    }

    private val theoDoi = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            GoiLai.doiTrangThai(call, state)
            GoiLai2.doiTrangThai(call, state)
            GoiLai3.doiTrangThai(call, state)
            if (state != Call.STATE_RINGING) baoHieu()
            veThanh()
            capNhat?.invoke()
        }
    }

    override fun onCallAdded(call: Call) {
        dichVu = this
        luotCuoc++
        thoiDiemCuoc = System.currentTimeMillis()
        cuocGoi = call
        if (call.details.callDirection == Call.Details.DIRECTION_OUTGOING) {
            // Mỗi lần bấm gọi chỉ gắn cho một cuộc, quá 30 giây thì bỏ
            if (choGan && SystemClock.elapsedRealtime() - lucBam < 30_000L) soCuaCuoc[call] = soHienThi
            choGan = false
            val soThat = soDaGoi
            if (soThat.isNotEmpty() && cungSo(call.details.handle?.schemeSpecificPart.orEmpty(), soThat)) {
                luuSoNhap(thoiDiemCuoc, soThat, soHienThi)
            }
        }
        call.registerCallback(theoDoi)
        GoiLai.themCuoc(call)
        GoiLai2.themCuoc(call)
        GoiLai3.themCuoc(call)
        baoHieu()
        startActivity(manHinh().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        capNhat?.invoke()
    }

    override fun onCallRemoved(call: Call) {
        call.unregisterCallback(theoDoi)
        soCuaCuoc.remove(call)
        GoiLai.boCuoc(call)
        GoiLai2.boCuoc(call)
        GoiLai3.boCuoc(call)
        // Hết một chuỗi « 3 cuộc 3 »: tự đặt 14s sau khi máy ghi nhật ký (không dựa vào danh sách calls, vì có thể còn sót)
        if (!GoiLai3.dangChay && applicationContext.goiBaCuoc3) {
            val app = applicationContext
            val mocLuot = luotCuoc
            val tu = thoiDiemCuoc
            Thread {
                // Chỉ đặt nếu không có cuộc gọi mới nào bắt đầu
                if (luotCuoc == mocLuot && !GoiLai3.dangChay) ThoiGianGoi.tuDongDat(app, tu)
            }.start()
        }
        // không giữ lại cuộc vừa kết thúc hoặc cuộc đang ngắt, để màn gọi biết là đã hết
        cuocGoi = calls.lastOrNull { it != call && it.state != Call.STATE_DISCONNECTED && it.state != Call.STATE_DISCONNECTING }
        if (cuocGoi == null) getSystemService(NotificationManager::class.java).cancel(1)
        veThanh()
        capNhat?.invoke()
    }

    override fun onCallAudioStateChanged(audioState: CallAudioState) {
        capNhat?.invoke()
    }

    private fun manHinh() = Intent(this, GoiActivity::class.java)

    /** Thông báo để mở lại màn hình cuộc gọi, kể cả khi máy đang khoá. */
    @Suppress("DEPRECATION")
    private fun baoHieu() {
        val call = cuocGoi ?: return
        val dangDo = call.state == Call.STATE_RINGING
        val kenh = if (dangDo) "den" else "dang_goi"
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(
                kenh, if (dangDo) "Cuộc gọi đến" else "Đang gọi",
                if (dangDo) NotificationManager.IMPORTANCE_HIGH else NotificationManager.IMPORTANCE_LOW
            ).apply { setSound(null, null) }
        )
        val mo = PendingIntent.getActivity(this, 0, manHinh(), PendingIntent.FLAG_IMMUTABLE)
        val tb = Notification.Builder(this, kenh)
            .setSmallIcon(android.R.drawable.sym_action_call)
            .setContentTitle(if (dangDo) "Cuộc gọi đến" else "Đang trong cuộc gọi")
            .setContentText(soHien(call) ?: "Số ẩn")
            .setCategory(Notification.CATEGORY_CALL)
            .setOngoing(true)
            .setContentIntent(mo)
        if (dangDo) tb.setFullScreenIntent(mo, true)
        else tb.addAction(
            Notification.Action.Builder(
                null, "Kết thúc",
                PendingIntent.getBroadcast(
                    this, 0, Intent(this, KetThucReceiver::class.java), PendingIntent.FLAG_IMMUTABLE
                )
            ).build()
        )
        nm.notify(1, tb.build())
    }
}
