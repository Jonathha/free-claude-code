package com.example.fcc.ui

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.fcc.proxy.ProviderCheckResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

open class FccViewModelProviders(application: Application) : FccViewModelBase(application) {

    private val _providerCheckResults = MutableStateFlow<Map<String, ProviderCheckResult>>(emptyMap())
    val providerCheckResults: StateFlow<Map<String, ProviderCheckResult>> = _providerCheckResults.asStateFlow()

    private val _testingProviderId = MutableStateFlow<String?>(null)
    val testingProviderId: StateFlow<String?> = _testingProviderId.asStateFlow()

    private val _refreshingAllModels = MutableStateFlow(false)
    val refreshingAllModels: StateFlow<Boolean> = _refreshingAllModels.asStateFlow()

    fun testProvider(providerId: String) {
        viewModelScope.launch {
            _testingProviderId.value = providerId
            val result = runtime.providerClient.testProvider(providerId)
            _providerCheckResults.value = _providerCheckResults.value + (providerId to result)
            _testingProviderId.value = null
            _statusBanner.value = "${providerId}: ${result.message}"
        }
    }

    fun refreshAllModels() {
        viewModelScope.launch {
            _refreshingAllModels.value = true
            val map = runtime.providerClient.refreshAllConfiguredModels()
            _refreshingAllModels.value = false
            _statusBanner.value = "Modelos atualizados de ${map.size} provedor(es)"
        }
    }
}
