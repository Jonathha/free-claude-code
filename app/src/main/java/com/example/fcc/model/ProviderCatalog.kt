package com.example.fcc.model

object ProviderCatalog {
    // Exact upstream insertion order is preserved across the focused provider modules.
    val ALL: List<ProviderDescriptor> = listOf(
        providerCatalogEntries01(),
        providerCatalogEntries02(),
        providerCatalogEntries03(),
        providerCatalogEntries04(),
        providerCatalogEntries05(),
        providerCatalogEntries06(),
        providerCatalogEntries07(),
        providerCatalogEntries08(),
        providerCatalogEntries09()
    ).flatten()

    private val byIdMap = ALL.associateBy { it.providerId }

    fun byId(id: String): ProviderDescriptor? = byIdMap[id]

    val recommendedSeedModels: List<String> = PROVIDER_RECOMMENDED_SEED_MODELS

    val nvidiaNimExclusions: Set<String> = NVIDIA_NIM_EXCLUSIONS
}
