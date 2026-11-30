package me.rufia.fightorflight.data.abilitytrigger;

import me.rufia.fightorflight.CobblemonFightOrFlight;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * One json file inside {@code data/<namespace>/fof_ability_trigger/}.
 * <p>
 * When a Pokemon with one of {@link #abilities} is hit by a move that matches {@link #types} and {@link #moves},
 * the {@link #effects} are applied to {@link #target} and the damage of that hit is scaled by
 * {@link #damageMultiplier}.
 * <p>
 * The raw json is turned into immutable {@link Compiled} entries once, when the datapack is loaded, so a hit only
 * pays for a hash lookup, a few set lookups and the effect application.
 */
public class FOFAbilityTrigger {
    private final List<String> abilities;
    private final List<String> types;
    private final List<String> moves;
    private final List<AbilityTriggerEffect> effects;
    private final String damageMultiplier;
    private final float damageMultiplierValue;
    private final Boolean ignoredByMoldBreaker;

    public FOFAbilityTrigger(List<String> abilities, List<String> types, List<String> moves, List<AbilityTriggerEffect> effects, String damageMultiplier, float damageMultiplierValue, Boolean ignoredByMoldBreaker) {
        this.abilities = abilities;
        this.types = types;
        this.moves = moves;
        this.effects = effects;
        this.damageMultiplier = damageMultiplier;
        this.damageMultiplierValue = damageMultiplierValue;
        this.ignoredByMoldBreaker = ignoredByMoldBreaker;
    }

    public List<String> getAbilities() {
        return abilities;
    }

    public List<String> getTypes() {
        return types;
    }

    public List<String> getMoves() {
        return moves;
    }

    public List<AbilityTriggerEffect> getEffects() {
        return effects;
    }

    public String getDamageMultiplier() {
        return damageMultiplier;
    }

    public float getDamageMultiplierValue() {
        return damageMultiplierValue;
    }

    public Boolean getIgnoredByMoldBreaker() {
        return ignoredByMoldBreaker;
    }

    /**
     * Builds one entry per ability listed in the file. Malformed parts are logged and dropped here instead of
     * producing a trigger that can never fire and is impossible to debug from in-game.
     */
    public List<Compiled> compile(ResourceLocation source) {
        List<String> abilityIds = normalizeNames(abilities);
        if (abilityIds.isEmpty()) {
            CobblemonFightOrFlight.LOGGER.warn("[FOF] Ability trigger {} has no valid abilities, skipped.", source);
            return List.of();
        }
        Set<String> typeFilter = new LinkedHashSet<>(normalizeNames(types));
        Set<String> moveFilter = new LinkedHashSet<>(normalizeNames(moves));
        DamageMode mode = DamageMode.parse(damageMultiplier, source);
        List<CompiledEffect> compiledEffects = new ArrayList<>();
        if (effects != null) {
            for (AbilityTriggerEffect effect : effects) {
                CompiledEffect compiled = effect == null ? null : effect.compile(source);
                if (compiled != null) {
                    compiledEffects.add(compiled);
                }
            }
        }
        if (mode == DamageMode.NONE && compiledEffects.isEmpty()) {
            CobblemonFightOrFlight.LOGGER.warn("[FOF] Ability trigger {} has neither effects nor a damage multiplier, skipped.", source);
            return List.of();
        }
        boolean bypassedByMoldBreaker = ignoredByMoldBreaker == null || ignoredByMoldBreaker;
        List<Compiled> result = new ArrayList<>(abilityIds.size());
        for (String ability : abilityIds) {
            result.add(new Compiled(ability, typeFilter, moveFilter, compiledEffects, mode, damageMultiplierValue, bypassedByMoldBreaker));
        }
        return result;
    }

    /**
     * Lowercase and strip everything that is not a letter or a digit: Cobblemon stores abilities as
     * {@code lightningrod}, while datapack authors reasonably write {@code lightning_rod} or {@code Lightning Rod}.
     */
    public static String normalize(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder builder = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = Character.toLowerCase(value.charAt(i));
            if (c >= 'a' && c <= 'z' || c >= '0' && c <= '9') {
                builder.append(c);
            }
        }
        return builder.toString();
    }

    private static List<String> normalizeNames(List<String> raw) {
        List<String> result = new ArrayList<>();
        if (raw == null) {
            return result;
        }
        for (String value : raw) {
            String normalized = normalize(value);
            if (!normalized.isEmpty() && !result.contains(normalized)) {
                result.add(normalized);
            }
        }
        return result;
    }

    public enum DamageMode {
        SUPER_EFFECTIVE,
        NOT_VERY_EFFECTIVE,
        NO_EFFECT,
        CUSTOM,
        NONE;

        public static DamageMode parse(String raw, ResourceLocation source) {
            if (raw == null || raw.isBlank()) {
                return NONE;
            }
            return switch (normalize(raw)) {
                case "supereffective" -> SUPER_EFFECTIVE;
                case "notveryeffective" -> NOT_VERY_EFFECTIVE;
                case "noeffect" -> NO_EFFECT;
                case "custom" -> CUSTOM;
                case "none", "normal" -> NONE;
                default -> {
                    CobblemonFightOrFlight.LOGGER.warn("[FOF] Unknown damageMultiplier '{}' in {}, treated as none.", raw, source);
                    yield NONE;
                }
            };
        }
    }

    public enum EffectTarget {
        SELF,
        ATTACKER;

        public static EffectTarget parse(String raw, ResourceLocation source) {
            if (raw == null || raw.isBlank()) {
                return SELF;
            }
            return switch (normalize(raw)) {
                case "self" -> SELF;
                case "attacker" -> ATTACKER;
                default -> {
                    CobblemonFightOrFlight.LOGGER.warn("[FOF] Unknown effect target '{}' in {}, treated as self.", raw, source);
                    yield SELF;
                }
            };
        }
    }

    /**
     * A single configured effect. Effects are polymorphic so a trigger can mix instant mob effects with direct
     * healing without turning the json into a type tree: {@code type} selects the implementation.
     */
    public sealed interface CompiledEffect permits CompiledMobEffect, CompiledHeal {
        EffectTarget target();
    }

    /**
     * A mob effect instance, with the registry holder already resolved.
     */
    public record CompiledMobEffect(Holder<MobEffect> effect, int duration, int amplifier,
                                    EffectTarget target) implements CompiledEffect {
    }

    /**
     * A direct heal applied with {@link net.minecraft.world.entity.LivingEntity#heal(float)}. When {@code fraction}
     * is positive the heal is {@code fraction * maxHealth}, otherwise it is a flat {@code amount} of health points.
     */
    public record CompiledHeal(float fraction, float amount, EffectTarget target) implements CompiledEffect {
    }

    /**
     * The runtime form of one ability entry: filters are normalized sets, so matching is O(1) per condition.
     *
     * @param ignoredByMoldBreaker whether Mold Breaker (ability or move) cancels this trigger
     */
    public record Compiled(String ability, Set<String> types, Set<String> moves, List<CompiledEffect> effects,
                           DamageMode damageMode, float damageMultiplierValue, boolean ignoredByMoldBreaker) {
        public Compiled {
            types = Set.copyOf(types);
            moves = Set.copyOf(moves);
            effects = List.copyOf(effects);
        }
    }
}
