package me.rufia.fightorflight.utils;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.tags.CobblemonItemTags;
import com.cobblemon.mod.common.pokemon.OriginalTrainerType;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.pokemon.evolution.variants.LevelUpEvolution;
import me.rufia.fightorflight.CobblemonFightOrFlight;
import me.rufia.fightorflight.item.ItemFightOrFlight;

import java.util.Objects;

/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
//This class is a rewritten version of the ExperienceCalculator interface from Cobblemon
public class FOFExpCalculator {
    public static int calculate(Pokemon battlePokemon, Pokemon opponentPokemon) {
        return calculate(battlePokemon, opponentPokemon, 1);
    }

    public static int calculate(Pokemon battlePokemon, Pokemon opponentPokemon, int participantCount) {
        float FOFExpMultiplier = CobblemonFightOrFlight.commonConfig().experience_multiplier;
        int baseExp = opponentPokemon.getForm().getBaseExperienceYield();
        int opponentLevel = opponentPokemon.getLevel();
        float term1 = (float) (baseExp * opponentLevel) / (participantCount * 5.0f);
        float victorLevel = battlePokemon.getLevel();
        float term2 = (float) Math.pow(((2.0f * opponentLevel) + 10) / (opponentLevel + victorLevel + 10), 2.5);
        float term3 = term1 * term2 + 1;
        int result = Math.round(applyYieldBonuses(battlePokemon, term3) * FOFExpMultiplier) + 1;
        result = Math.max(result, CobblemonFightOrFlight.commonConfig().min_xp_from_pokemon);
        return CobblemonFightOrFlight.commonConfig().max_xp_from_pokemon < 0 ? result : Math.min(result, CobblemonFightOrFlight.commonConfig().max_xp_from_pokemon);
    }

    /**
     * Bonuses shared by every out-of-battle yield (battle-style formula and mob kills): non-OT bonus,
     * lucky egg, level-up evolution ready, high friendship and the Cobblemon global experience multiplier.
     */
    public static float applyYieldBonuses(Pokemon pokemon, float value) {
        float nonOtBonus = getNonOtBonus(pokemon);
        boolean hasLuckyEgg = pokemon.heldItemNoCopy$common().is(CobblemonItemTags.LUCKY_EGG) || pokemon.heldItemNoCopy$common().is(ItemFightOrFlight.ORANLUCKYEGG.get());
        float luckyEggMultiplier = hasLuckyEgg ? (float) Cobblemon.config.getLuckyEggMultiplier() : 1.0f;
        float evolutionMultiplier = pokemon.getEvolutionProxy().server().stream().anyMatch(evolution -> {
            var requirements = evolution.getRequirements();
            return requirements.stream().anyMatch(evolutionRequirement -> evolutionRequirement instanceof LevelUpEvolution) && requirements.stream().allMatch(evolutionRequirement -> evolutionRequirement.check(pokemon));
        }) ? 1.2f : 1.0f;
        float affectionMultiplier = pokemon.getFriendship() >= 220 ? 1.2f : 1.0f;
        float gimmickBoost = Cobblemon.config.getExperienceMultiplier();
        return value * nonOtBonus * luckyEggMultiplier * evolutionMultiplier * affectionMultiplier * gimmickBoost;
    }

    public static float getNonOtBonus(Pokemon pokemon) {
        boolean isPlayerOwned = pokemon.getOriginalTrainerType() == OriginalTrainerType.PLAYER;
        var otUUID = pokemon.getOriginalTrainer();
        String ownerUUID = pokemon.getOwnerUUID() != null ? pokemon.getOwnerUUID().toString() : null;

        return isPlayerOwned && Objects.equals(otUUID, ownerUUID) ? 1f : 1.5f;//If the original trainer type is player, the UUID won't be null, right?
    }
}
