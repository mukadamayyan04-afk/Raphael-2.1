package com.example.data.orchestrator

import com.example.data.apihub.ApiRegistry
import com.example.data.model.AgentType
import com.example.data.model.SafetyLevel

/**
 * Intelligent Tool Router + Multi-Command Parser + Task Decomposition Engine.
 * Detects compound prompts, extracts independent tasks, assigns agents/tools/APIs,
 * resolves sequential dependencies, detects conflicts, and removes duplicates.
 */
class MultiCommandParser(
    private val disabledApiIds: Set<String> = emptySet(),
    private val configuredApiIds: Set<String> = emptySet(),
) {

    data class RouteMatch(
        val agent: AgentType,
        val tools: List<String>,
        val targetApiId: String?,
        val safetyLevel: SafetyLevel,
        val priority: TaskPriorityLevel,
        val parameters: Map<String, String>,
    )

    private val sequentialLinkCues = listOf(
        "generate a pdf", "pdf summary", "create a pdf", "export summary",
        "based on", "using those", "from the research", "summarize the findings",
        "analyze the findings", "then summarize", "after that",
    )

    fun parseToPlan(
        planId: String,
        rawPrompt: String,
        maxConcurrency: Int = 5,
    ): OrchestrationPlan {
        val clauses = splitClauses(rawPrompt)
        if (clauses.isEmpty()) {
            return OrchestrationPlan(
                planId = planId,
                originalPrompt = rawPrompt,
                tasks = emptyList(),
                isMultiCommand = false,
                maxConcurrency = maxConcurrency.coerceIn(1, 10),
            )
        }

        val seenKeys = mutableSetOf<String>()
        var duplicatesRemoved = 0
        val extracted = mutableListOf<OrchestratedTask>()

        clauses.forEachIndexed { idx, clause ->
            val route = routeClause(clause)
            val normKey = "${route.agent.name}:${route.targetApiId.orEmpty()}:${clause.lowercase().replace(Regex("[^a-z0-9 ]"), "").trim()}"
            if (!seenKeys.add(normKey)) {
                duplicatesRemoved++
                return@forEachIndexed
            }
            val taskId = "task_${idx + 1}"
            extracted.add(
                OrchestratedTask(
                    taskId = taskId,
                    description = clause.trim(),
                    assignedAgent = route.agent,
                    requiredTools = route.tools,
                    targetApiId = route.targetApiId,
                    parameters = route.parameters,
                    dependencies = emptyList(),
                    priority = route.priority,
                    safetyLevel = route.safetyLevel,
                    idempotencyKey = "${planId}_$normKey",
                )
            )
        }

        // Resolve dependencies: summary/PDF/export/analysis synthesis tasks wait for upstream research/API/file tasks
        val resolvedTasks = extracted.mapIndexed { idx, task ->
            val lower = task.description.lowercase()
            val needsUpstream = sequentialLinkCues.any { lower.contains(it) } ||
                (idx > 0 && lower.startsWith("then "))
            if (needsUpstream && idx > 0) {
                val upstreamIds = extracted.subList(0, idx)
                    .filter {
                        it.assignedAgent == AgentType.RESEARCH ||
                            it.assignedAgent == AgentType.API_INTEGRATION ||
                            it.assignedAgent == AgentType.FILE ||
                            it.assignedAgent == AgentType.CODING
                    }
                    .map { it.taskId }
                    .ifEmpty { listOf(extracted[idx - 1].taskId) }
                task.copy(dependencies = upstreamIds)
            } else {
                task
            }
        }

        val conflicts = detectConflicts(resolvedTasks)

        return OrchestrationPlan(
            planId = planId,
            originalPrompt = rawPrompt,
            tasks = resolvedTasks,
            isMultiCommand = resolvedTasks.size > 1,
            conflictsDetected = conflicts,
            duplicatesRemoved = duplicatesRemoved,
            maxConcurrency = maxConcurrency.coerceIn(1, 10),
        )
    }

    internal fun splitClauses(prompt: String): List<String> {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) return emptyList()

        // Split by explicit delimiters: newlines, semicolons, numbered lists, " and ", ", " before action verbs
        val rawSegments = trimmed
            .replace(Regex("\\s+then\\s+", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("\\s+and also\\s+", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("\\s+also\\s+", RegexOption.IGNORE_CASE), "\n")
            .split(Regex("[\n;]+"))
            .flatMap { segment ->
                val commaParts = segment.split(Regex(",\\s*(?:and\\s+)?|\\s+and\\s+", RegexOption.IGNORE_CASE))
                if (commaParts.size > 1 && commaParts.count { looksLikeCommandClause(it) } >= 2) {
                    commaParts
                } else {
                    listOf(segment)
                }
            }
            .map { it.replace(Regex("^\\d+[.)]\\s*"), "").trim() }
            .filter { it.length >= 3 }

        return if (rawSegments.isEmpty()) listOf(trimmed) else rawSegments
    }

    private fun looksLikeCommandClause(fragment: String): Boolean {
        val lower = fragment.trim().lowercase()
        val actionVerbs = listOf(
            "check", "research", "find", "search", "analyze", "analyse", "create",
            "remind", "reminder", "set", "generate", "open", "tell", "get", "fetch",
            "summarize", "translate", "review", "run", "audit", "weather", "news",
            "book", "movie", "space", "mars", "currency", "exchange", "code", "pdf",
            "delete", "remove", "send", "email", "schedule", "crypto", "bitcoin", "sunrise",
        )
        return actionVerbs.any { lower.contains(it) }
    }

    private fun isCallable(apiId: String): Boolean {
        if (apiId in disabledApiIds) return false
        val entry = ApiRegistry.findById(apiId) ?: return false
        return !entry.requiresAuth || apiId in configuredApiIds
    }

    private fun pickAvailableApi(vararg candidateIds: String): String? {
        return candidateIds.firstOrNull { isCallable(it) }
    }

    fun routeClause(clause: String): RouteMatch {
        val lower = clause.lowercase()

        // Safety classification first
        val safety = when {
            listOf("delete ", "permanently remove", "wipe ", "erase ").any { it in lower } ->
                SafetyLevel.IRREVERSIBLE
            listOf("send email", "post to ", "publish ", "run automation", "execute command").any { it in lower } ->
                SafetyLevel.SENSITIVE
            listOf("create reminder", "create task", "add task", "set timer", "open app", "save memory").any { it in lower } ->
                SafetyLevel.REVERSIBLE
            else -> SafetyLevel.READ_ONLY
        }

        val priority = when {
            "urgent" in lower || "critical" in lower || "asap" in lower -> TaskPriorityLevel.HIGH
            "later" in lower || "optional" in lower -> TaskPriorityLevel.LOW
            else -> TaskPriorityLevel.NORMAL
        }

        // Tool & API routing (prefer enabled & configured/zero-auth APIs, honoring explicit user API choices)
        return when {
            listOf("sunrise", "sunset", "solar noon", "twilight").any { it in lower } -> {
                val apiId = pickAvailableApi("sunrise_sunset")
                RouteMatch(
                    agent = AgentType.API_INTEGRATION,
                    tools = listOfNotNull(apiId, "ApiHubEngine"),
                    targetApiId = apiId,
                    safetyLevel = safety,
                    priority = priority,
                    parameters = mapOf("query" to extractQueryTarget(clause, "New Delhi")),
                )
            }
            listOf("weather", "temperature", "forecast", "rain", "humidity").any { it in lower } -> {
                val apiId = if ("openweathermap" in lower && "openweathermap" !in disabledApiIds) {
                    "openweathermap"
                } else {
                    pickAvailableApi("open_meteo", "openweathermap")
                }
                RouteMatch(
                    agent = AgentType.API_INTEGRATION,
                    tools = listOfNotNull(apiId, "ApiHubEngine"),
                    targetApiId = apiId,
                    safetyLevel = safety,
                    priority = priority,
                    parameters = mapOf("query" to extractQueryTarget(clause, "Mumbai")),
                )
            }
            listOf("mars", "space", "nasa", "isro", "rocket", "orbit", "astronomy").any { it in lower } -> {
                val apiId = if (("apod" in lower || "astronomy picture" in lower) && "nasa_apod" !in disabledApiIds) {
                    "nasa_apod"
                } else {
                    pickAvailableApi("spaceflight_news", "nasa_apod")
                }
                RouteMatch(
                    agent = AgentType.API_INTEGRATION,
                    tools = listOfNotNull(apiId, "ResearchAgent"),
                    targetApiId = apiId,
                    safetyLevel = safety,
                    priority = priority,
                    parameters = mapOf("query" to extractQueryTarget(clause, "Mars")),
                )
            }
            listOf("crypto", "bitcoin", "btc", "ethereum", "eth", "solana", "coingecko").any { it in lower } -> {
                val apiId = pickAvailableApi("coingecko_crypto")
                RouteMatch(
                    agent = AgentType.API_INTEGRATION,
                    tools = listOfNotNull(apiId, "ApiHubEngine"),
                    targetApiId = apiId,
                    safetyLevel = safety,
                    priority = priority,
                    parameters = mapOf("query" to extractQueryTarget(clause, "bitcoin")),
                )
            }
            listOf("stock", "stocks", "nasdaq", "alpha vantage", "ticker").any { it in lower } -> {
                val apiId = if ("alpha_vantage" !in disabledApiIds) "alpha_vantage" else null
                RouteMatch(
                    agent = AgentType.API_INTEGRATION,
                    tools = listOfNotNull(apiId, "ApiHubEngine"),
                    targetApiId = apiId,
                    safetyLevel = safety,
                    priority = priority,
                    parameters = mapOf("query" to extractQueryTarget(clause, "IBM")),
                )
            }
            listOf("currency", "exchange rate", "usd", "inr", "eur", "finance", "forex").any { it in lower } -> {
                val apiId = pickAvailableApi("frankfurter_fx", "coingecko_crypto")
                RouteMatch(
                    agent = AgentType.API_INTEGRATION,
                    tools = listOfNotNull(apiId),
                    targetApiId = apiId,
                    safetyLevel = safety,
                    priority = priority,
                    parameters = mapOf("query" to "USD"),
                )
            }
            listOf("paper", "papers", "citation", "openalex", "academic", "scholarly").any { it in lower } -> {
                val apiId = pickAvailableApi("openalex_works", "wikipedia_summary")
                RouteMatch(
                    agent = AgentType.RESEARCH,
                    tools = listOfNotNull(apiId, "GeminiSynthesis"),
                    targetApiId = apiId,
                    safetyLevel = safety,
                    priority = priority,
                    parameters = mapOf("query" to extractQueryTarget(clause, "artificial intelligence")),
                )
            }
            listOf("book", "novel", "author", "isbn").any { it in lower } -> {
                val apiId = pickAvailableApi("open_library")
                RouteMatch(
                    agent = AgentType.API_INTEGRATION,
                    tools = listOfNotNull(apiId),
                    targetApiId = apiId,
                    safetyLevel = safety,
                    priority = priority,
                    parameters = mapOf("query" to extractQueryTarget(clause, "Clean Architecture")),
                )
            }
            listOf("movie", "show", "series", "film", "tmdb").any { it in lower } -> {
                val apiId = if ("tmdb" in lower && "tmdb_movies" !in disabledApiIds) {
                    "tmdb_movies"
                } else {
                    pickAvailableApi("tvmaze_shows", "tmdb_movies")
                }
                RouteMatch(
                    agent = AgentType.API_INTEGRATION,
                    tools = listOfNotNull(apiId),
                    targetApiId = apiId,
                    safetyLevel = safety,
                    priority = priority,
                    parameters = mapOf("query" to extractQueryTarget(clause, "Severance")),
                )
            }
            listOf("trivia", "quiz", "flashcard").any { it in lower } -> {
                val apiId = pickAvailableApi("open_trivia")
                RouteMatch(
                    agent = AgentType.API_INTEGRATION,
                    tools = listOfNotNull(apiId),
                    targetApiId = apiId,
                    safetyLevel = safety,
                    priority = priority,
                    parameters = mapOf("query" to "science"),
                )
            }
            listOf("pokemon", "pokedex", "pikachu", "pokeapi").any { it in lower } -> {
                val apiId = pickAvailableApi("pokeapi")
                RouteMatch(
                    agent = AgentType.API_INTEGRATION,
                    tools = listOfNotNull(apiId),
                    targetApiId = apiId,
                    safetyLevel = safety,
                    priority = priority,
                    parameters = mapOf("query" to extractQueryTarget(clause, "pikachu")),
                )
            }
            listOf("dog", "dogs", "puppy").any { it in lower } -> {
                val apiId = pickAvailableApi("dog_ceo")
                RouteMatch(
                    agent = AgentType.API_INTEGRATION,
                    tools = listOfNotNull(apiId),
                    targetApiId = apiId,
                    safetyLevel = safety,
                    priority = priority,
                    parameters = mapOf("query" to "random"),
                )
            }
            listOf("news", "ai developments", "recent ai", "headlines", "research", "gnews", "newsapi").any { it in lower } -> {
                val apiId = when {
                    "gnews" in lower && "gnews_api" !in disabledApiIds -> "gnews_api"
                    "newsapi" in lower && "newsapi" !in disabledApiIds -> "newsapi"
                    else -> pickAvailableApi("hacker_news", "gnews_api", "newsapi")
                }
                RouteMatch(
                    agent = AgentType.RESEARCH,
                    tools = listOfNotNull("WebSearch", apiId, "GeminiSynthesis"),
                    targetApiId = apiId,
                    safetyLevel = safety,
                    priority = priority,
                    parameters = mapOf("query" to extractQueryTarget(clause, "Android AI")),
                )
            }
            listOf("code", "project", "kotlin", "bug", "debug", "refactor", "architecture").any { it in lower } -> {
                val ghId = if ("github" in lower || "repo" in lower) pickAvailableApi("github_rest") else null
                RouteMatch(
                    agent = AgentType.CODING,
                    tools = listOfNotNull("CodeAnalyzer", ghId, "GeminiSynthesis"),
                    targetApiId = ghId,
                    safetyLevel = safety,
                    priority = priority,
                    parameters = mapOf("query" to clause),
                )
            }
            listOf("document", "file", "pdf", "attachment", "report", "summary").any { it in lower } -> {
                RouteMatch(
                    agent = AgentType.FILE,
                    tools = listOf("DocumentReader", "PdfSummaryFormatter"),
                    targetApiId = null,
                    safetyLevel = safety,
                    priority = priority,
                    parameters = mapOf("query" to clause),
                )
            }
            listOf("reminder", "task", "todo", "schedule").any { it in lower } -> {
                RouteMatch(
                    agent = AgentType.TASK,
                    tools = listOf("TaskRepository"),
                    targetApiId = null,
                    safetyLevel = safety,
                    priority = priority,
                    parameters = mapOf("title" to clause.take(120)),
                )
            }
            listOf("timer", "battery", "diagnostics", "device", "open ", "notification").any { it in lower } -> {
                RouteMatch(
                    agent = AgentType.ANDROID,
                    tools = listOf("AndroidActionController"),
                    targetApiId = null,
                    safetyLevel = safety,
                    priority = priority,
                    parameters = mapOf("action" to clause),
                )
            }
            listOf("automation", "workflow", "trigger").any { it in lower } -> {
                RouteMatch(
                    agent = AgentType.AUTOMATION,
                    tools = listOf("AutomationEngine"),
                    targetApiId = null,
                    safetyLevel = safety,
                    priority = priority,
                    parameters = mapOf("rule" to clause),
                )
            }
            else -> {
                // Match against dynamic ApiRegistry keywords preferring enabled & callable APIs
                val dynamicApi = ApiRegistry.catalog.firstOrNull { entry ->
                    isCallable(entry.id) && entry.keywords.any { kw -> lower.contains(kw) }
                }
                if (dynamicApi != null) {
                    RouteMatch(
                        agent = AgentType.API_INTEGRATION,
                        tools = listOf(dynamicApi.id),
                        targetApiId = dynamicApi.id,
                        safetyLevel = safety,
                        priority = priority,
                        parameters = mapOf("query" to extractQueryTarget(clause, dynamicApi.sampleQuery)),
                    )
                } else {
                    RouteMatch(
                        agent = AgentType.GENERAL,
                        tools = listOf("GeminiSynthesis"),
                        targetApiId = null,
                        safetyLevel = safety,
                        priority = priority,
                        parameters = mapOf("query" to clause),
                    )
                }
            }
        }
    }

    private fun extractQueryTarget(clause: String, fallback: String): String {
        val cleaned = clause
            .replace(Regex("(?i)(check|find|tell me about|get|search|what is the|information about|weather in|for)\\s+"), "")
            .trim()
            .trim('?', '.', '!')
        return cleaned.ifBlank { fallback }
    }

    private fun detectConflicts(tasks: List<OrchestratedTask>): List<String> {
        val conflicts = mutableListOf<String>()
        val hasClear = tasks.any { "clear" in it.description.lowercase() || "delete" in it.description.lowercase() }
        val hasCreate = tasks.any { "create" in it.description.lowercase() || "save" in it.description.lowercase() }
        if (hasClear && hasCreate) {
            conflicts += "Potential write/delete conflict detected: review approvals before confirming destructive actions."
        }
        return conflicts
    }
}
