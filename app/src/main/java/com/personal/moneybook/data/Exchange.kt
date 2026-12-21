package com.personal.moneybook.data

import androidx.room.withTransaction
import java.time.LocalDateTime
import java.time.ZoneId
import java.math.BigInteger

data class Snapshot(
    val ledgers: List<LedgerEntity>, val accounts: List<AccountEntity>, val categories: List<CategoryEntity>,
    val bills: List<TransactionEntity>, val batches: List<ImportBatch>, val sources: List<TransactionOrigin>,
    val wallets: List<AccountOrigin>, val labels: List<CategoryOrigin>, val prefs: Preferences, val recurring: List<RecurringBill> = emptyList()
)

data class Preview(
    val before: Snapshot, val batch: ImportBatch, val accounts: List<AccountEntity>,
    val categories: List<CategoryEntity>, val bills: List<TransactionEntity>, val lines: List<String>,
    val duplicateCount: Int, val totals: String, val corrections: Int
) {
    fun summary() = batch.summary() + if (corrections > 0) "\n已自动修正金额正负号 $corrections 笔" else ""
}

fun ImportBatch.summary() = "$fileName · $template · 账本 $ledgerId\n" +
    LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(createdAt),ZoneId.systemDefault()).withNano(0) +
    "\n共 $total 笔，导入 $imported 笔，收入 $income，支出 $expense\n跳过零额 $zeros，重复 $duplicates，错误 $errors" +
    "\n新建账户 $accounts，一级分类 $parents，二级分类 $children"

class Exchange(internal val db: MoneyBookDatabase) {
    private val dao = db.exchangeDao()
    suspend fun snapshot() = db.withTransaction {
        Snapshot(dao.ledgers(),dao.accounts(),db.categoryDao().getAll(),dao.bills(),
            dao.batches(),dao.sources(),dao.wallets(),dao.labels(),dao.settings() ?: Preferences(),db.recurringDao().all())
    }

    suspend fun preview(
        ledger: Long, name: String, rows: List<BillCsv.Record>, mapping: Map<String,Int>,
        monthFirst: Boolean?, excel: Boolean?, keep: Boolean, own: Boolean,
        aliases: Map<List<String>,String> = emptyMap()
    ): Preview {
        val before = snapshot()
        require(before.ledgers.any { it.id == ledger && !it.isArchived }) { "账本不可用" }
        val short = "币种" !in mapping
        val header = if (short) BillCsv.simple else BillCsv.standard
        require(mapping.keys == header.toSet() && mapping.values.distinct().size == header.size &&
            mapping.values.all { it in rows.first().fields.indices }) { "请补齐字段且不要重复映射" }
        val accounts = before.accounts.filter { it.ledgerId == ledger }.groupBy { it.name to it.currencyCode }
        val categories = before.categories.associateBy { Triple(it.kind,it.parentId,it.name) }
        val newAccounts = linkedMapOf<Pair<String,String>,AccountEntity>()
        val newCats = linkedMapOf<Triple<String,Long?,String>,CategoryEntity>()
        val seen = before.bills.filter { it.ledgerId == ledger }.mapTo(hashSetOf()) { it.copy(id=0,secondOfDay=it.secondOfDay ?: 0) }
        val accepted = mutableListOf<TransactionEntity>()
        val lines = mutableListOf<String>()
        var zeros = 0
        var duplicates = 0
        var errors = 0
        var corrections = 0
        var unresolved = false
        var order = before.categories.maxOfOrNull { it.sortOrder } ?: 0
        // 同一天的流水常连续出现，只复用本次预览中上一条成功解析的日期。
        var lastDate: Pair<String, java.time.LocalDateTime>? = null
        for (i in 1 until rows.size) {
            val row = rows[i]
            fun field(key: String) = row.fields[mapping.getValue(key)]
            fun text(key: String) = if (own) BillCsv.restore(field(key)) else field(key)
            val original = "第 "+row.line+" 行 "+row.fields.joinToString(" | ")+"\n"
            try {
                require(row.fields.size == rows.first().fields.size) { "列数不符" }
                val rawDate = field("日期时间")
                val time = lastDate?.takeIf { it.first == rawDate }?.second
                    ?: BillCsv.date(rawDate,monthFirst,excel).also { lastDate = rawDate to it }
                val currency = if (short) "CNY" else field("币种").trim().uppercase()
                val (amount, corrected) = BillCsv.importAmount(field("金额"),currency,if (short) null else field("类型").trim())
                if (amount == 0L) {
                    zeros++
                    lines.add(original+"零金额")
                    continue
                }
                val kind = if (amount > 0) "income" else "expense"
                val wallet = if (short) "钱包" else text("账户").trim()
                val parent = text("一级分类").trim()
                val child = if (short) "" else text("二级分类").trim()
                require(wallet.isNotBlank() && parent.isNotBlank()) { "缺少账户或一级分类" }
                val key = (aliases[listOf("账户",currency,wallet)] ?: wallet) to currency
                val matches = accounts[key].orEmpty()
                require(matches.size <= 1) { "存在同名同币种账户，请先改名" }
                val account = matches.firstOrNull() ?: newAccounts.getOrPut(key) {
                    AccountEntity(-1L-newAccounts.size,ledger,key.first,currency)
                }
                fun category(label: String, root: Long?, path: List<String>): Long {
                    val mapped = aliases[path] ?: label
                    val index = Triple(kind,root,mapped)
                    return (categories[index] ?: newCats.getOrPut(index) {
                        CategoryEntity(-1L-newCats.size,mapped,kind,root,sortOrder=++order)
                    }).id
                }
                val path = listOf(kind,parent)
                val root = category(parent,null,path)
                val id = if (child.isEmpty()) root else category(child,root,path+child)
                val bill = TransactionEntity(0,ledger,kind,kotlin.math.abs(amount),currency,account.id,id,
                    time.toLocalDate().toEpochDay(),text("备注"),time.toLocalTime().toSecondOfDay())
                val duplicate = !seen.add(bill)
                if (duplicate) duplicates++
                if (!duplicate || keep) {
                    accepted.add(bill)
                    if (corrected) corrections++
                }
                val direction = if (amount > 0) "收入" else "支出"
                lines.add(original+"$time · $direction · "+account.name+" · $currency "+MoneyAmount.format(amount,currency)+
                    (if (corrected) " · 已修正正负号" else "")+
                    (if (duplicate) " · 疑似重复" else ""))
            } catch (e: Exception) {
                errors++
                val reason = when (e) {
                    is java.time.DateTimeException -> "日期或时间无效"
                    is ArithmeticException -> "金额溢出或小数精度过高"
                    else -> e.message ?: "数据无效"
                }
                if (reason.startsWith("请选择")) unresolved = true
                lines.add(original+"错误：$reason")
            }
        }
        require(!unresolved) { "请先选择歧义日期顺序或 Excel 日期系统，再预览" }
        val income = accepted.count { it.kind == "income" }
        val parents = newCats.values.count { it.parentId == null }
        val batch = ImportBatch(0,System.currentTimeMillis(),name,if (short) "简易" else "标准",ledger,
            rows.size-1,accepted.size,income,accepted.size-income,zeros,if (keep) 0 else duplicates,errors,
            newAccounts.size,parents,newCats.size-parents,false)
        val totals = accepted.groupBy { it.currencyCode }.map { (code, group) ->
            fun total(kind: String) = group.filter { it.kind == kind }.fold(BigInteger.ZERO) { sum,b -> sum+b.amountMinor.toBigInteger() }
            fun format(n: BigInteger) = n.toBigDecimal(MoneyAmount.scale(code)).toPlainString()
            val plus = total("income")
            val minus = total("expense")
            "$code 收入 "+format(plus)+" 支出 "+format(minus)+" 净额 "+format(plus-minus)
        }.joinToString("\n")
        return Preview(before,batch,newAccounts.values.toList(),newCats.values.toList(),accepted,lines,duplicates,totals,corrections)
    }

    suspend fun commit(plan: Preview) = db.withTransaction {
        require(plan.bills.isNotEmpty() && snapshot() == plan.before) { "数据已变化，请重新预览" }
        val batch = dao.batch(plan.batch.copy(createdAt=System.currentTimeMillis()))
        val wallets = mutableMapOf<Long,Long>()
        val labels = mutableMapOf<Long,Long>()
        for (a in plan.accounts) {
            val id = db.accountDao().insert(a.copy(id=0))
            wallets[a.id] = id
            dao.wallet(AccountOrigin(id,batch))
        }
        for (c in plan.categories) {
            val id = db.categoryDao().insert(c.copy(id=0,parentId=c.parentId?.let { labels[it] ?: it }))
            labels[c.id] = id
            dao.label(CategoryOrigin(id,batch))
        }
        for (chunk in plan.bills.chunked(500)) {
            val ids = dao.bills(chunk.map { it.copy(accountId=wallets[it.accountId] ?: it.accountId,
                categoryId=labels[it.categoryId] ?: it.categoryId) })
            dao.sources(ids.map { TransactionOrigin(it,batch) })
        }
        db.openHelper.writableDatabase.query("SELECT accountId,SUM(CASE WHEN kind='income' THEN amountMinor ELSE -amountMinor END) FROM transactions GROUP BY accountId").use {
            while (it.moveToNext()) Math.addExact(db.accountDao().getById(it.getLong(0))!!.openingBalanceMinor,it.getLong(1))
        }
        batch
    }
}
