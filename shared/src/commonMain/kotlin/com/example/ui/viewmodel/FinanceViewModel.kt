package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.example.data.model.BudgetProgress
import com.example.data.model.CategoryBudgetEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.CategoryStat
import com.example.data.model.DefaultCategories
import com.example.data.model.DefaultLedgers
import com.example.data.model.LedgerEntity
import com.example.data.model.LedgerSummary
import com.example.data.model.TimeFilter
import com.example.data.model.TransactionEntity
import com.example.data.model.TransactionType
import com.example.data.repository.FinanceRepository
import com.example.platform.KeyValueStore
import com.example.platform.PlatformServices
import com.example.platform.ReportShareExporter
import com.example.security.SecurityPreferences
import com.example.sync.AuthGateway
import com.example.sync.CloudSyncManager
import com.example.sync.SyncState
import com.example.sync.budgetDocumentId
import com.example.util.TimeUtils
import com.example.util.randomUuid
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.reflect.KClass

data class FinanceUiState(
    val userId: String = "",
    val userDisplayName: String = "",
    val userEmail: String = "",
    val userPhotoUrl: String? = null,
    val ledgers: List<LedgerEntity> = listOf(DefaultLedgers.getDefaultLedger()),
    val activeLedgerId: String = DefaultLedgers.DEFAULT_LEDGER_ID,
    val activeLedger: LedgerEntity = DefaultLedgers.getDefaultLedger(),
    val ledgerSummaries: Map<String, LedgerSummary> = emptyMap(),
    val allTransactions: List<TransactionEntity> = emptyList(),
    val filteredTransactions: List<TransactionEntity> = emptyList(),
    val timeFilter: TimeFilter = TimeFilter.MONTH,
    val statTypeFilter: TransactionType = TransactionType.EXPENSE,
    val currentMonth: Int = TimeUtils.currentMonth(),
    val currentYear: Int = TimeUtils.currentYear(),
    val totalIncome: Double = 0.0,
    val totalExpense: Double = 0.0,
    val netBalance: Double = 0.0,
    val grandTotalIncome: Double = 0.0,
    val grandTotalExpense: Double = 0.0,
    val grandNetBalance: Double = 0.0,
    val todayExpense: Double = 0.0,
    val todayIncome: Double = 0.0,
    val categoryStats: List<CategoryStat> = emptyList(),
    val budgetProgressList: List<BudgetProgress> = emptyList(),
    val totalBudget: Double = 0.0,
    val totalBudgetSpent: Double = 0.0,
    val categories: List<CategoryEntity> = emptyList(),
    val expenseCategories: List<CategoryEntity> = emptyList(),
    val incomeCategories: List<CategoryEntity> = emptyList(),
    val userDefinedCategories: List<CategoryEntity> = emptyList(),
    val isAppLocked: Boolean = false,
    val syncState: SyncState = SyncState.Idle,
    val activeTab: Int = 0,
    val lastSyncTime: Long = 0L,
    val isBiometricEnabled: Boolean = true,
    val isSecurityLockEnabled: Boolean = false,
    val hasPin: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class FinanceViewModel(
    private val repository: FinanceRepository,
    private val cloudSyncManager: CloudSyncManager,
    private val authGateway: AuthGateway,
    private val securityPreferences: SecurityPreferences,
    private val ledgerPrefs: KeyValueStore,
    private val reportExporter: ReportShareExporter,
    private val currentUserId: String
) : ViewModel() {

    private val _activeLedgerId = MutableStateFlow(
        ledgerPrefs.getString("active_ledger_id_$currentUserId", DefaultLedgers.DEFAULT_LEDGER_ID)
            ?: DefaultLedgers.DEFAULT_LEDGER_ID
    )
    private val _timeFilter = MutableStateFlow(TimeFilter.MONTH)
    private val _statTypeFilter = MutableStateFlow(TransactionType.EXPENSE)
    private val _activeTab = MutableStateFlow(0)
    private val _isAppLocked = MutableStateFlow(securityPreferences.isSecurityLockEnabled())
    private val _isSecurityLockEnabled = MutableStateFlow(securityPreferences.isSecurityLockEnabled())
    private val _isBiometricEnabled = MutableStateFlow(securityPreferences.isBiometricEnabled())
    private val _hasPin = MutableStateFlow(securityPreferences.getPinCode() != null)
    private val _syncState = MutableStateFlow<SyncState>(SyncState.Idle)
    private val _lastSyncTime = MutableStateFlow(cloudSyncManager.getLastSyncTime(currentUserId))

    private var syncJob: Job? = null
    private val realtimeJobs = mutableListOf<Job>()
    private val pendingDeletedCategoryIds = mutableSetOf<String>()
    private val pendingDeletedBudgetDocIds = mutableSetOf<String>()
    private val categoryMutationMutex = Mutex()
    private val budgetMutationMutex = Mutex()

    private val currentMonth = TimeUtils.currentMonth()
    private val currentYear = TimeUtils.currentYear()

    private val ledgersFlow = repository.allLedgers ?: flowOf(listOf(DefaultLedgers.getDefaultLedger()))

    private val activeBudgetsFlow = _activeLedgerId.flatMapLatest { ledgerId ->
        repository.getBudgetsForMonthAndLedger(ledgerId, currentMonth, currentYear)
    }

    private data class FilterParams(
        val activeLedgerId: String,
        val timeFilter: TimeFilter,
        val statType: TransactionType,
        val activeTab: Int,
        val isLocked: Boolean,
        val syncStatus: SyncState,
        val lastSyncTime: Long,
        val isSecurityLockEnabled: Boolean,
        val isBiometricEnabled: Boolean,
        val hasPin: Boolean
    )

    private val securitySnapshotFlow = combine(
        _isSecurityLockEnabled,
        _isBiometricEnabled,
        _hasPin
    ) { lockEnabled, bioEnabled, hasPin ->
        Triple(lockEnabled, bioEnabled, hasPin)
    }

    private val filterParamsFlow = combine(
        _activeLedgerId,
        _timeFilter,
        _statTypeFilter,
        _activeTab,
        _isAppLocked,
        _syncState,
        _lastSyncTime,
        securitySnapshotFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val sec = values[7] as Triple<Boolean, Boolean, Boolean>
        FilterParams(
            activeLedgerId = values[0] as String,
            timeFilter = values[1] as TimeFilter,
            statType = values[2] as TransactionType,
            activeTab = values[3] as Int,
            isLocked = values[4] as Boolean,
            syncStatus = values[5] as SyncState,
            lastSyncTime = values[6] as Long,
            isSecurityLockEnabled = sec.first,
            isBiometricEnabled = sec.second,
            hasPin = sec.third
        )
    }

    val uiState: StateFlow<FinanceUiState> = combine(
        repository.allTransactions,
        activeBudgetsFlow,
        repository.allCategories,
        ledgersFlow,
        filterParamsFlow
    ) { allDbTx, budgets, allCategories, ledgers, filters ->
        val resolvedLedgers = if (ledgers.isNotEmpty()) ledgers else listOf(DefaultLedgers.getDefaultLedger())
        val activeLedger = resolvedLedgers.find { it.id == filters.activeLedgerId } ?: resolvedLedgers.first()
        val effectiveLedgerId = activeLedger.id

        val ledgerSummaries = allDbTx
            .groupBy { it.ledgerId }
            .mapValues { (lId, txs) ->
                val inc = txs.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
                val exp = txs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
                LedgerSummary(
                    ledgerId = lId,
                    transactionCount = txs.size,
                    totalIncome = inc,
                    totalExpense = exp
                )
            }

        val allTx = allDbTx.filter { it.ledgerId == effectiveLedgerId }

        val timeFilter = filters.timeFilter
        val statType = filters.statType
        val tab = filters.activeTab
        val isLocked = filters.isLocked
        val syncStatus = filters.syncStatus

        val (startTime, endTime) = TimeUtils.getRangeForFilter(timeFilter, currentMonth, currentYear)
        val filteredTx = allTx.filter { it.date in startTime..endTime }

        val totalIncome = filteredTx.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val totalExpense = filteredTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        val netBalance = totalIncome - totalExpense

        val grandTotalIncome = allTx.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val grandTotalExpense = allTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        val grandNetBalance = grandTotalIncome - grandTotalExpense

        val (todayStart, todayEnd) = TimeUtils.getDayRange()
        val todayTx = allTx.filter { it.date in todayStart..todayEnd }
        val todayExpense = todayTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        val todayIncome = todayTx.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }

        val typeFilteredTx = filteredTx.filter { it.type == statType }
        val typeTotal = typeFilteredTx.sumOf { it.amount }
        val categoryStats = typeFilteredTx
            .groupBy { it.categoryId }
            .map { (catId, items) ->
                val sum = items.sumOf { it.amount }
                val firstItem = items.first()
                val percent = if (typeTotal > 0) ((sum / typeTotal) * 100).toFloat() else 0f
                CategoryStat(
                    categoryId = catId,
                    categoryName = firstItem.categoryName,
                    iconName = firstItem.categoryIcon,
                    color = firstItem.categoryColor,
                    totalAmount = sum,
                    percentage = percent,
                    count = items.size
                )
            }
            .sortedByDescending { it.totalAmount }

        val resolvedCategories = if (allCategories.isNotEmpty()) allCategories else DefaultCategories.getDefaultEntities()
        val expenseCats = resolvedCategories.filter { it.type == TransactionType.EXPENSE }
        val incomeCats = resolvedCategories.filter { it.type == TransactionType.INCOME }
        val userDefinedCats = resolvedCategories.filter { !it.isDefault }

        val (monthStart, monthEnd) = TimeUtils.getMonthRange(currentMonth, currentYear)
        val monthExpenses = allTx.filter { it.date in monthStart..monthEnd && it.type == TransactionType.EXPENSE }
        val spentByCategory = monthExpenses.groupBy { it.categoryId }
            .mapValues { entry -> entry.value.sumOf { it.amount } }

        val budgetedCategoryIds = budgets.map { it.categoryId }.toSet()
        val allBudgetItems = mutableListOf<BudgetProgress>()

        budgets.forEach { b ->
            val spent = spentByCategory[b.categoryId] ?: 0.0
            val remaining = b.monthlyLimit - spent
            val progress = if (b.monthlyLimit > 0) (spent / b.monthlyLimit).toFloat() else 0f
            val category = resolvedCategories.find { it.id == b.categoryId }
            allBudgetItems.add(
                BudgetProgress(
                    budgetId = b.id,
                    categoryId = b.categoryId,
                    categoryName = b.categoryName,
                    iconName = category?.iconName ?: "Category",
                    color = category?.color ?: 0xFF0F766E,
                    limit = b.monthlyLimit,
                    spent = spent,
                    remaining = remaining,
                    progressPercent = progress,
                    isExceeded = spent > b.monthlyLimit,
                    isNearLimit = progress in 0.8f..0.999f
                )
            )
        }

        if (effectiveLedgerId == DefaultLedgers.DEFAULT_LEDGER_ID) {
            resolvedCategories.filter { it.budgetLimit > 0 && it.type == TransactionType.EXPENSE && it.id !in budgetedCategoryIds }.forEach { cat ->
                val spent = spentByCategory[cat.id] ?: 0.0
                val remaining = cat.budgetLimit - spent
                val progress = if (cat.budgetLimit > 0) (spent / cat.budgetLimit).toFloat() else 0f
                allBudgetItems.add(
                    BudgetProgress(
                        budgetId = 0L,
                        categoryId = cat.id,
                        categoryName = cat.name,
                        iconName = cat.iconName,
                        color = cat.color,
                        limit = cat.budgetLimit,
                        spent = spent,
                        remaining = remaining,
                        progressPercent = progress,
                        isExceeded = spent > cat.budgetLimit,
                        isNearLimit = progress in 0.8f..0.999f
                    )
                )
            }
        }

        val budgetProgressList = allBudgetItems.sortedByDescending { it.progressPercent }
        val totalBudget = budgetProgressList.sumOf { it.limit }
        val totalBudgetSpent = budgetProgressList.sumOf { it.spent }

        val authUser = authGateway.currentUser

        FinanceUiState(
            userId = currentUserId,
            userDisplayName = authUser?.displayName?.takeIf { it.isNotBlank() }
                ?: authUser?.email?.substringBefore("@")
                ?: "Tài khoản Google",
            userEmail = authUser?.email ?: "",
            userPhotoUrl = authUser?.photoUrl,
            ledgers = resolvedLedgers,
            activeLedgerId = effectiveLedgerId,
            activeLedger = activeLedger,
            ledgerSummaries = ledgerSummaries,
            allTransactions = allTx,
            filteredTransactions = filteredTx,
            timeFilter = timeFilter,
            statTypeFilter = statType,
            currentMonth = currentMonth,
            currentYear = currentYear,
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            netBalance = netBalance,
            grandTotalIncome = grandTotalIncome,
            grandTotalExpense = grandTotalExpense,
            grandNetBalance = grandNetBalance,
            todayExpense = todayExpense,
            todayIncome = todayIncome,
            categoryStats = categoryStats,
            budgetProgressList = budgetProgressList,
            totalBudget = totalBudget,
            totalBudgetSpent = totalBudgetSpent,
            categories = resolvedCategories,
            expenseCategories = expenseCats,
            incomeCategories = incomeCats,
            userDefinedCategories = userDefinedCats,
            isAppLocked = isLocked,
            syncState = syncStatus,
            activeTab = tab,
            lastSyncTime = filters.lastSyncTime,
            isBiometricEnabled = filters.isBiometricEnabled,
            isSecurityLockEnabled = filters.isSecurityLockEnabled,
            hasPin = filters.hasPin
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = FinanceUiState(userId = currentUserId)
    )

    init {
        startCloudSyncSession()
    }

    private fun startCloudSyncSession() {
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            _syncState.value = SyncState.Syncing
            val result = cloudSyncManager.syncWithCloud(currentUserId)
            _syncState.value = result
            _lastSyncTime.value = cloudSyncManager.getLastSyncTime(currentUserId)
            attachRealtimeListeners()
        }
    }

    private fun attachRealtimeListeners() {
        detachRealtimeOnly()

        realtimeJobs += viewModelScope.launch {
            cloudSyncManager.observeLedgers(currentUserId)
                .catch { error ->
                    if (error is CancellationException) throw error
                    println("[$TAG] Error observing ledgers: ${error.message}")
                    _syncState.value = SyncState.Error(error.message ?: "Lỗi đồng bộ sổ chi tiêu")
                }
                .collect { remoteLedgers ->
                    if (remoteLedgers.isNotEmpty()) {
                        repository.mergeRemoteLedgers(remoteLedgers)
                    }
                }
        }

        realtimeJobs += viewModelScope.launch {
            cloudSyncManager.observeCategories(currentUserId)
                .catch { error ->
                    if (error is CancellationException) throw error
                    println("[$TAG] Error observing categories: ${error.message}")
                    _syncState.value = SyncState.Error(error.message ?: "Lỗi đồng bộ danh mục")
                }
                .collect { remoteCategories ->
                    categoryMutationMutex.withLock {
                        val filtered = remoteCategories.filter { it.id !in pendingDeletedCategoryIds }
                        if (filtered.isNotEmpty()) {
                            repository.mergeRemoteCategories(filtered)
                        }
                        val remoteIds = remoteCategories.map { it.id }.toSet()
                        pendingDeletedCategoryIds.retainAll(remoteIds)
                    }
                }
        }

        realtimeJobs += viewModelScope.launch {
            cloudSyncManager.observeBudgets(currentUserId)
                .catch { error ->
                    if (error is CancellationException) throw error
                    println("[$TAG] Error observing budgets: ${error.message}")
                    _syncState.value = SyncState.Error(error.message ?: "Lỗi đồng bộ ngân sách")
                }
                .collect { remoteBudgets ->
                    budgetMutationMutex.withLock {
                        val filtered = remoteBudgets.filter {
                            budgetDocumentId(it.ledgerId, it.categoryId, it.month, it.year) !in pendingDeletedBudgetDocIds
                        }
                        if (filtered.isNotEmpty()) {
                            repository.mergeRemoteBudgets(filtered)
                        }
                        val remoteDocIds = remoteBudgets.map {
                            budgetDocumentId(it.ledgerId, it.categoryId, it.month, it.year)
                        }.toSet()
                        pendingDeletedBudgetDocIds.retainAll(remoteDocIds)
                    }
                }
        }

        realtimeJobs += viewModelScope.launch {
            cloudSyncManager.observeTransactions(currentUserId)
                .catch { error ->
                    if (error is CancellationException) throw error
                    println("[$TAG] Error observing transactions: ${error.message}")
                    _syncState.value = SyncState.Error(error.message ?: "Lỗi đồng bộ giao dịch")
                }
                .collect { remoteTransactions ->
                    if (remoteTransactions.isNotEmpty()) {
                        repository.mergeRemoteTransactions(remoteTransactions)
                    }
                }
        }
    }

    private fun detachRealtimeOnly() {
        realtimeJobs.forEach { it.cancel() }
        realtimeJobs.clear()
    }

    fun detachCloudListeners() {
        syncJob?.cancel()
        syncJob = null
        detachRealtimeOnly()
    }

    override fun onCleared() {
        super.onCleared()
        detachCloudListeners()
    }

    fun selectLedger(ledgerId: String) {
        _activeLedgerId.value = ledgerId
        ledgerPrefs.putString("active_ledger_id_$currentUserId", ledgerId)
    }

    fun saveLedger(
        id: String? = null,
        name: String,
        description: String,
        iconName: String,
        color: Long,
        selectAfterCreate: Boolean = true
    ) {
        val trimmedName = name.trim()
        if (trimmedName.isBlank()) return
        viewModelScope.launch {
            val ledgerId = id ?: "ledger_${randomUuid().take(8)}"
            val existing = repository.getLedgerById(ledgerId)
            val now = TimeUtils.currentTimeMillis()
            val entity = LedgerEntity(
                id = ledgerId,
                name = trimmedName,
                description = description.trim(),
                iconName = iconName,
                color = color,
                isDefault = existing?.isDefault ?: false,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
            repository.saveLedger(entity)
            if (selectAfterCreate || id == null) {
                selectLedger(ledgerId)
            }
            cloudSyncManager.pushLedger(currentUserId, entity)
                .onSuccess { _lastSyncTime.value = cloudSyncManager.getLastSyncTime(currentUserId) }
        }
    }

    fun deleteLedger(ledgerId: String) {
        viewModelScope.launch {
            val currentList = repository.getAllLedgersSnapshot()
            if (currentList.size <= 1) return@launch
            val deleted = repository.deleteLedger(ledgerId)
            if (deleted) {
                if (_activeLedgerId.value == ledgerId) {
                    val fallback = currentList.firstOrNull { it.id != ledgerId }?.id ?: DefaultLedgers.DEFAULT_LEDGER_ID
                    selectLedger(fallback)
                }
                cloudSyncManager.deleteLedgerRemote(currentUserId, ledgerId)
                    .onSuccess { _lastSyncTime.value = cloudSyncManager.getLastSyncTime(currentUserId) }
            }
        }
    }

    fun setTimeFilter(filter: TimeFilter) {
        _timeFilter.value = filter
    }

    fun setStatTypeFilter(type: TransactionType) {
        _statTypeFilter.value = type
    }

    fun setActiveTab(tab: Int) {
        _activeTab.value = tab
    }

    fun unlockApp() {
        _isAppLocked.value = false
    }

    fun lockApp() {
        if (securityPreferences.isSecurityLockEnabled()) {
            _isAppLocked.value = true
        }
    }

    fun verifyPin(inputPin: String): Boolean {
        return securityPreferences.verifyPin(inputPin)
    }

    fun addOrUpdateTransaction(
        id: Long = 0,
        type: TransactionType,
        amount: Double,
        categoryId: String,
        categoryName: String,
        categoryIcon: String,
        categoryColor: Long,
        date: Long,
        note: String,
        wallet: String,
        invoiceUri: String? = null
    ) {
        viewModelScope.launch {
            val targetLedgerId = uiState.value.activeLedgerId
            val now = TimeUtils.currentTimeMillis()
            val tx = if (id == 0L) {
                val entity = TransactionEntity(
                    ledgerId = targetLedgerId,
                    type = type,
                    amount = amount,
                    categoryId = categoryId,
                    categoryName = categoryName,
                    categoryIcon = categoryIcon,
                    categoryColor = categoryColor,
                    date = date,
                    note = note,
                    wallet = wallet,
                    invoiceUri = invoiceUri,
                    updatedAt = now
                )
                repository.insertTransaction(entity)
                entity
            } else {
                val existing = uiState.value.allTransactions.find { it.id == id }
                val entity = TransactionEntity(
                    id = id,
                    uuid = existing?.uuid ?: randomUuid(),
                    ledgerId = existing?.ledgerId ?: targetLedgerId,
                    type = type,
                    amount = amount,
                    categoryId = categoryId,
                    categoryName = categoryName,
                    categoryIcon = categoryIcon,
                    categoryColor = categoryColor,
                    date = date,
                    note = note,
                    wallet = wallet,
                    invoiceUri = invoiceUri,
                    updatedAt = now
                )
                repository.updateTransaction(entity)
                entity
            }
            cloudSyncManager.pushTransaction(currentUserId, tx)
                .onSuccess { _lastSyncTime.value = cloudSyncManager.getLastSyncTime(currentUserId) }
        }
    }

    fun deleteTransaction(id: Long) {
        viewModelScope.launch {
            val target = uiState.value.allTransactions.find { it.id == id }
            repository.deleteTransaction(id)
            if (target != null) {
                cloudSyncManager.pushTransaction(
                    currentUserId,
                    target.copy(isDeleted = true, updatedAt = TimeUtils.currentTimeMillis())
                ).onSuccess {
                    _lastSyncTime.value = cloudSyncManager.getLastSyncTime(currentUserId)
                }
            }
        }
    }

    fun saveCategoryBudget(categoryId: String, categoryName: String, limit: Double) {
        viewModelScope.launch {
            val activeLedgerId = uiState.value.activeLedgerId
            val saved = budgetMutationMutex.withLock {
                pendingDeletedBudgetDocIds.remove(
                    budgetDocumentId(activeLedgerId, categoryId, currentMonth, currentYear)
                )
                repository.setBudget(
                    categoryId = categoryId,
                    categoryName = categoryName,
                    limit = limit,
                    month = currentMonth,
                    year = currentYear,
                    ledgerId = activeLedgerId
                )
                repository.getAllBudgetsSnapshot().firstOrNull {
                    it.ledgerId == activeLedgerId && it.categoryId == categoryId && it.month == currentMonth && it.year == currentYear
                }
            }
            if (saved != null) {
                cloudSyncManager.pushBudget(currentUserId, saved)
                    .onSuccess { _lastSyncTime.value = cloudSyncManager.getLastSyncTime(currentUserId) }
            }
        }
    }

    fun deleteBudget(id: Long, categoryId: String = "") {
        viewModelScope.launch {
            val activeLedgerId = uiState.value.activeLedgerId
            val (matchingBudgets, resolvedCategoryId, remainingForCategory) = budgetMutationMutex.withLock {
                val allBudgets = repository.getAllBudgetsSnapshot()
                val matching = when {
                    id > 0 -> allBudgets.filter {
                        it.id == id || (
                            categoryId.isNotBlank() &&
                                it.ledgerId == activeLedgerId &&
                                it.categoryId == categoryId &&
                                it.month == currentMonth &&
                                it.year == currentYear
                            )
                    }
                    categoryId.isNotBlank() -> allBudgets.filter {
                        it.ledgerId == activeLedgerId &&
                            it.categoryId == categoryId &&
                            it.month == currentMonth &&
                            it.year == currentYear
                    }
                    else -> emptyList()
                }
                val resolvedCatId = categoryId.ifBlank {
                    matching.firstOrNull()?.categoryId.orEmpty()
                }
                val targetDocIds = buildSet {
                    matching.forEach {
                        add(budgetDocumentId(it.ledgerId, it.categoryId, it.month, it.year))
                    }
                    if (resolvedCatId.isNotBlank()) {
                        add(budgetDocumentId(activeLedgerId, resolvedCatId, currentMonth, currentYear))
                    }
                }
                pendingDeletedBudgetDocIds.addAll(targetDocIds)

                if (id > 0) {
                    repository.deleteBudget(id)
                }
                if (resolvedCatId.isNotBlank()) {
                    repository.deleteBudgetByCategoryInLedger(
                        ledgerId = activeLedgerId,
                        categoryId = resolvedCatId,
                        month = currentMonth,
                        year = currentYear
                    )
                }
                val remaining = resolvedCatId.isNotBlank() && repository.getAllBudgetsSnapshot()
                    .any { it.categoryId == resolvedCatId }
                Triple(matching, resolvedCatId, remaining)
            }

            if (resolvedCategoryId.isNotBlank()) {
                val categoryToUpdate = categoryMutationMutex.withLock {
                    val category = repository.getCategoryById(resolvedCategoryId)
                    if (category != null && category.budgetLimit > 0 &&
                        (activeLedgerId == DefaultLedgers.DEFAULT_LEDGER_ID || !remainingForCategory)
                    ) {
                        repository.updateCategoryBudgetLimit(resolvedCategoryId, 0.0)
                        category.copy(budgetLimit = 0.0)
                    } else {
                        null
                    }
                }
                if (categoryToUpdate != null) {
                    cloudSyncManager.pushCategory(currentUserId, categoryToUpdate)
                }
            }

            val remoteTargets = if (matchingBudgets.isNotEmpty()) {
                matchingBudgets
            } else if (resolvedCategoryId.isNotBlank()) {
                listOf(
                    CategoryBudgetEntity(
                        ledgerId = activeLedgerId,
                        categoryId = resolvedCategoryId,
                        categoryName = "",
                        monthlyLimit = 0.0,
                        month = currentMonth,
                        year = currentYear
                    )
                )
            } else {
                emptyList()
            }
            for (target in remoteTargets) {
                cloudSyncManager.deleteBudgetRemote(currentUserId, target)
                    .onSuccess { _lastSyncTime.value = cloudSyncManager.getLastSyncTime(currentUserId) }
            }
        }
    }

    fun saveCategory(
        id: String? = null,
        name: String,
        type: TransactionType,
        iconName: String,
        color: Long,
        budgetLimit: Double = 0.0
    ) {
        viewModelScope.launch {
            val now = TimeUtils.currentTimeMillis()
            val catId = id ?: "custom_$now"
            val entity = categoryMutationMutex.withLock {
                pendingDeletedCategoryIds.remove(catId)
                val existing = repository.getCategoryById(catId)
                CategoryEntity(
                    id = catId,
                    name = name.trim(),
                    type = type,
                    iconName = iconName,
                    color = color,
                    budgetLimit = budgetLimit,
                    isDefault = existing?.isDefault ?: false,
                    createdAt = existing?.createdAt ?: now
                ).also { repository.saveCategory(it) }
            }
            cloudSyncManager.pushCategory(currentUserId, entity)
            if (type == TransactionType.EXPENSE && budgetLimit > 0) {
                val activeLedgerId = uiState.value.activeLedgerId
                val savedBudget = budgetMutationMutex.withLock {
                    pendingDeletedBudgetDocIds.remove(
                        budgetDocumentId(activeLedgerId, catId, currentMonth, currentYear)
                    )
                    repository.setBudget(
                        categoryId = catId,
                        categoryName = name.trim(),
                        limit = budgetLimit,
                        month = currentMonth,
                        year = currentYear,
                        ledgerId = activeLedgerId
                    )
                    repository.getAllBudgetsSnapshot().firstOrNull {
                        it.ledgerId == activeLedgerId && it.categoryId == catId && it.month == currentMonth && it.year == currentYear
                    }
                }
                if (savedBudget != null) {
                    cloudSyncManager.pushBudget(currentUserId, savedBudget)
                }
            }
            _lastSyncTime.value = cloudSyncManager.getLastSyncTime(currentUserId)
        }
    }

    fun deleteCategory(categoryId: String) {
        viewModelScope.launch {
            val associatedBudgets = budgetMutationMutex.withLock {
                val budgets = repository.getAllBudgetsSnapshot().filter { it.categoryId == categoryId }
                budgets.forEach {
                    pendingDeletedBudgetDocIds.add(budgetDocumentId(it.ledgerId, it.categoryId, it.month, it.year))
                }
                repository.deleteBudgetsByCategory(categoryId)
                budgets
            }
            categoryMutationMutex.withLock {
                pendingDeletedCategoryIds.add(categoryId)
                repository.deleteCategoryById(categoryId)
            }
            for (budget in associatedBudgets) {
                cloudSyncManager.deleteBudgetRemote(currentUserId, budget)
            }
            cloudSyncManager.deleteCategoryRemote(currentUserId, categoryId)
                .onSuccess { _lastSyncTime.value = cloudSyncManager.getLastSyncTime(currentUserId) }
        }
    }

    fun updateCategoryBudget(categoryId: String, budgetLimit: Double) {
        viewModelScope.launch {
            val cat = categoryMutationMutex.withLock {
                repository.updateCategoryBudgetLimit(categoryId, budgetLimit)
                repository.getCategoryById(categoryId)
            }
            if (cat != null) {
                cloudSyncManager.pushCategory(currentUserId, cat)
                val activeLedgerId = uiState.value.activeLedgerId
                val savedBudget = budgetMutationMutex.withLock {
                    pendingDeletedBudgetDocIds.remove(
                        budgetDocumentId(activeLedgerId, categoryId, currentMonth, currentYear)
                    )
                    repository.setBudget(
                        categoryId = categoryId,
                        categoryName = cat.name,
                        limit = budgetLimit,
                        month = currentMonth,
                        year = currentYear,
                        ledgerId = activeLedgerId
                    )
                    repository.getAllBudgetsSnapshot().firstOrNull {
                        it.ledgerId == activeLedgerId && it.categoryId == categoryId && it.month == currentMonth && it.year == currentYear
                    }
                }
                if (savedBudget != null) {
                    cloudSyncManager.pushBudget(currentUserId, savedBudget)
                }
                _lastSyncTime.value = cloudSyncManager.getLastSyncTime(currentUserId)
            }
        }
    }

    fun triggerCloudSync() {
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            _syncState.value = SyncState.Syncing
            val result = cloudSyncManager.syncWithCloud(currentUserId)
            _syncState.value = result
            _lastSyncTime.value = cloudSyncManager.getLastSyncTime(currentUserId)
        }
    }

    fun exportPdfReport(): Boolean {
        val transactions = uiState.value.filteredTransactions.ifEmpty { uiState.value.allTransactions }
        return reportExporter.exportAndShareMonthlyPdf(
            month = currentMonth,
            year = currentYear,
            transactions = transactions,
            ledgerName = uiState.value.activeLedger.name
        )
    }

    fun exportCustomPdfReport(startDate: Long, endDate: Long): Boolean {
        val (start, end) = TimeUtils.normalizeRange(startDate, endDate)
        val transactions = uiState.value.allTransactions.filter { it.date in start..end }
        return reportExporter.exportAndShareCustomRangePdf(
            startDate = start,
            endDate = end,
            transactions = transactions,
            ledgerName = uiState.value.activeLedger.name
        )
    }

    fun exportExcelReport(): Boolean {
        val title = "${uiState.value.activeLedger.name} - ${uiState.value.timeFilter.title} (Tháng $currentMonth/$currentYear)"
        val transactions = uiState.value.filteredTransactions.ifEmpty { uiState.value.allTransactions }
        return reportExporter.exportAndShareExcel(
            periodTitle = title,
            transactions = transactions
        )
    }

    fun exportCustomExcelReport(startDate: Long, endDate: Long): Boolean {
        val (start, end) = TimeUtils.normalizeRange(startDate, endDate)
        val transactions = uiState.value.allTransactions.filter { it.date in start..end }
        val startStr = TimeUtils.formatDate(start)
        val endStr = TimeUtils.formatDate(end)
        val title = "${uiState.value.activeLedger.name}: Từ $startStr đến $endStr"
        return reportExporter.exportAndShareExcel(
            periodTitle = title,
            transactions = transactions
        )
    }

    fun setSecurityLock(enabled: Boolean) {
        securityPreferences.setSecurityLockEnabled(enabled)
        _isSecurityLockEnabled.value = enabled
    }

    fun setBiometric(enabled: Boolean) {
        securityPreferences.setBiometricEnabled(enabled)
        _isBiometricEnabled.value = enabled
    }

    fun setPinCode(pin: String) {
        securityPreferences.setPinCode(pin)
        _hasPin.value = true
    }

    class Factory(
        private val repository: FinanceRepository,
        private val platformServices: PlatformServices,
        private val currentUserId: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: KClass<T>, extras: CreationExtras): T {
            val cloudPrefs = platformServices.storeFactory.create(CloudSyncManager.PREFS_NAME)
            val securityPrefs = SecurityPreferences(
                platformServices.storeFactory.create(SecurityPreferences.PREFS_NAME)
            )
            val ledgerPrefs = platformServices.storeFactory.create("finance_ledger_prefs")
            val cloudSyncManager = CloudSyncManager(
                authGateway = platformServices.authGateway,
                remoteStore = platformServices.cloudSyncRemoteStore,
                repository = repository,
                prefs = cloudPrefs
            )
            return FinanceViewModel(
                repository = repository,
                cloudSyncManager = cloudSyncManager,
                authGateway = platformServices.authGateway,
                securityPreferences = securityPrefs,
                ledgerPrefs = ledgerPrefs,
                reportExporter = platformServices.reportExporter,
                currentUserId = currentUserId
            ) as T
        }
    }

    private companion object {
        const val TAG = "FinanceViewModel"
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
