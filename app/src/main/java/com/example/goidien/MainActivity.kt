package com.example.goidien

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var edtSo: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        edtSo = findViewById(R.id.edtSo)

        // Nhận số từ link tel: của app khác
        intent?.data?.takeIf { it.scheme == "tel" }?.let { edtSo.setText(it.schemeSpecificPart) }

        findViewById<Button>(R.id.btnDan).setOnClickListener {
            val cb = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val raw = cb.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString() ?: ""
            val so = trichSo(raw)
            if (so.isEmpty()) {
                Toast.makeText(this, "Không tìm thấy số trong nội dung đã copy", Toast.LENGTH_SHORT).show()
            } else {
                edtSo.setText(so)
            }
        }

        // Mở trình gọi điện của máy với số đã điền sẵn
        findViewById<Button>(R.id.btnGoi).setOnClickListener {
            val so = edtSo.text.toString().trim()
            if (so.isEmpty()) return@setOnClickListener
            try {
                startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", so, null)))
            } catch (e: ActivityNotFoundException) {
                Toast.makeText(this, "Máy không có ứng dụng gọi điện", Toast.LENGTH_SHORT).show()
            }
        }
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
