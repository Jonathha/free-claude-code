package com.example

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fcc.model.FccConfig
import com.example.fcc.ui.FccViewModel
import com.example.fcc.ui.screens.ModelConfigScreen
import com.example.fcc.ui.screens.ProvidersScreen

@Composable
internal fun SettingsProvidersScreen(viewModel: FccViewModel, config: FccConfig) {
    val checkResults by viewModel.providerCheckResults.collectAsStateWithLifecycle()
    val testingProviderId by viewModel.testingProviderId.collectAsStateWithLifecycle()
    val refreshingAll by viewModel.refreshingAllModels.collectAsStateWithLifecycle()
    ProvidersScreen(
        config = config,
        checkResults = checkResults,
        testingProviderId = testingProviderId,
        refreshingAll = refreshingAll,
        onRefreshAllModels = viewModel::refreshAllModels,
        onTestProvider = viewModel::testProvider,
        onSaveProvider = viewModel::updateProviderCredentials,
        onSaveCustomProvider = viewModel::upsertCustomProvider,
        onDeleteCustomProvider = viewModel::deleteCustomProvider,
        onSaveRuntime = viewModel::updateRuntimeSettings,
    )
}

@Composable
internal fun SettingsModelsScreen(viewModel: FccViewModel, config: FccConfig) {
    ModelConfigScreen(
        config = config,
        onQuickSwitchModel = viewModel::quickSelectModelAndEffort,
        onApplyModelConfig = viewModel::updateModelRouting,
    )
}
