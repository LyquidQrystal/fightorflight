package me.rufia.fightorflight.client.config;

import me.shedaniel.autoconfig.annotation.ConfigEntry;
import me.shedaniel.cloth.clothconfig.shadowed.blue.endless.jankson.Comment;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Reflection helpers that turn an autoconfig model into screen data.
 * <p>
 * Fields are discovered in declaration order, which is also the order used by the json5 file,
 * so the screen never drifts out of sync when a config option is added or removed.
 */
public final class ConfigFields {

    public enum Kind {
        BOOLEAN,
        INT,
        FLOAT,
        DOUBLE,
        STRING,
        STRING_LIST,
        UNSUPPORTED
    }

    /**
     * Options whose cached state is not refreshed by a plain save, so the tooltip tells the player
     * a restart is needed. Keep in sync with {@link FofConfigApplyHooks}.
     */
    private static final Map<String, Set<String>> RESTART_FIELDS = Map.of(
            "moves", Set.of("taunting_moves")
    );

    private ConfigFields() {
    }

    public static List<Field> all(Class<?> modelClass) {
        List<Field> fields = new ArrayList<>();
        for (Field field : modelClass.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) || !Modifier.isPublic(field.getModifiers())) {
                continue;
            }
            if (field.isAnnotationPresent(ConfigEntry.Gui.Excluded.class)) {
                continue;
            }
            if (kind(field) == Kind.UNSUPPORTED) {
                continue;
            }
            fields.add(field);
        }
        return fields;
    }

    public static Kind kind(Field field) {
        Class<?> type = field.getType();
        if (type == boolean.class) {
            return Kind.BOOLEAN;
        }
        if (type == int.class) {
            return Kind.INT;
        }
        if (type == float.class) {
            return Kind.FLOAT;
        }
        if (type == double.class) {
            return Kind.DOUBLE;
        }
        if (type == String.class) {
            return Kind.STRING;
        }
        if (type == String[].class) {
            return Kind.STRING_LIST;
        }
        return Kind.UNSUPPORTED;
    }

    /**
     * Raw {@code @ConfigEntry.Category} value, or an empty string for fields without a category.
     */
    public static String category(Field field) {
        ConfigEntry.Category category = field.getAnnotation(ConfigEntry.Category.class);
        return category != null ? category.value() : "";
    }

    public static String comment(Field field) {
        Comment comment = field.getAnnotation(Comment.class);
        return comment != null ? comment.value() : "";
    }

    public static boolean requiresRestart(FofConfigPage page, Field field) {
        return RESTART_FIELDS.getOrDefault(page.id(), Set.of()).contains(field.getName());
    }

    public static Object read(Field field, Object target) {
        try {
            return field.get(target);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("Cannot read config field " + field.getName(), e);
        }
    }

    public static void write(Field field, Object target, Object value) {
        try {
            field.set(target, value);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("Cannot write config field " + field.getName(), e);
        }
    }

    /**
     * Deep copy for the mutable types a config model can hold.
     */
    public static Object copy(Object value) {
        if (value instanceof String[] strings) {
            return strings.clone();
        }
        return value;
    }

    public static Field byName(Class<?> modelClass, String name) {
        for (Field field : all(modelClass)) {
            if (field.getName().equals(name)) {
                return field;
            }
        }
        return null;
    }
}
