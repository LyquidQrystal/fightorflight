package me.rufia.fightorflight.data.abilitytrigger;

import com.cobblemon.mod.common.api.types.ElementalType;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import me.rufia.fightorflight.CobblemonFightOrFlight;
import me.rufia.fightorflight.data.abilitytrigger.FOFAbilityTrigger.Compiled;
import me.rufia.fightorflight.data.abilitytrigger.FOFAbilityTrigger.CompiledEffect;
import me.rufia.fightorflight.data.abilitytrigger.FOFAbilityTrigger.EffectTarget;
import me.rufia.fightorflight.utils.PokemonUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Runtime side of the {@code fof_ability_trigger} datapack: "the defender reacts to an incoming hit".
 * <p>
 * A Pokemon defender is matched through its ability, any other living entity through its entity type or its entity
 * type tags. The two lookups never overlap: an entity selector can not match a Pokemon, because every Pokemon shares
 * the single {@code cobblemon:pokemon} entity type.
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
    private static final Map<ResourceLocation, List<Compiled>> BY_ENTITY_TYPE = new HashMap<>();
    private static final List<Compiled> BY_ENTITY_TAG = new ArrayList<>();

    private AbilityTriggerManager() {
    }

    public static void install(Map<ResourceLocation, FOFAbilityTrigger> loaded) {
        Map<String, List<Compiled>> byAbility = new HashMap<>();
        Map<ResourceLocation, List<Compiled>> byEntityType = new HashMap<>();
        List<Compiled> byEntityTag = new ArrayList<>();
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
                for (String ability : single.abilities()) {
                    byAbility.computeIfAbsent(ability, key -> new ArrayList<>()).add(single);
                }
                for (ResourceLocation entityType : single.entities()) {
                    byEntityType.computeIfAbsent(entityType, key -> new ArrayList<>()).add(single);
                }
                if (!single.entityTags().isEmpty()) {
                    byEntityTag.add(single);
                }
                ++triggerCount;
            }
            ++fileCount;
        }
        BY_ABILITY.clear();
        BY_ABILITY.putAll(byAbility);
        BY_ENTITY_TYPE.clear();
        BY_ENTITY_TYPE.putAll(byEntityType);
        BY_ENTITY_TAG.clear();
        BY_ENTITY_TAG.addAll(byEntityTag);
        CobblemonFightOrFlight.LOGGER.info("[FOF] {} defensive trigger files processed, {} triggers registered.", fileCount, triggerCount);
    }

    /**
     * Combined damage multiplier of every trigger of the defender that matches this hit.
     * Returns 1 when nothing matches, so it can be multiplied into the damage unconditionally.
     */
    public static float damageMultiplier(PokemonEntity attacker, Entity target, ElementalType type, String moveName) {
        if (attacker == null || target == null || target.level().isClientSide()) {
            return 1f;
        }
        if (!(target instanceof LivingEntity victim)) {
            return 1f;
        }
        if (!CobblemonFightOrFlight.commonConfig().activate_defensive_trigger) {
            return 1f;
        }
        String typeName = type == null ? attacker.getPokemon().getPrimaryType().getName() : type.getName();
        List<Compiled> matched = resolve(attacker, victim, typeName, moveName);
        if (matched.isEmpty()) {
            return 1f;
        }
        float multiplier = 1f;
        float noEffectMultiplier = CobblemonFightOrFlight.commonConfig().no_effect_multiplier;
        for (Compiled trigger : matched) {
            float singleMultiplier = multiplierOf(trigger);
            if (singleMultiplier == noEffectMultiplier) {
                return singleMultiplier;
            }
            multiplier *= singleMultiplier;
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
        if (attacker == null || victim == null || victim.level().isClientSide()) {
            return;
        }
        if (!CobblemonFightOrFlight.commonConfig().activate_defensive_trigger) {
            return;
        }
        String resolvedType = typeName == null || typeName.isEmpty() ? attacker.getPokemon().getPrimaryType().getName() : typeName;
        List<Compiled> matched = resolve(attacker, victim, resolvedType, moveName);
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
                LivingEntity receiver = effect.target() == EffectTarget.ATTACKER ? attacker : victim;
                if (receiver != null && receiver.isAlive()) {
                    applyEffect(effect, receiver, attacker);
                }
            }
            CobblemonFightOrFlight.LOGGER.debug("[FOF] Trigger {} fired on {} (type {}, move {})", trigger.describe(), victim.getName().getString(), resolvedType, moveName);
        }
    }

    private static List<Compiled> resolve(PokemonEntity attacker, LivingEntity victim, String typeName, String moveName) {
        if (victim instanceof PokemonEntity pokemon) {
            return matchingByAbility(attacker, pokemon, typeName, moveName);
        }
        return matchingByEntityType(attacker, victim, typeName, moveName);
    }

    private static List<Compiled> matchingByAbility(PokemonEntity attacker, PokemonEntity defender, String typeName, String moveName) {
        if (BY_ABILITY.isEmpty()) {
            return List.of();
        }
        List<Compiled> candidates = BY_ABILITY.get(FOFAbilityTrigger.normalize(defender.getPokemon().getAbility().getName()));
        return filter(candidates, attacker, typeName, moveName);
    }

    private static List<Compiled> matchingByEntityType(PokemonEntity attacker, LivingEntity defender, String typeName, String moveName) {
        if (BY_ENTITY_TYPE.isEmpty() && BY_ENTITY_TAG.isEmpty()) {
            return List.of();
        }
        List<Compiled> candidates = new ArrayList<>(1);
        List<Compiled> byType = BY_ENTITY_TYPE.get(EntityType.getKey(defender.getType()));
        if (byType != null) {
            candidates.addAll(byType);
        }
        for (Compiled trigger : BY_ENTITY_TAG) {
            if (candidates.contains(trigger)) {
                continue;
            }
            for (TagKey<EntityType<?>> tag : trigger.entityTags()) {
                if (defender.getType().is(tag)) {
                    candidates.add(trigger);
                    break;
                }
            }
        }
        return filter(candidates, attacker, typeName, moveName);
    }

    private static List<Compiled> filter(List<Compiled> candidates, PokemonEntity attacker, String typeName, String moveName) {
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