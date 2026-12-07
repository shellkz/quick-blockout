package quick.blockout.cli;

import java.awt.Color;
import java.util.List;
import java.util.Map;
import java.util.Collection;

/**
 * Typed access to one JSON object's fields, with errors that name the field's path.
 * Fields outside the allowed set are an error, so a misspelled name is reported
 * instead of silently falling back to a default.
 */
final class Fields {

    private final Map<String, Object> map;
    private final String path;

    /** {@code value} must be a JSON object whose keys are all in {@code allowed}. */
    Fields(Object value, String path, Collection<String> allowed) {
        this.map = object(value, path);
        this.path = path;
        for (String key : map.keySet()) {
            if (!allowed.contains(key)) {
                throw new InputException(path, "unknown field \"" + key + "\" (allowed: "
                        + String.join(", ", allowed) + ")");
            }
        }
    }

    String path() {
        return path;
    }

    String path(String key) {
        return path + "." + key;
    }

    boolean has(String key) {
        return map.containsKey(key);
    }

    Object get(String key) {
        if (!map.containsKey(key)) {
            throw new InputException(path, "missing field \"" + key + "\"");
        }
        return map.get(key);
    }

    double number(String key) {
        return number(get(key), path(key));
    }

    double number(String key, double fallback) {
        return has(key) ? number(key) : fallback;
    }

    int integer(String key, int fallback) {
        if (!has(key)) {
            return fallback;
        }
        double value = number(key);
        if (value != Math.rint(value) || Math.abs(value) > 1_000_000) {
            throw new InputException(path(key), "expected a whole number, got " + value);
        }
        return (int) value;
    }

    boolean bool(String key, boolean fallback) {
        if (!has(key)) {
            return fallback;
        }
        if (get(key) instanceof Boolean b) {
            return b;
        }
        throw new InputException(path(key), "expected true or false");
    }

    String string(String key, String fallback) {
        if (!has(key)) {
            return fallback;
        }
        if (get(key) instanceof String s) {
            return s;
        }
        throw new InputException(path(key), "expected a string");
    }

    /** An array of exactly {@code length} numbers. */
    double[] numbers(String key, int length) {
        return numbers(get(key), path(key), length);
    }

    double[] numbers(String key, double... fallback) {
        return has(key) ? numbers(key, fallback.length) : fallback;
    }

    /** "#rrggbb" or [r, g, b] with 0..255 channels. */
    Color color(String key, Color fallback) {
        if (!has(key)) {
            return fallback;
        }
        Object value = get(key);
        String p = path(key);
        if (value instanceof String s) {
            if (!s.matches("#[0-9a-fA-F]{6}")) {
                throw new InputException(p, "expected \"#rrggbb\", got \"" + s + "\"");
            }
            return new Color(Integer.parseInt(s.substring(1), 16));
        }
        if (value instanceof List<?>) {
            double[] rgb = numbers(value, p, 3);
            for (double c : rgb) {
                if (c != Math.rint(c) || c < 0 || c > 255) {
                    throw new InputException(p, "channels must be whole numbers 0..255");
                }
            }
            return new Color((int) rgb[0], (int) rgb[1], (int) rgb[2]);
        }
        throw new InputException(p, "expected \"#rrggbb\" or [r, g, b]");
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> object(Object value, String path) {
        if (value instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }
        throw new InputException(path, "expected an object {...}, got " + describe(value));
    }

    @SuppressWarnings("unchecked")
    static List<Object> array(Object value, String path) {
        if (value instanceof List<?> list) {
            return (List<Object>) list;
        }
        throw new InputException(path, "expected an array [...], got " + describe(value));
    }

    static double number(Object value, String path) {
        if (value instanceof Double d) {
            return d;
        }
        throw new InputException(path, "expected a number, got " + describe(value));
    }

    static double[] numbers(Object value, String path, int length) {
        List<Object> list = array(value, path);
        if (list.size() != length) {
            throw new InputException(path, "expected " + length + " numbers, got " + list.size());
        }
        double[] result = new double[length];
        for (int i = 0; i < length; i++) {
            result[i] = number(list.get(i), path + "[" + i + "]");
        }
        return result;
    }

    static String describe(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof Map<?, ?>) {
            return "an object";
        }
        if (value instanceof List<?>) {
            return "an array";
        }
        if (value instanceof String s) {
            return "\"" + s + "\"";
        }
        return value.toString();
    }
}
