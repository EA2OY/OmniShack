package org.ea2oy.omnishack.modes.ft

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.ea2oy.omnishack.core.awards.CtyDatDatabase
import org.ea2oy.omnishack.core.awards.MaidenheadGrid
import org.ea2oy.omnishack.core.clock.VirtualPrecisionClock
import org.ea2oy.omnishack.core.model.ModeCategory
import org.ea2oy.omnishack.core.model.ModeId
import org.ea2oy.omnishack.core.model.RigModulation
import org.ea2oy.omnishack.modes.api.AudioPipelineSpec
import org.ea2oy.omnishack.modes.api.ModeCommand
import org.ea2oy.omnishack.modes.api.ModemSessionDriver
import org.ea2oy.omnishack.modes.api.QsoDraftBus
import org.ea2oy.omnishack.modes.api.QsoDraftEvent
import org.ea2oy.omnishack.modes.api.WaterfallMarker
import org.ea2oy.omnishack.modes.api.WaterfallMarkerStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.math.roundToInt

internal class NativeFtModemBridge {
    companion object {
        init {
            System.loadLibrary("modem_ft")
        }
    }

    external fun nativeEncodeMessage(text: String, isFt4: Boolean, baseFreqHz: Float, sampleRateHz: Int): FloatArray?
    external fun nativeDecodeBuffer12k(audio12k: FloatArray, isFt4: Boolean, deepMode: Boolean): Array<String>?
}

/**
 * Headless FT8 / FT4 Modem Driver running inside RadioForegroundService (Carbon Review §2.1).
 * Includes real C++ NDK ft8_lib encode/decode (with 2-pass subtraction) AND built-in Simulator Mode
 * so operators can practice FT8/FT4 from Minute 1 without any radio attached.
 */
class FtModemDriver(
    private val clock: VirtualPrecisionClock,
    private val qsoDraftBus: QsoDraftBus,
    private val ctyDb: CtyDatDatabase? = null,
    private val dialFreqProvider: () -> Long = { 14_074_000L },
    private val onTransmitSlotPcm12k: ((FloatArray, String) -> Unit)? = null,
    private val ft2Modulate12k: ((ByteArray, Float) -> FloatArray)? = null,
    private val ft2Demodulate12k: ((FloatArray, Float) -> ByteArray)? = null,
    private val workedCallsignsProvider: () -> Set<String> = { emptySet() },
    private val workedDxccProvider: () -> Set<String> = { emptySet() }
) : ModemSessionDriver<FtModeState> {

    override val modeId: ModeId get() = _state.value.activeMode
    override val category: ModeCategory = ModeCategory.WEAK_SIGNAL
    override val nativeLibName: String = "modem_ft"
    override val audioSpec: AudioPipelineSpec = AudioPipelineSpec.BasebandModem(modemSampleRateHz = 12_000)
    override val recommendedRigMode: RigModulation = RigModulation.USB_DATA

    private val sequencer = FtAutoSequencer()
    private val ft2Scheduler = Ft2HardDeadlineScheduler()
    private val wsprHopper = WsprBandHopper()
    private val nativeBridge by lazy { NativeFtModemBridge() }
    @Volatile
    var udpEmitter: WsjtxUdpEmitter? = null

    private val _state = MutableStateFlow(FtModeState())
    override val state: StateFlow<FtModeState> = _state.asStateFlow()

    private val _markers = MutableStateFlow(buildMarkers(1500f, 1500f, 50f))
    override val waterfallMarkers: StateFlow<List<WaterfallMarker>> = _markers.asStateFlow()

    private var rxSlotBuffer = FloatArray(12_000 * 15)
    private var rxWritePos = 0
    private var txWaveBuffer: FloatArray? = null
    private var txReadPos = 0
    private var lastSlotIndex: Long = -1L
    private var running = false

    override fun start() {
        running = true
        rxWritePos = 0
    }

    override fun stop() {
        running = false
        txWaveBuffer = null
        txReadPos = 0
    }

    fun setActiveSubMode(mode: ModeId) {
        if (mode != ModeId.FT8 && mode != ModeId.FT4 && mode != ModeId.FT2 && mode != ModeId.WSPR) return
        val bw = mode.nominalBandwidthHz.toFloat()
        _state.update { it.copy(activeMode = mode) }
        _markers.value = buildMarkers(_state.value.rxFreqHz, _state.value.txFreqHz, bw)
        rxSlotBuffer = FloatArray(
            when (mode) {
                ModeId.FT2 -> 12_000 * 4
                ModeId.FT4 -> 12_000 * 8
                ModeId.WSPR -> 12_000 * 120
                else -> 12_000 * 15
            }
        )
        rxWritePos = 0
    }

    fun queueSotamatOffGridSpot(slot1To99: Int = 1) {
        val frame = SotamatFrameEncoder.buildCompactCommandFrame(_state.value.myCallsign, SotamatFrameEncoder.OffGridAction.SELF_SPOT, slot1To99)
        onCommand(ModeCommand.SendFreeText(frame))
    }

    fun getFt2Scheduler(): Ft2HardDeadlineScheduler = ft2Scheduler
    fun getWsprHopper(): WsprBandHopper = wsprHopper

    fun setSimulatorMode(enabled: Boolean) {
        _state.update { it.copy(simulatorMode = enabled) }
    }

    fun updateFilters(transform: (FtFilterState) -> FtFilterState) {
        _state.update { it.copy(filters = transform(it.filters)) }
    }

    fun pickFreeTxFrequency() {
        val free = sequencer.findBestFreeTxFrequency(_state.value.decodes)
        onCommand(ModeCommand.SetTxFrequency(free))
    }

    fun armWaitAndPounce(callsign: String, freqHz: Float) {
        _state.update { sequencer.armWaitAndPounce(it, callsign, freqHz) }
        refreshMarkers()
    }

    override fun onRxAudioSamples(samples: FloatArray, sampleRateHz: Int, monotonicTimestampNs: Long) {
        if (!running) return
        val cur = _state.value
        val cycleMs = cur.activeMode.cycleDurationMs.coerceAtLeast(3_800L)
        val utcNow = clock.currentUtcMillis()
        val slotIdx = utcNow / cycleMs
        val phaseMs = clock.cyclePhaseMillis(cycleMs)
        val progress = (phaseMs.toFloat() / cycleMs.toFloat()).coerceIn(0f, 1f)

        _state.update { it.copy(cycleProgress = progress) }

        val space = rxSlotBuffer.size - rxWritePos
        val toCopy = minOf(samples.size, space)
        if (toCopy > 0) {
            System.arraycopy(samples, 0, rxSlotBuffer, rxWritePos, toCopy)
            rxWritePos += toCopy
        }

        if (lastSlotIndex != -1L && slotIdx != lastSlotIndex) {
            // 1) Cycle boundary reached -> decode accumulated RX audio
            val minSamples = if (cur.activeMode == ModeId.FT2) 12_000 * 2 else 12_000 * 4
            if (cur.simulatorMode) {
                injectSimulatedCycle(utcNow)
            } else if (rxWritePos >= minSamples) {
                val snapshot = rxSlotBuffer.copyOf(rxWritePos)
                decodeAudio12k(snapshot, utcNow)
            }
            rxWritePos = 0

            // 2) Synchronous Slot TX Scheduler (P0-01): fire real RF TX on assigned Even/Odd boundary!
            val updated = _state.value
            val isEvenSlot = (slotIdx % 2L) == 0L
            val isMyTxSlot = (updated.txEvenSlot == isEvenSlot) || updated.activeMode == ModeId.WSPR
            if (updated.txEnabled && !updated.simulatorMode && isMyTxSlot && updated.pendingTxMessage.isNotBlank()) {
                val wave = prepareTxWaveformForCurrentMessage()
                if (wave != null && wave.isNotEmpty()) {
                    onTransmitSlotPcm12k?.invoke(wave, "${updated.activeMode.displayName} TX: ${updated.pendingTxMessage}")
                }
            } else if (updated.isCurrentlyTransmittingSlot) {
                _state.update { it.copy(isCurrentlyTransmittingSlot = false) }
            }
        }
        lastSlotIndex = slotIdx
    }

    override fun pollTxAudioSamples(outBuffer: FloatArray, sampleRateHz: Int): Int {
        val tx = txWaveBuffer ?: return 0
        val remaining = tx.size - txReadPos
        if (remaining <= 0) {
            txWaveBuffer = null
            txReadPos = 0
            _state.update { it.copy(isCurrentlyTransmittingSlot = false) }
            return 0
        }
        val toCopy = minOf(outBuffer.size, remaining)
        System.arraycopy(tx, txReadPos, outBuffer, 0, toCopy)
        txReadPos += toCopy
        return toCopy
    }

    fun prepareTxWaveformForCurrentMessage(): FloatArray? {
        val cur = _state.value
        if (!cur.txEnabled || cur.pendingTxMessage.isBlank()) return null
        val wave = when (cur.activeMode) {
            ModeId.WSPR -> {
                val symbols = WsprCodec.encodeSymbols(WsprMessage(cur.myCallsign, cur.myGrid.take(4), 30))
                WsprCodec.synthesizePcm12k(symbols, cur.txFreqHz)
            }
            ModeId.FT2 -> {
                val enc = ft2Modulate12k
                if (enc != null) {
                    enc(cur.pendingTxMessage.take(13).toByteArray(Charsets.US_ASCII), cur.txFreqHz)
                } else {
                    nativeBridge.nativeEncodeMessage(cur.pendingTxMessage, true, cur.txFreqHz, 12_000)
                }
            }
            ModeId.FT4 -> nativeBridge.nativeEncodeMessage(cur.pendingTxMessage, true, cur.txFreqHz, 12_000)
            else -> nativeBridge.nativeEncodeMessage(cur.pendingTxMessage, false, cur.txFreqHz, 12_000)
        }
        txWaveBuffer = wave
        txReadPos = 0
        if (wave != null) {
            _state.update { it.copy(isCurrentlyTransmittingSlot = true) }
        }
        return wave
    }

    /**
     * Runs native C++ ft8_lib / FT2 decoding on a 12 kHz buffer (also usable directly from Simulator / WAV test).
     */
    fun decodeAudio12k(audio12k: FloatArray, utcMillis: Long): List<FtDecodedMessage> {
        val cur = _state.value
        val timeFmt = SimpleDateFormat("HHmmss", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val label = timeFmt.format(Date(utcMillis))

        if (cur.activeMode == ModeId.FT2) {
            val dec = ft2Demodulate12k
            if (dec != null) {
                val bytes = dec(audio12k, cur.rxFreqHz)
                val txt = bytes.toString(Charsets.US_ASCII).trim()
                if (txt.isNotBlank()) {
                    val msg = enrichMessage(
                        FtAutoSequencer.parseDecodedLine(
                            id = UUID.randomUUID().toString(),
                            utcLabel = label,
                            snrDb = -8,
                            dtSec = 0.0f,
                            freqHz = cur.rxFreqHz,
                            rawText = txt,
                            myCallsign = cur.myCallsign
                        ),
                        cur.myGrid
                    )
                    applyDecodedBatch(listOf(msg), utcMillis)
                    return listOf(msg)
                }
                return emptyList()
            }
        }
        if (cur.activeMode == ModeId.WSPR) {
            return emptyList()
        }

        val isFt4 = cur.activeMode == ModeId.FT4
        val rawHits = nativeBridge.nativeDecodeBuffer12k(audio12k, isFt4, cur.deepDecodeEnabled).orEmpty()

        val parsed = rawHits.mapNotNull { line ->
            val parts = line.split('|', limit = 4)
            if (parts.size < 4) return@mapNotNull null
            val freq = parts[0].toFloatOrNull() ?: return@mapNotNull null
            val dt = parts[1].toFloatOrNull() ?: 0f
            val snr = parts[2].toIntOrNull() ?: -15
            val text = parts[3]
            clock.recordDecodedDtSeconds(dt.toDouble())
            enrichMessage(
                FtAutoSequencer.parseDecodedLine(
                    id = UUID.randomUUID().toString(),
                    utcLabel = label,
                    snrDb = snr,
                    dtSec = dt,
                    freqHz = freq,
                    rawText = text,
                    myCallsign = cur.myCallsign
                ),
                cur.myGrid
            )
        }
        applyDecodedBatch(parsed, utcMillis)
        return parsed
    }

    /**
     * Generates realistic simulated FT8/FT4 band activity (and replies to user's CQ or calls!) for sofa practice.
     */
    fun injectSimulatedCycle(utcMillis: Long = clock.currentUtcMillis()) {
        val cur = _state.value
        val timeFmt = SimpleDateFormat("HHmmss", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val label = timeFmt.format(Date(utcMillis))
        val myCall = cur.myCallsign.uppercase()
        val simulated = mutableListOf<FtDecodedMessage>()

        // Realistic European / DX / POTA band traffic
        val samples = listOf(
            Triple(920f, -6, "CQ POTA F5ABC JN18"),
            Triple(1240f, -12, "CQ DL1XYZ JO31"),
            Triple(1680f, -16, "CQ DX JA1KLM PM95"),
            Triple(2050f, -4, "CQ SOTA G4QRS IO91"),
            Triple(2310f, -18, "EA8/DK2MN EA2AA RR73")
        )
        for ((freq, snr, txt) in samples) {
            simulated.add(
                enrichMessage(
                    FtAutoSequencer.parseDecodedLine(UUID.randomUUID().toString(), label, snr, 0.1f, freq, txt, myCall),
                    cur.myGrid
                )
            )
        }

        // Interactive simulated QSO bot: replies step-by-step when TX is enabled!
        if (cur.txEnabled) {
            when (cur.qsoPhase) {
                FtQsoPhase.CALLING_CQ -> {
                    simulated.add(
                        0,
                        enrichMessage(
                            FtAutoSequencer.parseDecodedLine(
                                UUID.randomUUID().toString(), label, -8, 0.0f, 1450f,
                                "$myCall F5ABC JN18", myCall
                            ),
                            cur.myGrid
                        )
                    )
                }
                FtQsoPhase.CALLING_STATION -> {
                    val partner = cur.activePartnerCall ?: "F5ABC"
                    simulated.add(
                        0,
                        enrichMessage(
                            FtAutoSequencer.parseDecodedLine(
                                UUID.randomUUID().toString(), label, -9, 0.0f, cur.rxFreqHz,
                                "$myCall $partner -07", myCall
                            ),
                            cur.myGrid
                        )
                    )
                }
                FtQsoPhase.SENT_REPORT -> {
                    val partner = cur.activePartnerCall ?: "F5ABC"
                    simulated.add(
                        0,
                        enrichMessage(
                            FtAutoSequencer.parseDecodedLine(
                                UUID.randomUUID().toString(), label, -8, 0.0f, cur.rxFreqHz,
                                "$myCall $partner R-10", myCall
                            ),
                            cur.myGrid
                        )
                    )
                }
                FtQsoPhase.SENT_R_REPORT -> {
                    val partner = cur.activePartnerCall ?: "F5ABC"
                    simulated.add(
                        0,
                        enrichMessage(
                            FtAutoSequencer.parseDecodedLine(
                                UUID.randomUUID().toString(), label, -8, 0.0f, cur.rxFreqHz,
                                "$myCall $partner RR73", myCall
                            ),
                            cur.myGrid
                        )
                    )
                }
                FtQsoPhase.SENT_RR73 -> {
                    val partner = cur.activePartnerCall ?: "F5ABC"
                    simulated.add(
                        0,
                        enrichMessage(
                            FtAutoSequencer.parseDecodedLine(
                                UUID.randomUUID().toString(), label, -8, 0.0f, cur.rxFreqHz,
                                "$myCall $partner 73", myCall
                            ),
                            cur.myGrid
                        )
                    )
                }
                else -> {}
            }
        }
        applyDecodedBatch(simulated, utcMillis)
    }

    private fun applyDecodedBatch(batch: List<FtDecodedMessage>, utcMillis: Long) {
        if (batch.isEmpty()) return
        val cur = _state.value
        val seq = sequencer.onCycleDecoded(cur, batch, dialFreqProvider(), utcMillis)
        val mergedDecodes = (batch + seq.newState.decodes).take(120)
        val mergedDirected = (batch.filter { it.isDirectedToMe } + seq.newState.directedToMe).take(40)
        _state.value = seq.newState.copy(
            decodes = mergedDecodes,
            directedToMe = mergedDirected
        )
        refreshMarkers()
        val emitter = udpEmitter
        if (emitter != null) {
            val modeSym = when (cur.activeMode) {
                ModeId.FT4 -> "+"
                ModeId.FT2 -> "*"
                else -> "~"
            }
            val msOfDay = (utcMillis % 86_400_000L).toInt()
            batch.forEach { m ->
                emitter.sendPacket(
                    emitter.buildDecodePacket(
                        msSinceMidnightUtc = msOfDay,
                        snrDb = m.snrDb,
                        deltaTimeSec = m.dtSec.toDouble(),
                        deltaFreqHz = m.audioFreqHz.toInt(),
                        modeSymbol = modeSym,
                        message = m.rawText
                    )
                )
            }
            seq.committedQso?.let { q ->
                emitter.sendPacket(emitter.buildQsoLoggedSummaryPacket(q))
            }
        }
        seq.committedQso?.let { qsoDraftBus.emit(QsoDraftEvent.AutoCommitQso(it)) }
    }

    private fun enrichMessage(msg: FtDecodedMessage, myGrid: String): FtDecodedMessage {
        val call = msg.callerCallsign?.uppercase()
        val entity = if (call != null) ctyDb?.lookup(call) else null
        val path = if (!msg.gridOrReport.isNullOrBlank() && FtAutoSequencer.isGridSquare(msg.gridOrReport)) {
            MaidenheadGrid.calculatePathBetweenGrids(myGrid, msg.gridOrReport)
        } else null
        val workedCalls = workedCallsignsProvider()
        val workedDxcc = workedDxccProvider()
        val isB4 = call != null && workedCalls.contains(call)
        val isNewEntity = entity != null && workedDxcc.isNotEmpty() && !workedDxcc.contains(entity.name.uppercase())

        return msg.copy(
            dxccName = entity?.name,
            isNewDxcc = isNewEntity,
            isWorkedBefore = isB4,
            distanceKm = path?.distanceKm?.roundToInt(),
            azimuthDeg = path?.shortPathAzimuthDeg?.roundToInt()
        )
    }

    override fun onCommand(command: ModeCommand) {
        when (command) {
            is ModeCommand.SetRxFrequency -> {
                val f = command.audioFreqHz.coerceIn(200f, 3000f)
                _state.update {
                    it.copy(
                        rxFreqHz = f,
                        txFreqHz = if (it.holdTxFreq) it.txFreqHz else f
                    )
                }
                refreshMarkers()
            }
            is ModeCommand.SetTxFrequency -> {
                val f = command.audioFreqHz.coerceIn(200f, 3000f)
                _state.update { it.copy(txFreqHz = f) }
                refreshMarkers()
            }
            is ModeCommand.ToggleTxEnabled -> {
                _state.update { it.copy(txEnabled = command.enabled) }
            }
            ModeCommand.AbortTxImmediately -> {
                txWaveBuffer = null
                txReadPos = 0
                _state.update { it.copy(txEnabled = false, isCurrentlyTransmittingSlot = false) }
            }
            is ModeCommand.SelectCallsign -> {
                _state.update { sequencer.callStation(it, command.callsign, command.audioFreqHz, command.grid) }
                refreshMarkers()
            }
            is ModeCommand.QueueCallsign -> {
                _state.update {
                    sequencer.enqueuePileupCaller(it, FtPileupEntry(command.callsign, command.audioFreqHz))
                }
            }
            is ModeCommand.SendFreeText -> {
                _state.update {
                    it.copy(pendingTxMessage = command.text.uppercase().take(13), txEnabled = true)
                }
            }
            is ModeCommand.StartCq -> {
                _state.update { sequencer.startCq(it, command.modifier) }
            }
            is ModeCommand.UpdateStation -> {
                _state.update {
                    it.copy(
                        myCallsign = command.callsign.trim().uppercase(),
                        myGrid = command.grid.trim().uppercase().take(6)
                    )
                }
            }
            is ModeCommand.SetHoldTxFreq -> _state.update { it.copy(holdTxFreq = command.hold) }
            is ModeCommand.SetQsoLock -> _state.update { it.copy(qsoLockEnabled = command.locked) }
            is ModeCommand.SetDeepDecode -> _state.update { it.copy(deepDecodeEnabled = command.deep) }
        }
    }

    private fun refreshMarkers() {
        val s = _state.value
        _markers.value = buildMarkers(s.rxFreqHz, s.txFreqHz, s.activeMode.nominalBandwidthHz.toFloat())
    }

    private fun buildMarkers(rxHz: Float, txHz: Float, bwHz: Float): List<WaterfallMarker> = listOf(
        WaterfallMarker("ft_rx", rxHz, bwHz, WaterfallMarkerStyle.RX_BRACKET, "RX"),
        WaterfallMarker("ft_tx", txHz, bwHz, WaterfallMarkerStyle.TX_BRACKET, "TX")
    )
}
