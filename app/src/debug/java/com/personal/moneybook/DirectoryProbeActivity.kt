package com.personal.moneybook

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.time.LocalTime

@Composable
internal fun DirectoryProbeEntry() {
    val context = LocalContext.current
    OutlinedButton({ context.startActivity(Intent(context,DirectoryProbeActivity::class.java)) },
        Modifier.fillMaxWidth()) { Text("目录选择对照测试") }
}

// 只在调试源集存在。没有账本、设置或 ContentResolver 依赖。
class DirectoryProbeActivity : DirectoryHost() {
    private var report by mutableStateOf("")
    private var events by mutableStateOf("")

    private fun record(event: String, uri: Uri?) {
        val tag = uri?.let {
            java.security.MessageDigest.getInstance("SHA-256").digest(it.toString().toByteArray())
                .take(6).joinToString("",prefix=" #") { byte -> "%02x".format(byte) }
        }.orEmpty()
        val line = LocalTime.now().toString().take(12)+" "+event+tag
        events = (events+line+"\n").takeLast(8000)
    }

    private fun display(mode: String, result: ActivityResult?) {
        val code = when (result?.resultCode) {
            RESULT_OK -> "RESULT_OK (-1)"
            RESULT_CANCELED -> "RESULT_CANCELED (0)"
            null -> "启动失败或结果不匹配"
            else -> result.resultCode.toString()
        }
        report = "方案 $mode · $code\nURI："+(result?.data?.data?.toString() ?: "无")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) {
            events = savedInstanceState.getString("events").orEmpty()
            record("页面重建，旧请求已作废，请重新点击。",null)
        }
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("目录选择对照测试",style=MaterialTheme.typography.headlineSmall)
                        Text("不保存目录，不申请持久授权。打开后先等待 5 秒，再尝试浏览或取消。")
                        Button({
                            report = ""
                            chooseDirectory("A",ActivityResultContracts.OpenDocumentTree(),null,::record) {
                                display("A",it)
                            }
                        },enabled = !selecting) { Text("方案 A · 标准目录选择器") }
                        Button({
                            report = ""
                            chooseDirectory("B",ActivityResultContracts.StartActivityForResult(),
                                Intent(Intent.ACTION_OPEN_DOCUMENT_TREE),::record) { display("B",it) }
                        },enabled = !selecting) { Text("方案 B · 直接启动系统请求") }
                        if (report.isNotEmpty()) SelectionContainer { Text(report) }
                        Text("仅本页显示完整 URI，分享截图前请遮挡私人路径。")
                        Row {
                            TextButton({ report = ""; events = "" },enabled = !selecting) { Text("清空对照记录") }
                            TextButton({ onBackPressedDispatcher.onBackPressed() }) { Text("返回数据管理") }
                        }
                        SelectionContainer { Text(events,style=MaterialTheme.typography.bodySmall) }
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        record("保存页面状态",null)
        outState.putString("events",events)
        super.onSaveInstanceState(outState)
    }
}
