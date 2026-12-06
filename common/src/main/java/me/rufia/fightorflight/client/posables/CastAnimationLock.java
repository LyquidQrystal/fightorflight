package me.rufia.fightorflight.client.posables;

import com.cobblemon.mod.common.client.render.models.blockbench.PosableState;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-side guard that keeps a model's pose from being recomputed while a move animation is playing.
 * <p>
 * Cobblemon recomputes the pose from the entity's state every tick, and each {@code setPose} pushes a half-second
 * {@code PoseTransitionAnimation} into the primary slot, which masks the move animation (added as an active
 * animation). That is why a move animation only shows in the gaps between poses out of battle, while in battle the
 * pose is stable. Freezing the entity server side does not help: the client still recomputes the pose every tick.
 * <p>
 * The lock is time based (the animation's own duration), so it releases itself even if the animation is removed.
 */
public final class CastAnimationLock {
    private static final Map<PosableState, Long> LOCKED_UNTIL = new ConcurrentHashMap<>();

    private CastAnimationLock() {
    }

    public static void mark(PosableState state, float seconds) {
        if (seconds <= 0.0f) {
            return;
        }
        LOCKED_UNTIL.put(state, System.currentTimeMillis() + (long) (seconds * 1000.0F));
    }

    public static boolean isLocked(PosableState state) {
        Long until = LOCKED_UNTIL.get(state);
        if (until == null) {
            return false;
        }
        if (System.currentTimeMillis() >= until) {
            LOCKED_UNTIL.remove(state);
            return false;
        }
        return true;
    }
}