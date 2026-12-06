package me.rufia.fightorflight.utils;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokemon.Pokemon;
import me.rufia.fightorflight.CobblemonFightOrFlight;
import me.rufia.fightorflight.config.FightOrFlightVisualEffectConfigModel;

/**
 * Decides which Pokemon the move animation / delayed hit feature is allowed to run on.
 * <p>
 * The config exposes two independent axes and four switches: wild vs player-owned, and normal vs alpha (boss /
 * 头目). Alpha is resolved first, so the alpha switches never inherit from the normal ones — turning the feature
 * off for wild Pokemon says nothing about wild alphas, which is what the config comments promise.
 */
public final class MoveAnimationScope {
    private MoveAnimationScope() {
    }

    /**
     * @return true when the feature may play animations and delay hits for this caster
     */
    public static boolean appliesTo(PokemonEntity pokemonEntity) {
        if (pokemonEntity == null) {
            return false;
        }
        Pokemon pokemon = pokemonEntity.getPokemon();
        // A PokemonEntity always carries one, but a failed load should not take the attack path down with it.
        if (pokemon == null) {
            return false;
        }
        boolean playerOwned = pokemon.isPlayerOwned();
        FightOrFlightVisualEffectConfigModel config = CobblemonFightOrFlight.visualEffectConfig();
        if (pokemon.isAlpha()) {
            return playerOwned
                    ? config.move_animation_for_player_alpha_pokemon
                    : config.move_animation_for_wild_alpha_pokemon;
        }
        return playerOwned
                ? config.move_animation_for_player_pokemon
                : config.move_animation_for_wild_pokemon;
    }
}