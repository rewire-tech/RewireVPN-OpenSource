package com.tahmidx.vpn.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tahmidx.vpn.data.CatalogRepository
import com.tahmidx.vpn.data.CatalogResult
import com.tahmidx.vpn.data.CatalogServer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface ProfilePreparationState {
    data object Idle : ProfilePreparationState
    data object Loading : ProfilePreparationState
    data object Ready : ProfilePreparationState
    data class Error(val message: String) : ProfilePreparationState
}

/**
 * Retrieves a shared profile only after a deliberate user action. Plaintext is
 * never exposed through UI state and is cleared with a server change or this
 * ViewModel. No VPN tunnel is created here.
 */
class ProfilePreparationViewModel(private val repository: CatalogRepository) : ViewModel() {
    private val mutableState = MutableStateFlow<ProfilePreparationState>(ProfilePreparationState.Idle)
    val state: StateFlow<ProfilePreparationState> = mutableState.asStateFlow()
    private var preparedForServerId: Long? = null
    private var failedForServerId: Long? = null
    private var preparedProfile: String? = null

    /**
     * Automatic preparation used by the seamless Home flow.
     *
     * Idempotent: it never duplicates an in-flight request and never refetches
     * a server that is already prepared. Safe to call from any resume/selection
     * effect.
     */
    fun ensurePrepared(server: CatalogServer?) {
        if (server == null) {
            clear()
            return
        }
        if (!server.connectionAvailable) return
        val state = mutableState.value
        if (state is ProfilePreparationState.Loading) return
        if (state is ProfilePreparationState.Ready && preparedForServerId == server.id) return
        // Do not hammer a profile that just failed; the user gets an explicit retry.
        if (state is ProfilePreparationState.Error && failedForServerId == server.id) return
        if (preparedForServerId == server.id && preparedProfile != null) return
        prepare(server)
    }

    fun retry(server: CatalogServer?) {
        if (mutableState.value is ProfilePreparationState.Loading) return
        clear()
        prepare(server)
    }

    fun prepare(server: CatalogServer?) {
        if (mutableState.value is ProfilePreparationState.Loading) return
        if (server == null || !server.connectionAvailable) {
            mutableState.value = ProfilePreparationState.Error("This profile is not available for preparation.")
            return
        }

        failedForServerId = null
        mutableState.value = ProfilePreparationState.Loading
        viewModelScope.launch {
            when (val result = repository.profile(server.id)) {
                is CatalogResult.Success -> {
                    // Reserved solely for a future in-memory OpenVPN engine handoff.
                    preparedProfile = result.value
                    preparedForServerId = server.id
                    mutableState.value = ProfilePreparationState.Ready
                }
                is CatalogResult.Failure -> {
                    clearPreparedProfile()
                    failedForServerId = server.id
                    mutableState.value = ProfilePreparationState.Error(result.message)
                }
            }
        }
    }

    fun onSelectedServerChanged(serverId: Long?) {
        if (serverId != preparedForServerId) {
            failedForServerId = null
            clear()
        }
    }

    fun clear() {
        clearPreparedProfile()
        mutableState.value = ProfilePreparationState.Idle
    }

    /** Reserved for Step 26; consuming immediately clears the plaintext. */
    fun consumePreparedProfile(serverId: Long): String? {
        if (preparedForServerId != serverId) return null
        return preparedProfile.also { clearPreparedProfile() }
    }

    /**
     * Hands the prepared shared profile to the VPN engine as a wipeable character
     * buffer. The stored copy is cleared immediately; the caller owns the result
     * and must wipe it after the service consumes it.
     */
    fun takePreparedProfileChars(serverId: Long): CharArray? {
        if (preparedForServerId != serverId) return null
        val value = preparedProfile ?: return null
        clearPreparedProfile()
        mutableState.value = ProfilePreparationState.Idle
        return value.toCharArray()
    }

    private fun clearPreparedProfile() {
        preparedForServerId = null
        preparedProfile = null
    }

    override fun onCleared() {
        clearPreparedProfile()
        super.onCleared()
    }

    companion object {
        fun factory(repository: CatalogRepository) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = ProfilePreparationViewModel(repository) as T
        }
    }
}
