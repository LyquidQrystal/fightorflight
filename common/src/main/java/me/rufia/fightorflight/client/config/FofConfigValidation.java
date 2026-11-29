package me.rufia.fightorflight.client.config;

import me.shedaniel.clothconfig2.api.AbstractConfigListEntry;
import net.minecraft.network.chat.Component;

import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Cross field rules. They are evaluated by Cloth when the player presses Save, so a wrong
 * combination shows on the offending row and blocks the save instead of being written to disk.
 */
public final class FofConfigValidation {

    private FofConfigValidation() {
    }

    public static void wire(FofConfigPage page, Map<String, AbstractConfigListEntry<?>> entries) {
        switch (page) {
            case COMMON -> wireCommon(entries);
            case MOVES -> wireMoves(entries);
            case VISUAL -> {
            }
        }
    }

    private static void wireCommon(Map<String, AbstractConfigListEntry<?>> entries) {
        rule(entries, "aggressive_threshold", "error.threshold_order",
                "Angry threshold must be higher than the neutral threshold",
                values -> num(values, "aggressive_threshold") > num(values, "neutral_threshold"));

        damageRange(entries, "minimum_attack_damage", "maximum_attack_damage");
        damageRange(entries, "minimum_ranged_attack_damage", "maximum_ranged_attack_damage");
        damageRange(entries, "minimum_attack_damage_player", "maximum_attack_damage_player");
        damageRange(entries, "minimum_ranged_attack_damage_player", "maximum_ranged_attack_damage_player");
        damageRange(entries, "minimum_ranged_attack_interval", "maximum_ranged_attack_interval");
        damageRange(entries, "minimum_melee_attack_interval", "maximum_melee_attack_interval");
        damageRange(entries, "minimum_movement_speed", "maximum_movement_speed");

        rule(entries, "min_HP", "error.hp_order",
                "HP values must grow from min to mid to max",
                values -> num(values, "min_HP") <= num(values, "mid_HP"));
        rule(entries, "mid_HP", "error.hp_order",
                "HP values must grow from min to mid to max",
                values -> num(values, "mid_HP") <= num(values, "max_HP"));
        rule(entries, "min_HP_required_stat", "error.hp_stat_order",
                "HP stat thresholds must grow from min to mid to max",
                values -> num(values, "min_HP_required_stat") <= num(values, "mid_HP_required_stat"));
        rule(entries, "mid_HP_required_stat", "error.hp_stat_order",
                "HP stat thresholds must grow from min to mid to max",
                values -> num(values, "mid_HP_required_stat") <= num(values, "max_HP_required_stat"));

        positive(entries, "maximum_attack_stat");
        positive(entries, "maximum_special_attack_stat");
        positive(entries, "defense_stat_limit");
        positive(entries, "speed_stat_limit");
        positive(entries, "base_move_duration");
        positive(entries, "wild_alpha_switch_move_interval");

        rule(entries, "time_to_cry_again", "error.not_negative",
                "Value cannot be negative",
                values -> num(values, "time_to_cry_again") >= 0);
        rule(entries, "minimum_attack_level", "error.level_range",
                "Level must stay between 0 and 100",
                values -> num(values, "minimum_attack_level") >= 0 && num(values, "minimum_attack_level") <= 100);
        rule(entries, "minimum_attack_unprovoked_level", "error.level_range",
                "Level must stay between 0 and 100",
                values -> num(values, "minimum_attack_unprovoked_level") >= 0
                        && num(values, "minimum_attack_unprovoked_level") <= 100);
    }

    private static void wireMoves(Map<String, AbstractConfigListEntry<?>> entries) {
        rule(entries, "min_AoE_radius", "error.radius_order",
                "Minimum radius must not be above the maximum radius",
                values -> num(values, "min_AoE_radius") <= num(values, "max_AoE_radius"));
        positive(entries, "base_power");
        rule(entries, "max_AoE_damage_multiplier", "error.multiplier_range",
                "Multiplier must stay between 0 and 1",
                values -> num(values, "max_AoE_damage_multiplier") >= 0 && num(values, "max_AoE_damage_multiplier") <= 1);
        rule(entries, "min_AoE_damage_multiplier", "error.multiplier_range",
                "Multiplier must stay between 0 and 1",
                values -> num(values, "min_AoE_damage_multiplier") >= 0 && num(values, "min_AoE_damage_multiplier") <= 1);
    }

    private static void damageRange(Map<String, AbstractConfigListEntry<?>> entries, String minField, String maxField) {
        rule(entries, minField, "error.range_order",
                "Minimum must not be above the maximum of the same pair",
                values -> num(values, minField) <= num(values, maxField));
    }

    private static void positive(Map<String, AbstractConfigListEntry<?>> entries, String field) {
        rule(entries, field, "error.must_be_positive",
                "Value must be at least 1",
                values -> num(values, field) >= 1);
    }

    private static void rule(Map<String, AbstractConfigListEntry<?>> entries, String field, String key,
                             String fallback, Predicate<Map<String, AbstractConfigListEntry<?>>> valid) {
        AbstractConfigListEntry<?> entry = entries.get(field);
        if (entry == null) {
            return;
        }
        entry.setErrorSupplier(() -> valid.test(entries)
                ? Optional.empty()
                : Optional.of(ConfigText.button(key, fallback)));
    }

    private static double num(Map<String, AbstractConfigListEntry<?>> entries, String field) {
        AbstractConfigListEntry<?> entry = entries.get(field);
        if (entry == null) {
            return 0;
        }
        Object value = entry.getValue();
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        return 0;
    }

    public static Component message(String key, String fallback) {
        return ConfigText.button(key, fallback);
    }
}
