package me.rufia.fightorflight.client.config;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Builds translated labels with a readable English fallback, so a missing translation never
 * shows a raw key or a snake_case field name on screen.
 */
public final class ConfigText {

    private ConfigText() {
    }

    public static String humanize(String snakeCase) {
        String[] parts = snakeCase.split("_");
        StringBuilder builder = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            if (builder.length() > 0) {
                builder.append(' ');
            }
            builder.append(Character.toUpperCase(part.charAt(0)));
            if (part.length() > 1) {
                builder.append(part.substring(1));
            }
        }
        return builder.toString();
    }

    public static Component name(FofConfigPage page, Field field) {
        return Component.translatableWithFallback(page.fieldKey(field.getName()), humanize(field.getName()));
    }

    public static Component[] tooltip(FofConfigPage page, Field field) {
        List<Component> lines = new ArrayList<>();
        String comment = ConfigFields.comment(field);
        lines.add(Component.translatableWithFallback(
                page.tooltipKey(field.getName()),
                comment.isEmpty() ? humanize(field.getName()) : comment));
        if (ConfigFields.requiresRestart(page, field)) {
            lines.add(Component.translatableWithFallback(
                    "text.fightorflight.config.needs_restart",
                    "Takes effect after a game restart")
                    .withStyle(ChatFormatting.GOLD));
        }
        lines.add(Component.literal(field.getName()).withStyle(ChatFormatting.DARK_GRAY));
        return lines.toArray(new Component[0]);
    }

    /**
     * Category annotations sometimes carry an explanation after the first comma; that part becomes
     * the tab description instead of a 60 character tab title.
     */
    public static String categoryName(String raw) {
        int comma = raw.indexOf(',');
        return comma < 0 ? raw : raw.substring(0, comma);
    }

    public static String categoryDescription(String raw) {
        int comma = raw.indexOf(',');
        return comma < 0 ? "" : raw.substring(comma + 1).trim();
    }

    public static String categorySlug(String raw) {
        return categoryName(raw).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
    }

    public static Component categoryTitle(String raw) {
        if (raw.isEmpty()) {
            return Component.translatableWithFallback("text.fightorflight.config.category.misc", "General");
        }
        return Component.translatableWithFallback(
                "text.fightorflight.config.category." + categorySlug(raw), categoryName(raw));
    }

    public static Component categoryTooltip(String raw) {
        String description = categoryDescription(raw);
        return Component.translatableWithFallback(
                "text.fightorflight.config.category." + categorySlug(raw) + ".description", description);
    }

    public static Component button(String key, String fallback) {
        return Component.translatableWithFallback("text.fightorflight.config." + key, fallback);
    }
}
