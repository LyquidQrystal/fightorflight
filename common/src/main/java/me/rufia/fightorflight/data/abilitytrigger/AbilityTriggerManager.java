package me.rufia.fightorflight.data.abilitytrigger;

import com.cobblemon.mod.common.api.types.ElementalType;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import me.rufia.fightorflight.CobblemonFightOrFlight;
import me.rufia.fightorflight.data.abilitytrigger.FOFAbilityTrigger.Compiled;
import me.rufia.fightorflight.data.abilitytrigger.FOFAbilityTrigger.CompiledEffect;
import me.rufia.fightorflight.data.abilitytrigger.FOFAbilityTrigger.EffectTarget;
import me.rufia.fightorflight.utils.PokemonUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Runtime side of the {@code fof_ability_trigger} datapack: "the defender's ability reacts to an incoming hit".
 * <p>
 * Two entry points are used by the damage pipeline:
 * <ul>
 *     <li>{@link #damageMultiplier} is pure and runs inside the damage calculation, so every attack path
 *     (melee, ranged, AoE, charge, projectiles) gets the same scaling.</li>
 *     <li>{@link #onMoveHit} applies the configured effects and must be called once per landed hit, because the
 *     damage calculation alone runs several times per attack (projectile spawn, visual effects, recomputation).</li>
 * </ul>
 */
public final class AbilityTriggerManager {
    private static final Map<String, List<Compiled>> BY_ABILITY = new HashMap<>();

    private AbilityTriggerManager() {
    }

    public static void install(Map<ResourceLocation, FOFAbilityTrigger> loaded) {
        Map<String, List<Compiled>> built = new HashMap<>();
        int fileCount = 0;
        int triggerCount = 0;
        for (Map.Entry<ResourceLocation, FOFAbilityTrigger> entry : loaded.entrySet()) {
            FOFAbilityTrigger trigger = entry.getValue();
            if (trigger == null) {
                continue;
            }
            List<Compiled> compiled = trigger.compile(entry.getKey());
            if (compiled.isEmpty()) {
                continue;
            }
            for (Compiled single : compiled) {
                built.computeIfAbsent(single.ability(), key -> new ArrayList<>()).add(single);
            }
            triggerCount += compiled.size();
            ++fileCount;
        }
        BY_ABILITY.clear();
        BY_ABILITY.putAll(built);
        CobblemonFightOrFlight.LOGGER.info("[FOF] {} ability trigger files processed, {} triggers registered.", fileCount, triggerCount);
    }

    /**
     * Combined damage multiplier of every trigger of the defender that matches this hit.
     * Returns 1 when nothing matches, so it can be multiplied into the damage unconditionally.
     */
    public static float damageMultiplier(PokemonEntity attacker, Entity target, ElementalType type, String moveName) {
        if (attacker == null || target == null || target.level().isClientSide()) {
            return 1f;
        }
        if (!(target instanceof PokemonEntity defender)) {
            return 1f;
        }
        if (!CobblemonFightOrFlight.commonConfig().activate_defensive_ability_trigger) {
            return 1f;
        }
        String typeName = type == null ? attacker.getPokemon().getPrimaryType().getName() : type.getName();
        List<Compiled> matched = matching(attacker, defender, typeName, moveName);
        if (matched.isEmpty()) {
            return 1f;
        }
        float multiplier = 1f;
        for (Compiled trigger : matched) {
            multiplier *= multiplierOf(trigger);
        }
        return multiplier;
    }

    /**
     * Applies the effects of every matching trigger of the defender. Call this exactly once per damage site,
     * right after {@code hurt()}.
     *
     * @param landed whether {@code hurt()} reported damage. Triggers whose own multiplier is zero (a full immunity)
     *               still fire when the hit was fully negated, which is what an immunity ability is supposed to do.
     */
    public static void onMoveHit(PokemonEntity attacker, LivingEntity victim, String typeName, String moveName, boolean landed) {
        if (attacker == null || !(victim instanceof PokemonEntity defender) || victim.level().isClientSide()) {
            return;
        }
        if (!CobblemonFightOrFlight.commonConfig().activate_defensive_ability_trigger) {
            return;
        }
        String resolvedType = typeName == null || typeName.isEmpty() ? attacker.getPokemon().getPrimaryType().getName() : typeName;
        List<Compiled> matched = matching(attacker, defender, resolvedType, moveName);
        if (matched.isEmpty()) {
            return;
        }
        boolean negated = false;
        for (Compiled trigger : matched) {
            if (multiplierOf(trigger) <= 0f) {
                negated = true;
                break;
            }
        }
        if (!landed && !negated) {
            return;
        }
        for (Compiled trigger : matched) {
            if (!landed && multiplierOf(trigger) > 0f) {
                //The hit did no damage for an unrelated reason: only the immunity-like triggers fire.
                continue;
            }
            for (CompiledEffect effect : trigger.effects()) {
                LivingEntity receiver = effect.target() == EffectTarget.ATTACKER ? attacker : defender;
                if (receiver != null && receiver.isAlive()) {
                    applyEffect(effect, receiver, attacker);
                }
            }
            CobblemonFightOrFlight.LOGGER.debug("[FOF] Ability trigger {} fired on {} (type {}, move {})", trigger.ability(), defender.getName().getString(), resolvedType, moveName);
        }
    }

    private static void applyEffect(CompiledEffect effect, LivingEntity receiver, PokemonEntity attacker) {
        switch (effect) {
            case FOFAbilityTrigger.CompiledMobEffect mobEffect ->
                    receiver.addEffect(new MobEffectInstance(mobEffect.effect(), mobEffect.duration(), mobEffect.amplifier()), attacker);
            case FOFAbilityTrigger.CompiledHeal heal -> {
                float amount = heal.fraction() > 0f ? receiver.getMaxHealth() * heal.fraction() : heal.amount();
                //heal() keeps the Pokemon hp in sync through the PokemonEntity heal mixin, and clamps to max health.
                receiver.heal(amount);
            }
        }
    }

    private static List<Compiled> matching(PokemonEntity attacker, PokemonEntity defender, String typeName, String moveName) {
        if (BY_ABILITY.isEmpty()) {
            return List.of();
        }
        List<Compiled> candidates = BY_ABILITY.get(FOFAbilityTrigger.normalize(defender.getPokemon().getAbility().getName()));
        if (candidates == null || candidates.isEmpty()) {
            return List.of();
        }
        boolean moldBreaker = PokemonUtils.isMoldBreakerLike(attacker) || PokemonUtils.usingMoldBreakerMove(moveName);
        String type = FOFAbilityTrigger.normalize(typeName);
        String move = FOFAbilityTrigger.normalize(moveName);
        List<Compiled> matched = new ArrayList<>(1);
        for (Compiled trigger : candidates) {
            if (trigger.ignoredByMoldBreaker() && moldBreaker) {
                continue;
            }
            if (!trigger.types().isEmpty() && !trigger.types().contains(type)) {
                continue;
            }
            if (!trigger.moves().isEmpty() && !trigger.moves().contains(move)) {
                continue;
            }
            matched.add(trigger);
        }
        return matched;
    }

    private static float multiplierOf(Compiled trigger) {
        return switch (trigger.damageMode()) {
            case SUPER_EFFECTIVE -> CobblemonFightOrFlight.commonConfig().super_effective_multiplier;
            case NOT_VERY_EFFECTIVE -> CobblemonFightOrFlight.commonConfig().not_very_effective_multiplier;
            case NO_EFFECT -> CobblemonFightOrFlight.commonConfig().no_effect_multiplier;
            case CUSTOM -> Math.max(0f, trigger.damageMultiplierValue());
            case NONE -> 1f;
        };
    }
}
