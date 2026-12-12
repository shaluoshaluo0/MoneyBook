# 架构设计

采用单 Activity + Jetpack Compose + Material 3，MVVM 分层为 UI、ViewModel/状态流、Repository、Room。异步数据使用 Coroutines/Flow。第二阶段由 MoneyBookViewModel 汇合余额、分类和明细数据流，LedgerRepository 在 Room 事务内校验并调用 DAO。当前使用首个可用账本，无账本时创建“我的账本”。

依赖基线：JDK 17、Gradle 8.9、AGP 8.7.3、Kotlin 2.0.21、Compose BOM 2024.12.01、Room 2.6.1、KSP 2.0.21-1.0.28。应用没有网络权限。金额用 Long 最小单位。数据库升级采用显式 Room Migration，禁止 destructive fallback。

后续建议模块边界：账单写入服务、余额/统计领域计算、SAF 文件交换、生物识别适配、Compose 页面。UI 统计状态需统一封装时间范围及筛选器。
