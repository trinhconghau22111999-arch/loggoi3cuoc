package com.example.goidien

import android.Manifest
import android.app.Activity
import android.app.role.RoleManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.telecom.TelecomManager
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ListView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences("lichsu", Context.MODE_PRIVATE) }
    private val lichSu = mutableListOf<String>()
    private lateinit var adapter: ArrayAdapter<String>
    private lateinit var edtSo: EditText
    private lateinit var btnDan: Button
    private lateinit var btnGoi: Button
    private lateinit var btnThietLap: Button

    private val quyenCanCo = arrayOf(
        Manifest.permission.CALL_PHONE,
        Manifest.permission.ANSWER_PHONE_CALLS,
        Manifest.permission.READ_PHONE_STATE,
        Manifest.permission.READ_CALL_LOG,
        Manifest.permission.WRITE_CALL_LOG
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        edtSo = findViewById(R.id.edtSo)
        btnDan = findViewById(R.id.btnDan)
        btnGoi = findViewById(R.id.btnGoi)
        btnThietLap = findViewById(R.id.btnThietLap)

        lichSu.addAll(prefs.getString("ds", "")!!.split("\n").filter { it.isNotBlank() })
        adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, lichSu)
        findViewById<ListView>(R.id.lstLichSu).adapter = adapter

        btnThietLap.setOnClickListener { thietLap() }

        btnDan.setOnClickListener {
            if (!sanSang()) return@setOnClickListener
            val cb = getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            val raw = cb.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString() ?: ""
            val so = trichSo(raw)
            if (so.isEmpty()) {
                Toast.makeText(this, "Không tìm thấy số trong nội dung đã copy", Toast.LENGTH_SHORT).show()
            } else {
                edtSo.setText(so)
            }
        }

        btnGoi.setOnClickListener {
            if (!sanSang()) return@setOnClickListener
            val so = edtSo.text.toString().trim()
            if (so.isEmpty()) return@setOnClickListener

            val tm = getSystemService(Context.TELECOM_SERVICE) as TelecomManager
            try {
                tm.placeCall(Uri.fromParts("tel", so, null), Bundle())
            } catch (e: SecurityException) {
                Toast.makeText(this, "Thiếu quyền gọi", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // Kết thúc đúng một lần sau 300 ms rồi ghi lịch sử
            handler.postDelayed({ ketThucCuocGoi(so) }, 300L)
        }

        // Lần đầu mở app mà chưa đủ điều kiện thì yêu cầu thiết lập ngay
        if (!sanSang()) thietLap()
    }

    override fun onResume() {
        super.onResume()
        capNhatTrangThai()
    }

    private fun laMacDinh(): Boolean =
        getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_DIALER)

    private fun coQuyen(): Boolean = quyenCanCo.all {
        checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED
    }

    // Chỉ dùng được khi đã là ứng dụng gọi điện mặc định và đủ quyền
    private fun sanSang(): Boolean = laMacDinh() && coQuyen()

    private fun capNhatTrangThai() {
        val san = sanSang()
        btnDan.isEnabled = san
        btnGoi.isEnabled = san
        btnThietLap.visibility = if (san) View.GONE else View.VISIBLE
    }

    // Bước 1: đặt làm ứng dụng mặc định. Bước 2: cấp đủ quyền.
    private fun thietLap() {
        if (!laMacDinh()) {
            val rm = getSystemService(RoleManager::class.java)
            startActivity(rm.createRequestRoleIntent(RoleManager.ROLE_DIALER))
            return
        }
        if (!coQuyen()) {
            requestPermissions(quyenCanCo, 1)
        }
    }

    private fun ketThucCuocGoi(so: String) {
        val tm = getSystemService(Context.TELECOM_SERVICE) as TelecomManager
        try {
            tm.endCall()
        } catch (e: SecurityException) {
            // Không có quyền thì không kết thúc được, vẫn ghi lịch sử
        }
        ghiLichSu(so)
    }

    // Ghi 4 dòng cho mỗi cuộc gọi bị kết thúc sớm, đánh số 1/4 đến 4/4.
    // Dòng mới nhất nằm trên cùng.
    private fun ghiLichSu(so: String) {
        val gio = SimpleDateFormat("HH:mm:ss dd/MM", Locale.getDefault()).format(Date())
        for (i in 4 downTo 1) {
            lichSu.add(0, "$gio  $so  — thất bại, kết thúc sau 0,3 s  ($i/4)")
        }
        prefs.edit().putString("ds", lichSu.joinToString("\n")).apply()
        adapter.notifyDataSetChanged()
    }

    // Lấy số điện thoại đầu tiên trong chuỗi, bỏ "(0)", khoảng trắng và dấu gạch
    private fun trichSo(raw: String): String {
        val sach = raw.replace(Regex("\\(\\s*0\\s*\\)"), "")
        val m = Regex("\\+?[0-9][0-9 .\\-]{6,}[0-9]").find(sach) ?: return ""
        var out = m.value.filter { it.isDigit() || it == '+' }
        if (out.startsWith("+84")) out = "0" + out.substring(3)
        return out
    }
}
