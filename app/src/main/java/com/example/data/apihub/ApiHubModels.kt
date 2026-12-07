package com.example.data.apihub

enum class ApiCategory(val displayName: String) {
    ARTIFICIAL_INTELLIGENCE("Artificial Intelligence"),
    WEATHER("Weather"),
    NEWS("News"),
    SEARCH("Search"),
    MAPS("Maps"),
    EDUCATION("Education"),
    BOOKS("Books"),
    MOVIES("Movies"),
    GAMES("Games"),
    SPACE("Space"),
    ANIMALS("Animals"),
    MUSIC("Music"),
    PRODUCTIVITY("Productivity"),
    DEVELOPER_TOOLS("Developer Tools"),
    FINANCE("Finance"),
    ENTERTAINMENT("Entertainment"),
}

enum class ApiAuthType(val label: String) {
    NONE("No Auth"),
    API_KEY("API Key"),
    BEARER_TOKEN("Bearer Token"),
}

enum class ApiHealthState(val label: String) {
    UNKNOWN("Untested"),
    HEALTHY("Working"),
    DEGRADED("Degraded"),
    RATE_LIMITED("Rate Limited"),
    ERROR("Failed"),
    UNCONFIGURED("Unconfigured"),
}

data class ApiCatalogEntry(
    val id: String,
    val name: String,
    val category: ApiCategory,
    val description: String,
    val docsUrl: String,
    val baseUrl: String,
    val authType: ApiAuthType,
    val requiresAuth: Boolean = false,
    val apiKeyParamName: String? = null,
    val httpsSupported: Boolean = true,
    val corsInfo: String = "Yes",
    val rateLimitPerMinute: Int = 30,
    val rateLimitNotes: String,
    val pricingAndFreeTier: String,
    val privacyNotes: String,
    val responseFormat: String = "JSON",
    val keywords: List<String> = emptyList(),
    val sampleQuery: String = "",
)

data class ApiHealthMetrics(
    val apiId: String,
    val healthState: ApiHealthState = ApiHealthState.UNKNOWN,
    val totalRequests: Int = 0,
    val cacheHits: Int = 0,
    val successCount: Int = 0,
    val errorCount: Int = 0,
    val lastLatencyMs: Long = 0L,
    val lastHttpStatus: Int = 0,
    val lastError: String? = null,
    val lastCheckedAtMillis: Long = 0L,
)

data class ApiCallLog(
    val id: String,
    val apiId: String,
    val apiName: String,
    val requestSummary: String,
    val httpStatus: Int,
    val latencyMs: Long,
    val fromCache: Boolean,
    val success: Boolean,
    val errorMessage: String? = null,
    val timestampMillis: Long = System.currentTimeMillis(),
)

data class ApiExecutionResult(
    val apiId: String,
    val apiName: String,
    val httpStatus: Int,
    val rawJson: String,
    val summary: String,
    val fromCache: Boolean,
    val latencyMs: Long,
)

data class ApiTestItemResult(
    val entry: ApiCatalogEntry,
    val healthState: ApiHealthState,
    val httpStatus: Int,
    val latencyMs: Long,
    val message: String,
)

data class ApiTestSuiteReport(
    val testedAtMillis: Long = System.currentTimeMillis(),
    val working: List<ApiTestItemResult> = emptyList(),
    val failed: List<ApiTestItemResult> = emptyList(),
    val unconfigured: List<ApiTestItemResult> = emptyList(),
    val disabled: List<ApiTestItemResult> = emptyList(),
) {
    val totalCount: Int get() = working.size + failed.size + unconfigured.size + disabled.size
}
