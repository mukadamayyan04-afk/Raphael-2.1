package com.example

import com.example.data.model.AgentType
import com.example.data.model.OrchestratedTaskStatus
import com.example.data.model.SafetyLevel
import com.example.data.orchestrator.MultiCommandParser
import com.example.data.orchestrator.OrchestratedTask
import com.example.data.orchestrator.OrchestrationPlan
import com.example.data.orchestrator.ParallelTaskEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class MultiCommandAndParallelEngineTest {

    @Test
    fun parserExtractsCompoundTasksDependenciesConflictsAndRemovesDuplicates() {
        val parser = MultiCommandParser()
        val prompt = "Check the weather in Mumbai; Check the weather in Mumbai; Research recent AI developments; Then generate a PDF summary of findings"
        val plan = parser.parseToPlan("plan_test", prompt, maxConcurrency = 5)

        assertTrue(plan.isMultiCommand)
        assertEquals(1, plan.duplicatesRemoved)
        assertEquals(3, plan.tasks.size)

        val weatherTask = plan.tasks[0]
        val researchTask = plan.tasks[1]
        val pdfTask = plan.tasks[2]

        assertEquals(AgentType.API_INTEGRATION, weatherTask.assignedAgent)
        assertEquals("open_meteo", weatherTask.targetApiId)
        assertEquals(AgentType.RESEARCH, researchTask.assignedAgent)
        assertEquals(AgentType.FILE, pdfTask.assignedAgent)
        assertTrue(pdfTask.dependencies.contains(researchTask.taskId))
    }

    @Test
    fun parserRoutesNewPublicApisAndFallsBackWhenApiDisabled() {
        val defaultParser = MultiCommandParser()
        assertEquals("coingecko_crypto", defaultParser.routeClause("Check bitcoin crypto price").targetApiId)
        assertEquals("sunrise_sunset", defaultParser.routeClause("Check sunrise time in Pune").targetApiId)
        assertEquals("openalex_works", defaultParser.routeClause("Find scholarly papers on transformers").targetApiId)

        // When open_meteo is disabled and openweathermap is configured, router switches seamlessly
        val fallbackParser = MultiCommandParser(
            disabledApiIds = setOf("open_meteo"),
            configuredApiIds = setOf("openweathermap"),
        )
        assertEquals("openweathermap", fallbackParser.routeClause("Check weather in Mumbai").targetApiId)
    }

    @Test
    fun parallelEngineRunsIndependentTasksConcurrentlyAndRespectsMaxConcurrency() = runBlocking(Dispatchers.Default) {
        val engine = ParallelTaskEngine()
        val activeNow = AtomicInteger(0)
        val peakActive = AtomicInteger(0)
        val executionCount = AtomicInteger(0)

        val tasks = (1..4).map { idx ->
            OrchestratedTask(
                taskId = "t$idx",
                description = "Parallel item $idx",
                assignedAgent = AgentType.RESEARCH,
                requiredTools = listOf("WebSearch"),
                idempotencyKey = "k_$idx",
            )
        }
        val plan = OrchestrationPlan(
            planId = "parallel_p",
            originalPrompt = "Run 4 items",
            tasks = tasks,
            isMultiCommand = true,
            maxConcurrency = 3,
        )

        val finished = engine.runPlan(plan, this) { task, _ ->
            val current = activeNow.incrementAndGet()
            peakActive.updateAndGet { prev -> maxOf(prev, current) }
            executionCount.incrementAndGet()
            delay(80L)
            activeNow.decrementAndGet()
            Result.success("Done ${task.taskId}")
        }

        assertEquals(4, finished.completedCount)
        assertEquals(4, executionCount.get())
        assertTrue("Expected concurrent execution peak >= 2, got ${peakActive.get()}", peakActive.get() >= 2)
        assertTrue("Expected bounded concurrency <= 3, got ${peakActive.get()}", peakActive.get() <= 3)
    }

    @Test
    fun parallelEnginePreservesCompletedSiblingOnFailureAndSafelyRetriesFailedOnly() = runBlocking(Dispatchers.Default) {
        val engine = ParallelTaskEngine()
        val runCounts = mutableMapOf<String, Int>()
        var failSecondTask = true

        val plan = OrchestrationPlan(
            planId = "fail_recover",
            originalPrompt = "Sibling A and Flaky B",
            tasks = listOf(
                OrchestratedTask("t1", "Read-only weather", AgentType.API_INTEGRATION, listOf("open_meteo"), idempotencyKey = "k1"),
                OrchestratedTask("t2", "Flaky search", AgentType.RESEARCH, listOf("WebSearch"), idempotencyKey = "k2"),
                OrchestratedTask("t3", "Summarize flaky", AgentType.FILE, listOf("PdfSummaryFormatter"), dependencies = listOf("t2"), idempotencyKey = "k3"),
            ),
            isMultiCommand = true,
        )

        val firstRun = engine.runPlan(plan, this) { task, deps ->
            runCounts[task.taskId] = (runCounts[task.taskId] ?: 0) + 1
            if (task.taskId == "t2" && failSecondTask) {
                Result.failure(IllegalStateException("Transient timeout"))
            } else {
                Result.success("OK ${task.taskId} deps=${deps.keys}")
            }
        }

        assertEquals(1, firstRun.completedCount) // t1 completed and preserved
        assertEquals(2, firstRun.failedCount)    // t2 failed, t3 cascaded fail
        assertEquals(OrchestratedTaskStatus.COMPLETED, firstRun.tasks[0].status)

        // Retry failed tasks without re-executing t1!
        failSecondTask = false
        engine.retryFailedTasks(this) { task, deps ->
            runCounts[task.taskId] = (runCounts[task.taskId] ?: 0) + 1
            Result.success("OK ${task.taskId} deps=${deps.keys}")
        }

        val recovered = engine.planState.value!!
        assertEquals(3, recovered.completedCount)
        assertEquals(0, recovered.failedCount)
        assertEquals(1, runCounts["t1"]) // Idempotent: never re-ran t1
    }

    @Test
    fun safetyGateBlocksIrreversibleTaskUntilExplicitUserApproval() = runBlocking(Dispatchers.Default) {
        val engine = ParallelTaskEngine()
        val executed = AtomicInteger(0)

        val plan = OrchestrationPlan(
            planId = "gate_plan",
            originalPrompt = "Delete old cache",
            tasks = listOf(
                OrchestratedTask(
                    taskId = "t_del",
                    description = "Delete backup archive",
                    assignedAgent = AgentType.FILE,
                    requiredTools = listOf("DocumentReader"),
                    safetyLevel = SafetyLevel.IRREVERSIBLE,
                    idempotencyKey = "k_del",
                )
            ),
            isMultiCommand = false,
        )

        val job = async {
            engine.runPlan(plan, this@runBlocking) { _, _ ->
                executed.incrementAndGet()
                Result.success("Deleted after approval")
            }
        }

        delay(120L)
        assertEquals(0, executed.get())
        assertEquals(OrchestratedTaskStatus.AWAITING_APPROVAL, engine.planState.value?.tasks?.first()?.status)
        assertFalse(engine.planState.value?.isFinished == true)

        engine.approveTask("t_del")
        val finalPlan = job.await()
        assertEquals(1, executed.get())
        assertEquals(OrchestratedTaskStatus.COMPLETED, finalPlan.tasks.first().status)
    }
}
