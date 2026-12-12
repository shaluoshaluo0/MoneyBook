# 数据库设计

Room 数据库目标版本 3，沿用版本 1 的四张表。

- `ledgers`：账本名称、币种、归档状态。
- `accounts`：账本、名称、币种、期初余额（最小货币单位）、归档状态。
- `categories`：收支类型、父分类、名称、图标、ARGB 颜色、排序、启用状态。停用保留记录。
- `transactions`：账本、类型、金额 Long、币种、转出账户、可选转入账户/分类、本地日序数、可空日内秒数 secondOfDay、备注。

版本 1 已包含 `categories.isActive`。显式迁移 `MIGRATION_1_2` 只创建索引 `index_categories_isActive`，保留原有启停状态及历史引用。构建配置将 Room schema 输出到 `app/schemas`。迁移测试按版本 1 的实体和索引建立独立测试库，检查升级和关闭重开后的记录及余额。

版本 2→3 在原表执行 `ALTER TABLE transactions ADD COLUMN secondOfDay INTEGER`。本地日历日不转换为其他时区，日内秒数范围 0 至 86399。时间未知的旧记录保留 NULL，同日排在已知时间之后，同秒按编号降序。分类沿用原有 icon 和 colorArgb，未自定义时按名称映射或回退通用图标。历史一级分类即使已有子分类也能原样保存。新记录要求选择有效叶子。

当前由 LedgerRepository 在事务中校验关联关系，未声明数据库外键。转账按一条独立 kind 记录，toAccountId 保存收款账户。AccountDao 根据期初余额和各账户流水计算余额，转出扣减、转入增加。统计功能后续仍须排除转账。

升级必须新增 migration 并保留数据；重要数据恢复需在事务和文件完整性校验后执行。
