package com.example.data.orchestrator

import com.example.data.model.AgentType
import com.example.data.model.OrchestratedTaskStatus
import com.example.data.model.SafetyLevel

enum class TaskPriorityLevel(val weight: Int, val label: String) {
    CRITICAL(3, "Critical"),
    HIGH(2, "High"),
    NORMAL(1, "Normal"),
    LOW(0, "Low"),
}

data class OrchestratedTask(
    val taskId: String,
    val description: String,
    val assignedAgent: AgentType,
    val requiredTools: List<String>,
    val targetApiId: String? = null,
    val parameters: Map<String, String> = emptyMap(),
    val dependencies: List<String> = emptyList(),
    val priority: TaskPriorityLevel = TaskPriorityLevel.NORMAL,
    val safetyLevel: SafetyLevel = SafetyLevel.READ_ONLY,
    val status: OrchestratedTaskStatus = OrchestratedTaskStatus.PENDING,
    val approvedByUser: Boolean = false,
    val result: String? = null,
    val errorMessage: String? = null,
    val startedAtMillis: Long = 0L,
    val durationMs: Long = 0L,
    val idempotencyKey: String = "",
)

data class OrchestrationPlan(
    val planId: String,
    val originalPrompt: String,
    val tasks: List<OrchestratedTask>,
    val isMultiCommand: Boolean,
    val conflictsDetected: List<String> = emptyList(),
    val duplicatesRemoved: Int = 0,
    val maxConcurrency: Int = 5,
    val isPaused: Boolean = false,
    val aggregatedSummary: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
) {
    val totalCount: Int get() = tasks.size
    val runningCount: Int get() = tasks.count { it.status == OrchestratedTaskStatus.RUNNING }
    val completedCount: Int get() = tasks.count { it.status == OrchestratedTaskStatus.COMPLETED }
    val failedCount: Int get() = tasks.count { it.status == OrchestratedTaskStatus.FAILED }
    val pendingCount: Int
        get() = tasks.count {
            it.status == OrchestratedTaskStatus.PENDING ||
                it.status == OrchestratedTaskStatus.AWAITING_APPROVAL ||
                it.status == OrchestratedTaskStatus.PAUSED
        }
    val progressFraction: Float
        get() = if (tasks.isEmpty()) 0f else completedCount.toFloat() / tasks.size.toFloat()
    val isFinished: Boolean
        get() = tasks.isNotEmpty() && tasks.all {
            it.status == OrchestratedTaskStatus.COMPLETED ||
                it.status == OrchestratedTaskStatus.FAILED ||
                it.status == OrchestratedTaskStatus.CANCELLED
        }
}

enum class ContinuousPhaseStatus {
    PENDING, RUNNING, AWAITING_APPROVAL, COMPLETED, FAILED, CANCELLED
}

data class ContinuousPhase(
    val phaseId: String,
    val title: String,
    val description: String,
    val agentType: AgentType,
    val safetyLevel: SafetyLevel,
    val status: ContinuousPhaseStatus = ContinuousPhaseStatus.PENDING,
    val output: String = "",
    val errorMessage: String? = null,
)

data class ContinuousObjectiveState(
    val objectiveId: String,
    val objectiveText: String,
    val phases: List<ContinuousPhase>,
    val isRunning: Boolean = false,
    val isCancelled: Boolean = false,
    val finalReport: String? = null,
)
