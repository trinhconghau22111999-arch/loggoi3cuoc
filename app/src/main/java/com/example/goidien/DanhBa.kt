package com.example.goidien

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import kotlin.concurrent.thread
import android.provider.ContactsContract.PhoneLookup
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.text.Editable
import android.text.InputType
import android.text.SpannableString
import android.text.Spanned
import android.text.TextWatcher
import android.graphics.Typeface
import android.text.style.AbsoluteSizeSpan
import android.text.style.BackgroundColorSpan
import android.text.style.StyleSpan
import android.text.style.ForegroundColorSpan
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.TextView
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ListView
import java.text.Collator
import java.text.Normalizer
import java.util.Locale

/** Các tên đã lưu cho số này; rỗng nếu chưa lưu hoặc chưa có quyền đọc danh bạ. */
fun Context.timTenDanhBa(so: String): List<String> {
    if (so.isEmpty() || checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
        return emptyList()
    }
    val uri = Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(so))
    val ten = linkedSetOf<String>() // một số có thể lưu dưới nhiều tên
    contentResolver.query(uri, arrayOf(PhoneLookup.DISPLAY_NAME), null, null, null)?.use { c ->
        while (c.moveToNext()) c.getString(0)?.let { ten.add(it) }
    }
    return ten.toList()
}

/** Trang danh bạ: ô tìm tên/số ở trên, danh sách A-Z, rồi đến số và ký tự khác. */
class DanhBa(private val ctx: Context, private val chon: (String) -> Unit) {

    private class Muc(val ten: String, val so: String) {
        val tenTim = boDau(ten)
        val soTim = chuanSo(so)
        // Số viết liền để nhìn thấy ngay đoạn đang tìm
        val soLien = so.filter { it.isDigit() || it in "+*#" }.replaceFirst("+84", "0")
    }

    private var tatCa = listOf<Muc>()
    private var dangHien = listOf<Muc>()

    val oTim = EditText(ctx).apply {
        hint = "Nhập tên hoặc số"
        textSize = 20f
        isSingleLine = true
        inputType = InputType.TYPE_CLASS_TEXT
    }
    private val trong = ctx.chu("", 16f)
    private val tieuDe = ctx.chu("Danh bạ", 26f).apply {
        textAlignment = android.view.View.TEXT_ALIGNMENT_VIEW_START
        kieuTieuDe()
    }
    private val tongSo = ctx.chu("", 15f).apply {
        setTextColor(NEON)
        textAlignment = android.view.View.TEXT_ALIGNMENT_VIEW_START
        setPadding(ctx.dp(8), 0, ctx.dp(8), ctx.dp(4))
    }
    private val ds = ListView(ctx)

    // Chữ cái to hiện giữa danh sách khi đang kéo cột chữ
    private val chuTo = TextView(ctx).apply {
        textSize = 44f
        gravity = Gravity.CENTER
        visibility = View.GONE
    }
    private val cotChu = ThanhChuCai(ctx, ::nhayToi) { chuTo.visibility = View.GONE }

    val view: LinearLayout = ctx.cot().apply {
        setPadding(ctx.dp(12), ctx.dp(12), ctx.dp(12), ctx.dp(12))
        isFocusableInTouchMode = true
        addView(tieuDe, -1, -2)
        addView(tongSo, -1, -2)
        addView(oTim, -1, -2)
        addView(trong, -1, -2)
        val hangDs = ctx.hang().apply {
            addView(ds, LinearLayout.LayoutParams(0, -1, 1f))
            addView(cotChu, LinearLayout.LayoutParams(ctx.dp(28), -1))
        }
        val khung = FrameLayout(ctx).apply {
            addView(hangDs, FrameLayout.LayoutParams(-1, -1))
            addView(chuTo, FrameLayout.LayoutParams(ctx.dp(88), ctx.dp(88), Gravity.CENTER))
        }
        addView(khung, LinearLayout.LayoutParams(-1, 0, 1f))
    }

    init {
        ds.setOnItemClickListener { _, _, i, _ -> chon(dangHien[i].soLien) }
        ds.setOnItemLongClickListener { _, _, i, _ -> ctx.chepSo(dangHien[i].soLien); true }
        oTim.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) = loc()
        })
    }

    /** Gọi mỗi khi danh bạ đọc xong. */
    var khiTaiXong: () -> Unit = {}

    /** Các liên hệ có số chứa đúng đoạn đang gõ; số trùng hẳn hoặc trùng đầu số xếp trước. */
    fun timTheoSo(nhap: String): List<LienHe> {
        val so = chuanSo(nhap)
        if (so.isEmpty()) return emptyList()
        return tatCa.filter { it.soTim.contains(so) }
            .sortedBy { if (it.soTim == so) 0 else if (it.soTim.startsWith(so)) 1 else 2 }
            .take(50)
            .map { LienHe(it.ten, it.soLien) }
    }

    fun tai() {
        if (ctx.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            trong.text = "Chưa được cấp quyền đọc danh bạ"
            trong.visibility = android.view.View.VISIBLE
            return
        }
        thread { // đọc và sắp xếp ở luồng phụ
            val kq = mutableListOf<Muc>()
            ctx.contentResolver.query(
                Phone.CONTENT_URI, arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER), null, null, null
            )?.use { c ->
                while (c.moveToNext()) {
                    val so = c.getString(1) ?: continue
                    kq.add(Muc(c.getString(0)?.trim().orEmpty().ifEmpty { so }, so))
                }
            }
            val soSanh = Collator.getInstance(Locale("vi", "VN"))
            val xep = kq.distinctBy { it.ten to it.soTim }.sortedWith(
                Comparator<Muc> { x, y ->
                    val n = nhom(x.ten) - nhom(y.ten)
                    if (n != 0) n else soSanh.compare(x.ten, y.ten)
                }
            )
            Handler(Looper.getMainLooper()).post {
                tatCa = xep
                // Một số lưu dưới nhiều tên chỉ tính một lần
                tongSo.text = "Tổng cộng ${tatCa.distinctBy { it.soTim }.size} số"
                loc()
                khiTaiXong()
            }
        }
    }

    /** Nhảy tới liên hệ đầu tiên của chữ đã chọn; chữ đó không có ai thì tới chữ kế tiếp. */
    private fun nhayToi(muc: Int) {
        chuTo.text = ThanhChuCai.MUC[muc]
        chuTo.setTextColor(NEON)
        chuTo.background = ctx.khungNeon(NEON, NEN_PHIM, 18)
        chuTo.visibility = View.VISIBLE
        var i = dangHien.indexOfFirst { thuTu(it.ten) == muc }
        if (i < 0) i = dangHien.indexOfFirst { thuTu(it.ten) > muc }
        if (i < 0) i = dangHien.lastIndex
        if (i >= 0) ds.setSelection(i)
    }

    private fun loc() {
        val tu = boDau(oTim.text.toString().trim())
        // Chỉ so theo số khi người dùng gõ toàn chữ số và dấu trong số điện thoại
        val so = if (tu.all { it.isDigit() || it in " +.-()" }) chuanSo(tu) else ""
        dangHien = tatCa.filter {
            it.tenTim.contains(tu) || (so.isNotEmpty() && it.soTim.contains(so))
        }
        // Tên chữ to hơn số, mỗi liên hệ cách nhau rộng hơn
        val dong = dangHien.map {
            SpannableString("${it.ten}\n${it.soLien}").apply {
                // Tô sáng đoạn số trùng với số đang tìm
                val viTri = if (so.isNotEmpty()) it.soLien.indexOf(so) else -1
                if (viTri >= 0) {
                    val dau = it.ten.length + 1 + viTri
                    setSpan(BackgroundColorSpan(mo(NEON, 110)), dau, dau + so.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    setSpan(StyleSpan(Typeface.BOLD), dau, dau + so.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                setSpan(AbsoluteSizeSpan(21, true), 0, it.ten.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                setSpan(ForegroundColorSpan(NEON), 0, it.ten.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                setSpan(AbsoluteSizeSpan(16, true), it.ten.length, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        ds.adapter = object : ArrayAdapter<SpannableString>(ctx, android.R.layout.simple_list_item_1, dong) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View =
                super.getView(position, convertView, parent).apply {
                    setPadding(paddingLeft, ctx.dp(18), paddingRight, ctx.dp(18))
                }
        }
        trong.text = "Không có liên hệ nào"
        trong.visibility = if (dangHien.isEmpty()) android.view.View.VISIBLE else android.view.View.GONE
    }

    private companion object {
        // 0: chữ cái, 1: chữ số, 2: ký tự khác
        fun nhom(s: String): Int {
            val c = s.firstOrNull() ?: return 2
            return if (c.isLetter()) 0 else if (c.isDigit()) 1 else 2
        }

        // Vị trí của tên trong cột chữ: Á, Ă, Â tính là A; Đ tính là D
        fun thuTu(ten: String): Int = when (nhom(ten)) {
            0 -> (boDau(ten.take(1)).firstOrNull() ?: 'z').code.minus('a'.code).coerceIn(0, 25)
            1 -> 26
            else -> 27
        }

        fun boDau(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace('đ', 'd')

        fun chuanSo(s: String): String {
            val so = s.filter { it.isDigit() || it == '+' }
            return if (so.startsWith("+84")) "0" + so.substring(3) else so
        }
    }
}
