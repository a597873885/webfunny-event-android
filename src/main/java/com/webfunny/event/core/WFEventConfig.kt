package com.webfunny.event.core

// ─── 嵌套配置类 ────────────────────────────────────────────────────────────────

/**
 * 全埋点预置点位 ID 配置
 * 对应 H5 initEvent 中的 initPoints 字段
 */
data class WFInitPoints(
    /** 心跳点位 ID */
    val heatBeat: Int  = 0,
    /** 停留点位 ID（Android 对应 Activity pause） */
    val mouseStop: Int = 0,
    /** 点击点位 ID */
    val click: Int     = 0,
    /** 浏览记录点位 ID */
    val browsing: Int  = 0
)

/**
 * 心跳子配置
 * 对应 H5 setting.heartBeat
 */
data class WFHeartBeatSetting(
    /** 心跳开关，true=开，false=关 */
    val enable: Boolean = true,
    /** 心跳间隔，单位：秒；有效枚举值：5 / 15 / 30 / 60，其他值自动回退为 15 */
    val gap: Int = 15
) {
    /** 规范化后的有效间隔（秒） */
    val validGap: Int get() = when (gap) {
        5, 15, 30, 60 -> gap
        else -> 15
    }
    /** 转为毫秒，供内部定时器使用 */
    internal val gapMs: Long get() = validGap * 1_000L
}

/**
 * SDK 行为设置
 * 对应 H5 initEvent 中的 setting 字段
 */
data class WFSetting(
    val heartBeat: WFHeartBeatSetting = WFHeartBeatSetting(),
    /** 是否打印 SDK 调试日志（不对外暴露，仅供开发阶段使用） */
    val debugLog: Boolean = false
)

// ─── 主配置类 ──────────────────────────────────────────────────────────────────

/**
 * Webfunny 埋点 SDK 初始化配置
 *
 * 风格与 H5 SDK 的 WfEvent.initEvent({...}) 完全对齐：
 *
 *   WFEvent.initEvent(
 *       WFEventConfig(
 *           webfunnyDomain  = "https://your-server.com/",
 *           projectId       = "event_20250312_153829902",
 *           env             = "pro",
 *           projectVersion  = "1.0.0",
 *           initPoints      = WFInitPoints(heatBeat=9, mouseStop=10, click=11, browsing=13),
 *           setting         = WFSetting(
 *               heartBeat = WFHeartBeatSetting(enable=true, gap=15)
 *           )
 *       )
 *   )
 */
data class WFEventConfig(

    /** 上报服务域名，末尾斜杠可选，如：https://monitor.example.com/ */
    val webfunnyDomain: String,

    /** 埋点项目 ID，在 Webfunny 事件分析控制台创建项目后获取 */
    val projectId: String,

    /** 当前环境标识，可选：dev / sit / stag / pro（默认 pro） */
    val env: String = "pro",

    /** 应用版本号（默认 1.0.0） */
    val projectVersion: String = "1.0.0",

    /** 全埋点预置点位 ID（参考 H5 initPoints） */
    val initPoints: WFInitPoints = WFInitPoints(),

    /** SDK 行为配置（心跳、调试日志等） */
    val setting: WFSetting = WFSetting()

) {
    private val domain get() = webfunnyDomain.trimEnd('/')

    /** 初始化配置接口完整地址 */
    internal val initCfUrl: String get() = "$domain/wfEvent/initCf"

    /** 埋点数据批量上报接口完整地址 */
    internal val uploadUrl: String get() = "$domain/wfEvent/upEvents"

    /** 内部：队列最大条数（固定 20，与 H5 保持一致） */
    internal val maxQueueSize: Int = 20

    /** 内部：定时刷新间隔（固定 8s，与 H5 task queue 节奏对齐） */
    internal val flushIntervalMs: Long = 8_000L
}
