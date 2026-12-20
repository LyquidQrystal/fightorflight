package me.rufia.fightorflight.mixin;

import com.cobblemon.mod.common.api.drop.DropEntry;
import me.rufia.fightorflight.utils.FOFAbilityKillBonus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Cobblemon rolls wild Pokemon drops with its own DropTable, not the vanilla loot table, so the vanilla
 * Luck and Looting rules never reach them. While a boosted kill is being rolled (see
 * PokemonServerDelegateMixin), scale the percentage each drop entry is checked against.
 */
@Mixin(targets = "com.cobblemon.mod.common.api.drop.DropTable", remap = false)
public abstract class DropTableMixin {
    @Redirect(
            method = "getDrops",
            at = @At(value = "INVOKE", target = "Lcom/cobblemon/mod/common/api/drop/DropEntry;getPercentage()F"),
            remap = false
    )
    private float fof$boostDropPercentage(DropEntry entry) {
        float percentage = entry.getPercentage();
        if (!FOFAbilityKillBonus.isDropBoostActive()) {
            return percentage;
        }
        return FOFAbilityKillBonus.boostDropPercentage(percentage);
    }
}
