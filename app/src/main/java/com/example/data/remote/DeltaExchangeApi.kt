package com.example.data.remote

import com.example.data.model.DeltaProductsResponse
import com.example.data.model.DeltaTickersResponse
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Public read-only REST API interface for Delta Exchange India.
 * No API key or authentication header is required for market tickers and products.
 */
interface DeltaExchangeApi {

    @GET("v2/tickers")
    suspend fun getTickers(
        @Query("contract_types") contractTypes: String = "call_options,put_options",
        @Query("underlying_asset_symbols") underlyingAssetSymbols: String
    ): DeltaTickersResponse

    @GET("v2/products")
    suspend fun getProducts(
        @Query("contract_types") contractTypes: String = "call_options,put_options",
        @Query("states") states: String = "live"
    ): DeltaProductsResponse
}
