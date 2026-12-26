package org.ea2oy.omnishack.modes.ft

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

enum class Ft2DecodePhase {
    PHASE_1_FAST_PARTNER,
    PHASE_2_DEEP_BOUNDED
}

data class Ft2SlotTiming(
    val slotIndex: Long,
    val isEvenSlot: Boolean,
    val cycleStartUtcMs: Long,
    val phase1TriggerUtcMs: Long,
    val hardDeadlineUtcMs: Long,
    val nextTxStartUtcMs: Long
)

data class Ft2DecodeCycleReport(
    val slotIndex: Long,
    val phase1Messages: List<FtDecodedMessage>,
    val phase2Messages: List<FtDecodedMessage>,
    val phase2TruncatedByHardDeadline: Boolean,
    val elapsedMs: Long
) {
    val allUniqueMessages: List<FtDecodedMessage>
        get() = (phase1Messages + phase2Messages).distinctBy { "${it.rawText}@${(it.audioFreqHz / 15f).toInt()}" }
}

/**
 * FT2 (3.8 s cycle) 2-Phase Hard-Deadline Decoder Scheduler (Carbon Review §1.2 & ADR-006):
 * - Phase 1 (Early Fast Pass at T_cycle_end - 450 ms): decodes active QSO partner + strong signals
 *   so auto-sequencer knows the next TX reply before the slot ends.
 * - Phase 2 (Deep Pass): runs ONLY within the remaining budget up to T_tx_start - 150 ms.
 *   If CPU cannot finish in time, Phase 2 is cancelled cleanly so TX PTT + GFSK audio NEVER starts late!
 */
class Ft2HardDeadlineScheduler(
    private val cycleDurationMs: Long = FT2_CYCLE_MS,
    private val phase1LeadBeforeEndMs: Long = 450L,
    private val hardDeadlineLeadBeforeTxMs: Long = 150L
) {
    fun computeSlotTiming(utcNowMs: Long): Ft2SlotTiming {
        val slotIndex = utcNowMs / cycleDurationMs
        val start = slotIndex * cycleDurationMs
        val nextStart = start + cycleDurationMs
        return Ft2SlotTiming(
            slotIndex = slotIndex,
            isEvenSlot = (slotIndex % 2L) == 0L,
            cycleStartUtcMs = start,
            phase1TriggerUtcMs = nextStart - phase1LeadBeforeEndMs,
            hardDeadlineUtcMs = nextStart - hardDeadlineLeadBeforeTxMs,
            nextTxStartUtcMs = nextStart
        )
    }

    /**
     * Executes Phase 1 fast pass and bounded Phase 2 deep pass with a strict Hard Deadline.
     */
    suspend fun executeTwoPhaseDecode(
        slotTiming: Ft2SlotTiming,
        nowUtcMsProvider: () -> Long,
        runPhase1Fast: suspend () -> List<FtDecodedMessage>,
        runPhase2Deep: suspend () -> List<FtDecodedMessage>
    ): Ft2DecodeCycleReport {
        val t0 = nowUtcMsProvider()
        val p1 = runPhase1Fast()

        val remainingBudgetMs = (slotTiming.hardDeadlineUtcMs - nowUtcMsProvider()).coerceAtLeast(0L)
        var truncated = false
        val p2 = if (remainingBudgetMs >= 25L) {
            try {
                val res = withTimeoutOrNull(remainingBudgetMs) { runPhase2Deep() }
                if (res == null) {
                    truncated = true
                    emptyList()
                } else {
                    res
                }
            } catch (_: CancellationException) {
                truncated = true
                emptyList()
            }
        } else {
            truncated = true
            emptyList()
        }

        val elapsed = (nowUtcMsProvider() - t0).coerceAtLeast(0L)
        return Ft2DecodeCycleReport(
            slotIndex = slotTiming.slotIndex,
            phase1Messages = p1,
            phase2Messages = p2,
            phase2TruncatedByHardDeadline = truncated,
            elapsedMs = elapsed
        )
    }

    companion object {
        const val FT2_CYCLE_MS = 3_800L
        const val FT2_HARD_DEADLINE_LEAD_MS = 150L
    }
}
