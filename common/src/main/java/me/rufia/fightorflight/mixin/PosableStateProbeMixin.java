package me.rufia.fightorflight.mixin;

import com.cobblemon.mod.common.client.render.models.blockbench.PosableModel;
import com.cobblemon.mod.common.client.render.models.blockbench.PosableState;
import com.cobblemon.mod.common.client.render.models.blockbench.animation.ActiveAnimation;
import com.cobblemon.mod.common.client.render.models.blockbench.animation.PrimaryAnimation;
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockActiveAnimation;
import me.rufia.fightorflight.CobblemonFightOrFlight;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Set;

/**
 * TEMPORARY diagnostic for "the move animation sometimes plays": traces both ways an animation can reach the
 * client model and logs what actually got applied.
 * <p>
 * {@code PlayPosableAnimationPacket} lands in {@code addFirstAnimation} (label names, resolved per pose), while
 * {@code q.play_animation(...)} from a {@code RunPosableMoLangPacket} ends in {@code addPrimaryAnimation}. The
 * label path resolves nothing for most species, so the stateful path is the interesting one: if
 * {@code addPrimaryAnimation} logs the move animation and nothing is visible, the problem is the animation being
 * replaced/ended afterwards, not the lookup.
 * <p>
 * Remove once the intermittent animation is understood.
 */
@Mixin(value = PosableState.class, remap = false)
public class PosableStateProbeMixin {
    @Inject(method = "addFirstAnimation", at = @At("HEAD"))
    private void fof$probeAddFirstAnimation(Set<String> animations, CallbackInfo ci) {
        PosableState state = (PosableState) (Object) this;
        PosableModel model = state.getCurrentModel();
        StringBuilder result = new StringBuilder();
        if (model == null) {
            result.append("no model");
        } else {
            for (String name : animations) {
                String resolved;
                try {
                    ActiveAnimation animation = model.getAnimation(state, name, state.getRuntime());
                    resolved = animation == null ? "null" : animation.getClass().getSimpleName();
                } catch (RuntimeException e) {
                    resolved = "throw:" + e;
                }
                result.append(name).append('=').append(resolved).append(' ');
            }
        }
        CobblemonFightOrFlight.LOGGER.info("[FOF] probe addFirstAnimation entity={} pose={} poses={} -> {}",
                state.getEntity(), state.getCurrentPose(), model == null ? -1 : model.getPoses().size(), result);
    }

    @Inject(method = "addPrimaryAnimation", at = @At("HEAD"))
    private void fof$probeAddPrimaryAnimation(PrimaryAnimation primary, CallbackInfo ci) {
        String description = describe(primary);
        if (description.startsWith("PoseTransitionAnimation")) {
            PosableState state = (PosableState) (Object) this;
            if (me.rufia.fightorflight.client.posables.CastAnimationLock.isLocked(state)) {
                CobblemonFightOrFlight.LOGGER.info("[FOF] probe POSE MASKS CAST entity={} pose={}",
                        state.getEntity(), state.getCurrentPose());
            }
            return;
        }
        PosableState state = (PosableState) (Object) this;
        CobblemonFightOrFlight.LOGGER.info("[FOF] probe addPrimaryAnimation entity={} pose={} anim={} duration={} transition={}",
                state.getEntity(), state.getCurrentPose(), description, primary.getDuration(), primary.isTransition());
    }

    @Inject(method = "addActiveAnimation", at = @At("HEAD"))
    private void fof$probeAddActiveAnimation(ActiveAnimation animation, kotlin.jvm.functions.Function1<PosableState, kotlin.Unit> afterAction, CallbackInfo ci) {
        PosableState state = (PosableState) (Object) this;
        CobblemonFightOrFlight.LOGGER.info("[FOF] probe addActiveAnimation entity={} pose={} anim={} duration={}",
                state.getEntity(), state.getCurrentPose(), describe(animation), animation.getDuration());
    }

    private static String describe(ActiveAnimation animation) {
        if (animation instanceof PrimaryAnimation primary) {
            return describe(primary.getAnimation());
        }
        if (animation instanceof BedrockActiveAnimation bedrock) {
            return bedrock.getAnimation().getName()
                    + "(len=" + bedrock.getAnimation().getAnimationLength() + ")";
        }
        return animation.getClass().getSimpleName();
    }
}