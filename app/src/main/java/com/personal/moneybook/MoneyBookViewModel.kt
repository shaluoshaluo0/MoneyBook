package com.personal.moneybook

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import com.personal.moneybook.data.AccountBalance
import com.personal.moneybook.data.CategoryEntity
import com.personal.moneybook.data.LedgerRepository
import com.personal.moneybook.data.MoneyBookDatabase
import com.personal.moneybook.data.TransactionDraft
import com.personal.moneybook.data.TransactionRow
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update

data class DashboardState(
    val ledgerId: Long? = null,
    val accounts: List<AccountBalance> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val transactions: List<TransactionRow> = emptyList(),
    val loading: Boolean = true,
    val error: String? = null,
    val ledgerName: String = "我的账本"
)

class MoneyBookViewModel(
    application: Application,
    private val database: MoneyBookDatabase = Room.databaseBuilder(application, MoneyBookDatabase::class.java, "moneybook.db")
        .addMigrations(MoneyBookDatabase.MIGRATION_1_2, MoneyBookDatabase.MIGRATION_2_3, MoneyBookDatabase.MIGRATION_3_4, MoneyBookDatabase.MIGRATION_4_5, MoneyBookDatabase.MIGRATION_5_6)
        .enableMultiInstanceInvalidation().build()
) : AndroidViewModel(application) {
    internal val recurring = com.personal.moneybook.data.RecurringStore(database)
    internal suspend fun catchUp() = getApplication<Application>().processBills(recurring)
    internal val exchange = com.personal.moneybook.data.Exchange(database)
    private val repository = LedgerRepository(database)
    private val activeLedgerId = MutableStateFlow<Long?>(null)
    private val _state = MutableStateFlow(DashboardState())
    val state: StateFlow<DashboardState> = _state.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val ledgerId = repository.initialize()
                activeLedgerId.value = ledgerId
                launch {
                    try {
                        LocalBackup(application, exchange).reconcile()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        _state.update { it.copy(error = "请在自动备份设置中重新保存备份任务") }
                    }
                }
                activeLedgerId.filterNotNull().collectLatest { current ->
                combine(
                    repository.observeBalances(current).distinctUntilChanged(),
                    repository.observeCategories().distinctUntilChanged(),
                    repository.observeTransactions(current).distinctUntilChanged().flowOn(Dispatchers.Default),
                    database.ledgerDao().observeActive()
                ) { accounts, categories, transactions, ledgers ->
                    DashboardState(ledgerId = current, ledgerName = ledgers.find { it.id == current }?.name ?: "我的账本", accounts = accounts, categories = categories, transactions = transactions, loading = false)
                }.collect { _state.value = it }
                }
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                _state.update { it.copy(loading = false, error = exception.message ?: "本地数据初始化失败") }
            }
        }
    }

    internal suspend fun reload() { activeLedgerId.value = repository.initialize(); catchUp() }

    suspend fun saveTransaction(draft: TransactionDraft): Long =
        repository.saveTransaction(activeLedgerId.value ?: error("账本尚未准备好"), draft)

    suspend fun deleteSelected(ids: Set<Long>) =
        repository.deleteSelected(checkNotNull(activeLedgerId.value), ids)

    suspend fun deleteTransaction(id: Long) = repository.deleteTransaction(id)

    suspend fun saveAccount(id: Long?, name: String, currency: String, openingBalance: Long) =
        repository.saveAccount(id, name, currency, openingBalance)

    suspend fun deleteAccount(id: Long) = repository.deleteAccount(id)

    suspend fun saveCategory(id: Long?, name: String, kind: String, parentId: Long?, icon: String, color: Long, confirmedRows: Int) =
        repository.saveCategory(id, name, kind, parentId, icon, color, confirmedRows)

    suspend fun deleteCategory(id: Long, targetId: Long?, confirmedRows: Int) =
        repository.deleteCategory(id, targetId, confirmedRows)

    override fun onCleared() {
        database.close()
        super.onCleared()
    }
}
