package com.example.goidien

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService

class CuocGoiService : InCallService() {

    companion object {
        var dichVu: CuocGoiService? = null
        var cuocGoi: Call? = null
        var capNhat: (() -> Unit)? = null
    }

    private val theoDoi = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            if (state != Call.STATE_RINGING) baoHieu()
            capNhat?.invoke()
        }
    }

    override fun onCallAdded(call: Call) {
        dichVu = this
        cuocGoi = call
        call.registerCallback(theoDoi)
        baoHieu()
        startActivity(manHinh().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        capNhat?.invoke()
    }

    override fun onCallRemoved(call: Call) {
        call.unregisterCallback(theoDoi)
        cuocGoi = calls.lastOrNull()
        if (cuocGoi == null) getSystemService(NotificationManager::class.java).cancel(1)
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
            .setContentText(call.details.handle?.schemeSpecificPart ?: "Số ẩn")
            .setCategory(Notification.CATEGORY_CALL)
            .setOngoing(true)
            .setContentIntent(mo)
        if (dangDo) tb.setFullScreenIntent(mo, true)
        nm.notify(1, tb.build())
    }
}
