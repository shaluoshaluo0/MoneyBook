package com.personal.moneybook

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.personal.moneybook.data.*
import kotlinx.coroutines.launch

@Composable
internal fun CategoryDeletion(
    category: CategoryEntity, state: DashboardState, dismiss: () -> Unit, delete: suspend (Long?, Int) -> Unit
) {
    val count = remember(state.transactions, category.id) { state.transactions.count { it.categoryId == category.id } }
    val children = state.categories.any { it.parentId == category.id }
    val targets = remember(state.categories, category) {
        val names = state.categories.associate { it.id to it.name }
        state.categories.filter { it.kind == category.kind && it.id != category.id }.map {
            it.id to listOfNotNull(names[it.parentId], it.name).joinToString(" › ")
        }
    }
    var target by remember(targets, count) { mutableStateOf<Long?>(null) }
    val blocked = children || (count > 0 && targets.isEmpty())
    DeletionDialog("删除分类", blocked, count == 0 || target != null, if (count == 0) "删除" else "迁移并删除",
        dismiss, { delete(target, count) }) {
        Text(if (blocked) "暂时无法删除「${category.name}」。" else "确定删除「${category.name}」分类吗？")
        if (count > 0) Text("该分类关联 $count 笔账单。")
        when {
            children -> Text("请先移动或删除下属二级分类。")
            count == 0 -> Unit
            targets.isEmpty() -> Text("请先创建同类型的目标分类。")
            else -> DropdownChoice("请选择目标分类", targets, target) { target = it }
        }
    }
}

@Composable
internal fun AccountDeletion(
    account: AccountBalance, rows: List<TransactionRow>, dismiss: () -> Unit, delete: suspend () -> Unit
) {
    val reasons = remember(account, rows) {
        buildList {
            val bills = rows.count { it.accountId == account.id && it.kind != TransactionKind.TRANSFER }
            val outgoing = rows.count { it.accountId == account.id && it.kind == TransactionKind.TRANSFER }
            val incoming = rows.count { it.toAccountId == account.id }
            if (bills > 0) add("请先处理 $bills 笔收支账单。")
            if (outgoing + incoming > 0) add("请先处理转出 $outgoing 笔、转入 $incoming 笔转账。")
            if (account.balanceMinor != 0L) {
                add("请先处理账户余额 ${account.currencyCode} ${MoneyAmount.format(account.balanceMinor, account.currencyCode)}。")
            }
        }
    }
    DeletionDialog("删除账户", reasons.isNotEmpty(), true, "删除", dismiss, delete) {
        Text(if (reasons.isEmpty()) "确定删除「${account.name}」账户吗？" else "暂时无法删除「${account.name}」。")
        reasons.forEach { Text(it) }
    }
}

@Composable
private fun DeletionDialog(
    title: String, blocked: Boolean, ready: Boolean, action: String, dismiss: () -> Unit,
    delete: suspend () -> Unit, body: @Composable () -> Unit
) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(onDismissRequest = { if (!busy) dismiss() }, title = { Text(title) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            body()
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }, confirmButton = {
        if (!blocked) TextButton({
            if (!busy) {
                busy = true
                scope.launch {
                    try { delete(); dismiss() }
                    catch (e: Exception) { error = e.message ?: "删除失败"; busy = false }
                }
            }
        }, Modifier.testTag("confirm_delete"), enabled = ready && !busy) { Text(action) }
    }, dismissButton = {
        TextButton(dismiss, Modifier.testTag("cancel_delete"), enabled = !busy) { Text(if (blocked) "知道了" else "取消") }
    })
}
