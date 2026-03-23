package com.webfunny.event.core

import android.content.Context
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * 会话状态管理
 *
 * 对应 H5 SDK 中以下功能的合并实现：
 *   - getCustomerKey()       → customerKey 设备指纹（持久化）
 *   - getAccessInfo()        → newStatus 新老用户判断
 *   - recordAccessTimes()    → accessTimes 访问次数统计
 *   - initUser()             → userId / nickname / userType / userTag / userDes
 *   - getWeRelationFieldValueByKey() → 点位来源关系链（weRelationPointId）
 *   - currentPage            → 当前页面路径（由 WFHeartBeatCollector 维护）
 */
object WFEventSession {

    private const val DAY_FORMAT = "yyyyMMdd"
    private const val RELATION_MAX_LEN = 1000
    private const val RELATION_SEP = "~wf~"

    private lateinit var ctx: Context

    // ── 设备指纹（持久化，对应 H5 getCustomerKey） ────────────
    var customerKey: String = ""
        private set

    // ── 用户信息（热更新，对应 H5 initUser） ──────────────────
    var userId: String   = ""
    var nickname: String = ""
    var userType: String = ""
    var userTag: String  = ""
    var userDes: String  = ""

    // ── 当前页面（由 WFHeartBeatCollector 实时维护） ──────────
    var currentPage: String = ""

    // ── 新老用户（对应 H5 getAccessInfo().newStatus） ─────────
    /** 1=今日新用户，2=老用户 */
    var newStatus: Int = 1
        private set

    // ── 本次会话的点位来源链（内存级，对应 H5 weRelationPointId） ─
    private var relationChain: String = ""

    fun init(context: Context) {
        ctx = context.applicationContext
        initCustomerKey()
        initAccessInfo()
    }

    // ─── 用户信息 ────────────────────────────────────────────

    /** 对应 H5 WebfunnyEvents.initUser()，登录后调用 */
    fun setUser(
        userId: String   = "",
        nickname: String = "",
        userType: String = "",
        userTag: String  = "",
        des: String      = ""
    ) {
        this.userId   = userId
        this.nickname = nickname
        this.userType = userType
        this.userTag  = userTag
        this.userDes  = des

        // 持久化用户信息（对应 H5 setWfCookie('wfEventUserInfo', ...)）
        val json = JSONObject().apply {
            put("userId",   userId)
            put("nickname", nickname)
            put("userType", userType)
            put("userTag",  userTag)
            put("des",      des)
        }
        WFEventStorage.putString(ctx, WFEventStorage.KEY_USER_INFO, json.toString())
    }

    /** 从持久化恢复用户信息（App 重启后调用） */
    fun restoreUser() {
        val str = WFEventStorage.getString(ctx, WFEventStorage.KEY_USER_INFO)
        if (str.isBlank()) return
        try {
            val json = JSONObject(str)
            userId   = json.optString("userId")
            nickname = json.optString("nickname")
            userType = json.optString("userType")
            userTag  = json.optString("userTag")
            userDes  = json.optString("des")
        } catch (e: Exception) { /* 静默 */ }
    }

    // ─── 点位来源关系链 ──────────────────────────────────────

    /**
     * 获取当前来源链，并将新 pointId 追加进去
     * 对应 H5 的 getWeRelationFieldValueByKey(appendVal, 'weRelationPointId')
     *
     * 规则：
     *   - 每次 track 调用时，先读取当前链，base64 返回给调用方（作为本次上报的 weRelationPointId）
     *   - 再把本次 pointId 追加到链尾（供下一次 track 使用）
     *   - 超过 1000 字符时追加 "~wf~【too long】"，不再继续追加
     *   - 每次 App 冷启动时重置（会话级别）
     */
    fun getAndAppendRelationPointId(pointId: String): String {
        val current = relationChain
        when {
            current.length >= RELATION_MAX_LEN -> {
                if (!current.endsWith("${RELATION_SEP}【too long】")) {
                    relationChain = "$current${RELATION_SEP}【too long】"
                }
            }
            current.isBlank() -> relationChain = pointId
            else              -> relationChain = "$current$RELATION_SEP$pointId"
        }
        return current  // 返回追加前的链（本次上报使用）
    }

    /** App 冷启动时重置会话级来源链 */
    fun resetRelationChain() {
        relationChain = ""
    }

    // ─── 内部初始化 ──────────────────────────────────────────

    /** 初始化设备指纹（对应 H5 getCustomerKey） */
    private fun initCustomerKey() {
        val saved = WFEventStorage.getString(ctx, WFEventStorage.KEY_CUSTOMER_KEY)
        customerKey = if (saved.isNotBlank()) {
            saved
        } else {
            UUID.randomUUID().toString().also {
                WFEventStorage.putString(ctx, WFEventStorage.KEY_CUSTOMER_KEY, it)
            }
        }
    }

    /**
     * 初始化新老用户 + 访问次数
     * 对应 H5 的 getAccessInfo() + recordAccessTimes()
     */
    private fun initAccessInfo() {
        val today = today()

        // 首次安装日期（永久存储，用于新老用户判断）
        val firstInstall = WFEventStorage.getString(ctx, WFEventStorage.KEY_FIRST_INSTALL)
        if (firstInstall.isBlank()) {
            WFEventStorage.putString(ctx, WFEventStorage.KEY_FIRST_INSTALL, today)
        }
        val installDate = WFEventStorage.getString(ctx, WFEventStorage.KEY_FIRST_INSTALL)

        // 新老用户：首次安装当天为新用户（1），之后为老用户（2）
        // 对应 H5：dateStr === currentDate ? 1 : 2
        newStatus = if (installDate == today) 1 else 2

        // 访问次数（按天去重，每天只计一次）
        val lastAccessDate = WFEventStorage.getString(ctx, WFEventStorage.KEY_LAST_ACCESS_DATE)
        if (lastAccessDate != today) {
            val times = WFEventStorage.getInt(ctx, WFEventStorage.KEY_ACCESS_TIMES, 0)
            WFEventStorage.putInt(ctx, WFEventStorage.KEY_ACCESS_TIMES, times + 1)
            WFEventStorage.putString(ctx, WFEventStorage.KEY_LAST_ACCESS_DATE, today)
        }
    }

    private fun today(): String =
        SimpleDateFormat(DAY_FORMAT, Locale.getDefault()).format(Date())
}
