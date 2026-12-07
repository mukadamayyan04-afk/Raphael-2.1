package com.example.data.orchestrator

import com.example.data.model.OrchestratedTaskStatus
import com.example.data.model.SafetyLevel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeout

fun interface TaskExecutor {
    suspend fun execute(
        task: OrchestratedTask,
        dependencyResults: Map<String, String>,
    ): Result<String>
}

/**
 * Dependency-aware Parallel Task Execution Engine.
 * - Executes independent tasks concurrently up to maxConcurrentTasks (default 5, max 10).
 * - Preserves completed task results on sibling failure.
 * - Prevents duplicate re-execution via completed-state/idempotency tracking.
 * - Enforces explicit approval gates for SENSITIVE and IRREVERSIBLE tasks.
 * - Supports Pause/Resume, individual task cancellation, and safe Retry Failed.
 */
class ParallelTaskEngine {

    private val _planState = MutableStateFlow<OrchestrationPlan?>(null)
    val planState: StateFlow<OrchestrationPlan?> = _planState.asStateFlow()

    private val stateMutex = Mutex()
    private val pauseFlag = MutableStateFlow(false)
    private val activeJobs = mutableMapOf<String, Job>()
    private val executedIdempotencyKeys = mutableSetOf<String>()
    private var planJob: Job? = null

    suspend fun runPlan(
        initialPlan: OrchestrationPlan,
        scope: CoroutineScope,
        perTaskTimeoutMs: Long = 30_000L,
        executor: TaskExecutor,
    ): OrchestrationPlan {
        cancelAll()
        pauseFlag.value = false
        executedIdempotencyKeys.clear()
        val boundedConcurrency = initialPlan.maxConcurrency.coerceIn(1, 10)
        _planState.value = initialPlan.copy(maxConcurrency = boundedConcurrency)

        val job = scope.async {
            executeLoop(perTaskTimeoutMs, boundedConcurrency, executor)
        }
        planJob = job
        return try {
            job.await()
        } catch (e: CancellationException) {
            markRemainingCancelled()
            throw e
        }
    }

    private suspend fun executeLoop(
        perTaskTimeoutMs: Long,
        maxConcurrency: Int,
        executor: TaskExecutor,
    ): OrchestrationPlan {
        val semaphore = Semaphore(maxConcurrency)

        while (true) {
            while (pauseFlag.value) {
                delay(120L)
            }

            val snapshot = _planState.value ?: break
            val tasksById = snapshot.tasks.associateBy { it.taskId }

            // Mark sensitive/irreversible tasks lacking approval as AWAITING_APPROVAL
            var awaitingUpdated = false
            val gatedTasks = snapshot.tasks.map { task ->
                if (task.status == OrchestratedTaskStatus.PENDING &&
                    (task.safetyLevel == SafetyLevel.SENSITIVE || task.safetyLevel == SafetyLevel.IRREVERSIBLE) &&
                    !task.approvedByUser
                ) {
                    awaitingUpdated = true
                    task.copy(status = OrchestratedTaskStatus.AWAITING_APPROVAL)
                } else {
                    task
                }
            }
            if (awaitingUpdated) {
                updatePlan { it.copy(tasks = gatedTasks) }
            }

            val currentTasks = _planState.value?.tasks ?: break
            val readyTasks = currentTasks
                .filter { task ->
                    task.status == OrchestratedTaskStatus.PENDING &&
                        task.dependencies.all { depId ->
                            tasksById[depId]?.status == OrchestratedTaskStatus.COMPLETED
                        }
                }
                .sortedByDescending { it.priority.weight }

            // Fail downstream tasks whose dependency failed or was cancelled
            var cascadeUpdated = false
            val afterCascade = currentTasks.map { task ->
                val brokenDep = task.dependencies.firstOrNull { depId ->
                    val s = tasksById[depId]?.status
                    s == OrchestratedTaskStatus.FAILED || s == OrchestratedTaskStatus.CANCELLED
                }
                if (task.status == OrchestratedTaskStatus.PENDING && brokenDep != null) {
                    cascadeUpdated = true
                    task.copy(
                        status = OrchestratedTaskStatus.FAILED,
                        errorMessage = "Blocked: dependency '$brokenDep' did not complete.",
                    )
                } else task
            }
            if (cascadeUpdated) {
                updatePlan { it.copy(tasks = afterCascade) }
            }

            if (readyTasks.isEmpty()) {
                val now = _planState.value ?: break
                val stillRunningOrAwaiting = now.tasks.any {
                    it.status == OrchestratedTaskStatus.RUNNING ||
                        it.status == OrchestratedTaskStatus.AWAITING_APPROVAL ||
                        it.status == OrchestratedTaskStatus.PAUSED
                }
                if (!stillRunningOrAwaiting) {
                    break
                }
                delay(100L)
                continue
            }

            coroutineScope {
                readyTasks.map { task ->
                    async {
                        semaphore.withPermit {
                            if (task.idempotencyKey.isNotBlank() && task.idempotencyKey in executedIdempotencyKeys) {
                                return@withPermit
                            }
                            while (pauseFlag.value) {
                                delay(100L)
                            }
                            runSingleTask(task.taskId, perTaskTimeoutMs, executor)
                        }
                    }.also { job ->
                        stateMutex.withLock { activeJobs[task.taskId] = job }
                    }
                }.awaitAll()
            }
        }

        return _planState.value ?: OrchestrationPlan("empty", "", emptyList(), false)
    }

    private suspend fun runSingleTask(
        taskId: String,
        perTaskTimeoutMs: Long,
        executor: TaskExecutor,
    ) {
        val current = _planState.value?.tasks?.firstOrNull { it.taskId == taskId } ?: return
        if (current.status == OrchestratedTaskStatus.COMPLETED ||
            current.status == OrchestratedTaskStatus.CANCELLED
        ) return

        val startMs = System.currentTimeMillis()
        updateTask(taskId) {
            it.copy(status = OrchestratedTaskStatus.RUNNING, startedAtMillis = startMs, errorMessage = null)
        }

        val depResults = _planState.value?.tasks
            ?.filter { it.taskId in current.dependencies && it.result != null }
            ?.associate { it.taskId to it.result.orEmpty() }
            .orEmpty()

        try {
            val res = withTimeout(perTaskTimeoutMs) {
                executor.execute(current, depResults)
            }
            val duration = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            res.onSuccess { output ->
                if (current.idempotencyKey.isNotBlank()) {
                    stateMutex.withLock { executedIdempotencyKeys.add(current.idempotencyKey) }
                }
                updateTask(taskId) {
                    it.copy(
                        status = OrchestratedTaskStatus.COMPLETED,
                        result = output,
                        durationMs = duration,
                        errorMessage = null,
                    )
                }
            }.onFailure { err ->
                updateTask(taskId) {
                    it.copy(
                        status = OrchestratedTaskStatus.FAILED,
                        durationMs = duration,
                        errorMessage = err.localizedMessage ?: "Task execution error",
                    )
                }
            }
        } catch (e: CancellationException) {
            val duration = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            updateTask(taskId) {
                it.copy(
                    status = OrchestratedTaskStatus.CANCELLED,
                    durationMs = duration,
                    errorMessage = "Cancelled by user",
                )
            }
            throw e
        } catch (e: Exception) {
            val duration = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            updateTask(taskId) {
                it.copy(
                    status = OrchestratedTaskStatus.FAILED,
                    durationMs = duration,
                    errorMessage = e.localizedMessage ?: "Timed out or failed",
                )
            }
        } finally {
            stateMutex.withLock { activeJobs.remove(taskId) }
        }
    }

    suspend fun approveTask(taskId: String) {
        updateTask(taskId) { task ->
            if (task.status == OrchestratedTaskStatus.AWAITING_APPROVAL) {
                task.copy(approvedByUser = true, status = OrchestratedTaskStatus.PENDING)
            } else task
        }
    }

    suspend fun rejectTask(taskId: String) {
        updateTask(taskId) { task ->
            if (task.status == OrchestratedTaskStatus.AWAITING_APPROVAL) {
                task.copy(
                    status = OrchestratedTaskStatus.CANCELLED,
                    errorMessage = "Declined by user safety gate",
                )
            } else task
        }
    }

    suspend fun pauseExecution() {
        pauseFlag.value = true
        updatePlan { plan ->
            plan.copy(
                isPaused = true,
                tasks = plan.tasks.map {
                    if (it.status == OrchestratedTaskStatus.PENDING) it.copy(status = OrchestratedTaskStatus.PAUSED) else it
                }
            )
        }
    }

    suspend fun resumeExecution() {
        pauseFlag.value = false
        updatePlan { plan ->
            plan.copy(
                isPaused = false,
                tasks = plan.tasks.map {
                    if (it.status == OrchestratedTaskStatus.PAUSED) it.copy(status = OrchestratedTaskStatus.PENDING) else it
                }
            )
        }
    }

    suspend fun cancelTask(taskId: String) {
        stateMutex.withLock { activeJobs[taskId]?.cancel() }
        updateTask(taskId) { task ->
            if (task.status != OrchestratedTaskStatus.COMPLETED) {
                task.copy(status = OrchestratedTaskStatus.CANCELLED, errorMessage = "Cancelled by user")
            } else task
        }
    }

    suspend fun retryFailedTasks(
        scope: CoroutineScope,
        perTaskTimeoutMs: Long = 30_000L,
        executor: TaskExecutor,
    ) {
        val current = _planState.value ?: return
        val resetTasks = current.tasks.map { task ->
            when {
                task.status == OrchestratedTaskStatus.FAILED && task.safetyLevel != SafetyLevel.IRREVERSIBLE ->
                    task.copy(status = OrchestratedTaskStatus.PENDING, errorMessage = null)
                else -> task
            }
        }
        updatePlan { it.copy(tasks = resetTasks) }
        executeLoop(perTaskTimeoutMs, current.maxConcurrency, executor)
    }

    fun cancelAll() {
        pauseFlag.value = false
        planJob?.cancel()
        activeJobs.values.forEach { it.cancel() }
        activeJobs.clear()
    }

    fun clearPlan() {
        cancelAll()
        _planState.value = null
    }

    private suspend fun markRemainingCancelled() {
        updatePlan { plan ->
            plan.copy(
                tasks = plan.tasks.map { task ->
                    if (task.status == OrchestratedTaskStatus.PENDING ||
                        task.status == OrchestratedTaskStatus.RUNNING ||
                        task.status == OrchestratedTaskStatus.PAUSED
                    ) {
                        task.copy(status = OrchestratedTaskStatus.CANCELLED, errorMessage = "Cancelled")
                    } else task
                }
            )
        }
    }

    suspend fun setAggregatedSummary(summary: String) {
        updatePlan { it.copy(aggregatedSummary = summary) }
    }

    private suspend fun updateTask(taskId: String, transform: (OrchestratedTask) -> OrchestratedTask) {
        stateMutex.withLock {
            val current = _planState.value ?: return
            _planState.value = current.copy(
                tasks = current.tasks.map { if (it.taskId == taskId) transform(it) else it }
            )
        }
    }

    private suspend fun updatePlan(transform: (OrchestrationPlan) -> OrchestrationPlan) {
        stateMutex.withLock {
            val current = _planState.value ?: return
            _planState.value = transform(current)
        }
    }
}
