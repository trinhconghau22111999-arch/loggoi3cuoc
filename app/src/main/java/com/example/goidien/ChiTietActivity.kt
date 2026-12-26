package com.example.goidien

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.provider.BlockedNumberContract.BlockedNumbers
import android.provider.CallLog
import android.provider.ContactsContract
import android.text.format.DateUtils
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/** Chi tiết một số: tạo liên hệ, chặn số, nhật ký cuộc gọi của số đó. */
class ChiTietActivity : Activity() {

    private lateinit var so: String
    private lateinit var goc: LinearLayout

    private val xam = Color.rgb(140, 140, 140)

    override fun onCreate(savedInstanceState: Bundle?) {
        apGiaoDien()
        super.onCreate(savedInstanceState)
        so = intent.getStringExtra("so") ?: return finish()
        goc = cot().apply { setPadding(dp(16), dp(16), dp(16), dp(16)) }
        setContentView(ScrollView(this).apply {
            setBackgroundColor(NEN)
            isFillViewport = true
            addView(goc)
        })
    }

    override fun onResume() {
        super.onResume()
        ve()
    }

    private fun ve() {
        goc.removeAllViews()
        // Số đã lưu trong danh bạ: hiện tên ở trên số, và không hiện nút tạo liên hệ mới nữa
        val ten = timTenDanhBa(so).joinToString(" / ")
        if (ten.isNotEmpty()) goc.addView(dong(ten, 22f, CHU))
        goc.addView(dong(so, 26f, NEON).apply { setOnLongClickListener { chepSo(so); true } })

        if (ten.isEmpty()) the().addView(dong("Tạo liên hệ mới", 18f, CHU).apply {
            setOnClickListener { taoLienHe() }
        })

        val daChan = daChan()
        the().addView(dong(if (daChan) "Bỏ chặn số" else "Chặn số", 18f, DO).apply {
            setOnClickListener { doiChan(daChan) }
        })

        val coQuyen = checkSelfPermission(Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED
        val ds = if (coQuyen) docNhatKy().filter { cungSo(it.so, so) } else emptyList()

        goc.addView(hang().apply {
            addView(dong("Nhật ký cuộc gọi", 16f, xam), LinearLayout.LayoutParams(0, -2, 1f))
            if (ds.isNotEmpty()) {
                addView(dong("Xóa", 16f, NEON).apply {
                    setOnClickListener { hoiXoa(ds) }
                })
            }
        })

        val khung = the()
        if (ds.isEmpty()) khung.addView(dong("Không có cuộc gọi nào", 16f, xam))
        for (c in ds) {
            khung.addView(hang().apply {
                gravity = Gravity.CENTER_VERTICAL
                addView(cot().apply {
                    addView(dong(thoiGian(c.luc), 18f, CHU).apply { setPadding(dp(8), dp(8), dp(8), 0) })
                    val muiTen = if (c.loai == CallLog.Calls.OUTGOING_TYPE) "↗" else "↙"
                    addView(dong("📞$muiTen ${c.so}", 14f, xam).apply { setPadding(dp(8), 0, dp(8), dp(8)) })
                }, LinearLayout.LayoutParams(0, -2, 1f))
                addView(dong(trangThai(c), 14f, xam).apply { gravity = Gravity.END })
            })
        }
    }

    private fun trangThai(c: CuocGoi): String {
        val thoiLuong = DateUtils.formatElapsedTime(c.giay)
        return when (c.loai) {
            CallLog.Calls.OUTGOING_TYPE ->
                "Cuộc gọi đi\n" + if (c.giay == 0L) "Chưa được kết nối" else thoiLuong
            CallLog.Calls.INCOMING_TYPE -> "Cuộc gọi đến\n$thoiLuong"
            CallLog.Calls.MISSED_TYPE -> "Cuộc gọi nhỡ"
            CallLog.Calls.REJECTED_TYPE -> "Đã từ chối"
            CallLog.Calls.BLOCKED_TYPE -> "Đã chặn"
            else -> "Khác"
        }
    }

    private fun dong(noiDung: String, co: Float, mau: Int): TextView = chu(noiDung, co).apply {
        textAlignment = TextView.TEXT_ALIGNMENT_GRAVITY
        setTextColor(mau)
        setPadding(dp(8), dp(12), dp(8), dp(12))
    }

    /** Khung trắng bo góc, thêm vào cuối trang. */
    private fun the(): LinearLayout {
        val t = cot().apply {
            background = khungNeon(mo(NEON, 120), NEN_PHIM, 20)
            setPadding(dp(12), dp(6), dp(12), dp(6))
        }
        goc.addView(t, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) })
        return t
    }

    private fun taoLienHe() {
        val i = Intent(Intent.ACTION_INSERT, ContactsContract.Contacts.CONTENT_URI)
            .putExtra(ContactsContract.Intents.Insert.PHONE, so)
        try {
            startActivity(i)
        } catch (e: android.content.ActivityNotFoundException) {
            bao("Máy không có app danh bạ")
        }
    }

    // Chỉ app gọi điện mặc định mới đọc và sửa được danh sách chặn
    private fun daChan(): Boolean = try {
        android.provider.BlockedNumberContract.isBlocked(this, so)
    } catch (e: SecurityException) {
        false
    }

    private fun doiChan(daChan: Boolean) {
        try {
            if (daChan) {
                android.provider.BlockedNumberContract.unblock(this, so)
            } else {
                contentResolver.insert(
                    BlockedNumbers.CONTENT_URI,
                    ContentValues().apply { put(BlockedNumbers.COLUMN_ORIGINAL_NUMBER, so) }
                )
            }
            ve()
        } catch (e: SecurityException) {
            bao("Hãy đặt app này làm app gọi điện mặc định để chặn số")
        }
    }

    private fun hoiXoa(ds: List<CuocGoi>) {
        AlertDialog.Builder(this)
            .setMessage("Xóa nhật ký cuộc gọi của số $so?")
            .setNegativeButton("Huỷ", null)
            .setPositiveButton("Xóa") { _, _ -> xoa(ds) }
            .show()
    }

    private fun xoa(ds: List<CuocGoi>) {
        if (checkSelfPermission(Manifest.permission.WRITE_CALL_LOG) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.WRITE_CALL_LOG), 1)
            return
        }
        for (c in ds) {
            contentResolver.delete(CallLog.Calls.CONTENT_URI, "${CallLog.Calls._ID}=?", arrayOf(c.id.toString()))
        }
        ve()
    }

    private fun bao(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
}
