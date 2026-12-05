package me.rufia.fightorflight.utils;

import com.cobblemon.mod.common.net.messages.client.effect.SpawnSnowstormParticlePacket;
import me.rufia.fightorflight.CobblemonFightOrFlight;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Broadcasts Cobblemon's Snowstorm (bedrock JSON) particle effects from the server.
 * <p>
 * Cobblemon keeps its particle effects outside the vanilla particle registry: the server only sends an
 * effect id plus a position ({@link SpawnSnowstormParticlePacket}) and every client resolves and drives
 * the emitter locally. The emitter is anchored to the position it was sent with, so it does not follow a
 * moving entity - spawn a new one when the effect has to move.
 * <p>
 * Everything here is server side only: a client level is rejected so a call site can stay side-agnostic
 * without spawning the effect twice in single player.
 */
public final class BedrockParticleUtils {
    /**
     * Default broadcast radius in blocks. Mirrors the range vanilla uses for particle packets.
     */
    public static final double DEFAULT_RADIUS = 64.0D;

    private static final Set<String> WARNED_IDS = ConcurrentHashMap.newKeySet();

    private BedrockParticleUtils() {
    }

    /**
     * Resolves an effect id. A missing namespace defaults to {@code cobblemon}, and the {@code minecraft}
     * namespace (what brigadier's resource-location argument produces for a bare name) is rewritten the same
     * way, because no bedrock particle lives in {@code minecraft}.
     *
     * @return the resolved id, or {@code null} when the input cannot be parsed
     */
    public static @Nullable ResourceLocation resolveEffectId(@Nullable String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim().toLowerCase(Locale.ROOT);
        if (value.isEmpty()) {
            return null;
        }
        if (!value.contains(":")) {
            value = CobblemonFightOrFlight.COBBLEMON_MOD_ID + ":" + value;
        } else if (value.startsWith("minecraft:")) {
            value = CobblemonFightOrFlight.COBBLEMON_MOD_ID + ":" + value.substring("minecraft:".length());
        }
        return ResourceLocation.tryParse(value);
    }

    /**
     * Spawns one emitter at a world position for every player within {@code radius} blocks.
     *
     * @return {@code true} when the packet was handed to the network layer
     */
    public static boolean spawn(Level level, String effectId, Vec3 position, double radius) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return false;
        }
        ResourceLocation id = resolveEffectId(effectId);
        if (id == null) {
            warnOnce("invalid bedrock particle id: " + effectId);
            return false;
        }
        try {
            List<ServerPlayer> receivers = serverLevel.getPlayers(player -> player.distanceToSqr(position) <= radius * radius);
            if (receivers.isEmpty()) {
                return true;
            }
            new SpawnSnowstormParticlePacket(id, position).sendToPlayers(receivers);
            return true;
        } catch (RuntimeException e) {
            // The packet classes belong to Cobblemon's internals, not a published API: never let a cosmetic
            // effect take down the attack that triggered it.
            warnOnce("failed to send bedrock particle " + id + ": " + e);
            return false;
        }
    }

    public static boolean spawn(Level level, String effectId, Vec3 position) {
        return spawn(level, effectId, position, DEFAULT_RADIUS);
    }

    /**
     * Spawns one emitter at the anchor entity's body centre. The emitter stays where it was spawned.
     */
    public static boolean spawnAtEntity(Level level, String effectId, Entity anchor) {
        return spawn(level, effectId, bodyCentre(anchor), DEFAULT_RADIUS);
    }

    public static boolean spawnAtEntity(Level level, String effectId, Entity anchor, double radius) {
        return spawn(level, effectId, bodyCentre(anchor), radius);
    }

    public static Vec3 bodyCentre(Entity entity) {
        return new Vec3(entity.getX(), entity.getY() + entity.getBbHeight() * 0.5D, entity.getZ());
    }

    private static void warnOnce(String message) {
        if (WARNED_IDS.add(message)) {
            CobblemonFightOrFlight.LOGGER.warn("[FOF] {}", message);
        }
    }
}