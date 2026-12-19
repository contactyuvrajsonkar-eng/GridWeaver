package com.gridweaver.simulator;

import java.util.Map;

/** Small JSON writer for the simulator's typed values and diagnostic reports. */
final class Json {
    private Json() { }

    static String write(Object value) {
        if (value == null) return "null";
        if (value instanceof String text) return quote(text);
        if (value instanceof Boolean || value instanceof Number) {
            if (value instanceof Double number && !Double.isFinite(number)) return "null";
            if (value instanceof Float number && !Float.isFinite(number)) return "null";
            return value.toString();
        }
        if (value instanceof Map<?, ?> map) {
            StringBuilder json = new StringBuilder("{");
            for (var entry : map.entrySet()) {
                if (json.length() > 1) json.append(',');
                json.append(quote(entry.getKey().toString())).append(':').append(write(entry.getValue()));
            }
            return json.append('}').toString();
        }
        if (value instanceof Iterable<?> list) {
            StringBuilder json = new StringBuilder("[");
            for (Object item : list) {
                if (json.length() > 1) json.append(',');
                json.append(write(item));
            }
            return json.append(']').toString();
        }
        return quote(value.toString());
    }

    static String quote(String text) {
        StringBuilder escaped = new StringBuilder("\"");
        for (int index = 0; index < text.length(); index++) {
            char character = text.charAt(index);
            switch (character) {
                case '"' -> escaped.append("\\\"");
                case '\\' -> escaped.append("\\\\");
                case '\n' -> escaped.append("\\n");
                case '\r' -> escaped.append("\\r");
                case '\t' -> escaped.append("\\t");
                default -> {
                    if (character < 0x20) escaped.append(String.format("\\u%04x", (int) character));
                    else escaped.append(character);
                }
            }
        }
        return escaped.append('"').toString();
    }
}
