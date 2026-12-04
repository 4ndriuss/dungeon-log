package com.example.dungeonlog.data.remote;

import java.util.List;

public class SrdSpellResponse {
    public int count;
    public List<SrdSpellDto> results;

    public int getCount() { return count; }
    public List<SrdSpellDto> getResults() { return results; }
}
