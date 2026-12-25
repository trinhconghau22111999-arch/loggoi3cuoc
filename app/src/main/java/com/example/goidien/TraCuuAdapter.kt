package com.example.goidien

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView

class LienHe(val ten: String, val so: String)

/** Kết quả tra cứu khi đang nhập số: chữ cái đầu, tên, số (tô màu đoạn khớp) và nút (i). */
class TraCuuAdapter(private val ctx: Context) : BaseAdapter() {

    private var ds = listOf<LienHe>()
    private var tu = ""

    fun dat(moi: List<LienHe>, soDangGo: String) {
        ds = moi
        tu = soDangGo
        notifyDataSetChanged()
    }

    override fun getCount() = ds.size
    override fun getItem(i: Int) = ds[i]
    override fun getItemId(i: Int) = i.toLong()

    override fun getView(i: Int, cu: View?, cha: ViewGroup): View {
        val l = ds[i]
        val chuCai = TextView(ctx).apply {
            text = l.ten.take(1).uppercase()
            textSize = 20f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(toi(NEON, 0.6f))
            }
        }
        val soTo = SpannableString(l.so).apply {
            val viTri = l.so.indexOf(tu)
            if (tu.isNotEmpty() && viTri >= 0) {
                setSpan(ForegroundColorSpan(NEON), viTri, viTri + tu.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        val giua = ctx.cot().apply {
            addView(TextView(ctx).apply {
                text = l.ten
                textSize = 20f
                setTextColor(CHU)
            })
            addView(TextView(ctx).apply {
                text = soTo
                textSize = 16f
                setTextColor(Color.GRAY)
            })
        }
        val thongTin = ImageButton(ctx).apply {
            setImageResource(R.drawable.ic_thong_tin)
            setColorFilter(NEON)
            contentDescription = "Chi tiết"
            background = null
            isFocusable = false // để bấm vào dòng vẫn điền số
            setOnClickListener {
                ctx.startActivity(Intent(ctx, ChiTietActivity::class.java).putExtra("so", l.so))
            }
        }
        return ctx.hang().apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(ctx.dp(4), ctx.dp(10), 0, ctx.dp(10))
            addView(chuCai, LinearLayout.LayoutParams(ctx.dp(42), ctx.dp(42)))
            addView(giua, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = ctx.dp(14) })
            addView(thongTin, LinearLayout.LayoutParams(ctx.dp(48), ctx.dp(48)))
        }
    }
}
