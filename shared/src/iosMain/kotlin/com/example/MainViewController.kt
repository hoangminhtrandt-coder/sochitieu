package com.example

import androidx.compose.ui.window.ComposeUIViewController
import com.example.data.db.IosDatabaseProvider
import com.example.data.repository.FinanceRepository
import com.example.platform.IosFeedbackBus
import com.example.platform.IosPlatformServices
import com.example.ui.SoChiTieuApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import platform.UIKit.UIViewController

private object IosAppHolder {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val database by lazy { IosDatabaseProvider.getDatabase(applicationScope) }
    val repository by lazy {
        FinanceRepository(
            database.transactionDao(),
            database.budgetDao(),
            database.categoryDao(),
            database.ledgerDao()
        )
    }
    val platformServices by lazy { IosPlatformServices() }

    private var seeded = false

    fun ensureSeeded() {
        if (seeded) return
        seeded = true
        applicationScope.launch {
            repository.ensureDefaultLedgerSeeded()
            repository.ensureDefaultCategoriesSeeded()
        }
    }
}

fun MainViewController(): UIViewController {
    IosAppHolder.ensureSeeded()
    return ComposeUIViewController {
        SoChiTieuApp(
            repository = IosAppHolder.repository,
            platformServices = IosAppHolder.platformServices,
            snackbarMessages = IosFeedbackBus.messages
        )
    }
}
