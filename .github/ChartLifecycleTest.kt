package com.personal.moneybook

import android.os.ParcelFileDescriptor
import android.graphics.Bitmap
import android.view.PixelCopy
import android.os.Handler
import android.os.Looper
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.Executors
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.time.YearMonth
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Test

// 只在隔离的录屏与销毁检查任务中编译。使用系统帧时钟，避免测试时钟快进。
class ChartLifecycleTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val sample = chartFixture(18).let { data ->
        val labels = listOf("通讯","教育","宠物","数码","运动","社交")
        data.copy(categories = data.categories.map { category ->
            if (category.id in 13L..18L) category.copy(name = labels[category.id.toInt()-13]) else category
        })
    }

    private fun swipe(up: Boolean, duration: Int) {
        val bounds = instrumentation.targetContext.resources.displayMetrics
        val x = bounds.widthPixels / 3
        val low = bounds.heightPixels * 84 / 100
        val high = bounds.heightPixels * 20 / 100
        val (a,b) = if (up) low to high else high to low
        val pipe = instrumentation.uiAutomation.executeShellCommand("input swipe $x $a $x $b $duration")
        ParcelFileDescriptor.AutoCloseInputStream(pipe).use { it.readBytes() }
    }

    @Test fun video() {
        val dir = instrumentation.targetContext.filesDir
        val bars = AtomicInteger()
        val rings = AtomicInteger()
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            instrumentation.waitForIdleSync()
            val recording = AtomicBoolean(true)
            val executor = Executors.newSingleThreadExecutor()
            val window = arrayOfNulls<android.view.Window>(1)
            scenario.onActivity { window[0] = it.window }
            val frames = File(dir,"frames").apply { mkdirs() }
            val drawing = CountDownLatch(1)
            val capture = executor.submit<Int> {
                check(drawing.await(30,TimeUnit.SECONDS))
                val bitmap = Bitmap.createBitmap(720,1560,Bitmap.Config.ARGB_8888)
                val handler = Handler(Looper.getMainLooper())
                var count = 0
                try {
                    while (recording.get()) {
                        val result = AtomicInteger(-1)
                        val done = CountDownLatch(1)
                        PixelCopy.request(checkNotNull(window[0]),bitmap,{ code ->
                            result.set(code)
                            done.countDown()
                        },handler)
                        check(done.await(8,TimeUnit.SECONDS))
                        if (result.get() == PixelCopy.SUCCESS) {
                            val time = SystemClock.elapsedRealtimeNanos()
                            File(frames,"$time.jpg").outputStream().buffered().use {
                                check(bitmap.compress(Bitmap.CompressFormat.JPEG,95,it))
                            }
                            count++
                        } else {
                            check(result.get() == PixelCopy.ERROR_SOURCE_NO_DATA)
                        }
                        SystemClock.sleep(35)
                    }
                } finally { bitmap.recycle() }
                count
            }
            try {
                scenario.onActivity { activity ->
                    activity.setContent {
                        CompositionLocalProvider(LocalChartStart provides { name ->
                            if (name == "bars") bars.incrementAndGet() else rings.incrementAndGet()
                            Unit
                        }, LocalDragonTheme provides true) {
                            MaterialTheme(colorScheme = bookColors(false)) { StatisticsPage(sample,chartDay) {} }
                        }
                    }
                }
                drawing.countDown()
                SystemClock.sleep(4500)
                repeat(2) {
                    repeat(3) { swipe(true, 550); SystemClock.sleep(350) }
                    SystemClock.sleep(900)
                    repeat(3) { swipe(false, 550); SystemClock.sleep(350) }
                    SystemClock.sleep(1700)
                }
            } finally {
                recording.set(false)
                executor.shutdown()
                check(capture.get(15, TimeUnit.SECONDS) >= 50)
            }
            check(bars.get()==1 && rings.get()==1) { "录屏期间图表次数异常" }
            File(dir,"video.csv").writeText("bars,ring\n${bars.get()},${rings.get()}\n")
        }
    }

    @Test fun rapidExit() {
        var restoredSwipes = 0
        repeat(12) { cycle ->
            ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                repeat(2) { pass ->
                    if (pass == 1) scenario.recreate()
                    var show by mutableStateOf(true)
                    val mounted = CountDownLatch(1)
                    val entries = CountDownLatch(1)
                    val returned = CountDownLatch(1)
                    scenario.onActivity { activity ->
                        activity.setContent {
                            MaterialTheme {
                                if (show) {
                                    CompositionLocalProvider(LocalChartStart provides { name ->
                                        if (name == "bars") {
                                            if (mounted.count > 0L) mounted.countDown() else returned.countDown()
                                        }
                                    }) { StatisticsPage(sample,chartDay) {} }
                                } else {
                                    EntriesPage(sample,YearMonth.from(chartDay),{},Modifier,{},{})
                                    SideEffect { entries.countDown() }
                                }
                            }
                        }
                    }
                    // 重建会保留 LazyColumn 的滚动位置，离屏图表不会启动。先返回顶部再核对。
                    if (pass == 1 && !mounted.await(2,TimeUnit.SECONDS)) {
                        repeat(3) {
                            swipe(false, 280)
                            restoredSwipes++
                            SystemClock.sleep(400)
                        }
                    }
                    check(mounted.await(60,TimeUnit.SECONDS)) { "图表未进入视口，轮次 $cycle 阶段 $pass" }
                    swipe(true,110)
                    scenario.onActivity { show = false }
                    check(entries.await(20,TimeUnit.SECONDS)) { "明细未挂载 $cycle/$pass" }
                    scenario.onActivity { show = true }
                    check(returned.await(20,TimeUnit.SECONDS)) { "返回统计未触发 $cycle/$pass" }
                    if (cycle % 2 == 0) swipe(true,110)
                    // 不主动卸载组合，直接重建或销毁，保留原异常路径。
                }
            }
        }
        File(instrumentation.targetContext.filesDir,"stress.csv").writeText(
            "launch,recreate,close,switch,swipe,restoredSwipes\n12,12,12,48,36,$restoredSwipes\n")
    }
}
