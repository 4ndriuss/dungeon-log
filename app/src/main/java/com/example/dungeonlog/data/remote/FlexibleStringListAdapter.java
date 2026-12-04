package com.example.dungeonlog.data.remote;

import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Deserializes JSON fields that may arrive as either a single string (Open5e v1)
 * or an array of strings into a normalized {@link List} of strings.
 */
public final class FlexibleStringListAdapter extends TypeAdapter<List<String>> {

    @Override
    public void write(JsonWriter out, List<String> value) throws IOException {
        if (value == null) {
            out.nullValue();
            return;
        }
        out.beginArray();
        for (String item : value) {
            out.value(item);
        }
        out.endArray();
    }

    @Override
    public List<String> read(JsonReader in) throws IOException {
        JsonToken token = in.peek();
        if (token == JsonToken.NULL) {
            in.nextNull();
            return new ArrayList<>();
        }
        List<String> result = new ArrayList<>();
        if (token == JsonToken.STRING) {
            String value = in.nextString();
            if (value != null && !value.trim().isEmpty()) {
                result.add(value);
            }
            return result;
        }
        if (token == JsonToken.BEGIN_ARRAY) {
            in.beginArray();
            while (in.hasNext()) {
                if (in.peek() == JsonToken.NULL) {
                    in.nextNull();
                } else if (in.peek() == JsonToken.STRING) {
                    String item = in.nextString();
                    if (item != null && !item.trim().isEmpty()) {
                        result.add(item);
                    }
                } else {
                    in.skipValue();
                }
            }
            in.endArray();
            return result;
        }
        in.skipValue();
        return result;
    }
}
