# CSV 格式与数据交换

导出采用 UTF-8 BOM、逗号分隔、双引号转义（字段内 `"` 写为 `""`），支持含逗号、引号和换行字段。导入/导出经 Android Storage Access Framework，不申请存储权限。

建议模板列：`id,type,amount,currency,date,ledger,account,to_account,category,parent_category,note`。金额以十进制主单位文本导入后按币种精度校验并转换为 Long；不得浮点舍入。日期格式 `yyyy-MM-dd`。转账用 `type=transfer`、amount 为正值、account/to_account 分别为转出/转入账户，不作为收入或支出。导入需预览、字段映射、重复检测、逐行错误报告；全批校验成功后事务写入，失败不得污染已有数据。完整备份恢复需校验格式和完整性。当前未实现。
