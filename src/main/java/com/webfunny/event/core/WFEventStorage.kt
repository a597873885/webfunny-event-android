package com.webfunny.event.core

import android.content.Context
import android.content.SharedPreferences

/**
 * 统一本地存储工具
 *
 * 对应 H5 SDK 的 localStorage.WEBFUNNY_COOKIE（模拟 Cookie 实现）。
 * Android 使用 SharedPreferences 替代，不需要模拟过期时间（用 key 区分即可）。
 */
object WFEventStorage {

    private const val PREF_NAME = "wf_event_storage"

    // ── Key 常量（对应 H5 的 cookie key） ────────────────────
    const val KEY_CUSTOMER_KEY    = "wf_event_customer_key"
    const val KEY_SIGNATURE       = "wf_event_signature"
    const val KEY_FIRST_INSTALL   = "wf_event_first_install_date"   // 首次安装日期 yyyyMMdd
    const val KEY_ACCESS_TIMES    = "wf_event_access_times"         // 累计访问次数
    const val KEY_LAST_ACCESS_DATE= "wf_event_last_access_date"     // 上次访问日期
    const val KEY_USER_INFO       = "wf_event_user_info"            // 用户信息 JSON
    const val KEY_INIT_POINTS     = "wf_event_init_points"          // 全埋点点位配置
    const val KEY_RELATION_CHAIN  = "wf_event_relation_chain"       // 本次会话点位来源链
    const val KEY_SETTING         = "wf_event_setting"              // 心跳等设置

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun getString(context: Context, key: String, default: String = ""): String =
        prefs(context).getString(key, default) ?: default

    fun putString(context: Context, key: String, value: String) =
        prefs(context).edit().putString(key, value).apply()

    fun getInt(context: Context, key: String, default: Int = 0): Int =
        prefs(context).getInt(key, default)

    fun putInt(context: Context, key: String, value: Int) =
        prefs(context).edit().putInt(key, value).apply()

    fun remove(context: Context, key: String) =
        prefs(context).edit().remove(key).apply()
}
