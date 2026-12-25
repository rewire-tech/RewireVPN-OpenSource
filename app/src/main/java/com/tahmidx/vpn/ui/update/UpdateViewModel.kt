package com.tahmidx.vpn.ui.update

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tahmidx.vpn.BuildConfig
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface UpdateUiState {
    data object Hidden : UpdateUiState
    data object Checking : UpdateUiState
    data object UpToDate : UpdateUiState
    data class Failed(val message: String) : UpdateUiState
}

/**
 * Local-only build status. The open-source edition has no remote update
 * service and never downloads or installs APKs; newer releases are installed
 * through the user's chosen distribution source.
 */
class UpdateViewModel(application: Application) : AndroidViewModel(application) {
    private val mutableState = MutableStateFlow<UpdateUiState>(UpdateUiState.Hidden)
    val state: StateFlow<UpdateUiState> = mutableState.asStateFlow()

    val installedVersionName: String = BuildConfig.VERSION_NAME

    fun checkForUpdates(manual: Boolean) {
        if (!manual || mutableState.value is UpdateUiState.Checking) return
        mutableState.value = UpdateUiState.Checking
        viewModelScope.launch {
            delay(250)
            mutableState.value = UpdateUiState.UpToDate
        }
    }

    fun dismiss() {
        if (mutableState.value !is UpdateUiState.Checking) {
            mutableState.value = UpdateUiState.Hidden
        }
    }
}
