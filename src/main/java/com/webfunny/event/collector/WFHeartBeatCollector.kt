package com.webfunny.event.collector

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.webfunny.event.core.WFEventConfig
import com.webfunny.event.core.WFEventSession
import com.webfunny.event.core.WFEventUploader
import com.webfunny.event.model.WFEventLog

class WFHeartBeatCollector(
    private val app: Application,
    private val config: WFEventConfig
) {
    private val TAG = "WFHeartBeat"
    private val handler = Handler(Looper.getMainLooper())
    private var staySeconds = 0
    private var isRunning = false

    private val tickRunnable = object : Runnable {
        override fun run() {
            if (!isRunning) return
            staySeconds++
            if (staySeconds * 1000L >= config.setting.heartBeat.gapMs) {
                onHeartBeat()
                staySeconds = 0
            }
            handler.postDelayed(this, 1_000L)
        }
    }

    fun install() {
        app.registerActivityLifecycleCallbacks(lifecycleCallbacks)
    }

    private fun start() {
        if (isRunning) return
        isRunning = true
        handler.postDelayed(tickRunnable, 1_000L)
    }

    private fun stop() {
        isRunning = false
        handler.removeCallbacks(tickRunnable)
        WFEventUploader.flushNow()
        staySeconds = 0
    }

    private fun onHeartBeat() {
        val pointId = config.initPoints.heatBeat

        if (pointId == 0) {
            Log.w(TAG, "initPoints.heatBeat 未配置（=0），跳过心跳事件，仅 flush 队列")
            WFEventUploader.flushNow()
            return
        }

        val params = mapOf(
            "wePageTitle" to WFEventSession.currentPage,
            "stayTime"    to staySeconds
        )

        try {
            val log = WFEventLog(config, pointId.toString(), params)
            val logMap = log.toMap()

            Log.d(TAG, "┌─────────── 心跳事件上报 ───────────────────")
            Log.d(TAG, "│ pointId  : $pointId")
            Log.d(TAG, "│ 停留时间 : ${staySeconds}s")
            Log.d(TAG, "│ 当前页面 : ${WFEventSession.currentPage}")
            logMap.entries.forEach { (k, v) ->
                Log.d(TAG, "│   $k = $v")
            }
            Log.d(TAG, "└────────────────────────────────────────────")

            WFEventUploader.enqueue(logMap)
        } catch (e: Exception) {
            Log.e(TAG, "心跳事件构建失败：${e.message}")
        }

        WFEventUploader.flushNow()
    }

    private val lifecycleCallbacks = object : Application.ActivityLifecycleCallbacks {
        override fun onActivityResumed(activity: Activity) {
            WFEventSession.currentPage = activity.javaClass.simpleName
            Log.d(TAG, "页面进入：${activity.javaClass.simpleName}，心跳计时开始（gap=${config.setting.heartBeat.validGap}s）")
            start()
        }

        override fun onActivityPaused(activity: Activity) {
            Log.d(TAG, "页面离开：${activity.javaClass.simpleName}，已停留 ${staySeconds}s")
            stop()
        }

        override fun onActivityCreated(a: Activity, b: Bundle?) {}
        override fun onActivityStarted(a: Activity) {}
        override fun onActivityStopped(a: Activity) {}
        override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
        override fun onActivityDestroyed(a: Activity) {}
    }
}
