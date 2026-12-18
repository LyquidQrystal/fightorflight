package me.rufia.fightorflight.utils;

import com.cobblemon.mod.common.api.pokemon.experience.SidemodExperienceSource;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokemon.Pokemon;
import me.rufia.fightorflight.CobblemonFightOrFlight;
import me.rufia.fightorflight.config.FightOrFlightCommonConfigModel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Awards experience to player-owned Pokemon that defeat non-Pokemon mobs.
 * <p>
 * The base value comes either from {@code mob_kill_exp_list} ({@code "entity_id=experience"}) or, when the
 * list is disabled or does not mention the mob, from {@code max_health * mob_kill_exp_health_multiplier}.
 * The shared yield bonuses are then applied per recipient, matching the out-of-battle Pokemon yield.
 */
public final class FOFMobKillExp {
    private static String[] cachedListSource;
    private static Map<String, Integer> cachedList = Map.of();

    private FOFMobKillExp() {
    }

    /**
     * The Pokemon that dealt the killing blow, or null when the damage source has no Pokemon attacker.
     * All FOF damage sources put the PokemonEntity in the causing (or direct) entity slot; projectiles
     * carry it as their owner.
     */
    @Nullable
    public static PokemonEntity resolveKiller(DamageSource source) {
        Entity entity = source.getEntity();
        if (entity instanceof PokemonEntity pokemonEntity) {
            return pokemonEntity;
        }
        Entity direct = source.getDirectEntity();
        if (direct instanceof PokemonEntity pokemonEntity) {
            return pokemonEntity;
        }
        if (direct instanceof Projectile projectile && projectile.getOwner() instanceof PokemonEntity pokemonEntity) {
            return pokemonEntity;
        }
        return null;
    }

    /**
     * Called when a LivingEntity dies, before vanilla drops its loot. {@code damagers} holds the player-owned
     * Pokemon that damaged the victim while it was alive.
     */
    public static void onLivingDeath(LivingEntity victim, DamageSource source, Set<Pokemon> damagers) {
        if (victim.level().isClientSide() || victim instanceof PokemonEntity || victim instanceof Player || victim instanceof ArmorStand) {
            return;
        }
        FightOrFlightCommonConfigModel config = CobblemonFightOrFlight.commonConfig();
        if (!config.mob_kill_exp_enabled) {
            return;
        }
        PokemonEntity killerEntity = resolveKiller(source);
        if (killerEntity == null) {
            return;
        }
        Pokemon killer = killerEntity.getPokemon();
        if (killer == null || !killer.isPlayerOwned() || killer.isFainted()) {
            return;
        }

        String victimId = BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()).toString();
        Integer listed = config.mob_kill_exp_list_enabled ? parseList(config.mob_kill_exp_list).get(victimId) : null;
        int base = listed != null
                ? Math.max(0, listed)
                : Math.max(0, Math.round(victim.getMaxHealth() * config.mob_kill_exp_health_multiplier));
        if (base <= 0) {
            return;
        }

        Map<UUID, Pokemon> recipients = new LinkedHashMap<>();
        if (config.pokemon_share_yield) {
            for (Pokemon pokemon : damagers) {
                if (isEligible(pokemon)) {
                    recipients.putIfAbsent(pokemon.getUuid(), pokemon);
                }
            }
        }
        recipients.putIfAbsent(killer.getUuid(), killer);

        int share = recipients.size() > 1 ? Math.max(1, base / recipients.size()) : base;
        List<String> awarded = new ArrayList<>();
        for (Pokemon pokemon : recipients.values()) {
            int experience = Math.round(FOFExpCalculator.applyYieldBonuses(pokemon, share));
            if (experience <= 0) {
                continue;
            }
            pokemon.addExperience(new SidemodExperienceSource(CobblemonFightOrFlight.MODID), experience);
            awarded.add(pokemon.getDisplayName(false).getString() + ":" + experience);
        }
        CobblemonFightOrFlight.LOGGER.info("[FOF] Mob kill exp: victim={} killer={} base={} mode={} share={} awarded={}",
                victimId, killer.getDisplayName(false).getString(), base, listed != null ? "list" : "health", share, awarded);
    }

    private static boolean isEligible(@Nullable Pokemon pokemon) {
        return pokemon != null && pokemon.isPlayerOwned() && !pokemon.isFainted();
    }

    /**
     * Parses {@code "entity_id=experience"} entries. Malformed and duplicate entries are logged and skipped
     * (the first entry for an id wins). The result is cached against the current config array contents.
     */
    public static Map<String, Integer> parseList(@Nullable String[] entries) {
        if (entries == cachedListSource && (entries == null || Arrays.equals(entries, cachedListSource))) {
            return cachedList;
        }
        if (entries == null) {
            cachedListSource = null;
            cachedList = Map.of();
            return cachedList;
        }
        Map<String, Integer> parsed = new LinkedHashMap<>();
        for (String raw : entries) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            int separator = raw.indexOf('=');
            String idText = separator > 0 ? raw.substring(0, separator).trim().toLowerCase(Locale.ROOT) : "";
            ResourceLocation id = idText.isEmpty() ? null : ResourceLocation.tryParse(idText);
            Integer amount = separator > 0 ? parseAmount(raw.substring(separator + 1).trim()) : null;
            if (id == null || amount == null) {
                CobblemonFightOrFlight.LOGGER.warn("[FOF] Ignoring invalid mob kill exp entry '{}': expected \"entity_id=experience\"", raw);
                continue;
            }
            String key = id.toString();
            if (parsed.containsKey(key)) {
                CobblemonFightOrFlight.LOGGER.warn("[FOF] Ignoring duplicate mob kill exp entry '{}': first entry for {} wins", raw, key);
                continue;
            }
            parsed.put(key, amount);
        }
        cachedListSource = entries.clone();
        cachedList = Collections.unmodifiableMap(parsed);
        return cachedList;
    }

    @Nullable
    private static Integer parseAmount(String text) {
        try {
            int value = Integer.parseInt(text);
            return value >= 0 ? value : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
