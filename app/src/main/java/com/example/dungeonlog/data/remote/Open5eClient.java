package com.example.dungeonlog.data.remote;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public final class Open5eClient {
    private static volatile Open5eClient instance;
    private final Open5eApiService api;

    private Open5eClient() {
        OkHttpClient okHttpClient = new OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .build();
        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl("https://api.open5e.com/")
                .client(okHttpClient)
                .addConverterFactory(GsonConverterFactory.create())
                .build();
        api = retrofit.create(Open5eApiService.class);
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
}
