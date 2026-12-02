package gradetrack.server;

import gradetrack.logic.Validator.InvalidInputException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

/**
 * A very small JSON reader and writer, so the server needs no outside library.
 * Reading gives: Map (object), List (array), String, Double, Boolean or null.
 */
public class Json {

    // ---------------------------------------------------------------- writing

    /** Turns a Map, List, String, Number, Boolean or null into JSON text. */
    public static String stringify(Object value) {
        if (value == null) { return "null"; }
        if (value instanceof Number) {
            double d = ((Number) value).doubleValue();
            if (Double.isNaN(d) || Double.isInfinite(d)) { return "null"; }
            return d == Math.rint(d) && Math.abs(d) < 1e15 ? String.valueOf((long) d) : String.valueOf(d);   // 3.0 is written as 3
        }
        if (value instanceof Map) {
            StringJoiner out = new StringJoiner(",", "{", "}");
            for (Map.Entry<?, ?> e : ((Map<?, ?>) value).entrySet()) { out.add(quote(String.valueOf(e.getKey())) + ":" + stringify(e.getValue())); }
            return out.toString();
        }
        if (value instanceof List) {
            StringJoiner out = new StringJoiner(",", "[", "]");
            for (Object item : (List<?>) value) { out.add(stringify(item)); }
            return out.toString();
        }
        return value instanceof Boolean ? value.toString() : quote(value.toString());
    }

    /** Puts a text between quotes. Quotes, backslashes and line breaks get a backslash. */
    private static String quote(String text) {
        StringBuilder sb = new StringBuilder("\"");
        for (char c : text.toCharArray()) {
            if (c == '"' || c == '\\') { sb.append('\\').append(c); }
            else if (c == '\n') { sb.append("\\n"); }
            else if (c == '\r') { sb.append("\\r"); }
            else if (c == '\t') { sb.append("\\t"); }
            else if (c < 0x20) { sb.append(String.format("\\u%04x", (int) c)); }
            else { sb.append(c); }
        }
        return sb.append('"').toString();
    }

    // ---------------------------------------------------------------- reading

    private String text;   // the JSON text that is being read
    private int pos;       // the position of the next character

    private Json(String text) { this.text = text; }

    /** Reads a JSON text. An empty text gives an empty object. */
    public static Object parse(String text) throws InvalidInputException {
        if (text == null || text.trim().isEmpty()) { return new LinkedHashMap<String, Object>(); }
        Json reader = new Json(text);
        Object value = reader.readValue();
        reader.skipSpaces();
        if (reader.pos != text.length()) { throw reader.fail(); }
        return value;
    }

    /** Reads a JSON text that must be an object. */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> parseObject(String text) throws InvalidInputException {
        Object value = parse(text);
        if (!(value instanceof Map)) { throw new InvalidInputException("The request must be a JSON object."); }
        return (Map<String, Object>) value;
    }

    private InvalidInputException fail() { return new InvalidInputException("The request is not valid JSON."); }

    private void skipSpaces() {
        while (pos < text.length() && Character.isWhitespace(text.charAt(pos))) { pos++; }
    }

    /** True when the next character (after spaces) is the given one. */
    private boolean next(char expected) {
        skipSpaces();
        return pos < text.length() && text.charAt(pos) == expected;
    }

    private Object readValue() throws InvalidInputException {
        skipSpaces();
        if (pos >= text.length()) { throw fail(); }
        char c = text.charAt(pos);
        if (c == '{' || c == '[') { return readContainer(c == '{'); }
        if (c == '"') { return readText(); }
        if (text.startsWith("true", pos)) { pos += 4; return Boolean.TRUE; }
        if (text.startsWith("false", pos)) { pos += 5; return Boolean.FALSE; }
        if (text.startsWith("null", pos)) { pos += 4; return null; }
        int start = pos;
        while (pos < text.length() && "+-0123456789.eE".indexOf(text.charAt(pos)) >= 0) { pos++; }
        try {
            return Double.valueOf(text.substring(start, pos));
        } catch (NumberFormatException e) {
            throw fail();               // also when no number was found
        }
    }

    /** Reads an object {"key": value, ...} (asObject) or an array [value, ...]. */
    private Object readContainer(boolean asObject) throws InvalidInputException {
        Map<String, Object> map = new LinkedHashMap<>();
        List<Object> list = new ArrayList<>();
        char close = asObject ? '}' : ']';
        pos++;                          // skip { or [
        if (next(close)) { pos++; return asObject ? map : list; }
        while (true) {
            if (asObject) {
                if (!next('"')) { throw fail(); }
                String key = readText();
                if (!next(':')) { throw fail(); }
                pos++;
                map.put(key, readValue());
            } else {
                list.add(readValue());
            }
            if (next(',')) { pos++; }
            else if (next(close)) { pos++; return asObject ? map : list; }
            else { throw fail(); }
        }
    }

    private String readText() throws InvalidInputException {
        StringBuilder sb = new StringBuilder();
        pos++;                          // skip the opening quote
        while (pos < text.length()) {
            char c = text.charAt(pos++);
            if (c == '"') { return sb.toString(); }
            if (c != '\\') { sb.append(c); continue; }
            if (pos >= text.length()) { throw fail(); }
            char e = text.charAt(pos++);
            int at = "ntrbf".indexOf(e);
            if (at >= 0) { sb.append("\n\t\r\b\f".charAt(at)); }
            else if (e == 'u') {
                try {
                    sb.append((char) Integer.parseInt(text.substring(pos, pos + 4), 16));
                } catch (NumberFormatException | IndexOutOfBoundsException ex) {
                    throw fail();
                }
                pos += 4;
            } else { sb.append(e); }    // \" \\ and \/
        }
        throw fail();                   // the text ended inside a string
    }
}
