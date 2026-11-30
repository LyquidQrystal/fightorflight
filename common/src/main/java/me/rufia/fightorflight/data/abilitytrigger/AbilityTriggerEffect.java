package me.rufia.fightorflight.data.abilitytrigger;

import me.rufia.fightorflight.CobblemonFightOrFlight;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;

/**
 * One entry of the {@code effects} array of an ability trigger file.
 * <p>
 * {@code duration} is in ticks (20 ticks = 1 second) and {@code amplifier} is zero based, so Strength I is 0.
 */
public class AbilityTriggerEffect {
    private final String effect;
    private final Integer amplifier;
    private final Integer duration;
    private final String target;

    public AbilityTriggerEffect(String effect, Integer amplifier, Integer duration, String target) {
        this.effect = effect;
        this.amplifier = amplifier;
        this.duration = duration;
        this.target = target;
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

    public String getTarget() {
        return target;
    }

    public FOFAbilityTrigger.CompiledEffect compile(ResourceLocation source) {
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
        return new FOFAbilityTrigger.CompiledEffect(holder, duration, appliedAmplifier, FOFAbilityTrigger.EffectTarget.parse(target, source));
    }
}
