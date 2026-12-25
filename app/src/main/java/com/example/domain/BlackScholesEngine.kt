package com.example.domain

import com.example.data.model.OptionSide
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Pure Kotlin Black-76 / Black-Scholes (r = 0) engine matching crypto / tokenized
 * European option conventions on Delta Exchange India.
 */
object BlackScholesEngine {

    private const val HOURS_PER_YEAR = 365.0 * 24.0
    private val INV_SQRT_2PI = 1.0 / sqrt(2.0 * PI)

    data class Greeks(
        val price: Double,
        val delta: Double,
        val gamma: Double,
        val thetaPerDay: Double,
        val vegaPer1Pct: Double
    )

    fun normPdf(x: Double): Double = INV_SQRT_2PI * exp(-0.5 * x * x)

    /**
     * Abramowitz & Stegun (26.2.17) cumulative standard normal distribution.
     */
    fun normCdf(x: Double): Double {
        val absX = abs(x)
        val t = 1.0 / (1.0 + 0.2316419 * absX)
        val poly = t * (
            0.319381530 +
                t * (
                    -0.356563782 +
                        t * (
                            1.781477937 +
                                t * (-1.821255978 + t * 1.330274429)
                            )
                    )
            )
        val approx = 1.0 - normPdf(absX) * poly
        return if (x >= 0.0) approx else 1.0 - approx
    }

    fun calculate(
        side: OptionSide,
        spot: Double,
        strike: Double,
        hoursToExpiry: Double,
        sigma: Double
    ): Greeks {
        if (spot <= 0.0 || strike <= 0.0) {
            return Greeks(0.0, 0.0, 0.0, 0.0, 0.0)
        }
        val tYears = (hoursToExpiry / HOURS_PER_YEAR).coerceAtLeast(1e-6)
        val vol = sigma.coerceIn(0.02, 5.0)
        val sqrtT = sqrt(tYears)

        val d1 = (ln(spot / strike) + 0.5 * vol * vol * tYears) / (vol * sqrtT)
        val d2 = d1 - vol * sqrtT
        val pdfD1 = normPdf(d1)

        val price = when (side) {
            OptionSide.CALL -> (spot * normCdf(d1) - strike * normCdf(d2)).coerceAtLeast(0.0)
            OptionSide.PUT -> (strike * normCdf(-d2) - spot * normCdf(-d1)).coerceAtLeast(0.0)
        }

        val delta = when (side) {
            OptionSide.CALL -> normCdf(d1)
            OptionSide.PUT -> normCdf(d1) - 1.0
        }

        val gamma = pdfD1 / (spot * vol * sqrtT)
        val thetaAnnual = -(spot * pdfD1 * vol) / (2.0 * sqrtT)
        val thetaPerDay = thetaAnnual / 365.0
        val vegaPer1Pct = (spot * pdfD1 * sqrtT) / 100.0

        return Greeks(
            price = price,
            delta = delta,
            gamma = gamma,
            thetaPerDay = thetaPerDay,
            vegaPer1Pct = vegaPer1Pct
        )
    }

    fun straddlePrice(
        spot: Double,
        strike: Double,
        hoursToExpiry: Double,
        sigma: Double
    ): Double {
        if (hoursToExpiry <= 0.0) {
            return abs(spot - strike)
        }
        val call = calculate(OptionSide.CALL, spot, strike, hoursToExpiry, sigma).price
        val put = calculate(OptionSide.PUT, spot, strike, hoursToExpiry, sigma).price
        return call + put
    }

    fun straddleThetaPerHour(
        spot: Double,
        strike: Double,
        hoursToExpiry: Double,
        sigma: Double
    ): Double {
        if (hoursToExpiry <= 0.02) return 0.0
        val cTheta = calculate(OptionSide.CALL, spot, strike, hoursToExpiry, sigma).thetaPerDay
        val pTheta = calculate(OptionSide.PUT, spot, strike, hoursToExpiry, sigma).thetaPerDay
        return -(cTheta + pTheta) / 24.0
    }

    /**
     * Bisection solver for implied volatility when exchange ticker omits IV.
     */
    fun solveImpliedVol(
        side: OptionSide,
        spot: Double,
        strike: Double,
        hoursToExpiry: Double,
        marketPrice: Double
    ): Double {
        if (spot <= 0.0 || strike <= 0.0 || hoursToExpiry <= 0.0 || marketPrice <= 0.0) {
            return 0.0
        }
        val intrinsic = when (side) {
            OptionSide.CALL -> max(0.0, spot - strike)
            OptionSide.PUT -> max(0.0, strike - spot)
        }
        if (marketPrice <= intrinsic + 1e-6) return 0.05

        var low = 0.03
        var high = 3.50
        repeat(42) {
            val mid = (low + high) / 2.0
            val p = calculate(side, spot, strike, hoursToExpiry, mid).price
            if (p > marketPrice) {
                high = mid
            } else {
                low = mid
            }
        }
        return ((low + high) / 2.0).coerceIn(0.03, 3.50)
    }
}
