package com.webfunny.event.model

import android.os.Build
import android.util.Base64
import com.webfunny.event.core.WFEventConfig
import com.webfunny.event.core.WFEventSession

/**
 * 埋点上报数据模型
 *
 * 字段与 H5 SDK 的 getCustomerInfo() + trackEvent() 组装逻辑完全对应：
 *   - 公共字段由 WFEventSession 提供（设备信息、用户信息、新老用户等）
 *   - 业务字段由调用方通过 params 传入，所有字符串值自动 base64 编码
 */
class WFEventLog(
    config: WFEventConfig,
    val pointId: String,
    params: Map<String, Any>
) {
    // ── 项目标识 ────────────────────────────────────────────
    val projectId: String = config.projectId

    // ── 时间 ────────────────────────────────────────────────
    val weHappenTime: Long = System.currentTimeMillis()

    // ── 设备指纹（内置 ID） ──────────────────────────────────
    val weCustomerKey: String = WFEventSession.customerKey

    // ── 用户信息（base64 编码，对应 H5 getCustomerInfo） ─────
    val weUserId: String   = b64(WFEventSession.userId)
    val weNickname: String = b64(WFEventSession.nickname)
    val weUserType: String = b64(WFEventSession.userType)
    val weUserLabel: String= b64(WFEventSession.userTag)
    val weRemark: String   = b64(WFEventSession.userDes)

    // ── 页面路径 ─────────────────────────────────────────────
    val wePath: String = b64(WFEventSession.currentPage)

    // ── 设备信息（对应 H5 getDeviceInfo） ───────────────────
    val weDeviceName: String = Build.MODEL
    val wePlatform: String   = "android"
    val weOs: String         = "android"
    val weSystem: String     = "android ${Build.VERSION.RELEASE}"
    val weBrowserName: String = ""
    val weBrowserInfo: String = b64("Android/${Build.VERSION.RELEASE} ${Build.MANUFACTURER}/${Build.MODEL}")

    // ── 用户状态 ─────────────────────────────────────────────
    /** 1=新用户（今日首次安装），2=老用户 */
    val weNewStatus: Int = WFEventSession.newStatus

    // ── 来源关系链 ────────────────────────────────────────────
    /** 点位来源链路，用 ~wf~ 拼接，最长 1000 字符 */
    val weRelationPointId: String = b64(WFEventSession.getAndAppendRelationPointId(pointId))

    // ── 业务自定义字段（所有字符串值做 base64） ──────────────
    val extraParams: Map<String, Any> = params.mapValues { (_, v) ->
        if (v is String) b64(v) else v
    }

    /**
     * 转换为 Map，用于 JSON 序列化后上报
     * 对应 H5 的 combineObject 逐步组装最终 params 的过程
     */
    fun toMap(): Map<String, Any> = buildMap {
        put("projectId",        projectId)
        put("pointId",          pointId)
        put("weHappenTime",     weHappenTime)
        put("weCustomerKey",    weCustomerKey)
        put("weUserId",         weUserId)
        put("weNickname",       weNickname)
        put("weUserType",       weUserType)
        put("weUserLabel",      weUserLabel)
        put("weRemark",         weRemark)
        put("wePath",           wePath)
        put("weDeviceName",     weDeviceName)
        put("wePlatform",       wePlatform)
        put("weOs",             weOs)
        put("weSystem",         weSystem)
        put("weBrowserName",    weBrowserName)
        put("weBrowserInfo",    weBrowserInfo)
        put("weNewStatus",      weNewStatus)
        put("weRelationPointId",weRelationPointId)
        // 业务自定义字段覆盖合并（对应 H5 的 combineObject(params, customerInfo)）
        putAll(extraParams)
    }

    companion object {
        /** Base64 编码，对应 H5 的 b64Code() */
        fun b64(str: String): String = try {
            Base64.encodeToString(str.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        } catch (e: Exception) {
            str
        }
    }
}
