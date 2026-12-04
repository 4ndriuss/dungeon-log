package com.example.dungeonlog.data.compendium;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Path;

/**
 * Retrofit client for the 5e SRD API ({@code https://www.dnd5eapi.co/api/2014/}).
 * Returns raw {@link ResponseBody} payloads so JSON can be written verbatim to disk cache
 * before parsing.
 */
public interface CompendiumApiService {

    @GET("api/2014/{endpoint}")
    Call<ResponseBody> getCategoryList(@Path("endpoint") String endpoint);

    @GET("api/2014/{endpoint}/{index}")
    Call<ResponseBody> getEntryDetail(
            @Path("endpoint") String endpoint,
            @Path("index") String index
    );
}
