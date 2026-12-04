package com.example.dungeonlog.data.remote;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Path;
import retrofit2.http.Query;

/**
 * Fallback open-licensed 5e SRD API client (https://www.dnd5eapi.co/api/2014/).
 */
public interface Dnd5eApiService {

    @GET("api/2014/spells")
    Call<Dnd5eSpellListResponse> listSpells(
            @Query("name") String name,
            @Query("level") Integer level
    );

    @GET("api/2014/spells/{index}")
    Call<Dnd5eSpellDetailDto> getSpellDetail(@Path("index") String index);
}
