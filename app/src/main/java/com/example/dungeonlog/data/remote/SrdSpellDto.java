package com.example.dungeonlog.data.remote;

import com.google.gson.annotations.JsonAdapter;
import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.List;

public class SrdSpellDto {
    @SerializedName("slug")
    public String slug;

    @SerializedName("name")
    public String name;

    @SerializedName("desc")
    @JsonAdapter(FlexibleStringListAdapter.class)
    public List<String> desc;

    @SerializedName("higher_level")
    @JsonAdapter(FlexibleStringListAdapter.class)
    public List<String> higherLevel;

    @SerializedName("range")
    public String range;

    @SerializedName("components")
    public String components;

    @SerializedName("material")
    public String material;

    @SerializedName("ritual")
    public String ritual;

    @SerializedName("duration")
    public String duration;

    @SerializedName("concentration")
    public String concentration;

    @SerializedName("casting_time")
    public String castingTime;

    @SerializedName("level_int")
    public Integer levelInt;

    @SerializedName("school")
    public String school;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getSlug() { return slug; }
    public void setSlug(String slug) { this.slug = slug; }
    public List<String> getDesc() { return desc; }
    public void setDesc(List<String> desc) { this.desc = desc; }
    public void setDesc(String desc) {
        this.desc = desc == null ? new ArrayList<>() : java.util.Collections.singletonList(desc);
    }
    public List<String> getHigherLevel() { return higherLevel; }
    public void setHigherLevel(List<String> higherLevel) { this.higherLevel = higherLevel; }
    public void setHigherLevel(String higherLevel) {
        this.higherLevel = higherLevel == null ? new ArrayList<>() : java.util.Collections.singletonList(higherLevel);
    }
    public String getRange() { return range; }
    public void setRange(String range) { this.range = range; }
    public String getComponents() { return components; }
    public void setComponents(String components) { this.components = components; }
    public String getMaterial() { return material; }
    public void setMaterial(String material) { this.material = material; }
    public String getRitual() { return ritual; }
    public void setRitual(String ritual) { this.ritual = ritual; }
    public void setRitual(boolean ritual) { this.ritual = ritual ? "yes" : "no"; }
    public String getDuration() { return duration; }
    public void setDuration(String duration) { this.duration = duration; }
    public String getConcentration() { return concentration; }
    public void setConcentration(String concentration) { this.concentration = concentration; }
    public String getCastingTime() { return castingTime; }
    public void setCastingTime(String castingTime) { this.castingTime = castingTime; }
    public Integer getLevelInt() { return levelInt; }
    public void setLevelInt(Integer levelInt) { this.levelInt = levelInt; }
    public void setLevelInt(int levelInt) { this.levelInt = levelInt; }
    public String getSchool() { return school; }
    public void setSchool(String school) { this.school = school; }
}
