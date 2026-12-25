package com.tahmidx.vpn.ui.insights

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tahmidx.vpn.data.usage.DataStoreUsageLedgerStore
import com.tahmidx.vpn.data.usage.UsageLedger
import com.tahmidx.vpn.data.usage.UsageLedgerStore
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class UsageViewModel(application: Application) : AndroidViewModel(application) {
    private val store: UsageLedgerStore = DataStoreUsageLedgerStore(application)

    val ledger: StateFlow<UsageLedger> = store.ledger.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UsageLedger(),
    )

    fun resetHistory() {
        viewModelScope.launch { store.clear() }
    }
}
