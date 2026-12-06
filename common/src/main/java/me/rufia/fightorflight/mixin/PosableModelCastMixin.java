package me.rufia.fightorflight.mixin;

import com.cobblemon.mod.common.client.render.models.blockbench.PosableModel;
import com.cobblemon.mod.common.client.render.models.blockbench.PosableState;
import com.cobblemon.mod.common.client.render.models.blockbench.pose.Pose;
import me.rufia.fightorflight.client.posables.CastAnimationLock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Blocks the pose transition that would otherwise mask a playing move animation.
 * <p>
 * {@code PosableModel.moveToPose} is what builds the half-second {@code PoseTransitionAnimation}; the renderer calls
 * it every tick the pose should change, which out of battle is constantly (walking/standing/fly...). While
 * {@link CastAnimationLock} is set for the state, this returns the current pose unchanged instead.
 */
@Mixin(value = PosableModel.class, remap = false)
public class PosableModelCastMixin {
    @Inject(method = "moveToPose", at = @At("HEAD"), cancellable = true)
    private void fof$holdPoseDuringCast(PosableState state, Pose pose, CallbackInfoReturnable<String> cir) {
        if (CastAnimationLock.isLocked(state)) {
            cir.setReturnValue(state.getCurrentPose());
        }
    }
}