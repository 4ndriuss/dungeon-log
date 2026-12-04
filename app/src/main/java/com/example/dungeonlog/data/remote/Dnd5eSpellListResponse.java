package com.example.dungeonlog.data.remote;

import com.google.gson.annotations.SerializedName;

import java.util.List;

public class Dnd5eSpellListResponse {
    @SerializedName("count")
    public int count;

    @SerializedName("results")
    public List<Summary> results;

    public static class Summary {
        @SerializedName("index")
        public String index;

        @SerializedName("name")
        public String name;

        @SerializedName("level")
        public Integer level;
    }
}
