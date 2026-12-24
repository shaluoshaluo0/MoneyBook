package com.personal.moneybook

import android.os.Debug
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.view.FrameMetrics
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.personal.moneybook.data.*
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Rule
import org.junit.Test

// 同一台临时模拟器的方向性数据，不以软件渲染帧率判定真机是否达标。
class ScrollProfileTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun sample() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val out = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir") ?: return
        val file = File(out, "scroll.csv")
        file.parentFile?.mkdirs()
        file.writeText("rows,theme,stats,readyMs,pssKiB,frames,medianUs,p95Us,overDeadline,lostReports,gc\n")
        val date = LocalDate.of(2026, 6, 30)
        val categories = (1L..30L).map { CategoryEntity(it,"分类$it","expense") }
        val host = rule.runOnUiThread {
            android.widget.FrameLayout(rule.activity).also { rule.activity.setContentView(it) }
        }
        val thread = HandlerThread("FrameMetrics").apply { start() }
        val window = rule.activity.window
        val device = instrumentation.uiAutomation
        val bounds = rule.activity.resources.displayMetrics
        val x = bounds.widthPixels / 2
        val low = bounds.heightPixels * 4 / 5
        val high = bounds.heightPixels * 2 / 5
        fun drag(from: Int, to: Int) {
            val pipe = device.executeShellCommand("input swipe $x $from $x $to 260")
            android.os.ParcelFileDescriptor.AutoCloseInputStream(pipe).use { it.readBytes() }
            rule.waitForIdle()
        }
        fun gc() = Debug.getRuntimeStat("art.gc.gc-count")?.toIntOrNull() ?: 0
        try {
            for (count in listOf(1000,10000,50000,100000)) {
                val sample = DashboardState(ledgerId = 1, categories = categories, loading = false,
                    transactions = List(count) { i ->
                        TransactionRow(i+1L,"expense",i+100L,"CNY",1,i%30+1L,
                            date.toEpochDay() - i*30/count,"测试","现金",null,3600)
                    })
                for (mode in 0..2) for (report in listOf(false,true)) {
                    // 各档独立挂载和销毁，避免跨样本复用同一组合的槽表。
                    rule.waitForIdle()
                    val start = SystemClock.elapsedRealtime()
                    val view = rule.runOnUiThread {
                        ComposeView(host.context).also { scene ->
                            scene.setContent {
                                CompositionLocalProvider(LocalDragonTheme provides (mode == 0)) {
                                    MaterialTheme(colorScheme = bookColors(mode == 2)) {
                                        if (report) StatisticsPage(sample, date) {}
                                        else EntriesPage(sample, YearMonth.from(date), {}, Modifier, {}, {}, onAdd = {})
                                    }
                                }
                            }
                            host.addView(scene)
                        }
                    }
                    try {
                        rule.waitUntil(30000) {
                            rule.onAllNodesWithTag(if (report) "bars" else "bill_1").fetchSemanticsNodes().isNotEmpty()
                        }
                        rule.waitForIdle()
                        val ready = SystemClock.elapsedRealtime() - start
                        SystemClock.sleep(500)
                        val pss = Debug.getPss()
                        val frames = ConcurrentLinkedQueue<Long>()
                        val late = AtomicInteger()
                        val lost = AtomicInteger()
                        val listener = Window.OnFrameMetricsAvailableListener { _, f, dropped ->
                            val duration = f.getMetric(FrameMetrics.TOTAL_DURATION)
                            val deadline = if (android.os.Build.VERSION.SDK_INT >= 31) f.getMetric(FrameMetrics.DEADLINE) else 0L
                            if (deadline > 0 && duration > deadline) late.incrementAndGet()
                            lost.addAndGet(dropped)
                            frames.add(duration / 1000)
                        }
                        val before = gc()
                        rule.runOnUiThread { window.addOnFrameMetricsAvailableListener(listener, Handler(thread.looper)) }
                        try {
                            drag(low,high)
                            drag(high,low)
                            SystemClock.sleep(350)
                        } finally {
                            rule.runOnUiThread { window.removeOnFrameMetricsAvailableListener(listener) }
                        }
                        val times = frames.sorted()
                        check(times.isNotEmpty())
                        file.appendText(listOf(count,mode,report,ready,pss,times.size,times[times.size/2],
                            times[(times.size*95-1)/100],late.get(),lost.get(),gc()-before).joinToString(",")+"\n")
                    } finally {
                        rule.runOnUiThread {
                            host.removeView(view)
                            check(!view.hasComposition)
                        }
                        rule.waitForIdle()
                    }
                }
            }
        } finally {
            thread.quitSafely()
            thread.join(5000)
            check(!thread.isAlive)
        }
    }
}
