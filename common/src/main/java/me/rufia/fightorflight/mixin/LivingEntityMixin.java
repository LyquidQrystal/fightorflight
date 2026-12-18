package me.rufia.fightorflight.mixin;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokemon.Pokemon;
import me.rufia.fightorflight.effects.FOFEffects;
import me.rufia.fightorflight.utils.FOFMobKillExp;
import net.minecraft.core.Holder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.LinkedHashSet;
import java.util.Set;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {

    @Unique
    private final Set<Pokemon> fof$mobKillDamagers = new LinkedHashSet<>();

    @Shadow
    @Nullable
    public abstract MobEffectInstance getEffect(Holder<MobEffect> effect);

    @Shadow
    public abstract boolean hasEffect(Holder<MobEffect> effect);

    @ModifyVariable(method = "hurt", at = @At("HEAD"), argsOnly = true)
    private float updateDmg(float damageAmount) {
        if (hasEffect(FOFEffects.RESISTANCE_WEAKENED)) {
            int amp = -1;
            var effect = getEffect(FOFEffects.RESISTANCE_WEAKENED);
            if (effect != null) {
                //CobblemonFightOrFlight.LOGGER.info("EFFECT DETECTED! Amp:{}", effect.getAmplifier());
                amp = effect.getAmplifier();
            }
            if (amp > 3) {
                amp = 3;
            }
            return damageAmount * 5 / (4 - amp);
        }
        return damageAmount;
    }

    /**
     * Records the player-owned Pokemon that damaged this entity so the kill can be shared when
     * {@code pokemon_share_yield} is enabled. Victims that never yield kill experience are skipped.
     */
    @Inject(method = "actuallyHurt", at = @At("HEAD"))
    private void fof$recordMobKillDamager(DamageSource source, float amount, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self.level().isClientSide || amount <= 0 || self instanceof PokemonEntity || self instanceof Player || self instanceof ArmorStand) {
            return;
        }
        PokemonEntity attacker = FOFMobKillExp.resolveKiller(source);
        if (attacker == null) {
            return;
        }
        Pokemon pokemon = attacker.getPokemon();
        if (pokemon != null && pokemon.isPlayerOwned() && !pokemon.isFainted()) {
            fof$mobKillDamagers.add(pokemon);
        }
    }

    @Inject(method = "die", at = @At("HEAD"))
    private void fof$awardMobKillExp(DamageSource source, CallbackInfo ci) {
        FOFMobKillExp.onLivingDeath((LivingEntity) (Object) this, source, fof$mobKillDamagers);
        fof$mobKillDamagers.clear();
    }
}
