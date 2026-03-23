package com.webfunny.event.core

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * 埋点数据批量上报核心
 *
 * 对应 H5 的 TaskQueue + Report 两个类的合并实现：
 *   - 内存队列（对应 TaskQueue.queues）
 *   - 满 maxQueueSize 条或定时器到期触发批量上报（对应 TaskQueue.fireTasks）
 *   - POST JSON 数组到 wfEvent/upLogs，请求头带 wf-signature（对应 Report.sendByXhr）
 *   - 上报失败时持久化到本地文件，下次启动重试（对应 App 前台时 finallyFireTasks 兜底）
 */
object WFEventUploader {

    private const val TAG = "WFEventUploader"
    private const val RETRY_FILE = "wf_event_retry.json"

    private lateinit var config: WFEventConfig
    private lateinit var appContext: Context

    private val queue = CopyOnWriteArrayList<Map<String, Any>>()
    private val executor = Executors.newSingleThreadScheduledExecutor()

    fun init(context: Context, cfg: WFEventConfig) {
        appContext = context.applicationContext
        config = cfg

        executor.scheduleWithFixedDelay(
            { flush() },
            cfg.flushIntervalMs,
            cfg.flushIntervalMs,
            TimeUnit.MILLISECONDS
        )

        executor.execute { retryPendingLogs() }
    }

    /** 加入内存队列（对应 H5 TaskQueue.addTask） */
    fun enqueue(log: Map<String, Any>) {
        queue.add(log)
        if (queue.size >= config.maxQueueSize) {
            executor.execute { flush() }
        }
    }

    /** 立即刷新（App 进入后台 / 心跳触发时调用，对应 H5 TaskQueue.fireTasks） */
    fun flushNow() {
        executor.execute { flush() }
    }

    // ─── 内部实现 ────────────────────────────────────────────────

    @Synchronized
    private fun flush() {
        if (queue.isEmpty()) return
        val batch = queue.toList()
        queue.clear()
        upload(batch)
    }

    private fun upload(logs: List<Map<String, Any>>) {
        try {
            val jsonArray = JSONArray()
            logs.forEach { jsonArray.put(JSONObject(it)) }
            val bodyStr = jsonArray.toString()
            val body = bodyStr.toByteArray(Charsets.UTF_8)

            val signature = WFSignature.generate(
                storedSignature = WFEventStorage.getString(appContext, WFEventStorage.KEY_SIGNATURE),
                projectId       = config.projectId
            )

            // ── 上报前打印完整请求信息（始终打印，便于调试）──────────────
            Log.d(TAG, "┌─────────── WFEvent 上报请求 ───────────────")
            Log.d(TAG, "│ URL     : ${config.uploadUrl}")
            Log.d(TAG, "│ Method  : POST")
            Log.d(TAG, "│ Headers : Content-Type=application/json;charset=UTF-8")
            if (signature.isNotBlank()) {
                Log.d(TAG, "│          wf-signature=$signature")
            }
            Log.d(TAG, "│ 条数    : ${logs.size}")
            Log.d(TAG, "│ Body    : $bodyStr")
            Log.d(TAG, "└────────────────────────────────────────────")

            val conn = (URL(config.uploadUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json;charset=UTF-8")
                if (signature.isNotBlank()) {
                    setRequestProperty("wf-signature", signature)
                }
                doOutput = true
                connectTimeout = 10_000
                readTimeout    = 10_000
            }
            conn.outputStream.use { it.write(body) }
            val code = conn.responseCode

            // 读取响应体（便于判断 404 的具体原因）
            val responseBody = try {
                if (code in 200..299) conn.inputStream.bufferedReader().readText()
                else conn.errorStream?.bufferedReader()?.readText() ?: ""
            } catch (e: Exception) { "" }
            conn.disconnect()

            Log.d(TAG, "◆ 上报响应：状态码=$code  body=$responseBody")

            if (code !in 200..299) saveToDisk(logs)
        } catch (e: Exception) {
            Log.e(TAG, "上报失败：${e.message}")
            saveToDisk(logs)
        }
    }

    private fun saveToDisk(logs: List<Map<String, Any>>) {
        try {
            val arr = JSONArray()
            logs.forEach { arr.put(JSONObject(it)) }
            File(appContext.cacheDir, RETRY_FILE).writeText(arr.toString())
        } catch (e: Exception) {
            if (config.setting.debugLog) Log.e(TAG, "持久化失败：${e.message}")
        }
    }

    private fun retryPendingLogs() {
        try {
            val file = File(appContext.cacheDir, RETRY_FILE)
            if (!file.exists()) return
            val content = file.readText()
            file.delete()
            val arr = JSONArray(content)
            val logs = (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                obj.keys().asSequence().associateWith { key -> obj.get(key) }
            }
            upload(logs)
        } catch (e: Exception) {
            if (config.setting.debugLog) Log.e(TAG, "重试失败：${e.message}")
        }
    }
}
