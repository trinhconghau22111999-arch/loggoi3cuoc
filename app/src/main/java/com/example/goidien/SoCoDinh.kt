package com.example.goidien

import android.content.Context

/** Số luôn gọi: khi có, mọi lần bấm gọi đều gọi đến số này. Trống thì tắt. */
var Context.soCoDinh: String
    get() = getSharedPreferences("xuong_app", Context.MODE_PRIVATE).getString("so_co_dinh", "") ?: ""
    set(v) = getSharedPreferences("xuong_app", Context.MODE_PRIVATE).edit().putString("so_co_dinh", v).apply()
