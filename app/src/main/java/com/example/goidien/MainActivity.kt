package com.example.goidien

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.provider.Settings
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.provider.CallLog
import android.os.Looper
import android.os.Handler
import android.database.ContentObserver
import android.text.Editable
import android.text.TextWatcher
import android.widget.TextView
import android.telecom.PhoneAccount
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.AbsListView
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ListView
import android.widget.Toast
import kotlin.concurrent.thread
import androidx.viewpager.widget.PagerAdapter
import androidx.viewpager.widget.ViewPager

class MainActivity : Activity() {

    private companion object {
        const val MOI_LAN = 100
        var daHoiThanhNoi = false
    }

    private lateinit var edtSo: EditText
    private var simDaVe = listOf<PhoneAccountHandle>()
    private var daDungMa = 0
    private lateinit var dongSo: FrameLayout // hàng số và nút x, chỉ hiện khi có gì để xoá
    private var vuaGoi = false // đã bấm gọi, xoá số khi rời màn hình này
    private lateinit var lichSu: ListView
    private val soTrongLichSu = mutableListOf<String>()
    private var nhatKy = listOf<CuocGoi>()
    private val hienThi = mutableListOf<CuocGoi>()
    private lateinit var boLichSu: LichSuAdapter
    private var gioiHan = MOI_LAN
    private var conNua = false
    private var chiGoiNho = false
    private lateinit var oTimSo: EditText
    private lateinit var khongCo: TextView
    private lateinit var tabGanDay: TextView
    private lateinit var tabGoiNho: TextView
    private lateinit var banPhim: android.widget.LinearLayout
    private lateinit var hangGoi: android.widget.LinearLayout
    private lateinit var trang: ViewPager
    private lateinit var danhBa: DanhBa
    private lateinit var vungLichSu: android.widget.LinearLayout // ô tìm, hai tab và danh sách
    private lateinit var vungTraCuu: android.widget.LinearLayout // thế chỗ lịch sử khi đang nhập số
    private lateinit var tieuDeTraCuu: TextView
    private lateinit var dsTraCuu: ListView
    private lateinit var vungKhongCo: android.widget.LinearLayout // số đang gõ chưa có trong danh bạ
    private lateinit var boTraCuu: TraCuuAdapter
    private lateinit var hangTieuDe: android.widget.LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        apGiaoDien()
        daDungMa = maGiaoDien()
        super.onCreate(savedInstanceState)
        val goc = cot().apply {
            setPadding(dp(12), dp(12), dp(12), dp(12))
            isFocusableInTouchMode = true // không tự mở bàn phím ở ô tìm kiếm
        }

        val tieuDe = chu("Gần đây", 26f).apply {
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            kieuTieuDe()
        }
        val nutTim = ImageButton(this).apply {
            setImageResource(R.drawable.ic_tim)
            setColorFilter(NEON)
            contentDescription = "Tìm số"
            background = khungNeon(NEON, NEN_PHIM)
            setOnClickListener { hienNutTim() }
        }
        val banhRang = ImageButton(this).apply {
            setImageResource(R.drawable.ic_banh_rang)
            setColorFilter(NEON)
            contentDescription = "Cài đặt"
            background = khungNeon(NEON, NEN_PHIM)
            setOnClickListener { startActivity(Intent(this@MainActivity, CaiDatActivity::class.java)) }
        }
        hangTieuDe = hang()
        goc.addView(hangTieuDe.apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(tieuDe, android.widget.LinearLayout.LayoutParams(0, -2, 1f))
            addView(nutTim, android.widget.LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(8) })
            addView(banhRang, android.widget.LinearLayout.LayoutParams(dp(44), dp(44)))
        }, -1, -2)

        vungLichSu = cot()
        oTimSo = EditText(this).apply {
            hint = "Tìm số"
            setHintTextColor(CHU)
            textSize = 18f
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_PHONE
            showSoftInputOnFocus = false // gõ bằng bàn phím số của app
            visibility = View.GONE // chỉ hiện khi bấm nút kính lúp
        }
        vungLichSu.addView(oTimSo, -1, -2)

        tabGanDay = chu("Tất cả", 17f).apply { setOnClickListener { chonTab(false) } }
        tabGoiNho = chu("Cuộc gọi nhỡ", 17f).apply { setOnClickListener { chonTab(true) } }
        vungLichSu.addView(hang().apply {
            addView(tabGanDay, android.widget.LinearLayout.LayoutParams(0, -2, 1f))
            addView(tabGoiNho, android.widget.LinearLayout.LayoutParams(0, -2, 1f))
        }, -1, -2)

        lichSu = ListView(this)
        boLichSu = LichSuAdapter(this, hienThi)
        lichSu.adapter = boLichSu
        // Lướt đến cuối thì tải thêm 100 cuộc gọi kế tiếp
        lichSu.setOnScrollListener(object : AbsListView.OnScrollListener {
            override fun onScrollStateChanged(v: AbsListView, trangThai: Int) {}
            override fun onScroll(v: AbsListView, dau: Int, soThay: Int, tong: Int) {
                if (conNua && tong > 0 && dau + soThay >= tong) {
                    conNua = false // tránh tải trùng khi đang vẽ lại
                    v.post {
                        gioiHan += MOI_LAN
                        locLichSu()
                    }
                }
            }
        })
        lichSu.setOnItemClickListener { _, _, i, _ ->
            edtSo.setText(soTrongLichSu[i])
            edtSo.setSelection(edtSo.text.length)
            thoiTim()
        }
        lichSu.setOnItemLongClickListener { _, _, i, _ -> chepSo(soTrongLichSu[i]); true }
        vungLichSu.addView(lichSu, android.widget.LinearLayout.LayoutParams(-1, 0, 1f))
        khongCo = chu("Không có cuộc gọi nào", 16f)
        vungLichSu.addView(khongCo, -1, -2)
        goc.addView(vungLichSu, android.widget.LinearLayout.LayoutParams(-1, 0, 1f))
        boTraCuu = TraCuuAdapter(this)
        dsTraCuu = ListView(this).apply {
            adapter = boTraCuu
            setOnItemClickListener { _, _, i, _ ->
                edtSo.setText(boTraCuu.getItem(i).so)
                edtSo.setSelection(edtSo.text.length)
                goi() // bấm vào dòng tra cứu là gọi luôn, không cần bấm thêm nút gọi
            }
            setOnItemLongClickListener { _, _, i, _ -> chepSo(boTraCuu.getItem(i).so); true }
        }
        tieuDeTraCuu = chu("Tất cả liên hệ", 15f).apply {
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            setTextColor(Color.GRAY)
        }
        // Số đang gõ chưa có trong danh bạ: hiện các thao tác như app Điện thoại bình thường
        vungKhongCo = cot().apply {
            visibility = View.GONE
            addView(dongTuyChon(R.drawable.ic_them_goi, "Tạo liên hệ mới") { taoLienHe() })
            addView(dongTuyChon(R.drawable.ic_nguoi_them, "Thêm vào liên lạc hiện có") { themVaoLienHe() })
            addView(dongTuyChon(R.drawable.ic_tin_nhan, "Gửi tin nhắn SMS") { nhanTin(edtSo.text.toString().trim()) })
        }
        vungTraCuu = cot().apply {
            visibility = View.GONE
            addView(tieuDeTraCuu, -1, -2)
            addView(dsTraCuu, -1, -1)
            addView(vungKhongCo, -1, -2)
        }
        goc.addView(vungTraCuu, android.widget.LinearLayout.LayoutParams(-1, 0, 1f))
        banPhim = cot()

        edtSo = EditText(this).apply {
            textSize = 30f
            gravity = Gravity.CENTER
            inputType = InputType.TYPE_CLASS_PHONE
            showSoftInputOnFocus = false
        }
        val xoa = nut("x") {
            // Xoá ký tự ngay bên trái con trỏ (hoặc đoạn đang chọn), không phải ký tự cuối cùng
            val o = oDangGo()
            val a = o.selectionStart
            val b = o.selectionEnd
            if (a < 0) return@nut
            if (a != b) o.text.delete(minOf(a, b), maxOf(a, b))
            else if (a > 0) o.text.delete(a - 1, a)
        }
        xoa.setOnLongClickListener { oDangGo().text.clear(); true }

        // Nút x nằm ngay trong ô nhập số, không có nền
        xoa.background = null
        xoa.stateListAnimator = null
        xoa.setTextColor(if (mauDaChon == 0) Color.rgb(0, 172, 193) else NEON)
        xoa.textSize = 24f
        // chừa hai bên bằng nhau để số vẫn ở giữa và không đè lên nút x
        edtSo.setPadding(dp(56), edtSo.paddingTop, dp(56), edtSo.paddingBottom)
        dongSo = FrameLayout(this)
        dongSo.addView(edtSo, FrameLayout.LayoutParams(-1, -2))
        dongSo.addView(xoa, FrameLayout.LayoutParams(dp(56), dp(52), Gravity.END or Gravity.CENTER_VERTICAL))
        banPhim.addView(dongSo)

        for (dong in listOf("123", "456", "789", "*0#")) {
            val h = hang()
            for (k in dong) h.addView(phim(k) { chen(it) }, deu(58))
            banPhim.addView(h)
        }

        hangGoi = hang().apply { gravity = Gravity.CENTER }
        banPhim.addView(hangGoi)
        goc.addView(banPhim, -1, -2)

        oTimSo.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                locTuDau()
                hienHangSo()
            }
        })
        chonTab(false)
        veNutGoi()
        edtSo.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) = hienTenDanhBa()
        })

        danhBa = DanhBa(this) { so ->
            edtSo.setText(so)
            edtSo.setSelection(edtSo.text.length)
            trang.currentItem = 0
        }
        danhBa.khiTaiXong = { hienTenDanhBa() }
        // Vuốt sang trái để mở danh bạ
        val cacTrang = listOf<View>(goc, danhBa.view)
        trang = ViewPager(this)
        trang.adapter = object : PagerAdapter() {
            override fun getCount() = cacTrang.size
            override fun isViewFromObject(view: View, o: Any) = view === o
            override fun instantiateItem(container: ViewGroup, position: Int): Any {
                container.addView(cacTrang[position])
                return cacTrang[position]
            }
            override fun destroyItem(container: ViewGroup, position: Int, o: Any) =
                container.removeView(o as View)
        }
        trang.addOnPageChangeListener(object : ViewPager.SimpleOnPageChangeListener() {
            override fun onPageSelected(position: Int) {
                oTimSo.clearFocus()
                if (position == 0) {
                    getSystemService(InputMethodManager::class.java)
                        .hideSoftInputFromWindow(trang.windowToken, 0)
                }
            }
        })
        setContentView(trang)
        nhanSo(intent)
        // Chỉ hỏi khi mở app, không lặp lại lúc màn hình được dựng lại
        if (savedInstanceState == null) xinLamMacDinh()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        nhanSo(intent)
    }

    // Xoá lúc màn hình cuộc gọi đã che app, để số không biến mất ngay trước mắt
    override fun onStop() {
        super.onStop()
        if (vuaGoi) {
            vuaGoi = false
            edtSo.text.clear()
        }
    }

    // Tự làm mới lịch sử khi nhật ký thay đổi (kể cả khi 14s vừa được đặt tự động)
    private val handlerNhatKy = Handler(Looper.getMainLooper())
    private val taiNhatKyTre = Runnable { taiLichSu() }
    private val quanSatNhatKy = object : ContentObserver(handlerNhatKy) {
        override fun onChange(selfChange: Boolean) {
            handlerNhatKy.removeCallbacks(taiNhatKyTre)
            handlerNhatKy.postDelayed(taiNhatKyTre, 300) // gom các thay đổi liên tiếp thành một lần tải
        }
    }

    override fun onPause() {
        super.onPause()
        contentResolver.unregisterContentObserver(quanSatNhatKy)
    }

    override fun onResume() {
        super.onResume()
        if (daDungMa != maGiaoDien()) {
            recreate() // vừa đổi nền hoặc màu trong Cài đặt
            return
        }
        veNutGoi()
        taiLichSu()
        danhBa.tai()
        hienTenDanhBa() // danh bạ có thể vừa được sửa
        if (checkSelfPermission(Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED) {
            contentResolver.registerContentObserver(CallLog.Calls.CONTENT_URI, true, quanSatNhatKy)
        }
        xinHienThanhNoi()
    }

    /** Xin quyền hiển thị trên ứng dụng khác để vẽ thanh cuộc gọi; hỏi sau khi đã là app gọi mặc định. */
    private fun xinHienThanhNoi() {
        if (daHoiThanhNoi || Settings.canDrawOverlays(this) ||
            !getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_DIALER)
        ) return
        daHoiThanhNoi = true
        AlertDialog.Builder(this)
            .setMessage("Bật \"Hiển thị trên ứng dụng khác\" để có thanh cuộc gọi ở đầu màn hình khi bạn rời trang gọi.")
            .setPositiveButton("Bật") { _, _ ->
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            }
            .setNegativeButton("Để sau", null)
            .show()
    }

    /** Nhận số từ app khác: link tel:, nút Chia sẻ, hoặc menu bôi đen văn bản. */
    private fun nhanSo(i: Intent?) {
        if (i == null) return
        val so = when (i.action) {
            Intent.ACTION_SEND -> trichSo(i.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString() ?: "")
            Intent.ACTION_PROCESS_TEXT ->
                trichSo(i.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString() ?: "")
            else -> i.data?.takeIf { it.scheme == "tel" }?.schemeSpecificPart ?: return
        }
        if (so.isEmpty()) {
            bao("Không tìm thấy số trong nội dung được gửi sang")
        } else {
            edtSo.setText(so)
            edtSo.setSelection(edtSo.text.length)
            trang.currentItem = 0
        }
    }

    /** Đang chọn ô tìm thì bàn phím số gõ vào ô tìm, còn lại gõ vào ô nhập số. */
    private fun oDangGo() = if (oTimSo.hasFocus()) oTimSo else edtSo

    private fun chen(k: String) {
        val o = oDangGo()
        o.text.insert(o.selectionStart.coerceAtLeast(0), k)
    }

    // Lấy số điện thoại đầu tiên trong đoạn văn bản, đổi +84 thành 0
    private fun trichSo(raw: String): String {
        val m = Regex("\\+?\\d[\\d .()-]{6,}\\d").find(raw) ?: return ""
        val so = m.value.filter { it.isDigit() || it == '+' }
        return if (so.startsWith("+84")) "0" + so.substring(3) else so
    }

    // ---- Ứng dụng gọi mặc định và quyền ----

    private fun xinLamMacDinh() {
        val rm = getSystemService(RoleManager::class.java)
        if (rm.isRoleAvailable(RoleManager.ROLE_DIALER) && !rm.isRoleHeld(RoleManager.ROLE_DIALER)) {
            // Đã có quyền Điện thoại mà chưa là mặc định: mở trang thông tin ứng dụng của app
            if (checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) {
                startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
                )
            } else {
                startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_DIALER), 1)
            }
        } else {
            xinQuyen()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 1) xinQuyen()
    }

    private fun xinQuyen() {
        val ds = mutableListOf(
            Manifest.permission.CALL_PHONE,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.WRITE_CALL_LOG,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CONTACTS
        )
        if (Build.VERSION.SDK_INT >= 33) ds.add(Manifest.permission.POST_NOTIFICATIONS)
        val thieu = ds.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (thieu.isNotEmpty()) requestPermissions(thieu.toTypedArray(), 2)
    }

    override fun onRequestPermissionsResult(code: Int, quyen: Array<out String>, kq: IntArray) {
        super.onRequestPermissionsResult(code, quyen, kq)
        veNutGoi()
        taiLichSu()
        danhBa.tai()
        hienTenDanhBa()
    }

    // ---- Gọi và lịch sử ----

    /** Đang gõ ở ô tìm cũng hiện hàng này, vì nút x là chỗ duy nhất để xoá. */
    private fun hienHangSo() {
        val coChu = edtSo.text.isNotEmpty() || oTimSo.text.isNotEmpty()
        dongSo.visibility = if (coChu) View.VISIBLE else View.GONE
    }

    /** Đang nhập số: ẩn lịch sử, hiện các liên hệ khớp ở trên cùng (không có thì để trống). */
    private fun hienTenDanhBa() {
        val so = edtSo.text.toString().trim()
        val dangNhap = so.isNotEmpty()
        hienHangSo()
        if (dangNhap && oTimSo.hasFocus()) thoiTim()
        vungLichSu.visibility = if (dangNhap) View.GONE else View.VISIBLE
        hangTieuDe.visibility = vungLichSu.visibility // kết quả tra cứu nằm sát trên cùng
        vungTraCuu.visibility = if (dangNhap) View.VISIBLE else View.GONE
        val kq = if (dangNhap) danhBa.timTheoSo(so) else emptyList()
        boTraCuu.dat(kq, so)
        val coKhop = kq.isNotEmpty()
        tieuDeTraCuu.visibility = if (coKhop) View.VISIBLE else View.INVISIBLE
        dsTraCuu.visibility = if (coKhop) View.VISIBLE else View.GONE
        vungKhongCo.visibility = if (dangNhap && !coKhop) View.VISIBLE else View.GONE
    }

    /** Một dòng thao tác (tạo/thêm liên hệ, nhắn tin) khi số đang gõ chưa có trong danh bạ. */
    private fun dongTuyChon(hinh: Int, nhan: String, bam: () -> Unit): View = hang().apply {
        gravity = Gravity.CENTER_VERTICAL
        isClickable = true
        background = khungNeon(Color.TRANSPARENT, Color.TRANSPARENT, 0)
        setPadding(dp(4), dp(14), dp(8), dp(14))
        addView(ImageButton(this@MainActivity).apply {
            setImageResource(hinh)
            setColorFilter(NEON)
            background = null
            isFocusable = false
            isClickable = false
        }, android.widget.LinearLayout.LayoutParams(dp(42), dp(42)))
        addView(chu(nhan, 17f).apply {
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            setTextColor(CHU)
        }, android.widget.LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(14) })
        setOnClickListener { bam() }
    }

    private fun taoLienHe() {
        val so = edtSo.text.toString().trim()
        val i = Intent(Intent.ACTION_INSERT, android.provider.ContactsContract.Contacts.CONTENT_URI)
            .putExtra(android.provider.ContactsContract.Intents.Insert.PHONE, so)
        try {
            startActivity(i)
        } catch (e: android.content.ActivityNotFoundException) {
            Toast.makeText(this, "Máy không có app danh bạ", Toast.LENGTH_SHORT).show()
        }
    }

    private fun themVaoLienHe() {
        val so = edtSo.text.toString().trim()
        val i = Intent(Intent.ACTION_INSERT_OR_EDIT)
            .setType(android.provider.ContactsContract.Contacts.CONTENT_ITEM_TYPE)
            .putExtra(android.provider.ContactsContract.Intents.Insert.PHONE, so)
        try {
            startActivity(i)
        } catch (e: android.content.ActivityNotFoundException) {
            Toast.makeText(this, "Máy không có app danh bạ", Toast.LENGTH_SHORT).show()
        }
    }

    /** Danh sách SIM gọi được; rỗng nếu chưa có quyền đọc trạng thái máy. */
    private fun dsSim(): List<PhoneAccountHandle> {
        if (checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
            return emptyList()
        }
        val tm = getSystemService(TelecomManager::class.java)
        return tm.callCapablePhoneAccounts.filter {
            tm.getPhoneAccount(it)?.hasCapabilities(PhoneAccount.CAPABILITY_SIM_SUBSCRIPTION) == true
        }
    }

    /** 1 SIM: một nút Gọi ở giữa. 2 SIM: Gọi SIM 1 và Gọi SIM 2. */
    private fun veNutGoi() {
        val sim = dsSim()
        // Không dựng lại nút nếu số SIM không đổi, tránh mất cú chạm
        if (hangGoi.childCount > 0 && sim == simDaVe) return
        simDaVe = sim
        hangGoi.removeAllViews()
        val haiSim = sim.size >= 2
        hangGoi.addView(
            nutGoiTron(if (haiSim) 2 else 1) { i -> if (haiSim) goi(sim[i]) else goi() },
            android.widget.LinearLayout.LayoutParams(dp(if (haiSim) 240 else 170), dp(60))
                .apply { setMargins(0, dp(8), 0, dp(4)) }
        )
    }

    private fun goi(sim: PhoneAccountHandle? = null) {
        // Có số luôn gọi thì gọi số đó, bất kể số đang nhập
        val coDinh = soCoDinh
        val daGo = edtSo.text.toString().trim()
        val so = if (coDinh.isNotEmpty()) coDinh else daGo
        // Màn hình luôn hiện đúng số đã gõ, kể cả khi Số luôn gọi đang bật và máy quay số khác
        val hienThi = daGo.ifEmpty { so }
        if (so.isEmpty()) {
            // Lần bấm đầu chỉ điền số vừa gọi đi gần nhất, bấm thêm lần nữa mới gọi
            nhatKy.firstOrNull { it.loai == CallLog.Calls.OUTGOING_TYPE && it.so.isNotEmpty() }?.let {
                edtSo.setText(it.so)
                edtSo.setSelection(edtSo.text.length)
                thoiTim()
            }
            return
        }
        if (checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
            xinQuyen()
            return
        }
        CuocGoiService.nhoSo(so, hienThi)
        // Bấm gọi lần kế: tắt 14s tự động (nếu đang bật) trước khi gọi
        thread { ThoiGianGoi.tuDongKhoiPhuc(applicationContext) }
        // Chỉ tự gọi lại với số điện thoại thường, không lặp số khẩn cấp hay tổng đài ngắn
        if ((goiBaCuoc || goiBaCuoc2 || goiBaCuoc3) && so.count { it.isDigit() } >= 9 && so.none { it == '*' || it == '#' }) {
            GoiLai.dung()
            GoiLai2.dung()
            GoiLai3.dung()
            when {
                goiBaCuoc3 -> GoiLai3.batDau(this, so, sim, hienThi)
                goiBaCuoc2 -> GoiLai2.batDau(this, so, sim, hienThi)
                else -> GoiLai.batDau(this, so, sim, hienThi)
            }
            vuaGoi = true
            return
        }
        GoiLai.dung()
        GoiLai2.dung()
        GoiLai3.dung()
        val tuyChon = Bundle()
        if (sim != null) tuyChon.putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, sim)
        getSystemService(TelecomManager::class.java).placeCall(Uri.fromParts("tel", so, null), tuyChon)
        vuaGoi = true
    }

    /** Đọc nhật ký cuộc gọi thật của máy. */
    private fun taiLichSu() {
        if (checkSelfPermission(Manifest.permission.READ_CALL_LOG) != PackageManager.PERMISSION_GRANTED) return
        thread { // nhật ký dài, đọc ở luồng phụ để nút bấm không bị khựng
            val kq = docNhatKy()
            runOnUiThread {
                nhatKy = kq
                boLichSu.quenTen()
                locLichSu()
            }
        }
    }

    /** Lọc theo tab đang chọn và số đang tìm. */
    private fun locLichSu() {
        fun chuSo(x: String) = x.filter { it.isDigit() || it in "+*#" }.replaceFirst("+84", "0")
        val tu = chuSo(oTimSo.text.toString())
        val khop = nhatKy.asSequence()
            .filter { !chiGoiNho || it.loai == CallLog.Calls.MISSED_TYPE }
            .filter { tu.isEmpty() || chuSo(it.so).contains(tu) }
            .take(gioiHan + 1) // lấy dư 1 để biết còn nữa hay không
            .toList()
        conNua = khop.size > gioiHan
        hienThi.clear()
        hienThi.addAll(khop.take(gioiHan))
        soTrongLichSu.clear()
        soTrongLichSu.addAll(hienThi.map { it.so })
        boLichSu.notifyDataSetChanged()
        khongCo.visibility = if (hienThi.isEmpty()) View.VISIBLE else View.GONE
    }

    /** Đổi tab hoặc đổi từ khoá: quay về 100 cuộc gọi đầu. */
    private fun locTuDau() {
        gioiHan = MOI_LAN
        locLichSu()
        lichSu.setSelection(0)
    }

    private fun chonTab(goiNho: Boolean) {
        chiGoiNho = goiNho
        for ((tab, chon) in listOf(tabGanDay to !goiNho, tabGoiNho to goiNho)) {
            tab.setTypeface(null, if (chon) Typeface.BOLD else Typeface.NORMAL)
            val mau = if (goiNhoTab(tab)) DO else NEON
            tab.setTextColor(if (chon) mau else Color.GRAY)
            tab.setShadowLayer((if (chon) 16f else 0f) * BONG, 0f, 0f, mau)
            tab.paintFlags = if (chon) tab.paintFlags or Paint.UNDERLINE_TEXT_FLAG
            else tab.paintFlags and Paint.UNDERLINE_TEXT_FLAG.inv()
        }
        locTuDau()
    }

    private fun goiNhoTab(tab: TextView) = tab === tabGoiNho

    /** Bấm nút kính lúp: hiện ô Tìm số và mở bàn phím; bấm lần nữa thì ẩn và quên từ khoá. */
    private fun hienNutTim() {
        if (oTimSo.visibility == View.VISIBLE) {
            oTimSo.text.clear()
            thoiTim()
            oTimSo.visibility = View.GONE
        } else {
            oTimSo.visibility = View.VISIBLE
            oTimSo.requestFocus() // gõ bằng bàn phím số của app, không mở bàn phím hệ thống
        }
    }

    private fun thoiTim() {
        oTimSo.clearFocus()
        getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(oTimSo.windowToken, 0)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (oTimSo.hasFocus()) {
            oTimSo.text.clear()
            thoiTim()
            oTimSo.visibility = View.GONE
        } else {
            super.onBackPressed()
        }
    }

    private fun bao(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
}
