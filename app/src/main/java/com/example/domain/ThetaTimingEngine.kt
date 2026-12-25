package com.example.domain

import com.example.data.model.EntryCheckItem
import com.example.data.model.ExitPlan
import com.example.data.model.MonitoredStraddle
import com.example.data.model.MonitoredStraddleLiveState
import com.example.data.model.PayoffPoint
import com.example.data.model.PositionAction
import com.example.data.model.ScannerSettings
import com.example.data.model.SignalVerdict
import com.example.data.model.StraddleEvaluation
import com.example.data.model.StraddlePair
import com.example.data.model.SupportedAsset
import com.example.data.model.ThetaPoint
import com.example.data.model.TimingPhase
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Quantitative Short Straddle Theta Timing & Entry/Exit Evaluation Engine.
 * Calibrated specifically for Delta Exchange India's BTC, ETH, and GOLD (XAUT) options.
 */
object ThetaTimingEngine {

    private val istZone: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")

    fun evaluate(
        pair: StraddlePair,
        nowMillis: Long,
        settings: ScannerSettings
    ): StraddleEvaluation {
        val diffMillis = pair.expiryEpochMillis - nowMillis
        val minutesToExpiry = (diffMillis / 60_000L).coerceAtLeast(0L)
        val hoursToExpiry = (diffMillis / 3_600_000.0).coerceAtLeast(0.0)
        val asset = pair.asset
        val minExitMin = settings.minMinutesToExpiry.coerceAtLeast(15)

        val timingPhase = when {
            minutesToExpiry <= 0L -> TimingPhase.EXPIRED
            minutesToExpiry <= minExitMin -> TimingPhase.GAMMA_DANGER
            hoursToExpiry <= 8.0 -> TimingPhase.PEAK_DECAY
            hoursToExpiry <= 36.0 -> TimingPhase.SWEET_SPOT
            else -> TimingPhase.EARLY_DECAY
        }

        // 1. Time Window Score (0..30)
        val timeScore = when {
            minutesToExpiry <= 0L -> 0
            minutesToExpiry <= minExitMin -> 4
            hoursToExpiry < 3.0 -> 14
            hoursToExpiry <= 8.0 -> 26
            hoursToExpiry <= 28.0 -> 30
            hoursToExpiry <= 72.0 -> 24
            hoursToExpiry <= 168.0 -> 18
            else -> 11
        }
        val timePassed = minutesToExpiry > minExitMin && hoursToExpiry <= 72.0
        val timeWarn = minutesToExpiry > minExitMin && hoursToExpiry > 72.0

        // 2. Spread / Liquidity Score (0..20)
        val spreadPct = pair.combinedSpreadPct
        val maxSpread = settings.maxSpreadPct
        val spreadScore = when {
            !pair.isComplete -> 0
            spreadPct <= 0.0 -> 12 // Missing live top-of-book, rely on mark cautiously
            spreadPct <= maxSpread * 0.45 -> 20
            spreadPct <= maxSpread * 0.75 -> 16
            spreadPct <= maxSpread -> 12
            spreadPct <= maxSpread * 1.4 -> 6
            else -> 2
        }
        val spreadPassed = pair.isComplete && (spreadPct <= maxSpread)
        val spreadWarn = pair.isComplete && spreadPct > maxSpread && spreadPct <= maxSpread * 1.4

        // 3. Theta Yield / IV Richness Score (0..20) — calibrated per asset vol regime
        val dailyYieldPctOnSpot = if (pair.spotPrice > 0.0 && pair.netShortThetaPerDay > 0.0) {
            (pair.netShortThetaPerDay / pair.spotPrice) * 100.0
        } else 0.0
        val ivPct = pair.avgIv * 100.0
        val minIdealIv = when (asset) {
            SupportedAsset.BTC -> 38.0
            SupportedAsset.ETH -> 46.0
            SupportedAsset.GOLD -> 13.0
        }
        val highIdealIv = when (asset) {
            SupportedAsset.BTC -> 58.0
            SupportedAsset.ETH -> 70.0
            SupportedAsset.GOLD -> 21.0
        }
        val volScore = when {
            ivPct >= highIdealIv -> 20
            ivPct >= minIdealIv -> 16
            ivPct >= minIdealIv * 0.75 -> 11
            ivPct > 0.0 -> 6
            else -> 4
        }
        val volPassed = ivPct >= minIdealIv

        // 4. Gamma-to-Theta Efficiency Score (0..20)
        // Lower ratio = smoother theta capture vs spot move acceleration
        val normalizedGamma = abs(pair.netShortGamma) * pair.spotPrice * pair.spotPrice * 0.0001
        val gammaThetaRatio = if (pair.netShortThetaPerDay > 1e-6) {
            normalizedGamma / pair.netShortThetaPerDay
        } else {
            9.99
        }
        val gtScore = when {
            gammaThetaRatio <= 0.35 -> 20
            gammaThetaRatio <= 0.65 -> 16
            gammaThetaRatio <= 1.05 -> 12
            gammaThetaRatio <= 1.65 -> 7
            else -> 3
        }
        val gtPassed = gammaThetaRatio <= 1.05

        // 5. Delta Neutrality & IV Skew Score (0..10)
        val absDelta = abs(pair.netShortDelta)
        val absSkew = abs(pair.ivSkewPctPoints)
        val neutralityScore = when {
            absDelta <= 0.08 && absSkew <= 6.0 -> 10
            absDelta <= 0.14 && absSkew <= 10.0 -> 8
            absDelta <= 0.22 -> 5
            else -> 2
        }
        val neutralPassed = absDelta <= 0.14

        val totalScore = (timeScore + spreadScore + volScore + gtScore + neutralityScore)
            .coerceIn(0, 100)
            .let { if (!pair.isComplete) it.coerceAtMost(35) else it }

        val verdict = when {
            !pair.isComplete || minutesToExpiry <= minExitMin -> SignalVerdict.AVOID_EXIT
            totalScore >= 70 -> SignalVerdict.STRONG_ENTRY
            totalScore >= 45 -> SignalVerdict.WAIT_MONITOR
            else -> SignalVerdict.AVOID_EXIT
        }

        val timeStopMillis = (pair.expiryEpochMillis - minExitMin * 60_000L)
        val timeStopIst = formatIstClock(timeStopMillis)
        val entryWindowIst = recommendedWindowLabel(asset)

        val (headline, rationale) = when {
            !pair.isComplete -> {
                "Incomplete Straddle Quote" to "Missing live Call or Put leg on this strike; pick an adjacent active strike."
            }
            minutesToExpiry <= 0L -> {
                "Contract Settled" to "Select the next upcoming expiry for ${asset.shortCode} theta scanning."
            }
            minutesToExpiry <= minExitMin -> {
                "Exit Zone — Gamma Spike Risk" to "Only ${minutesToExpiry}m left before ${asset.settlementLabelIst}. Terminal gamma dominates theta decay; avoid new short straddles."
            }
            verdict == SignalVerdict.STRONG_ENTRY -> {
                "Clean Theta Decay Window" to "${formatHoursMins(minutesToExpiry)} to expiry with ${String.format(Locale.US, "%.1f%%", ivPct)} IV and ${String.format(Locale.US, "%.1f%%", spreadPct)} combined spread. Aim for ${settings.profitTargetPct.roundToInt()}% credit capture."
            }
            verdict == SignalVerdict.WAIT_MONITOR -> {
                "Selective Entry — Watch Conditions" to when {
                    !spreadPassed -> "Bid-ask spread (${String.format(Locale.US, "%.1f%%", spreadPct)}) is wider than your ${String.format(Locale.US, "%.1f%%", maxSpread)} limit. Place passive limits or wait."
                    !gtPassed -> "Gamma risk is elevated relative to theta. Consider a slightly further expiry or tighter stop-loss."
                    !volPassed -> "Implied volatility (${String.format(Locale.US, "%.1f%%", ivPct)}) is modest for ${asset.shortCode}; prefer higher IV spikes."
                    else -> "Conditions are mixed. Monitor ATM neutrality and wait for tighter spreads before entering."
                }
            }
            else -> {
                "Stand Aside — Unfavorable Edge" to "Risk-adjusted theta efficiency is weak for this expiry. Avoid shorting ATM straddles until volatility or spreads improve."
            }
        }

        val checks = listOf(
            EntryCheckItem(
                title = "Expiry Timing Window",
                valueText = formatHoursMins(minutesToExpiry),
                detail = if (minutesToExpiry <= minExitMin) {
                    "Below ${minExitMin}m safety cutoff"
                } else {
                    "Cutoff at $timeStopIst (${asset.settlementLabelIst} settle)"
                },
                passed = timePassed,
                isWarning = timeWarn
            ),
            EntryCheckItem(
                title = "Order Book Spread",
                valueText = if (spreadPct > 0.0) String.format(Locale.US, "%.2f%%", spreadPct) else "Mark",
                detail = "Threshold ≤ ${String.format(Locale.US, "%.1f%%", maxSpread)} combined bid-ask",
                passed = spreadPassed,
                isWarning = spreadWarn
            ),
            EntryCheckItem(
                title = "ATM Implied Volatility",
                valueText = String.format(Locale.US, "%.1f%%", ivPct),
                detail = "${asset.shortCode} rich band ≥ ${String.format(Locale.US, "%.0f%%", minIdealIv)} IV",
                passed = volPassed,
                isWarning = !volPassed && ivPct >= minIdealIv * 0.75
            ),
            EntryCheckItem(
                title = "Gamma / Theta Ratio",
                valueText = String.format(Locale.US, "%.2fx", gammaThetaRatio),
                detail = "1% spot curvature cost vs daily theta (prefer ≤ 1.05x)",
                passed = gtPassed,
                isWarning = gammaThetaRatio in 1.05..1.5
            ),
            EntryCheckItem(
                title = "Delta Neutrality & Skew",
                valueText = String.format(Locale.US, "Δ %+.2f | %+.1f%%", pair.netShortDelta, pair.ivSkewPctPoints),
                detail = "Balanced ATM short straddle keeps |Net Δ| ≤ 0.14",
                passed = neutralPassed,
                isWarning = absDelta in 0.14..0.22
            )
        )

        val credit = pair.markCreditPerUnit
        val targetFraction = (settings.profitTargetPct / 100.0).coerceIn(0.15, 0.90)
        val profitTargetGain = credit * targetFraction
        val profitTargetCredit = (credit - profitTargetGain).coerceAtLeast(0.0)
        val stopLossCredit = credit * settings.stopLossMultiplier
        val stopLossDrawdown = (stopLossCredit - credit).coerceAtLeast(0.0)
        val rr = if (stopLossDrawdown > 0.0) profitTargetGain / stopLossDrawdown else 0.0

        val exitPlan = ExitPlan(
            profitTargetCreditPerUnit = profitTargetCredit,
            profitTargetGainPerUnit = profitTargetGain,
            stopLossCreditPerUnit = stopLossCredit,
            stopLossDrawdownPerUnit = stopLossDrawdown,
            upperGuardSpot = pair.strike + credit * 0.85,
            lowerGuardSpot = (pair.strike - credit * 0.85).coerceAtLeast(0.0),
            timeStopIstLabel = timeStopIst,
            riskRewardRatio = rr
        )

        val effectiveIv = pair.avgIv.takeIf { it > 0.02 } ?: when (asset) {
            SupportedAsset.BTC -> 0.50
            SupportedAsset.ETH -> 0.60
            SupportedAsset.GOLD -> 0.18
        }

        val thetaCurve = buildThetaCurve(
            spot = pair.spotPrice,
            strike = pair.strike,
            hoursRemainingNow = hoursToExpiry,
            sigma = effectiveIv,
            liveCreditNow = credit
        )

        val payoffCurve = buildPayoffCurve(
            spot = pair.spotPrice,
            strike = pair.strike,
            entryCredit = credit,
            hoursRemainingNow = hoursToExpiry,
            sigma = effectiveIv
        )

        return StraddleEvaluation(
            pair = pair,
            hoursToExpiry = hoursToExpiry,
            minutesToExpiry = minutesToExpiry,
            score = totalScore,
            verdict = verdict,
            timingPhase = timingPhase,
            headline = headline,
            rationale = rationale,
            recommendedEntryWindowIst = entryWindowIst,
            timeStopCutoffIst = timeStopIst,
            dailyYieldPctOnSpot = dailyYieldPctOnSpot,
            gammaThetaRiskRatio = gammaThetaRatio,
            checks = checks,
            exitPlan = exitPlan,
            thetaCurve = thetaCurve,
            payoffCurve = payoffCurve
        )
    }

    private fun buildThetaCurve(
        spot: Double,
        strike: Double,
        hoursRemainingNow: Double,
        sigma: Double,
        liveCreditNow: Double
    ): List<ThetaPoint> {
        if (spot <= 0.0 || strike <= 0.0 || hoursRemainingNow <= 0.05) return emptyList()
        val steps = 20
        val startVal = max(liveCreditNow, BlackScholesEngine.straddlePrice(spot, strike, hoursRemainingNow, sigma))
        val modelAtNow = BlackScholesEngine.straddlePrice(spot, strike, hoursRemainingNow, sigma)
        val scale = if (modelAtNow > 1e-6 && liveCreditNow > 0.0) liveCreditNow / modelAtNow else 1.0

        return (0..steps).map { i ->
            val h = hoursRemainingNow * (1.0 - i.toDouble() / steps.toDouble())
            val proj = if (h <= 0.01) abs(spot - strike) else BlackScholesEngine.straddlePrice(spot, strike, h, sigma) * scale
            val decayCaptured = if (startVal > 0.0) (((startVal - proj) / startVal) * 100.0).coerceIn(0.0, 100.0) else 0.0
            val tHr = BlackScholesEngine.straddleThetaPerHour(spot, strike, max(h, 0.25), sigma) * scale
            ThetaPoint(
                hoursRemaining = h,
                projectedStraddlePerUnit = proj,
                decayPctCaptured = decayCaptured,
                thetaPerHour = tHr
            )
        }
    }

    private fun buildPayoffCurve(
        spot: Double,
        strike: Double,
        entryCredit: Double,
        hoursRemainingNow: Double,
        sigma: Double
    ): List<PayoffPoint> {
        if (spot <= 0.0 || strike <= 0.0 || entryCredit <= 0.0) return emptyList()
        val range = max(entryCredit * 2.3, spot * 0.015)
        val minSpot = (strike - range).coerceAtLeast(spot * 0.5)
        val maxSpot = strike + range
        val steps = 28

        val modelAtStrike = BlackScholesEngine.straddlePrice(spot, strike, max(hoursRemainingNow, 0.25), sigma)
        val scale = if (modelAtStrike > 1e-6) entryCredit / modelAtStrike else 1.0

        return (0..steps).map { i ->
            val s = minSpot + (maxSpot - minSpot) * (i.toDouble() / steps.toDouble())
            val intrinsic = abs(s - strike)
            val expiryPnl = entryCredit - intrinsic
            val currentVal = if (hoursRemainingNow <= 0.05) intrinsic else BlackScholesEngine.straddlePrice(s, strike, hoursRemainingNow, sigma) * scale
            val nowPnl = entryCredit - currentVal
            PayoffPoint(
                spot = s,
                expiryPnlPerUnit = expiryPnl,
                nowPnlPerUnit = nowPnl
            )
        }
    }

    fun evaluatePosition(
        position: MonitoredStraddle,
        matchingPair: StraddlePair?,
        nowMillis: Long,
        settings: ScannerSettings
    ): MonitoredStraddleLiveState {
        val minutesToExpiry = ((position.expiryEpochMillis - nowMillis) / 60_000L).coerceAtLeast(0L)
        val liveSpot = matchingPair?.spotPrice ?: position.entrySpot
        val liveCallMark = matchingPair?.call?.markPrice ?: position.entryCallMark
        val livePutMark = matchingPair?.put?.markPrice ?: position.entryPutMark
        val liveStraddleMark = if (matchingPair != null && matchingPair.isComplete) {
            matchingPair.markCreditPerUnit
        } else {
            position.entryCreditPerUnit
        }

        val pnlPerUnit = position.entryCreditPerUnit - liveStraddleMark
        val totalPnlUsd = pnlPerUnit * position.contractValue * position.lots
        val decayCapturedPct = if (position.entryCreditPerUnit > 0.0) {
            (pnlPerUnit / position.entryCreditPerUnit) * 100.0
        } else 0.0

        val targetExitMark = (position.entryCreditPerUnit * (1.0 - position.targetDecayPct / 100.0)).coerceAtLeast(0.0)
        val stopLossMark = position.entryCreditPerUnit * position.stopLossMultiplier
        val upperBe = position.strike + position.entryCreditPerUnit
        val lowerBe = (position.strike - position.entryCreditPerUnit).coerceAtLeast(0.0)

        val (action, reason) = when {
            minutesToExpiry == 0L -> PositionAction.TIME_EXIT to "Expiry reached — settle/close position."
            liveStraddleMark >= stopLossMark -> PositionAction.STOP_EXIT to "Straddle mark crossed ${String.format(Locale.US, "%.2fx", position.stopLossMultiplier)} stop-loss threshold."
            decayCapturedPct >= position.targetDecayPct -> PositionAction.BOOK_PROFIT to "Target ${position.targetDecayPct.roundToInt()}% theta decay achieved."
            minutesToExpiry <= settings.minMinutesToExpiry -> PositionAction.TIME_EXIT to "Within ${settings.minMinutesToExpiry}m settlement cutoff; close to avoid gamma spike."
            liveSpot >= upperBe || liveSpot <= lowerBe -> PositionAction.ROLL_ADJUST to "Spot breached breakeven band; watch untested leg roll or stop-loss."
            matchingPair != null && abs(matchingPair.netShortDelta) >= 0.25 -> PositionAction.ROLL_ADJUST to "Delta drift (${String.format(Locale.US, "%+.2f", matchingPair.netShortDelta)}); monitor spot momentum."
            else -> PositionAction.HOLD_THETA to "Inside breakevens — steady theta collection active."
        }

        return MonitoredStraddleLiveState(
            position = position,
            liveSpot = liveSpot,
            liveCallMark = liveCallMark,
            livePutMark = livePutMark,
            liveStraddleMark = liveStraddleMark,
            liveNetThetaPerDay = matchingPair?.netShortThetaPerDay ?: 0.0,
            liveNetDelta = matchingPair?.netShortDelta ?: 0.0,
            pnlPerUnitUsd = pnlPerUnit,
            totalPnlUsd = totalPnlUsd,
            decayCapturedPct = decayCapturedPct,
            minutesToExpiry = minutesToExpiry,
            targetExitMark = targetExitMark,
            stopLossMark = stopLossMark,
            upperBreakeven = upperBe,
            lowerBreakeven = lowerBe,
            action = action,
            actionReason = reason,
            hasLiveMatch = matchingPair != null
        )
    }

    fun recommendedWindowLabel(asset: SupportedAsset): String = when (asset) {
        SupportedAsset.BTC, SupportedAsset.ETH -> "9:00 PM – 1:00 PM IST"
        SupportedAsset.GOLD -> "1:00 AM – 5:30 PM IST"
    }

    fun currentIstHourFloat(nowMillis: Long): Float {
        val cal = Calendar.getInstance(istZone)
        cal.timeInMillis = nowMillis
        val h = cal.get(Calendar.HOUR_OF_DAY)
        val m = cal.get(Calendar.MINUTE)
        return h + m / 60f
    }

    fun formatIstClock(epochMillis: Long): String {
        val sdf = SimpleDateFormat("h:mm a 'IST'", Locale.US)
        sdf.timeZone = istZone
        return sdf.format(Date(epochMillis))
    }

    fun formatIstTimestamp(epochMillis: Long): String {
        val sdf = SimpleDateFormat("HH:mm:ss 'IST'", Locale.US)
        sdf.timeZone = istZone
        return sdf.format(Date(epochMillis))
    }

    fun formatHoursMins(minutesTotal: Long): String {
        if (minutesTotal <= 0L) return "Settled"
        val days = minutesTotal / (24 * 60)
        val hours = (minutesTotal % (24 * 60)) / 60
        val mins = minutesTotal % 60
        return when {
            days > 0 -> "${days}d ${hours}h"
            hours > 0 -> "${hours}h ${mins}m"
            else -> "${mins}m"
        }
    }
}
