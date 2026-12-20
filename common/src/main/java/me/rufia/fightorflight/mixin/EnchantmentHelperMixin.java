package me.rufia.fightorflight.mixin;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokemon.Pokemon;
import me.rufia.fightorflight.utils.FOFAbilityKillBonus;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vanilla loot conditions and functions read the Looting level from the attacking entity's equipment.
 * FOF damage sources use the Pokemon as the attacking entity, which has no equipment, so the Looting
 * level requested for a player-owned Pokemon is raised to the ability override published while its
 * victim's loot table is being evaluated.
 */
@Mixin(EnchantmentHelper.class)
public abstract class EnchantmentHelperMixin {
    @Inject(method = "getEnchantmentLevel(Lnet/minecraft/core/Holder;Lnet/minecraft/world/entity/LivingEntity;)I", at = @At("RETURN"), cancellable = true)
    private static void fof$abilityKillLooting(Holder<Enchantment> enchantment, LivingEntity entity, CallbackInfoReturnable<Integer> cir) {
        int override = FOFAbilityKillBonus.lootingOverride();
        if (override <= 0 || cir.getReturnValue() >= override) {
            return;
        }
        if (!enchantment.is(Enchantments.LOOTING)) {
            return;
        }
        if (!(entity instanceof PokemonEntity pokemonEntity)) {
            return;
        }
        Pokemon pokemon = pokemonEntity.getPokemon();
        if (pokemon == null || !pokemon.isPlayerOwned()) {
            return;
        }
        cir.setReturnValue(override);
    }
}
