package com.roguelike.util;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Loads the game's data-driven definitions (items, spells) from JSON using
 * Jackson.
 *
 * <p>For each kind it first looks for an editable file in a {@code data/}
 * directory next to the running game (override the location with the
 * {@code roguelike.data} system property) so players can add, remove or tweak
 * entries to mod the game. If no external file is present it falls back to the
 * copy bundled on the classpath, so the packaged jar always runs.
 */
public final class GameData {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<List<Map<String, Object>>> LIST_OF_OBJECTS =
            new TypeReference<>() {};

    private GameData() {}

    /** Parse {@code <kind>.json} into a list of objects (one per definition). */
    public static List<Map<String, Object>> load(String kind) {
        try {
            return MAPPER.readValue(read(kind), LIST_OF_OBJECTS);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed parsing data file " + kind + ".json", e);
        }
    }

    private static byte[] read(String kind) {
        String fileName = kind + ".json";
        Path external = dataDir().resolve(fileName);
        try {
            if (Files.isRegularFile(external)) {
                return Files.readAllBytes(external);
            }
            try (InputStream in = GameData.class.getResourceAsStream("/data/" + fileName)) {
                if (in == null) {
                    throw new IllegalStateException("No data file for '" + kind
                            + "' (looked in " + external.toAbsolutePath() + " and classpath /data/" + fileName + ")");
                }
                return in.readAllBytes();
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Failed reading data file " + fileName, e);
        }
    }

    private static Path dataDir() {
        String override = System.getProperty("roguelike.data");
        return override != null ? Path.of(override) : Path.of("data");
    }

    // ---- typed field accessors for a parsed object ---------------------
    public static String str(Map<String, Object> o, String key) {
        return String.valueOf(require(o, key));
    }

    public static int intVal(Map<String, Object> o, String key) {
        Object v = require(o, key);
        if (v instanceof Number n) return n.intValue();
        throw new IllegalArgumentException("Field '" + key + "' is not a number: " + v);
    }

    /** Required numeric field read as a double (accepts ints too). */
    public static double doubleVal(Map<String, Object> o, String key) {
        Object v = require(o, key);
        if (v instanceof Number n) return n.doubleValue();
        throw new IllegalArgumentException("Field '" + key + "' is not a number: " + v);
    }

    /** Optional numeric field read as a double; returns {@code def} if absent. */
    public static double doubleOr(Map<String, Object> o, String key, double def) {
        Object v = o.get(key);
        if (v == null) return def;
        if (v instanceof Number n) return n.doubleValue();
        throw new IllegalArgumentException("Field '" + key + "' is not a number: " + v);
    }

    public static boolean boolVal(Map<String, Object> o, String key) {
        Object v = require(o, key);
        if (v instanceof Boolean b) return b;
        throw new IllegalArgumentException("Field '" + key + "' is not a boolean: " + v);
    }

    /** Optional string-array field; returns an empty list if absent. */
    public static List<String> strList(Map<String, Object> o, String key) {
        Object v = o.get(key);
        if (v == null) return List.of();
        if (v instanceof List<?> list) {
            List<String> out = new ArrayList<>();
            for (Object e : list) out.add(String.valueOf(e));
            return out;
        }
        throw new IllegalArgumentException("Field '" + key + "' is not an array: " + v);
    }

    private static Object require(Map<String, Object> o, String key) {
        if (!o.containsKey(key)) throw new IllegalArgumentException("Missing field '" + key + "' in " + o);
        return o.get(key);
    }
}
