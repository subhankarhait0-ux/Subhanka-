package com.example.data.model

/**
 * Only the three requested Delta Exchange India option underlyings.
 */
enum class SupportedAsset(
    val apiSymbol: String,
    val fallbackSymbols: List<String>,
    val displayName: String,
    val shortCode: String,
    val settlementHourIst: Int,
    val settlementMinuteIst: Int,
    val defaultContractValue: Double,
    val optimalEntryStartHourIst: Int,
    val optimalEntryStartMinIst: Int,
    val optimalEntryEndHourIst: Int,
    val optimalEntryEndMinIst: Int,
    val exitCutoffMinutesBeforeExpiry: Int
) {
    BTC(
        apiSymbol = "BTC",
        fallbackSymbols = emptyList(),
        displayName = "Bitcoin",
        shortCode = "BTC",
        settlementHourIst = 17,
        settlementMinuteIst = 30,
        defaultContractValue = 0.001,
        optimalEntryStartHourIst = 21,
        optimalEntryStartMinIst = 0,
        optimalEntryEndHourIst = 13,
        optimalEntryEndMinIst = 0,
        exitCutoffMinutesBeforeExpiry = 90
    ),
    ETH(
        apiSymbol = "ETH",
        fallbackSymbols = emptyList(),
        displayName = "Ethereum",
        shortCode = "ETH",
        settlementHourIst = 17,
        settlementMinuteIst = 30,
        defaultContractValue = 0.01,
        optimalEntryStartHourIst = 21,
        optimalEntryStartMinIst = 0,
        optimalEntryEndHourIst = 13,
        optimalEntryEndMinIst = 0,
        exitCutoffMinutesBeforeExpiry = 90
    ),
    GOLD(
        apiSymbol = "XAUT",
        fallbackSymbols = listOf("PAXG", "XAU"),
        displayName = "Gold",
        shortCode = "GOLD",
        settlementHourIst = 21,
        settlementMinuteIst = 30,
        defaultContractValue = 0.01,
        optimalEntryStartHourIst = 1,
        optimalEntryStartMinIst = 0,
        optimalEntryEndHourIst = 17,
        optimalEntryEndMinIst = 30,
        exitCutoffMinutesBeforeExpiry = 90
    );

    val settlementLabelIst: String
        get() {
            val h12 = if (settlementHourIst > 12) settlementHourIst - 12 else if (settlementHourIst == 0) 12 else settlementHourIst
            val amPm = if (settlementHourIst >= 12) "PM" else "AM"
            return String.format("%d:%02d %s IST", h12, settlementMinuteIst, amPm)
        }
}

enum class OptionSide { CALL, PUT }

enum class SignalVerdict(val label: String, val shortLabel: String) {
    STRONG_ENTRY("FAVORABLE ENTRY", "ENTRY"),
    WAIT_MONITOR("WAIT / MONITOR", "WAIT"),
    AVOID_EXIT("AVOID / GAMMA RISK", "AVOID")
}

enum class TimingPhase(val label: String) {
    EARLY_DECAY("Early Decay"),
    SWEET_SPOT("Prime Theta Window"),
    PEAK_DECAY("Peak Decay Acceleration"),
    GAMMA_DANGER("Gamma Danger Cutoff"),
    EXPIRED("Settled")
}

enum class PositionAction(val label: String) {
    HOLD_THETA("HOLD THETA"),
    BOOK_PROFIT("BOOK PROFIT"),
    ROLL_ADJUST("ADJUST / WATCH"),
    STOP_EXIT("EXIT STOP-LOSS"),
    TIME_EXIT("TIME-STOP EXIT")
}

data class OptionContract(
    val productId: Long,
    val symbol: String,
    val asset: SupportedAsset,
    val rawUnderlyingSymbol: String,
    val side: OptionSide,
    val strike: Double,
    val expiryCodeDdMmYy: String,
    val expiryEpochMillis: Long,
    val expiryLabel: String,
    val spotPrice: Double,
    val markPrice: Double,
    val lastPrice: Double,
    val bestBid: Double,
    val bestAsk: Double,
    val bidSize: Double,
    val askSize: Double,
    val impliedVol: Double,      // decimal e.g. 0.55 = 55%
    val delta: Double,
    val gamma: Double,
    val thetaPerDay: Double,     // negative for long, per 1 underlying unit
    val vega: Double,
    val openInterest: Double,
    val oiUsd: Double,
    val volume: Double,
    val contractValue: Double,
    val isGreeksComputedFallback: Boolean
) {
    val midPrice: Double
        get() = when {
            bestBid > 0.0 && bestAsk > 0.0 -> (bestBid + bestAsk) / 2.0
            markPrice > 0.0 -> markPrice
            else -> lastPrice
        }

    val spreadUsd: Double
        get() = if (bestBid > 0.0 && bestAsk >= bestBid) bestAsk - bestBid else 0.0

    val spreadPercent: Double
        get() {
            val mid = midPrice
            return if (mid > 0.0 && spreadUsd >= 0.0) (spreadUsd / mid) * 100.0 else 0.0
        }
}

data class StraddlePair(
    val asset: SupportedAsset,
    val strike: Double,
    val expiryCodeDdMmYy: String,
    val expiryEpochMillis: Long,
    val expiryLabel: String,
    val spotPrice: Double,
    val call: OptionContract?,
    val put: OptionContract?
) {
    val isComplete: Boolean get() = call != null && put != null

    val contractValue: Double
        get() = call?.contractValue ?: put?.contractValue ?: asset.defaultContractValue

    /** Combined premium for 1 unit of underlying (USD) */
    val markCreditPerUnit: Double
        get() = (call?.markPrice ?: 0.0) + (put?.markPrice ?: 0.0)

    /** Combined conservative short entry credit (selling at best bid if available, else mark) */
    val bidCreditPerUnit: Double
        get() {
            val cBid = call?.let { if (it.bestBid > 0.0) it.bestBid else it.markPrice } ?: 0.0
            val pBid = put?.let { if (it.bestBid > 0.0) it.bestBid else it.markPrice } ?: 0.0
            return cBid + pBid
        }

    /** Combined conservative exit debit (buying back at best ask if available, else mark) */
    val askDebitPerUnit: Double
        get() {
            val cAsk = call?.let { if (it.bestAsk > 0.0) it.bestAsk else it.markPrice } ?: 0.0
            val pAsk = put?.let { if (it.bestAsk > 0.0) it.bestAsk else it.markPrice } ?: 0.0
            return cAsk + pAsk
        }

    val midCreditPerUnit: Double
        get() = (call?.midPrice ?: 0.0) + (put?.midPrice ?: 0.0)

    val combinedSpreadPct: Double
        get() {
            val c = call ?: return 0.0
            val p = put ?: return 0.0
            val totalMid = c.midPrice + p.midPrice
            return if (totalMid > 0.0) ((c.spreadUsd + p.spreadUsd) / totalMid) * 100.0 else 0.0
        }

    /** Net short theta earned per day (positive value for seller) per 1 unit of underlying */
    val netShortThetaPerDay: Double
        get() = -((call?.thetaPerDay ?: 0.0) + (put?.thetaPerDay ?: 0.0))

    val netShortThetaPerHour: Double
        get() = netShortThetaPerDay / 24.0

    /** Net short delta (near 0 = neutral straddle) */
    val netShortDelta: Double
        get() = -((call?.delta ?: 0.0) + (put?.delta ?: 0.0))

    /** Net short gamma (negative; larger magnitude = sharper adverse move acceleration) */
    val netShortGamma: Double
        get() = -((call?.gamma ?: 0.0) + (put?.gamma ?: 0.0))

    val netShortVega: Double
        get() = -((call?.vega ?: 0.0) + (put?.vega ?: 0.0))

    val avgIv: Double
        get() {
            val values = listOfNotNull(
                call?.impliedVol?.takeIf { it > 0.0 },
                put?.impliedVol?.takeIf { it > 0.0 }
            )
            return if (values.isEmpty()) 0.0 else values.average()
        }

    val ivSkewPctPoints: Double
        get() {
            val cIv = call?.impliedVol ?: return 0.0
            val pIv = put?.impliedVol ?: return 0.0
            return (pIv - cIv) * 100.0
        }

    val impliedMovePct: Double
        get() = if (spotPrice > 0.0) (markCreditPerUnit / spotPrice) * 100.0 else 0.0

    val upperBreakeven: Double get() = strike + markCreditPerUnit
    val lowerBreakeven: Double get() = (strike - markCreditPerUnit).coerceAtLeast(0.0)

    val totalOiUsd: Double
        get() = (call?.oiUsd ?: 0.0) + (put?.oiUsd ?: 0.0)

    val totalVolume: Double
        get() = (call?.volume ?: 0.0) + (put?.volume ?: 0.0)

    fun creditPerLotUsd(lots: Int): Double = markCreditPerUnit * contractValue * lots
    fun thetaPerDayPerLotUsd(lots: Int): Double = netShortThetaPerDay * contractValue * lots
    fun thetaPerHourPerLotUsd(lots: Int): Double = netShortThetaPerHour * contractValue * lots
}

data class ExpiryGroup(
    val expiryCodeDdMmYy: String,
    val expiryEpochMillis: Long,
    val expiryLabel: String,
    val hoursToExpiry: Double,
    val dteTag: String,
    val spotPrice: Double,
    val atmStrike: Double,
    val pairs: List<StraddlePair>
) {
    val atmPair: StraddlePair?
        get() = pairs.minByOrNull { kotlin.math.abs(it.strike - atmStrike) }
}

data class AssetMarketSnapshot(
    val asset: SupportedAsset,
    val resolvedSymbol: String,
    val spotPrice: Double,
    val expiries: List<ExpiryGroup>,
    val errorMessage: String? = null,
    val lastUpdatedMillis: Long = 0L
) {
    val isAvailable: Boolean get() = expiries.isNotEmpty() && spotPrice > 0.0
}

data class EntryCheckItem(
    val title: String,
    val valueText: String,
    val detail: String,
    val passed: Boolean,
    val isWarning: Boolean = false
)

data class ExitPlan(
    val profitTargetCreditPerUnit: Double,
    val profitTargetGainPerUnit: Double,
    val stopLossCreditPerUnit: Double,
    val stopLossDrawdownPerUnit: Double,
    val upperGuardSpot: Double,
    val lowerGuardSpot: Double,
    val timeStopIstLabel: String,
    val riskRewardRatio: Double
)

data class ThetaPoint(
    val hoursRemaining: Double,
    val projectedStraddlePerUnit: Double,
    val decayPctCaptured: Double,
    val thetaPerHour: Double
)

data class PayoffPoint(
    val spot: Double,
    val expiryPnlPerUnit: Double,
    val nowPnlPerUnit: Double
)

data class StraddleEvaluation(
    val pair: StraddlePair,
    val hoursToExpiry: Double,
    val minutesToExpiry: Long,
    val score: Int,                  // 0..100
    val verdict: SignalVerdict,
    val timingPhase: TimingPhase,
    val headline: String,
    val rationale: String,
    val recommendedEntryWindowIst: String,
    val timeStopCutoffIst: String,
    val dailyYieldPctOnSpot: Double,
    val gammaThetaRiskRatio: Double,
    val checks: List<EntryCheckItem>,
    val exitPlan: ExitPlan,
    val thetaCurve: List<ThetaPoint>,
    val payoffCurve: List<PayoffPoint>
)

data class MonitoredStraddle(
    val id: String,
    val asset: SupportedAsset,
    val strike: Double,
    val expiryCodeDdMmYy: String,
    val expiryLabel: String,
    val expiryEpochMillis: Long,
    val entrySpot: Double,
    val entryCallMark: Double,
    val entryPutMark: Double,
    val entryCreditPerUnit: Double,
    val contractValue: Double,
    val lots: Int,
    val entryTimeMillis: Long,
    val targetDecayPct: Double,
    val stopLossMultiplier: Double
)

data class MonitoredStraddleLiveState(
    val position: MonitoredStraddle,
    val liveSpot: Double,
    val liveCallMark: Double,
    val livePutMark: Double,
    val liveStraddleMark: Double,
    val liveNetThetaPerDay: Double,
    val liveNetDelta: Double,
    val pnlPerUnitUsd: Double,
    val totalPnlUsd: Double,
    val decayCapturedPct: Double,
    val minutesToExpiry: Long,
    val targetExitMark: Double,
    val stopLossMark: Double,
    val upperBreakeven: Double,
    val lowerBreakeven: Double,
    val action: PositionAction,
    val actionReason: String,
    val hasLiveMatch: Boolean
)

data class ScannerSettings(
    val inrPerUsd: Double = 85.0,
    val refreshIntervalSeconds: Int = 30,
    val defaultLots: Int = 1,
    val profitTargetPct: Double = 50.0,
    val stopLossMultiplier: Double = 1.5,
    val maxSpreadPct: Double = 8.0,
    val minMinutesToExpiry: Int = 90
)
