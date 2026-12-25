package com.example.data.repository

import com.example.data.model.AssetMarketSnapshot
import com.example.data.model.DeltaProductDto
import com.example.data.model.DeltaTickerDto
import com.example.data.model.ExpiryGroup
import com.example.data.model.OptionContract
import com.example.data.model.OptionSide
import com.example.data.model.StraddlePair
import com.example.data.model.SupportedAsset
import com.example.data.remote.DeltaExchangeApi
import com.example.domain.BlackScholesEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

class DeltaMarketRepository(
    private val api: DeltaExchangeApi
) {
    private val istZone: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")
    private val utcZone: TimeZone = TimeZone.getTimeZone("UTC")

    @Volatile
    private var cachedProductsBySymbol: Map<String, DeltaProductDto> = emptyMap()

    @Volatile
    private var productsCachedAtMillis: Long = 0L

    private val productsCacheTtlMillis = 10 * 60 * 1000L // 10 minutes

    suspend fun fetchAllAssets(): Map<SupportedAsset, AssetMarketSnapshot> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        ensureProductsMetadata(now)

        coroutineScope {
            SupportedAsset.entries.map { asset ->
                async {
                    asset to fetchAssetSnapshot(asset, now)
                }
            }.associate { it.await() }
        }
    }

    private suspend fun ensureProductsMetadata(nowMillis: Long) {
        if (cachedProductsBySymbol.isNotEmpty() && nowMillis - productsCachedAtMillis < productsCacheTtlMillis) {
            return
        }
        runCatching {
            val response = api.getProducts(
                contractTypes = "call_options,put_options",
                states = "live"
            )
            if (response.success && response.result.isNotEmpty()) {
                cachedProductsBySymbol = response.result.associateBy { it.symbol }
                productsCachedAtMillis = nowMillis
            }
        }
    }

    private suspend fun fetchAssetSnapshot(
        asset: SupportedAsset,
        nowMillis: Long
    ): AssetMarketSnapshot {
        val symbolsToTry = listOf(asset.apiSymbol) + asset.fallbackSymbols
        var lastError: String? = null

        for (symbolQuery in symbolsToTry) {
            try {
                val response = api.getTickers(
                    contractTypes = "call_options,put_options",
                    underlyingAssetSymbols = symbolQuery
                )
                if (!response.success) {
                    lastError = "Delta API returned unsuccessful status for $symbolQuery"
                    continue
                }
                if (response.result.isEmpty()) {
                    lastError = "No active $symbolQuery options listed right now"
                    continue
                }

                val parsedContracts = response.result.mapNotNull { dto ->
                    parseOptionContract(dto, asset, symbolQuery, nowMillis)
                }

                if (parsedContracts.isEmpty()) {
                    lastError = "No unexpired $symbolQuery option contracts found"
                    continue
                }

                val spotPrice = parsedContracts
                    .firstOrNull { it.spotPrice > 0.0 }
                    ?.spotPrice ?: 0.0

                val expiryGroups = parsedContracts
                    .groupBy { it.expiryCodeDdMmYy }
                    .mapNotNull { (code, contracts) ->
                        val expiryMillis = contracts.maxOfOrNull { it.expiryEpochMillis } ?: 0L
                        val hoursRemaining = ((expiryMillis - nowMillis) / 3_600_000.0).coerceAtLeast(0.0)
                        if (expiryMillis <= nowMillis - 5 * 60_000L) return@mapNotNull null

                        val pairsByStrike = contracts.groupBy { it.strike }.entries
                            .sortedBy { it.key }
                            .map { (strike, strikeLegs) ->
                                val call = strikeLegs.firstOrNull { it.side == OptionSide.CALL }
                                val put = strikeLegs.firstOrNull { it.side == OptionSide.PUT }
                                StraddlePair(
                                    asset = asset,
                                    strike = strike,
                                    expiryCodeDdMmYy = code,
                                    expiryEpochMillis = expiryMillis,
                                    expiryLabel = contracts.first().expiryLabel,
                                    spotPrice = spotPrice,
                                    call = call,
                                    put = put
                                )
                            }

                        if (pairsByStrike.isEmpty()) return@mapNotNull null

                        val completePairs = pairsByStrike.filter { it.isComplete }
                        val atmAnchorPool = if (completePairs.isNotEmpty()) completePairs else pairsByStrike
                        val atmStrike = atmAnchorPool.minByOrNull { abs(it.strike - spotPrice) }?.strike
                            ?: pairsByStrike.first().strike

                        ExpiryGroup(
                            expiryCodeDdMmYy = code,
                            expiryEpochMillis = expiryMillis,
                            expiryLabel = contracts.first().expiryLabel,
                            hoursToExpiry = hoursRemaining,
                            dteTag = formatDteTag(expiryMillis, nowMillis),
                            spotPrice = spotPrice,
                            atmStrike = atmStrike,
                            pairs = pairsByStrike
                        )
                    }
                    .sortedBy { it.expiryEpochMillis }

                if (expiryGroups.isNotEmpty()) {
                    return AssetMarketSnapshot(
                        asset = asset,
                        resolvedSymbol = symbolQuery,
                        spotPrice = spotPrice,
                        expiries = expiryGroups,
                        errorMessage = null,
                        lastUpdatedMillis = nowMillis
                    )
                }
            } catch (e: Exception) {
                lastError = e.localizedMessage ?: "Network error contacting Delta Exchange India"
            }
        }

        return AssetMarketSnapshot(
            asset = asset,
            resolvedSymbol = asset.apiSymbol,
            spotPrice = 0.0,
            expiries = emptyList(),
            errorMessage = lastError ?: "No live options available for ${asset.displayName}",
            lastUpdatedMillis = nowMillis
        )
    }

    private fun parseOptionContract(
        dto: DeltaTickerDto,
        asset: SupportedAsset,
        resolvedSymbol: String,
        nowMillis: Long
    ): OptionContract? {
        val side = when {
            dto.contractType.equals("call_options", ignoreCase = true) -> OptionSide.CALL
            dto.contractType.equals("put_options", ignoreCase = true) -> OptionSide.PUT
            dto.symbol.startsWith("C-", ignoreCase = true) -> OptionSide.CALL
            dto.symbol.startsWith("P-", ignoreCase = true) -> OptionSide.PUT
            else -> return null
        }

        val parts = dto.symbol.split("-")
        val strike = dto.strikePrice?.toDoubleOrNull()
            ?: parts.getOrNull(2)?.toDoubleOrNull()
            ?: return null
        if (strike <= 0.0) return null

        val expiryCode = parts.getOrNull(3)?.takeIf { it.length == 6 && it.all(Char::isDigit) }
            ?: "UNKNOWN"

        val productMeta = cachedProductsBySymbol[dto.symbol]
        val isoSettlement = dto.settlementTime ?: productMeta?.settlementTime
        val expiryMillis = parseIsoUtcMillis(isoSettlement)
            ?: parseExpiryCodeIstMillis(expiryCode, asset)
            ?: return null

        val spotPrice = dto.spotPrice?.toDoubleOrNull()
            ?: dto.greeks?.spot?.toDoubleOrNull()
            ?: 0.0
        val markPrice = dto.markPrice?.toDoubleOrNull() ?: 0.0
        val lastPrice = dto.close ?: 0.0
        val bestBid = dto.quotes?.bestBid?.toDoubleOrNull() ?: 0.0
        val bestAsk = dto.quotes?.bestAsk?.toDoubleOrNull() ?: 0.0
        val bidSize = dto.quotes?.bidSize?.toDoubleOrNull() ?: 0.0
        val askSize = dto.quotes?.askSize?.toDoubleOrNull() ?: 0.0
        val hoursToExpiry = ((expiryMillis - nowMillis) / 3_600_000.0).coerceAtLeast(0.01)

        // Normalize IV into decimal (e.g., 0.52 = 52%)
        val rawIv = dto.quotes?.markIv?.toDoubleOrNull()
            ?: dto.markIv?.toDoubleOrNull()
            ?: dto.iv?.toDoubleOrNull()
            ?: dto.markVol?.toDoubleOrNull()
            ?: averagePositive(dto.quotes?.bidIv?.toDoubleOrNull(), dto.quotes?.askIv?.toDoubleOrNull())

        var ivDecimal = when {
            rawIv == null || rawIv <= 0.0 -> 0.0
            rawIv > 5.0 -> rawIv / 100.0
            else -> rawIv
        }

        if (ivDecimal <= 0.0 && spotPrice > 0.0 && markPrice > 0.0) {
            ivDecimal = BlackScholesEngine.solveImpliedVol(
                side = side,
                spot = spotPrice,
                strike = strike,
                hoursToExpiry = hoursToExpiry,
                marketPrice = markPrice
            )
        }

        val apiDelta = dto.greeks?.delta?.toDoubleOrNull()
        val apiGamma = dto.greeks?.gamma?.toDoubleOrNull()
        val apiTheta = dto.greeks?.theta?.toDoubleOrNull()
        val apiVega = dto.greeks?.vega?.toDoubleOrNull()

        val needsFallback = apiDelta == null || apiTheta == null || (apiTheta == 0.0 && markPrice > 0.0 && hoursToExpiry > 0.1)
        val bsFallback = if (needsFallback && spotPrice > 0.0 && ivDecimal > 0.0) {
            BlackScholesEngine.calculate(side, spotPrice, strike, hoursToExpiry, ivDecimal)
        } else null

        val contractValue = dto.contractValue?.toDoubleOrNull()
            ?: productMeta?.contractValue?.toDoubleOrNull()
            ?: asset.defaultContractValue

        return OptionContract(
            productId = dto.productId,
            symbol = dto.symbol,
            asset = asset,
            rawUnderlyingSymbol = dto.underlyingAssetSymbol ?: resolvedSymbol,
            side = side,
            strike = strike,
            expiryCodeDdMmYy = expiryCode,
            expiryEpochMillis = expiryMillis,
            expiryLabel = formatExpiryLabel(expiryMillis),
            spotPrice = spotPrice,
            markPrice = markPrice,
            lastPrice = lastPrice,
            bestBid = bestBid,
            bestAsk = bestAsk,
            bidSize = bidSize,
            askSize = askSize,
            impliedVol = ivDecimal,
            delta = apiDelta ?: bsFallback?.delta ?: 0.0,
            gamma = apiGamma ?: bsFallback?.gamma ?: 0.0,
            thetaPerDay = if (apiTheta != null && apiTheta != 0.0) apiTheta else (bsFallback?.thetaPerDay ?: 0.0),
            vega = apiVega ?: bsFallback?.vegaPer1Pct ?: 0.0,
            openInterest = dto.oi?.toDoubleOrNull() ?: 0.0,
            oiUsd = dto.oiValueUsd?.toDoubleOrNull() ?: 0.0,
            volume = dto.volume ?: 0.0,
            contractValue = contractValue,
            isGreeksComputedFallback = bsFallback != null
        )
    }

    private fun averagePositive(a: Double?, b: Double?): Double? {
        val valid = listOfNotNull(a?.takeIf { it > 0.0 }, b?.takeIf { it > 0.0 })
        return if (valid.isEmpty()) null else valid.average()
    }

    private fun parseIsoUtcMillis(iso: String?): Long? {
        if (iso.isNullOrBlank()) return null
        val cleaned = iso.trim()
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSSSSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ssXXX"
        )
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = utcZone
                    isLenient = false
                }
                val normalized = if (cleaned.length > 23 && cleaned.endsWith("Z") && cleaned.contains(".")) {
                    val dot = cleaned.indexOf('.')
                    cleaned.substring(0, (dot + 4).coerceAtMost(cleaned.length - 1)) + "Z"
                } else {
                    cleaned
                }
                val parsed = sdf.parse(normalized)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // try next pattern
            }
        }
        return null
    }

    private fun parseExpiryCodeIstMillis(codeDdMmYy: String, asset: SupportedAsset): Long? {
        if (codeDdMmYy.length != 6 || !codeDdMmYy.all(Char::isDigit)) return null
        return try {
            val day = codeDdMmYy.substring(0, 2).toInt()
            val month = codeDdMmYy.substring(2, 4).toInt() - 1
            val year = 2000 + codeDdMmYy.substring(4, 6).toInt()
            val cal = Calendar.getInstance(istZone)
            cal.clear()
            cal.set(Calendar.YEAR, year)
            cal.set(Calendar.MONTH, month)
            cal.set(Calendar.DAY_OF_MONTH, day)
            cal.set(Calendar.HOUR_OF_DAY, asset.settlementHourIst)
            cal.set(Calendar.MINUTE, asset.settlementMinuteIst)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            cal.timeInMillis
        } catch (_: Exception) {
            null
        }
    }

    private fun formatExpiryLabel(expiryMillis: Long): String {
        val sdf = SimpleDateFormat("dd MMM", Locale.US)
        sdf.timeZone = istZone
        return sdf.format(Date(expiryMillis))
    }

    private fun formatDteTag(expiryMillis: Long, nowMillis: Long): String {
        val nowCal = Calendar.getInstance(istZone).apply { timeInMillis = nowMillis }
        val expCal = Calendar.getInstance(istZone).apply { timeInMillis = expiryMillis }
        val sameYear = nowCal.get(Calendar.YEAR) == expCal.get(Calendar.YEAR)
        val dayDiff = if (sameYear) {
            expCal.get(Calendar.DAY_OF_YEAR) - nowCal.get(Calendar.DAY_OF_YEAR)
        } else {
            ((expiryMillis - nowMillis) / (24 * 3_600_000.0)).toInt()
        }
        return when {
            dayDiff <= 0 -> "0DTE"
            dayDiff == 1 -> "1DTE"
            else -> "${dayDiff}D"
        }
    }
}
