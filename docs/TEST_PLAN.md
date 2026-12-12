# 测试计划

阶段一当前仅有金额以整数最小单位表达的基础 JVM 测试，尚未执行（本机无 JDK/Gradle）。GitHub Actions 配置执行 `testDebugUnitTest`、`lintDebug` 和 `assembleDebug`，并上传测试与 Lint 报告；待首次在线运行验证。后续测试覆盖：金额精度；日期首尾、闰年、跨年；分类父子去重；多分类组合；同比/环比及零分母；转账不计收支；账户余额；CSV BOM/中文/引号/换行及往返一致性；重复检测；Room migration；备份恢复完整性。

测试层次：领域纯 JVM 单元测试、Room 内存数据库测试、Compose UI 测试、真机 SAF/生物识别验收。不得以未执行测试宣称通过。
