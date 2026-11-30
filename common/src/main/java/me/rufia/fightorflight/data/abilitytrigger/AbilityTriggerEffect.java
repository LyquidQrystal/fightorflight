package me.rufia.fightorflight.data.abilitytrigger;

import me.rufia.fightorflight.CobblemonFightOrFlight;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;

/**
 * One entry of the {@code effects} array of an ability trigger file.
 * <p>
 * {@code type} selects what the entry does:
 * <ul>
 *     <li>{@code mob_effect} (also the default when {@code type} is omitted, for files written before the field
 *     existed): a vanilla mob effect, with {@code duration} in ticks and a zero based {@code amplifier}
 *     (Strength I is 0).</li>
 *     <li>{@code heal}: heals the receiver directly. Use {@code fraction} for a share of the max health
 *     (0.25 = a quarter) or {@code amount} for a flat number of health points.</li>
 * </ul>
 */
public class AbilityTriggerEffect {
    private final String type;
    private final String effect;
    private final Integer amplifier;
    private final Integer duration;
    private final Float fraction;
    private final Float amount;
    private final String target;

    public AbilityTriggerEffect(String type, String effect, Integer amplifier, Integer duration, Float fraction, Float amount, String target) {
        this.type = type;
        this.effect = effect;
        this.amplifier = amplifier;
        this.duration = duration;
        this.fraction = fraction;
        this.amount = amount;
        this.target = target;
    }

    public String getType() {
        return type;
    }

    public String getEffect() {
        return effect;
    }

    public Integer getAmplifier() {
        return amplifier;
    }

    public Integer getDuration() {
        return duration;
    }

    public Float getFraction() {
        return fraction;
    }

    public Float getAmount() {
        return amount;
    }

    public String getTarget() {
        return target;
    }

    public FOFAbilityTrigger.CompiledEffect compile(ResourceLocation source) {
        FOFAbilityTrigger.EffectTarget effectTarget = FOFAbilityTrigger.EffectTarget.parse(target, source);
        String kind = FOFAbilityTrigger.normalize(type);
        if (kind.isEmpty()) {
            //Files written before the type field existed: an entry with an effect id is a mob effect.
            kind = effect == null || effect.isBlank() ? "" : "mobeffect";
        }
        return switch (kind) {
            case "mobeffect", "effect", "status" -> compileMobEffect(source, effectTarget);
            case "heal" -> compileHeal(source, effectTarget);
            default -> {
                CobblemonFightOrFlight.LOGGER.warn("[FOF] Ability trigger {} has an unknown effect type '{}', effect skipped.", source, type);
                yield null;
            }
        };
    }

    private FOFAbilityTrigger.CompiledEffect compileMobEffect(ResourceLocation source, FOFAbilityTrigger.EffectTarget effectTarget) {
        ResourceLocation id = ResourceLocation.tryParse(effect == null ? "" : effect);
        if (id == null) {
            CobblemonFightOrFlight.LOGGER.warn("[FOF] Ability trigger {} has an invalid effect id '{}', effect skipped.", source, effect);
            return null;
        }
        Holder<MobEffect> holder = BuiltInRegistries.MOB_EFFECT.getHolder(id).orElse(null);
        if (holder == null) {
            CobblemonFightOrFlight.LOGGER.warn("[FOF] Ability trigger {} references the unknown effect '{}', effect skipped.", source, id);
            return null;
        }
        if (duration == null || duration <= 0) {
            CobblemonFightOrFlight.LOGGER.warn("[FOF] Ability trigger {} needs a positive duration for effect '{}', effect skipped.", source, id);
            return null;
        }
        int appliedAmplifier = amplifier == null ? 0 : Math.max(0, amplifier);
        return new FOFAbilityTrigger.CompiledMobEffect(holder, duration, appliedAmplifier, effectTarget);
    }

    private FOFAbilityTrigger.CompiledEffect compileHeal(ResourceLocation source, FOFAbilityTrigger.EffectTarget effectTarget) {
        boolean hasFraction = fraction != null;
        boolean hasAmount = amount != null;
        if (hasFraction == hasAmount) {
            CobblemonFightOrFlight.LOGGER.warn("[FOF] Ability trigger {} needs exactly one of 'fraction' or 'amount' for a heal effect, effect skipped.", source);
            return null;
        }
        if (hasFraction) {
            if (fraction <= 0f) {
                CobblemonFightOrFlight.LOGGER.warn("[FOF] Ability trigger {} has a non positive heal fraction {}, effect skipped.", source, fraction);
                return null;
            }
            return new FOFAbilityTrigger.CompiledHeal(fraction, 0f, effectTarget);
        }
        if (amount <= 0f) {
            CobblemonFightOrFlight.LOGGER.warn("[FOF] Ability trigger {} has a non positive heal amount {}, effect skipped.", source, amount);
            return null;
        }
        return new FOFAbilityTrigger.CompiledHeal(0f, amount, effectTarget);
    }
}