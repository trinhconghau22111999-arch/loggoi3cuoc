package com.example.goidien

import android.content.Context
import android.content.Intent
import android.provider.CallLog
import android.text.format.DateUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView

/** Mỗi dòng: tên và số; bên dưới là thời gian và icon tin nhắn; nút (i) ở ngoài cùng bên phải. */
class LichSuAdapter(private val ctx: Context, private val ds: List<CuocGoi>) : BaseAdapter() {

    private val tenTheoSo = HashMap<String, String>() // tra danh bạ một lần cho mỗi số

    /** Gọi khi tải lại nhật ký, vì danh bạ có thể vừa được sửa. */
    fun quenTen() = tenTheoSo.clear()

    override fun getCount() = ds.size
    override fun getItem(i: Int) = ds[i]
    override fun getItemId(i: Int) = ds[i].id

    override fun getView(i: Int, cu: View?, cha: ViewGroup): View {
        val c = ds[i]
        val loai = when (c.loai) {
            CallLog.Calls.OUTGOING_TYPE -> "Gọi đi"
            CallLog.Calls.INCOMING_TYPE -> "Gọi đến"
            CallLog.Calls.MISSED_TYPE -> "Gọi nhỡ"
            else -> "Khác"
        }

        val dong2 = ctx.hang().apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(TextView(ctx).apply {
                text = "$loai • ${thoiGian(c.luc)} • ${DateUtils.formatElapsedTime(c.giay)}"
                textSize = 14f
                setTextColor(CHU) // trắng trên nền đen, đậm trên nền trắng
            }, LinearLayout.LayoutParams(0, -2, 1f)) // chiếm hết phần trống để nút tin nhắn thẳng cột
            if (c.so.isNotEmpty()) {
                addView(
                    icon(R.drawable.ic_tin_nhan, "Nhắn tin") { ctx.nhanTin(c.so, ctx.tinNhanSan) },
                    LinearLayout.LayoutParams(ctx.dp(48), -2).apply { marginEnd = ctx.dp(32) }
                )
            }
        }

        val cot = ctx.cot().apply {
            val ten = tenTheoSo.getOrPut(c.so) { ctx.timTenDanhBa(c.so).joinToString(" / ") }
            val mau = if (c.loai == CallLog.Calls.MISSED_TYPE) DO else NEON
            fun dong(noiDung: String, co: Float) = TextView(ctx).apply {
                text = noiDung
                textSize = co
                setTextColor(mau)
            }
            // Có tên: tên to ở trên, số nhỏ ở dưới. Chưa lưu: số to bằng cỡ tên
            if (ten.isNotEmpty()) {
                addView(dong(ten, 23f))
                addView(dong(c.so, 17f))
            } else {
                addView(dong(c.so.ifEmpty { "Số ẩn" }, 23f))
            }
            addView(dong2, LinearLayout.LayoutParams(-1, -2))
        }

        return ctx.hang().apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(ctx.dp(4), ctx.dp(6), 0, ctx.dp(6))
            addView(cot, LinearLayout.LayoutParams(0, -2, 1f))
            if (c.so.isNotEmpty()) {
                addView(icon(R.drawable.ic_thong_tin, "Chi tiết") {
                    ctx.startActivity(Intent(ctx, ChiTietActivity::class.java).putExtra("so", c.so))
                })
            }
        }
    }

    private fun icon(hinh: Int, moTa: String, bam: () -> Unit) = ImageButton(ctx).apply {
        setImageResource(hinh)
        setColorFilter(NEON)
        contentDescription = moTa
        background = null
        isFocusable = false // để bấm vào dòng vẫn điền số
        setPadding(ctx.dp(12), ctx.dp(8), ctx.dp(12), ctx.dp(8))
        setOnClickListener { bam() }
    }
}
