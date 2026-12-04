package com.example.dungeonlog.data.remote;

import com.google.gson.annotations.SerializedName;

import java.util.List;

public class Dnd5eSpellDetailDto {
    @SerializedName("index")
    public String index;

    @SerializedName("name")
    public String name;

    @SerializedName("desc")
    public List<String> desc;

    @SerializedName("higher_level")
    public List<String> higherLevel;

    @SerializedName("range")
    public String range;

    @SerializedName("components")
    public List<String> components;

    @SerializedName("material")
    public String material;

    @SerializedName("ritual")
    public boolean ritual;

    @SerializedName("duration")
    public String duration;

    @SerializedName("concentration")
    public boolean concentration;

    @SerializedName("casting_time")
    public String castingTime;

    @SerializedName("level")
    public Integer level;

    @SerializedName("school")
    public NamedRef school;

    public static class NamedRef {
        @SerializedName("index")
        public String index;

        @SerializedName("name")
        public String name;
    }
}
