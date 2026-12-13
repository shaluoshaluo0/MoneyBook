package com.personal.moneybook

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.DocumentsContract
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.util.UUID

// 每次点击独立注册。只接受当前实例实际发出且系统请求码一致的回调。
abstract class DirectoryHost : ComponentActivity() {
    private class Request(val label: String, val log: (String, Uri?) -> Unit) {
        val id = UUID.randomUUID().toString()
        val start = SystemClock.elapsedRealtime()
        var code: Int? = null
        var raw: ActivityResult? = null
        var launcher: ActivityResultLauncher<*>? = null
        fun event(message: String, uri: Uri? = null) {
            val elapsed = SystemClock.elapsedRealtime() - start
            log("$label #"+id.take(8)+" +"+elapsed+"ms "+message,uri)
        }
    }

    private var active: Request? = null
    internal var selecting by mutableStateOf(false)
        private set

    internal fun <I,O> chooseDirectory(
        label: String, contract: ActivityResultContract<I,O>, input: I,
        log: (String,Uri?) -> Unit, complete: (ActivityResult?) -> Unit
    ) {
        if (active != null || !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            log("$label 忽略重复点击或非前台启动",null)
            return
        }
        val request = Request(label,log)
        active = request
        selecting = true
        request.event("点击，注册独立请求")
        var observing = false
        val observer = LifecycleEventObserver { _,event ->
            if (observing)
                request.event("生命周期 "+event.name)
        }
        lifecycle.addObserver(observer)
        observing = true
        fun finishRequest(result: ActivityResult?) {
            if (active !== request) return
            active = null
            selecting = false
            // 等注册表完成本次分发再移除映射。
            android.os.Handler(mainLooper).post {
                request.launcher?.unregister()
                lifecycle.removeObserver(observer)
                request.event("结束分发，宿主状态 "+lifecycle.currentState)
            }
            complete(result)
        }
        try {
            val launcher = activityResultRegistry.register("tree-"+request.id,contract) { parsed ->
                val raw = request.raw
                if (active !== request || raw == null) {
                    request.event("忽略无匹配系统回传的回调")
                } else {
                    val uri = when (parsed) {
                        is Uri -> parsed
                        is ActivityResult -> parsed.data?.data
                        else -> null
                    }
                    request.event("选择器回调 请求码 "+request.code+" 结果 "+raw.resultCode,uri)
                    finishRequest(if (raw.resultCode == RESULT_OK && uri != raw.data?.data) null else raw)
                }
            }
            request.launcher = launcher
            request.event("调用 launch 一次")
            launcher.launch(input)
        } catch (e: Exception) {
            request.event("启动失败 "+e.javaClass.simpleName)
            finishRequest(null)
        }
    }

    @Suppress("DEPRECATION")
    @Deprecated("仅观测 AndroidX 实际发出的系统请求")
    override fun startActivityForResult(intent: Intent, requestCode: Int, options: Bundle?) {
        val request = active
        if (request != null && intent.action == Intent.ACTION_OPEN_DOCUMENT_TREE) {
            check(request.code == null)
            request.code = requestCode
            request.event("系统启动 请求码 $requestCode "+intent.action+" flags="+intent.flags+
                " 初始URI="+intent.hasExtra(DocumentsContract.EXTRA_INITIAL_URI)+
                " data="+(intent.data != null)+" extras="+intent.extras?.keySet().orEmpty()+
                " 解析组件="+intent.resolveActivity(packageManager)?.flattenToShortString())
        }
        super.startActivityForResult(intent,requestCode,options)
    }

    @Suppress("DEPRECATION")
    @Deprecated("记录原始请求码后交给 AndroidX 分发")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val request = active
        if (request != null) {
            if (request.code == requestCode && request.raw == null) {
                request.raw = ActivityResult(resultCode,data)
                request.event("系统回传 请求码 $requestCode 结果 $resultCode flags="+(data?.flags ?: 0),data?.data)
            } else request.event("非本次或重复回传 请求码 $requestCode")
        }
        super.onActivityResult(requestCode,resultCode,data)
    }

    override fun onDestroy() {
        active?.let {
            it.event("宿主销毁，请求作废，重建后需重新选择")
            it.launcher?.unregister()
        }
        active = null
        super.onDestroy()
    }
}
