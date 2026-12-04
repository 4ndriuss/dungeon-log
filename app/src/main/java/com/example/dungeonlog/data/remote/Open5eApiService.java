package com.example.dungeonlog.data.remote;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Query;

public interface Open5eApiService {
    @GET("v1/spells/")
    Call<SrdSpellResponse> searchSpells(
            @Query("document__slug") String documentSlug,
            @Query("search") String search,
            @Query("level_int") Integer levelInt,
            @Query("limit") int limit
    );
}
