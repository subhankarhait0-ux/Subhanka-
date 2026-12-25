package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class DeltaTickersResponse(
    @Json(name = "success") val success: Boolean = false,
    @Json(name = "result") val result: List<DeltaTickerDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class DeltaTickerDto(
    @Json(name = "product_id") val productId: Long = 0L,
    @Json(name = "symbol") val symbol: String = "",
    @Json(name = "contract_type") val contractType: String? = null,
    @Json(name = "underlying_asset_symbol") val underlyingAssetSymbol: String? = null,
    @Json(name = "spot_price") val spotPrice: String? = null,
    @Json(name = "strike_price") val strikePrice: String? = null,
    @Json(name = "mark_price") val markPrice: String? = null,
    @Json(name = "close") val close: Double? = null,
    @Json(name = "open") val open: Double? = null,
    @Json(name = "high") val high: Double? = null,
    @Json(name = "low") val low: Double? = null,
    @Json(name = "volume") val volume: Double? = null,
    @Json(name = "turnover_usd") val turnoverUsd: Double? = null,
    @Json(name = "oi") val oi: String? = null,
    @Json(name = "oi_value_usd") val oiValueUsd: String? = null,
    @Json(name = "oi_contracts") val oiContracts: String? = null,
    @Json(name = "contract_value") val contractValue: String? = null,
    @Json(name = "mark_vol") val markVol: String? = null,
    @Json(name = "mark_iv") val markIv: String? = null,
    @Json(name = "iv") val iv: String? = null,
    @Json(name = "quotes") val quotes: DeltaQuotesDto? = null,
    @Json(name = "greeks") val greeks: DeltaGreeksDto? = null,
    @Json(name = "timestamp") val timestamp: Long? = null,
    @Json(name = "settlement_time") val settlementTime: String? = null,
    @Json(name = "tick_size") val tickSize: String? = null
)

@JsonClass(generateAdapter = true)
data class DeltaQuotesDto(
    @Json(name = "best_bid") val bestBid: String? = null,
    @Json(name = "bid_size") val bidSize: String? = null,
    @Json(name = "bid_iv") val bidIv: String? = null,
    @Json(name = "best_ask") val bestAsk: String? = null,
    @Json(name = "ask_size") val askSize: String? = null,
    @Json(name = "ask_iv") val askIv: String? = null,
    @Json(name = "impact_mid_price") val impactMidPrice: String? = null,
    @Json(name = "mark_iv") val markIv: String? = null
)

@JsonClass(generateAdapter = true)
data class DeltaGreeksDto(
    @Json(name = "delta") val delta: String? = null,
    @Json(name = "gamma") val gamma: String? = null,
    @Json(name = "theta") val theta: String? = null,
    @Json(name = "vega") val vega: String? = null,
    @Json(name = "rho") val rho: String? = null,
    @Json(name = "spot") val spot: String? = null
)

@JsonClass(generateAdapter = true)
data class DeltaProductsResponse(
    @Json(name = "success") val success: Boolean = false,
    @Json(name = "result") val result: List<DeltaProductDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class DeltaProductDto(
    @Json(name = "id") val id: Long = 0L,
    @Json(name = "symbol") val symbol: String = "",
    @Json(name = "contract_type") val contractType: String? = null,
    @Json(name = "contract_value") val contractValue: String? = null,
    @Json(name = "settlement_time") val settlementTime: String? = null,
    @Json(name = "tick_size") val tickSize: String? = null,
    @Json(name = "state") val state: String? = null,
    @Json(name = "strike_price") val strikePrice: String? = null,
    @Json(name = "underlying_asset") val underlyingAsset: DeltaAssetRefDto? = null
)

@JsonClass(generateAdapter = true)
data class DeltaAssetRefDto(
    @Json(name = "symbol") val symbol: String? = null
)
