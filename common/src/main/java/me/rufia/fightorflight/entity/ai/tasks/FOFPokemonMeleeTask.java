package me.rufia.fightorflight.entity.ai.tasks;

import com.cobblemon.mod.common.api.moves.Move;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import me.rufia.fightorflight.CobblemonFightOrFlight;
import me.rufia.fightorflight.PokemonInterface;
import me.rufia.fightorflight.entity.PokemonAttackEffect;
import me.rufia.fightorflight.utils.FOFUtils;
import me.rufia.fightorflight.utils.MoveAnimationPlayback;
import me.rufia.fightorflight.utils.MoveAnimationTiming;
import me.rufia.fightorflight.utils.MoveCastLock;
import me.rufia.fightorflight.utils.PokemonUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.behavior.OneShot;
import net.minecraft.world.entity.ai.behavior.declarative.BehaviorBuilder;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;

import java.util.Arrays;

public class FOFPokemonMeleeTask {
    public static OneShot<LivingEntity> create(int cooldownBetweenAttacks) {
        return BehaviorBuilder.create(context ->
                context.group(
                        context.registered(MemoryModuleType.LOOK_TARGET),
                        context.present(MemoryModuleType.ATTACK_TARGET),
                        context.absent(MemoryModuleType.ATTACK_COOLING_DOWN),
                        context.present(MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES)
                ).apply(context, (lookTargetAccessor, attackTargetAccessor, attackCooldownAccessor, visibleMobsAccessor) -> ((serverLevel, livingEntity, l) -> {
                    LivingEntity target = context.get(attackTargetAccessor);
                    if (livingEntity instanceof PokemonEntity pokemonEntity) {
                        pokemonEntity.setTarget(target);
                        int attackTime = PokemonAttackEffect.getAttackTime(pokemonEntity);
                        if (PokemonUtils.shouldMelee(pokemonEntity) && FOFPokemonAttackTask.sharedStartCondition(pokemonEntity)) {
                            tryQuickApproach(pokemonEntity, target);
                            if (canPerformAttack(pokemonEntity, target)) {
                                if (attackTime <= 0) {
                                    lookTargetAccessor.set(new EntityTracker(target, true));
                                    PokemonAttackEffect.resetAttackTime(pokemonEntity, 0);
                                    pokemonEntity.swing(InteractionHand.MAIN_HAND);
                                    pokemonDoHurtTarget(pokemonEntity, target);
                                    ((PokemonInterface) pokemonEntity).setAttackTime(cooldownBetweenAttacks);
                                    attackCooldownAccessor.setWithExpiry(true, cooldownBetweenAttacks);
                                    return true;
                                }
                            }
                        }
                    }
                    return false;
                }
                )));
    }

    protected static boolean canPerformAttack(PokemonEntity pokemonEntity, LivingEntity entity) {
        if (PokemonAttackEffect.hasPendingDelayedHit(pokemonEntity)) {
            // The previous swing's hit is still waiting for its animation to finish; starting another swing would
            // replay the animation and reset the cooldown indicator while the first hit has not landed yet.
            return false;
        }
        if (!pokemonEntity.getSensing().hasLineOfSight(entity)) {
            return false;
        }
        if (((PokemonInterface) pokemonEntity).isCharging()) {
            return false;
        }
        String moveName = PokemonUtils.getCurrentMoveName(pokemonEntity);
        if (PokemonUtils.isActiveChargeMoveName(moveName)
                && (!pokemonEntity.isWithinMeleeAttackRange(entity) || PokemonAttackEffect.isMinChargeForced(pokemonEntity, entity))) {
            return PokemonAttackEffect.canChargeToTarget(pokemonEntity, entity);
        }
        return pokemonEntity.isWithinMeleeAttackRange(entity);
    }

    protected static boolean pokemonDoHurtTarget(PokemonEntity pokemonEntity, LivingEntity hurtTarget) {
        if (!CobblemonFightOrFlight.commonConfig().do_pokemon_attack_in_battle) {
            if (FOFPokemonAttackTask.isTargetInBattle(pokemonEntity)) {
                return false;
            }
        }
        //CobblemonFightOrFlight.LOGGER.info("Trying to use melee attack");
        if (!PokemonUtils.pokemonTryForceEncounter(pokemonEntity, hurtTarget)) {
            Move move = PokemonUtils.getMove(pokemonEntity);
            if (PokemonAttackEffect.canUseMove(pokemonEntity) && move != null) {
                if (PokemonUtils.isSelfCenteredAoEMove(move.getName())
                        && !PokemonUtils.isActiveChargeMove(move)) {
                    // Same order as the regular melee path: the move's own animation when it has one (otherwise the
                    // generic contact action), then the damage, which waits for the animation if it can be timed.
                    // Special moves take this branch too (discharge, lavaplume, ...): the burst is centred on the
                    // caster, so it is cast from melee range and only the damage source differs from a contact hit.
                    MoveAnimationPlayback.Result burstAnimation = MoveAnimationPlayback.play(pokemonEntity, move, null);
                    if (!burstAnimation.played()) {
                        PokemonUtils.sendAnimationPacket(pokemonEntity, PokemonUtils.isPhysicalMove(move) ? "physical" : "special");
                    }
                    Runnable burst = () -> PokemonAttackEffect.dealAoEDamage(
                            pokemonEntity, pokemonEntity, true, PokemonUtils.isPhysicalMove(move));
                    float burstSeconds = burstAnimation.actorAnimationEnd();
                    if (!PokemonAttackEffect.scheduleDelayedSelfAction(pokemonEntity, move, burst, burstSeconds)) {
                        burst.run();
                    }
                    return true;
                }
            }
            boolean delaying = PokemonAttackEffect.shouldDelayHitUntilAnimationEnd(pokemonEntity, move);
            if (delaying && PokemonAttackEffect.hasPendingDelayedHit(pokemonEntity)) {
                // A hit for this Pokemon is already in flight; do not stack another one, and do not replay the
                // cast animation for it.
                return true;
            }
            MoveAnimationPlayback.Result played = MoveAnimationPlayback.play(pokemonEntity, move, hurtTarget);
            if (!played.played()) {
                PokemonUtils.sendAnimationPacket(pokemonEntity, "physical");
            } else if (CobblemonFightOrFlight.visualEffectConfig().freeze_movement_while_casting) {
                // Stand still while the animation plays: a moving Pokemon keeps switching poses, and pose
                // transitions are what used to mask the move animation.
                MoveCastLock.lock(pokemonEntity, played.actorAnimationEnd());
            }
            if (delaying) {
                // The playback already walked the timeline and knows when the animation it just sent ends; only fall
                // back to the estimate when that animation could not be measured.
                float seconds = played.actorAnimationEnd() > 0.05f
                        ? played.actorAnimationEnd()
                        : MoveAnimationTiming.resolve(move.getName()).hitDelaySeconds();
                PokemonAttackEffect.scheduleDelayedMeleeHit(pokemonEntity, hurtTarget, move, seconds);
                return true;
            }
            return PokemonAttackEffect.pokemonAttack(pokemonEntity, hurtTarget);
        }

        return false;
    }

    protected static void tryQuickApproach(PokemonEntity pokemonEntity, LivingEntity target) {
        if (target != null && PokemonAttackEffect.getAttackTime(pokemonEntity) == 0) {
            Move move = PokemonUtils.getMove(pokemonEntity);
            if (move != null) {
                String moveName = move.getName();
                if (Arrays.stream(CobblemonFightOrFlight.moveConfig().quick_attack_like_move).toList().contains(moveName)
                        && !PokemonUtils.isChargeMove(move)) {
                    float distance = pokemonEntity.distanceTo(target);
                    if (distance >= 1.5f && distance <= 10f) {
                        BlockPos targetBlockPos = target.blockPosition();
                        if (FOFUtils.multiSamplingCollisionCheckBlock(pokemonEntity, target, 5, 3)) {
                            PokemonUtils.makeParticle(4, pokemonEntity, ParticleTypes.WHITE_SMOKE);
                            pokemonEntity.teleportTo(targetBlockPos.getX(), targetBlockPos.getY(), targetBlockPos.getZ());
                            PokemonUtils.makeParticle(4, target, ParticleTypes.WHITE_SMOKE);
                        }
                    }
                }
            }
        }
    }
}
