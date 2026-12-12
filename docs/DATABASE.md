# 数据库设计

Room 数据库当前版本 2，沿用版本 1 的四张表。

- `ledgers`：账本名称、币种、归档状态。
- `accounts`：账本、名称、币种、期初余额（最小货币单位）、归档状态。
- `categories`：收支类型、父分类、名称、图标、ARGB 颜色、排序、启用状态。停用保留记录。
- `transactions`：账本、类型、金额 Long、币种、转出账户、可选转入账户/分类、epoch day、备注。

版本 1 已包含 `categories.isActive`。显式迁移 `MIGRATION_1_2` 只创建索引 `index_categories_isActive`，保留原有启停状态及历史引用。构建配置将 Room schema 输出到 `app/schemas`。迁移测试按版本 1 的实体和索引建立独立测试库，检查升级和关闭重开后的记录及余额。

当前由 LedgerRepository 在事务中校验关联关系，未声明数据库外键。转账按一条独立 kind 记录，toAccountId 保存收款账户。AccountDao 根据期初余额和各账户流水计算余额，转出扣减、转入增加。统计功能后续仍须排除转账。

升级必须新增 migration 并保留数据；重要数据恢复需在事务和文件完整性校验后执行。
