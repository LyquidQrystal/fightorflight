package me.rufia.fightorflight.mixin;

import com.cobblemon.mod.common.client.render.models.blockbench.PosableState;
import com.cobblemon.mod.common.client.render.models.blockbench.animation.ActiveAnimation;
import com.cobblemon.mod.common.client.render.models.blockbench.bedrock.animation.BedrockActiveAnimation;
import me.rufia.fightorflight.client.posables.CastAnimationLock;
import kotlin.jvm.functions.Function1;
import kotlin.Unit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Holds the pose while a move animation plays, so the per-tick pose recomputation cannot mask it with a
 * {@code PoseTransitionAnimation}. See {@link CastAnimationLock} for why this is needed on the client.
 * <p>
 * The transition animation itself is created by {@code PosableModel.moveToPose}, which is guarded by
 * {@link PosableModelCastMixin}.
 */
@Mixin(value = PosableState.class, remap = false)
public class PosableStateCastMixin {
    @Inject(method = "setPose", at = @At("HEAD"), cancellable = true)
    private void fof$holdPoseDuringCast(String pose, CallbackInfo ci) {
        PosableState state = (PosableState) (Object) this;
        if (CastAnimationLock.isLocked(state)) {
            ci.cancel();
        }
    }

    @Inject(method = "addActiveAnimation", at = @At("HEAD"))
    private void fof$markCastAnimation(ActiveAnimation animation, Function1<PosableState, Unit> afterAction, CallbackInfo ci) {
        if (animation instanceof BedrockActiveAnimation bedrock) {
            String name = bedrock.getAnimation().getName();
            // Move animations are keyed animation.<move>.actor; species animations are animation.<species>.<name>.
            if (name.endsWith(".actor")) {
                CastAnimationLock.mark((PosableState) (Object) this, animation.getDuration());
            }
        }
    }
}