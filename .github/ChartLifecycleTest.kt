package com.personal.moneybook

import android.os.ParcelFileDescriptor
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
    private val sample = chartFixture(12)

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
            File(dir,"ready").writeText("1")
            val start = SystemClock.elapsedRealtime()
            while (!File(dir,"go").exists()) {
                check(SystemClock.elapsedRealtime()-start < 45000)
                SystemClock.sleep(100)
            }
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
            SystemClock.sleep(4500)
            repeat(2) {
                repeat(3) { swipe(true, 550); SystemClock.sleep(350) }
                SystemClock.sleep(900)
                repeat(3) { swipe(false, 550); SystemClock.sleep(350) }
                SystemClock.sleep(1700)
            }
            check(bars.get()==1 && rings.get()==1) { "录屏期间图表次数异常" }
            File(dir,"video.csv").writeText("bars,ring\n${bars.get()},${rings.get()}\n")
        }
    }

    @Test fun rapidExit() {
        repeat(12) { cycle ->
            ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                repeat(2) { pass ->
                    if (pass == 1) scenario.recreate()
                    var show by mutableStateOf(true)
                    val mounted = CountDownLatch(1)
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
                                }
                            }
                        }
                    }
                    check(mounted.await(20,TimeUnit.SECONDS))
                    swipe(true,110)
                    scenario.onActivity { show = false }
                    instrumentation.waitForIdleSync()
                    SystemClock.sleep(250)
                    scenario.onActivity { show = true }
                    check(returned.await(20,TimeUnit.SECONDS))
                    if (cycle % 2 == 0) swipe(true,110)
                    // 不主动卸载组合，直接重建或销毁，保留原异常路径。
                }
            }
        }
        File(instrumentation.targetContext.filesDir,"stress.csv").writeText(
            "launch,recreate,close,switch,swipe\n12,12,12,48,36\n")
    }
}
