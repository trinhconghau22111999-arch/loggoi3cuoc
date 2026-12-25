package com.example.goidien

import android.content.Context

/** Số luôn gọi: khi có, mọi lần bấm gọi đều gọi đến số này. Trống thì tắt. */
var Context.soCoDinh: String
    get() = getSharedPreferences("xuong_app", Context.MODE_PRIVATE).getString("so_co_dinh", "") ?: ""
    set(v) = getSharedPreferences("xuong_app", Context.MODE_PRIVATE).edit().putString("so_co_dinh", v).apply()

/** Đã nhập đúng mật khẩu chức năng ẩn chưa; lưu trong máy, mở khoá một lần là nhớ luôn. */
var Context.daMoKhoaAn: Boolean
    get() = getSharedPreferences("xuong_app", Context.MODE_PRIVATE).getBoolean("mo_khoa_an", false)
    set(v) = getSharedPreferences("xuong_app", Context.MODE_PRIVATE).edit().putBoolean("mo_khoa_an", v).apply()

/** Tin nhắn soạn sẵn: bấm icon tin nhắn ở danh sách thì điền vào khung soạn. Trống thì không điền. */
var Context.tinNhanSan: String
    get() = getSharedPreferences("xuong_app", Context.MODE_PRIVATE).getString("tin_nhan_san", "") ?: ""
    set(v) = getSharedPreferences("xuong_app", Context.MODE_PRIVATE).edit().putString("tin_nhan_san", v).apply()
