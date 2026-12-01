package me.rufia.fightorflight.entity.projectile;

import com.cobblemon.mod.common.api.moves.Move;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import me.rufia.fightorflight.CobblemonFightOrFlight;
import me.rufia.fightorflight.data.abilitytrigger.AbilityTriggerManager;
import me.rufia.fightorflight.entity.EntityFightOrFlight;
import me.rufia.fightorflight.entity.PokemonAttackEffect;
import me.rufia.fightorflight.utils.PokemonUtils;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class PokemonArrow extends AbstractPokemonProjectile {
    protected int knockback;

    public PokemonArrow(EntityType<? extends AbstractPokemonProjectile> entityType, Level level) {
        super(entityType, level);
        this.noPhysics = true;
    }

    public PokemonArrow(Level level, LivingEntity shooter, Entity finalTarget) {
        super(EntityFightOrFlight.ARROW_PROJECTILE.get(), level);
        initPosition(shooter);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compound) {
        super.addAdditionalSaveData(compound);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compound) {
        super.readAdditionalSaveData(compound);
    }

    public void shoot(double x, double y, double z, float velocity, float inaccuracy) {
        super.shoot(x, y, z, velocity, inaccuracy);
    }

    /**
     * The arrow is the only FOF projectile that actually falls: {@link #tick()} applies the gravity unless the
     * arrow is a no physics one. Reporting the same condition here keeps the aim solver in sync with the flight.
     */
    @Override
    protected double getEffectiveGravity() {
        return this.noPhysics ? 0.0 : this.getGravity();
    }

    public void lerpMotion(double x, double y, double z) {
        super.lerpMotion(x, y, z);
    }

    public void move(MoverType type, Vec3 pos) {
        super.move(type, pos);
    }

    public void tick() {
        //super.tick();//Don't use it or the gravity will be applied twice.
        Vec3 vec3 = this.getDeltaMovement();
        double mul = (180F / (float) Math.PI);
        if (this.xRotO == 0.0F && this.yRotO == 0.0F) {
            double d = vec3.horizontalDistance();
            this.setYRot((float) (Mth.atan2(vec3.x, vec3.z) * mul));
            this.setXRot((float) (Mth.atan2(vec3.y, d) * mul));
            this.yRotO = this.getYRot();
            this.xRotO = this.getXRot();
        }
        double e = vec3.x;
        double f = vec3.y;
        double g = vec3.z;

        double h = this.getX() + e;
        double j = this.getY() + f;
        double k = this.getZ() + g;
        double l = vec3.horizontalDistance();
        if (this.noPhysics) {
            this.setYRot((float) (Mth.atan2(-e, -g) * mul));
        } else {
            this.setYRot((float) (Mth.atan2(e, g) * mul));
        }

        this.setXRot((float) (Mth.atan2(f, l) * mul));
        this.setXRot(lerpRotation(this.xRotO, this.getXRot()));
        this.setYRot(lerpRotation(this.yRotO, this.getYRot()));
        float m = 0.99F;
        if (this.isInWater()) {
            for (int o = 0; o < 4; ++o) {
                this.level().addParticle(ParticleTypes.BUBBLE, h - e * 0.25, j - f * 0.25, k - g * 0.25, e, f, g);
            }

            m = this.getWaterInertia();
        }
        HitResult hitResult = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hitResult.getType() != HitResult.Type.MISS) {
            this.onHit(hitResult);
        }
        this.setDeltaMovement(vec3.scale(m));
        if (!this.isNoGravity() && !this.noPhysics) {
            applyGravity();
        }

        this.setPos(h, j, k);
        this.checkInsideBlocks();
        if (shoudlCreateParticle()) {
            makeParticle(2);
        }
    }

    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        Entity target = result.getEntity();
        if (getOwner() instanceof PokemonEntity pokemonEntity) {
            if (!PokemonUtils.pokemonTryForceEncounter(pokemonEntity, target) && target instanceof LivingEntity livingEntity) {
                if (!PokemonAttackEffect.shouldHurtAllyMob(pokemonEntity, livingEntity)) {
                    this.discard();
                } else {
                    if (!hurtTarget(pokemonEntity, livingEntity)) {
                        this.setDeltaMovement(this.getDeltaMovement().scale(-0.1));
                        this.setYRot(this.getYRot() + 180.0F);
                        this.yRotO += 180.0F;
                    }
                }
            }
        } else {
            discard();
        }
    }

    protected boolean hurtTarget(PokemonEntity pokemonEntity, LivingEntity target) {
        DamageSource damageSource = this.damageSources().indirectMagic(this, pokemonEntity);
        float damage = getDamage();
        boolean shooterAvailable = pokemonEntity != null && !pokemonEntity.isRemoved();
        boolean hitsAnotherTarget = getTargetId() != 0 && getTargetId() != target.getId();
        if (hitsAnotherTarget && shooterAvailable) {
            //The stored damage was rolled against the entity we aimed at, so it has to be rolled again for the
            //entity we actually hit.
            damage = recalculateDamage(pokemonEntity, target);
        } else if (shooterAvailable && pokemonEntity.getOwner() instanceof Player) {
            Move move = PokemonUtils.getMove(pokemonEntity);
            if (move != null) {
                damage = PokemonAttackEffect.calculatePokemonDamage(pokemonEntity, target, move);
            }
        }

        if (target.hurt(damageSource, damage)) {
            if (target.getType() == EntityType.ENDERMAN) {
                this.discard();
                return false;//To be honest, idk if it's necessary.
            }
            pokemonEntity.setLastHurtMob(target);
            AbilityTriggerManager.onMoveHit(pokemonEntity, target, getElementalType(), getMoveName(), true);
            if (this.knockback > 0) {
                double d = Math.max(0.0, 1.0 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
                Vec3 vec3 = this.getDeltaMovement().multiply(1.0, 0.0, 1.0).normalize().scale((double) this.knockback * 0.6 * d);
                if (vec3.lengthSqr() > 0.0) {
                    target.push(vec3.x, 0.1, vec3.z);
                }
            }
            if (CobblemonFightOrFlight.commonConfig().activate_type_effect) {
                applyTypeEffect(pokemonEntity, target);
            }
            if (PokemonAttackEffect.canUseMove(pokemonEntity) && CobblemonFightOrFlight.commonConfig().activate_move_effect) {
                Move move = PokemonUtils.getMove(pokemonEntity);
                PokemonAttackEffect.applyPostEffect(pokemonEntity, target, move, true, damage);
            }
            this.discard();
            return true;
        }
        return false;
    }

    /**
     * Rolls the damage again for the entity that was actually hit. The move the projectile was fired with is
     * preferred over the current move, because the Pokemon may have switched moves while the projectile was flying.
     */
    private float recalculateDamage(PokemonEntity pokemonEntity, LivingEntity target) {
        if (getMoveName().isEmpty()) {
            return PokemonAttackEffect.calculatePokemonDamage(pokemonEntity, target, true);
        }
        Move move = PokemonUtils.findMove(pokemonEntity, getMoveName());
        if (move != null && getMoveName().equals(move.getName())) {
            return PokemonAttackEffect.calculatePokemonDamage(pokemonEntity, target, move);
        }
        return getDamage();
    }

    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        Vec3 vec3 = result.getLocation().subtract(this.getX(), this.getY(), this.getZ());
        this.setDeltaMovement(vec3);
        Vec3 vec32 = vec3.normalize().scale(0.05000000074505806);
        this.setPosRaw(this.getX() - vec32.x, this.getY() - vec32.y, this.getZ() - vec32.z);
        this.discard();
    }

    protected boolean canHitEntity(Entity target) {
        return super.canHitEntity(target);
    }

    protected float getWaterInertia() {
        return 0.6F;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
    }
}