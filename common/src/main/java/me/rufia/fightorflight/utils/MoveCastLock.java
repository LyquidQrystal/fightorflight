package me.rufia.fightorflight.utils;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/**
 * Freezes a Pokemon in place while its move animation plays.
 * <p>
 * The client picks the model pose from the entity's movement, and every pose change pushes a half-second
 * {@code PoseTransitionAnimation} into the primary animation slot, which masks the move's own animation (played as
 * an active animation). Out of battle a Pokemon keeps walking/stopping while it casts, so the animation only shows
 * in the gaps — in battle Cobblemon avoids this by keeping the Pokemon in a stable pose. Freezing the caster is the
 * world-side equivalent: the pose settles once, then the animation runs unobstructed.
 * <p>
 * The lock only pins horizontal movement; gravity, knockback on the vertical axis and everything else stay
 * untouched, and it expires on its own.
 */
public final class MoveCastLock {
    private static final Map<Integer, Integer> LOCKED_UNTIL_TICK = new HashMap<>();

    private MoveCastLock() {
    }

    public static void lock(PokemonEntity pokemon, float seconds) {
        MinecraftServer server = pokemon.getServer();
        if (server == null) {
            return;
        }
        int ticks = Math.max(1, (int) Math.ceil(seconds * 20.0f));
        LOCKED_UNTIL_TICK.put(pokemon.getId(), server.getTickCount() + ticks);
    }

    /**
     * Locks for as long as the move's animation is expected to play, capped so a broken timeline cannot pin a
     * Pokemon forever.
     */
    public static void lockForMove(PokemonEntity pokemon, String moveName) {
        float seconds = MoveAnimationTiming.resolve(moveName).hitDelaySeconds();
        if (seconds <= 0.05f) {
            return;
        }
        lock(pokemon, Math.min(seconds, 6.0f));
    }

    public static boolean isLocked(PokemonEntity pokemon) {
        Integer until = LOCKED_UNTIL_TICK.get(pokemon.getId());
        if (until == null) {
            return false;
        }
        MinecraftServer server = pokemon.getServer();
        if (server == null || server.getTickCount() > until) {
            LOCKED_UNTIL_TICK.remove(pokemon.getId());
            return false;
        }
        return true;
    }

    /**
     * Called every server tick for the Pokemon: stops navigation and pins the horizontal velocity while locked.
     */
    public static void tick(PokemonEntity pokemon) {
        if (!isLocked(pokemon)) {
            return;
        }
        pokemon.getNavigation().stop();
        pokemon.getMoveControl().setWantedPosition(pokemon.getX(), pokemon.getY(), pokemon.getZ(), 0.0D);
        Vec3 movement = pokemon.getDeltaMovement();
        pokemon.setDeltaMovement(0.0D, movement.y, 0.0D);
        pokemon.setSprinting(false);
    }
}