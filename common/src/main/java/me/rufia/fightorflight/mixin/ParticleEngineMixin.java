package me.rufia.fightorflight.mixin;

import com.cobblemon.mod.common.client.particle.ParticleStorm;
import me.rufia.fightorflight.CobblemonFightOrFlight;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Stops a malformed Cobblemon particle effect from crashing the client.
 * <p>
 * A Cobblemon effect is data: the molang expressions inside its {@code .particle.json} are evaluated while the
 * emitter is ticked, and a failed evaluation is thrown as an unchecked exception. Vanilla's
 * {@code ParticleEngine#tickParticle} wraps {@code Particle#tick()} in a crash report ("Ticking Particle"), so
 * the whole client dies. One shipped effect does exactly that today: {@code cobblemon:heal_sparkles} calls
 * {@code math.random()} with no arguments, which the bundled molang runtime rejects with
 * {@code IndexOutOfBoundsException: Index 0 out of bounds for length 0} inside {@code MoParams.get}.
 * <p>
 * Only Cobblemon storms are downgraded (one warning per broken effect, emitter removed); every other particle
 * keeps vanilla's crash report behaviour, so real bugs are still reported instead of being hidden.
 */
@Mixin(ParticleEngine.class)
public class ParticleEngineMixin {
    @Unique
    private static final Set<String> FOF_FAILED_STORMS = ConcurrentHashMap.newKeySet();

    @Redirect(method = "tickParticle", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/Particle;tick()V"))
    private void fof$guardCobblemonParticleStorm(Particle particle) {
        try {
            particle.tick();
        } catch (Throwable throwable) {
            if (!(particle instanceof ParticleStorm storm)) {
                // Not ours: let the vanilla crash report do its job.
                if (throwable instanceof Error error) {
                    throw error;
                }
                if (throwable instanceof RuntimeException runtimeException) {
                    throw runtimeException;
                }
                throw new RuntimeException(throwable);
            }
            String effectId = storm.getEffect() == null ? "<unknown>" : storm.getEffect().getId().toString();
            if (FOF_FAILED_STORMS.add(effectId)) {
                CobblemonFightOrFlight.LOGGER.warn("[FOF] particle effect {} failed to evaluate and was dropped: {}", effectId, throwable.toString());
            }
            particle.remove();
        }
    }
}