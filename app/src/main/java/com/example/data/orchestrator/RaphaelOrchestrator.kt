package com.example.data.orchestrator

import com.example.android.AndroidActionController
import com.example.data.ai.AiEngine
import com.example.data.apihub.ApiHubEngine
import com.example.data.apihub.ApiRegistry
import com.example.data.model.AgentType
import com.example.data.model.OrchestratedTaskStatus
import com.example.data.model.SafetyLevel
import com.example.data.prefs.RaphaelSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/**
 * Central RAPHAEL ORCHESTRATOR coordinating all 8 Agents, Tool Router, API Hub,
 * Android Actions, Continuous Task Mode, and Unified Response Synthesis.
 */
class RaphaelOrchestrator(
    private val aiEngine: AiEngine,
    private val apiHubEngine: ApiHubEngine,
    private val androidController: AndroidActionController,
) {

    val parallelEngine = ParallelTaskEngine()

    private val _continuousState = MutableStateFlow<ContinuousObjectiveState?>(null)
    val continuousState: StateFlow<ContinuousObjectiveState?> = _continuousState.asStateFlow()

    suspend fun executeMultiCommandPlan(
        plan: OrchestrationPlan,
        scope: CoroutineScope,
        settings: RaphaelSettings,
        systemInstruction: String,
        attachedDocumentText: String?,
        onCreateTaskRecord: suspend (title: String, notes: String) -> Unit,
        onLogActivity: suspend (category: String, title: String, detail: String, status: String) -> Unit,
    ): OrchestrationPlan {
        val executor = buildExecutor(
            settings = settings,
            systemInstruction = systemInstruction,
            attachedDocumentText = attachedDocumentText,
            onCreateTaskRecord = onCreateTaskRecord,
            onLogActivity = onLogActivity,
        )
        return parallelEngine.runPlan(
            initialPlan = plan,
            scope = scope,
            perTaskTimeoutMs = settings.timeoutSeconds * 1000L,
            executor = executor,
        )
    }

    suspend fun retryFailedInCurrentPlan(
        scope: CoroutineScope,
        settings: RaphaelSettings,
        systemInstruction: String,
        attachedDocumentText: String?,
        onCreateTaskRecord: suspend (title: String, notes: String) -> Unit,
        onLogActivity: suspend (category: String, title: String, detail: String, status: String) -> Unit,
    ): OrchestrationPlan? {
        val executor = buildExecutor(
            settings = settings,
            systemInstruction = systemInstruction,
            attachedDocumentText = attachedDocumentText,
            onCreateTaskRecord = onCreateTaskRecord,
            onLogActivity = onLogActivity,
        )
        parallelEngine.retryFailedTasks(scope, settings.timeoutSeconds * 1000L, executor)
        return parallelEngine.planState.value
    }

    private fun buildExecutor(
        settings: RaphaelSettings,
        systemInstruction: String,
        attachedDocumentText: String?,
        onCreateTaskRecord: suspend (title: String, notes: String) -> Unit,
        onLogActivity: suspend (category: String, title: String, detail: String, status: String) -> Unit,
    ): TaskExecutor = TaskExecutor { task, dependencyResults ->
        try {
            val apiId = task.targetApiId
            val apiContext = if (apiId != null) {
                val entry = ApiRegistry.findById(apiId)
                if (entry == null) {
                    return@TaskExecutor Result.failure(IllegalStateException("API '$apiId' not registered."))
                }
                if (entry.id in settings.disabledApiIds) {
                    return@TaskExecutor Result.failure(IllegalStateException("${entry.name} is disabled in API Hub."))
                }
                val cred = settings.apiCredentials[entry.id]
                val query = task.parameters["query"].orEmpty().ifBlank { entry.sampleQuery }
                val apiRes = apiHubEngine.execute(entry, query, cred)
                if (apiRes.isFailure) {
                    val err = apiRes.exceptionOrNull()?.message ?: "API call failed"
                    onLogActivity("ERROR", "${entry.name} failed", err, "FAILED")
                    return@TaskExecutor Result.failure(IllegalStateException(err))
                }
                val data = apiRes.getOrThrow()
                onLogActivity(
                    "PLUGIN",
                    "API Hub: ${entry.name}",
                    "HTTP ${data.httpStatus} (${if (data.fromCache) "cached" else "${data.latencyMs}ms"})",
                    "SUCCESS",
                )
                "Verified ${entry.name} Response:\n${data.summary}\nRaw Snippet:\n${data.rawJson.take(1500)}"
            } else ""

            val sideEffectSummary = when (task.assignedAgent) {
                AgentType.TASK -> {
                    val title = task.parameters["title"].orEmpty().ifBlank { task.description }
                    onCreateTaskRecord(title.take(140), "Created via RAPHAEL Orchestrator")
                    "Task/Reminder saved to your RAPHAEL Tasks list."
                }
                AgentType.ANDROID -> {
                    val diag = androidController.getDeviceDiagnostics()
                    val lower = task.description.lowercase()
                    when {
                        "timer" in lower -> {
                            val mins = Regex("(\\d+)\\s*min").find(lower)?.groupValues?.get(1)?.toIntOrNull() ?: 5
                            val res = androidController.startTimer(mins * 60, "RAPHAEL Timer")
                            res.getOrElse { it.localizedMessage ?: "Timer launch attempted" }
                        }
                        else -> {
                            "Device Telemetry (${diag.manufacturer} ${diag.deviceModel}): " +
                                "Android ${diag.androidVersion}, Network=${diag.networkType}, " +
                                "Battery=${diag.batteryPercent}%, Free RAM=${diag.availableRamMb}/${diag.totalRamMb} MB."
                        }
                    }
                }
                else -> ""
            }

            // If a direct read-only API call was requested without deep synthesis, or if we should synthesize cleanly:
            val depSection = if (dependencyResults.isNotEmpty()) {
                "\n\nUpstream Task Findings:\n" + dependencyResults.entries.joinToString("\n\n") { (id, v) ->
                    "[$id]:\n$v"
                }
            } else ""

            val docSection = if (!attachedDocumentText.isNullOrBlank() && task.assignedAgent == AgentType.FILE) {
                "\n\nAttached Document:\n${attachedDocumentText.take(6000)}"
            } else ""

            val combinedPrompt = buildString {
                append("Execute sub-task as ${task.assignedAgent.title}: ${task.description}\n")
                if (apiContext.isNotBlank()) append("\n$apiContext\n")
                if (sideEffectSummary.isNotBlank()) append("\nAndroid Action Result: $sideEffectSummary\n")
                if (depSection.isNotBlank()) append(depSection)
                if (docSection.isNotBlank()) append(docSection)
                append("\nBe strictly factual. Summarize verified results concisely.")
            }

            val buffer = StringBuilder()
            aiEngine.streamChatResponse(
                promptText = combinedPrompt,
                history = emptyList(),
                attachedImage = null,
                attachedDocumentText = null,
                systemInstruction = "$systemInstruction\n\nAgent Role: ${task.assignedAgent.systemPrompt}",
                settings = settings,
            ).collect { ev ->
                buffer.clear()
                buffer.append(ev.accumulatedText)
            }

            val finalText = buffer.toString().ifBlank {
                listOf(apiContext, sideEffectSummary).filter { it.isNotBlank() }.joinToString("\n")
            }
            Result.success(finalText.ifBlank { "Task completed." })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun formatAggregatedReport(plan: OrchestrationPlan): String {
        val sb = StringBuilder()
        sb.append("### Multi-Command Execution Summary\n")
        sb.append("Completed **${plan.completedCount}/${plan.totalCount}** tasks")
        if (plan.failedCount > 0) sb.append(" (${plan.failedCount} failed — successful outputs preserved)")
        sb.append(".\n\n")

        if (plan.conflictsDetected.isNotEmpty()) {
            sb.append("> **Notice:** ${plan.conflictsDetected.joinToString(" ")}\n\n")
        }

        plan.tasks.forEach { t ->
            sb.append("#### ${t.assignedAgent.title}: ${t.description}\n")
            when (t.status) {
                OrchestratedTaskStatus.COMPLETED -> {
                    sb.append(t.result.orEmpty()).append("\n\n")
                }
                OrchestratedTaskStatus.AWAITING_APPROVAL -> {
                    sb.append("*Awaiting explicit user confirmation (${t.safetyLevel.label}) in Live Task Controls.*\n\n")
                }
                OrchestratedTaskStatus.FAILED -> {
                    sb.append("**Failed:** ${t.errorMessage ?: "Unknown error"} *(Use Retry Failed to re-run safely)*\n\n")
                }
                OrchestratedTaskStatus.CANCELLED -> {
                    sb.append("*Cancelled.*\n\n")
                }
                else -> Unit
            }
        }
        return sb.toString().trim()
    }

    // --- Continuous Task Mode ---

    fun startContinuousObjective(objective: String): ContinuousObjectiveState {
        val clean = objective.trim()
        val id = "cont_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        val phases = listOf(
            ContinuousPhase(
                phaseId = "p1_inspect",
                title = "1. Scope & Telemetry Inspection",
                description = "Inspect environment, available APIs, and constraints for: $clean",
                agentType = AgentType.ANDROID,
                safetyLevel = SafetyLevel.READ_ONLY,
            ),
            ContinuousPhase(
                phaseId = "p2_analyze",
                title = "2. Deep Architecture & Risk Analysis",
                description = "Analyze architecture, failure modes, and security posture for: $clean",
                agentType = AgentType.CODING,
                safetyLevel = SafetyLevel.READ_ONLY,
            ),
            ContinuousPhase(
                phaseId = "p3_plan",
                title = "3. Implementation & Action Plan",
                description = "Generate concrete prioritized remediation steps for: $clean",
                agentType = AgentType.TASK,
                safetyLevel = SafetyLevel.REVERSIBLE,
            ),
            ContinuousPhase(
                phaseId = "p4_approve_verify",
                title = "4. Approval Gate & Final Report",
                description = "Confirm any external/stateful follow-up actions and compile final report.",
                agentType = AgentType.RESEARCH,
                safetyLevel = SafetyLevel.SENSITIVE,
            ),
        )
        val initial = ContinuousObjectiveState(
            objectiveId = id,
            objectiveText = clean,
            phases = phases,
            isRunning = false,
        )
        _continuousState.value = initial
        return initial
    }

    suspend fun runNextContinuousPhases(
        settings: RaphaelSettings,
        systemInstruction: String,
    ) {
        val state = _continuousState.value ?: return
        if (state.isCancelled) return
        _continuousState.value = state.copy(isRunning = true)

        val diag = androidController.getDeviceDiagnostics()
        val apiHealthyCount = apiHubEngine.healthMetrics.value.values.count { it.successCount > 0 }

        for (phase in _continuousState.value?.phases.orEmpty()) {
            if (_continuousState.value?.isCancelled == true) break
            if (phase.status == ContinuousPhaseStatus.COMPLETED || phase.status == ContinuousPhaseStatus.CANCELLED) {
                continue
            }
            if (phase.safetyLevel == SafetyLevel.SENSITIVE && phase.status != ContinuousPhaseStatus.AWAITING_APPROVAL) {
                updatePhase(phase.phaseId) { it.copy(status = ContinuousPhaseStatus.AWAITING_APPROVAL) }
                _continuousState.value = _continuousState.value?.copy(isRunning = false)
                return
            }
            executeContinuousPhase(phase, settings, systemInstruction, diag.toString(), apiHealthyCount)
        }

        val finalState = _continuousState.value ?: return
        if (finalState.phases.all { it.status == ContinuousPhaseStatus.COMPLETED }) {
            val report = finalState.phases.joinToString("\n\n") { "### ${it.title}\n${it.output}" }
            _continuousState.value = finalState.copy(isRunning = false, finalReport = report)
        } else {
            _continuousState.value = finalState.copy(isRunning = false)
        }
    }

    suspend fun approveContinuousGateAndResume(
        settings: RaphaelSettings,
        systemInstruction: String,
    ) {
        val state = _continuousState.value ?: return
        val gated = state.phases.firstOrNull { it.status == ContinuousPhaseStatus.AWAITING_APPROVAL } ?: return
        _continuousState.value = state.copy(isRunning = true)
        val diag = androidController.getDeviceDiagnostics()
        val apiHealthyCount = apiHubEngine.healthMetrics.value.values.count { it.successCount > 0 }
        executeContinuousPhase(gated, settings, systemInstruction, diag.toString(), apiHealthyCount)
        runNextContinuousPhases(settings, systemInstruction)
    }

    private suspend fun executeContinuousPhase(
        phase: ContinuousPhase,
        settings: RaphaelSettings,
        systemInstruction: String,
        diagSummary: String,
        apiHealthyCount: Int,
    ) {
        updatePhase(phase.phaseId) { it.copy(status = ContinuousPhaseStatus.RUNNING, errorMessage = null) }
        try {
            val objective = _continuousState.value?.objectiveText.orEmpty()
            val prevOutputs = _continuousState.value?.phases
                ?.filter { it.status == ContinuousPhaseStatus.COMPLETED }
                ?.joinToString("\n") { "${it.title}: ${it.output.take(600)}" }
                .orEmpty()

            val prompt = buildString {
                append("Continuous Objective: $objective\n")
                append("Current Phase: ${phase.title} — ${phase.description}\n")
                append("Live Telemetry: $diagSummary | Tested Healthy APIs: $apiHealthyCount\n")
                if (prevOutputs.isNotBlank()) append("Completed Phases:\n$prevOutputs\n")
                append("Provide grounded, actionable output for this phase only.")
            }

            val buf = StringBuilder()
            aiEngine.streamChatResponse(
                promptText = prompt,
                history = emptyList(),
                attachedImage = null,
                attachedDocumentText = null,
                systemInstruction = "$systemInstruction\n\n${phase.agentType.systemPrompt}",
                settings = settings,
            ).collect { ev ->
                buf.clear()
                buf.append(ev.accumulatedText)
            }
            updatePhase(phase.phaseId) {
                it.copy(status = ContinuousPhaseStatus.COMPLETED, output = buf.toString().ifBlank { "Phase completed." })
            }
        } catch (e: CancellationException) {
            updatePhase(phase.phaseId) { it.copy(status = ContinuousPhaseStatus.CANCELLED) }
            throw e
        } catch (e: Exception) {
            updatePhase(phase.phaseId) {
                it.copy(status = ContinuousPhaseStatus.FAILED, errorMessage = e.localizedMessage ?: "Phase failed")
            }
        }
    }

    fun cancelContinuousObjective() {
        val curr = _continuousState.value ?: return
        _continuousState.value = curr.copy(
            isRunning = false,
            isCancelled = true,
            phases = curr.phases.map {
                if (it.status == ContinuousPhaseStatus.PENDING ||
                    it.status == ContinuousPhaseStatus.RUNNING ||
                    it.status == ContinuousPhaseStatus.AWAITING_APPROVAL
                ) it.copy(status = ContinuousPhaseStatus.CANCELLED) else it
            }
        )
    }

    private fun updatePhase(phaseId: String, transform: (ContinuousPhase) -> ContinuousPhase) {
        val curr = _continuousState.value ?: return
        _continuousState.value = curr.copy(
            phases = curr.phases.map { if (it.phaseId == phaseId) transform(it) else it }
        )
    }
}
