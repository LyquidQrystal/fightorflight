package me.rufia.fightorflight.utils;

import com.cobblemon.mod.common.pokemon.Pokemon;
import me.rufia.fightorflight.CobblemonFightOrFlight;

import java.util.Collection;

/**
 * Out-of-battle bonuses of the Compound Eyes and Super Luck abilities: the drop chance of a defeated
 * wild Pokemon is raised when the player-owned Pokemon that damaged it has one of the abilities, and
 * defeating a non-Pokemon mob counts as a Looting attacker.
 * <p>
 * The values used by the vanilla loot path (the Looting override and the wild Pokemon drop boost) are
 * kept in thread locals because the hooks that consume them (EnchantmentHelper and Cobblemon's
 * DropTable) do not receive the damaged entity.
 */
public final class FOFAbilityKillBonus {
    private static final String[] LUCK_ABILITIES = {"compoundeyes", "superluck"};
    private static final float EPSILON = 1e-4f;

    private static final ThreadLocal<Integer> LOOTING_OVERRIDE = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> DROP_BOOST_ACTIVE = new ThreadLocal<>();

    private FOFAbilityKillBonus() {
    }

    public static boolean isLuckAbility(Pokemon pokemon) {
        if (pokemon == null) {
            return false;
        }
        String ability = pokemon.getAbility().getName();
        for (String name : LUCK_ABILITIES) {
            if (name.equals(ability)) {
                return true;
            }
        }
        return false;
    }

    /**
     * True when at least one of the player-owned Pokemon that damaged the victim is not fainted and has
     * Compound Eyes or Super Luck. Any damager counts, not only the one that landed the killing blow.
     */
    public static boolean hasQualifyingDamager(Collection<Pokemon> damagers) {
        if (damagers == null || damagers.isEmpty()) {
            return false;
        }
        for (Pokemon pokemon : damagers) {
            if (pokemon != null && pokemon.isPlayerOwned() && !pokemon.isFainted() && isLuckAbility(pokemon)) {
                return true;
            }
        }
        return false;
    }

    public static boolean dropBonusEnabled() {
        return CobblemonFightOrFlight.commonConfig().ability_kill_drop_bonus_enabled;
    }

    public static boolean playerCreditEnabled() {
        return CobblemonFightOrFlight.commonConfig().pokemon_kill_player_credit_enabled;
    }

    public static int lootingLevel() {
        return Math.max(0, CobblemonFightOrFlight.commonConfig().ability_kill_looting_level);
    }

    /**
     * Compound Eyes (shared by Super Luck since Generation VIII) raises the wild held item chances
     * 50/5/1% to 60/20/5%. Any other percentage is multiplied by the configured fallback multiplier.
     * The result is never lower than the input and capped at 100, which Cobblemon treats as guaranteed.
     */
    public static float boostDropPercentage(float percentage) {
        if (!dropBonusEnabled()) {
            return percentage;
        }
        float boosted;
        if (Math.abs(percentage - 50f) < EPSILON) {
            boosted = 60f;
        } else if (Math.abs(percentage - 5f) < EPSILON) {
            boosted = 20f;
        } else if (Math.abs(percentage - 1f) < EPSILON) {
            boosted = 5f;
        } else {
            boosted = percentage * CobblemonFightOrFlight.commonConfig().ability_kill_drop_fallback_multiplier;
        }
        return Math.min(100f, Math.max(percentage, boosted));
    }

    public static void setDropBoostActive(boolean active) {
        if (active) {
            DROP_BOOST_ACTIVE.set(Boolean.TRUE);
        } else {
            DROP_BOOST_ACTIVE.remove();
        }
    }

    public static boolean isDropBoostActive() {
        return Boolean.TRUE.equals(DROP_BOOST_ACTIVE.get());
    }

    public static void clearDropBoostActive() {
        DROP_BOOST_ACTIVE.remove();
    }

    public static void setLootingOverride(int level) {
        if (level > 0) {
            LOOTING_OVERRIDE.set(level);
        } else {
            LOOTING_OVERRIDE.remove();
        }
    }

    public static int lootingOverride() {
        Integer level = LOOTING_OVERRIDE.get();
        return level == null ? 0 : level;
    }

    public static void clearLootingOverride() {
        LOOTING_OVERRIDE.remove();
    }
}
