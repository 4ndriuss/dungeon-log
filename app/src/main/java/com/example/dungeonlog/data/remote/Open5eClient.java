package com.example.dungeonlog.data.remote;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public final class Open5eClient {
    private static volatile Open5eClient instance;
    private final Open5eApiService api;
    private final Dnd5eApiService fallbackApi;

    private Open5eClient() {
        OkHttpClient okHttpClient = new OkHttpClient.Builder()
                .connectTimeout(6, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .build();
        Retrofit open5eRetrofit = new Retrofit.Builder()
                .baseUrl("https://api.open5e.com/")
                .client(okHttpClient)
                .addConverterFactory(GsonConverterFactory.create())
                .build();
        Retrofit dnd5eRetrofit = new Retrofit.Builder()
                .baseUrl("https://www.dnd5eapi.co/")
                .client(okHttpClient)
                .addConverterFactory(GsonConverterFactory.create())
                .build();
        api = open5eRetrofit.create(Open5eApiService.class);
        fallbackApi = dnd5eRetrofit.create(Dnd5eApiService.class);
    }

    public static Open5eClient getInstance() {
        Open5eClient result = instance;
        if (result == null) {
            synchronized (Open5eClient.class) {
                result = instance;
                if (result == null) {
                    instance = result = new Open5eClient();
                }
            }
        }
        return result;
    }

    public Open5eApiService getApi() {
        return api;
    }

    public Dnd5eApiService getFallbackApi() {
        return fallbackApi;
    }
}
