package me.rufia.fightorflight.entity;

import com.cobblemon.mod.common.CobblemonItems;
import com.cobblemon.mod.common.api.moves.Move;
import com.cobblemon.mod.common.api.types.ElementalType;
import com.cobblemon.mod.common.api.types.ElementalTypes;
import com.cobblemon.mod.common.api.scheduling.ServerTaskTracker;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokemon.Pokemon;
import me.rufia.fightorflight.CobblemonFightOrFlight;
import me.rufia.fightorflight.PokemonInterface;
import me.rufia.fightorflight.data.abilitytrigger.AbilityTriggerManager;
import me.rufia.fightorflight.data.movedata.MoveData;
import me.rufia.fightorflight.entity.areaeffect.AbstractPokemonAreaEffect;
import me.rufia.fightorflight.entity.projectile.*;
import me.rufia.fightorflight.utils.*;
import me.rufia.fightorflight.utils.event.move.FOFShootArrowEvent;
import me.rufia.fightorflight.utils.event.move.FOFShootBulletEvent;
import me.rufia.fightorflight.utils.event.move.FOFShootTracingBulletEvent;
import me.rufia.fightorflight.utils.explosion.FOFExplosion;
import kotlin.Unit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.awt.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

public class PokemonAttackEffect {
    private static final Set<String> COBBLEMON_IMPACT_TYPES = Set.of(
            "normal", "fire", "water", "electric", "grass", "ice", "fighting", "poison", "ground",
            "flying", "psychic", "bug", "rock", "ghost", "dragon", "dark", "steel", "fairy");

    /**
     * Entities whose melee hit has been scheduled but has not landed yet, by entity id.
     */
    private static final Set<Integer> PENDING_DELAYED_HITS = ConcurrentHashMap.newKeySet();

    /**
     * Move names whose gate decision has already been logged, so the log line appears once per move.
     */
    private static final Set<String> GATE_LOGGED_MOVES = ConcurrentHashMap.newKeySet();

    /**
     * Trace keys already logged, so the temporary diagnostics stay one line per move.
     */
    private static final Set<String> TRACE_LOGGED = ConcurrentHashMap.newKeySet();

    public static SimpleParticleType getParticleFromType(String name) {
        String nameLower = name.toLowerCase();
        return switch (nameLower) {
            case "fire" -> ParticleTypes.FLAME;
            case "ice" -> ParticleTypes.SNOWFLAKE;
            case "poison" -> ParticleTypes.SCULK_CHARGE_POP;
            case "psychic" -> ParticleTypes.PORTAL;
            case "fairy" -> ParticleTypes.CHERRY_LEAVES;
            case "fighting" -> ParticleTypes.TRIAL_SPAWNER_DETECTED_PLAYER_OMINOUS;
            case "ground", "rock" -> ParticleTypes.POOF;
            case "steel" -> ParticleTypes.WAX_OFF;
            case "ghost" -> ParticleTypes.SOUL;
            case "dark" -> ParticleTypes.RAID_OMEN;
            case "electric" -> ParticleTypes.ELECTRIC_SPARK;
            case "bug" -> ParticleTypes.INFESTED;
            case "grass" -> ParticleTypes.GLOW;
            case "dragon" -> ParticleTypes.DRAGON_BREATH;
            case "flying" -> ParticleTypes.SMALL_GUST;
            case "water" -> ParticleTypes.SPLASH;
            case "normal" -> ParticleTypes.CRIT;
            default -> ParticleTypes.CRIT;
        };
    }

    /**
     * The Cobblemon bedrock effect id ({@code cobblemon:impact_<type>}) that matches an elemental type.
     * Cobblemon 1.8.x ships an {@code impact_*} effect for all 18 types; an unknown type falls back to normal.
     */
    public static String getParticleFromTypeCobblemon(String name) {
        String nameLower = name == null ? "normal" : name.toLowerCase(Locale.ROOT);
        return "cobblemon:impact_" + (COBBLEMON_IMPACT_TYPES.contains(nameLower) ? nameLower : "normal");
    }

    public static Color getColorFromType(String typeName) {
        String nameLower = typeName.toLowerCase();
        return switch (nameLower) {
            case "fire" -> new Color(230, 40, 41);
            case "ice" -> new Color(63, 216, 255);
            case "poison" -> new Color(145, 65, 203);
            case "psychic" -> new Color(239, 65, 121);
            case "fairy" -> new Color(239, 112, 239);
            case "fighting" -> new Color(255, 128, 0);
            case "steel" -> new Color(96, 161, 184);
            case "ghost" -> new Color(112, 65, 112);
            case "dark" -> new Color(80, 65, 63);
            case "ground" -> new Color(145, 81, 33);
            case "rock" -> new Color(175, 169, 129);
            case "electric" -> new Color(250, 192, 0);
            case "bug" -> new Color(145, 161, 25);
            case "grass" -> new Color(63, 161, 41);
            case "dragon" -> new Color(80, 96, 225);
            case "flying" -> new Color(129, 185, 239);
            case "water" -> new Color(41, 128, 239);
            case "normal" -> new Color(159, 161, 159);
            default -> new Color(68, 104, 94);
        };
    }

    public static Item getTypeEnhancingItem(String typeName) {
        String name = typeName.toLowerCase();
        return switch (name) {
            case "fire" -> CobblemonItems.CHARCOAL;
            case "ice" -> CobblemonItems.NEVER_MELT_ICE;
            case "poison" -> CobblemonItems.POISON_BARB;
            case "psychic" -> CobblemonItems.TWISTED_SPOON;
            case "fairy" -> CobblemonItems.FAIRY_FEATHER;
            case "fighting" -> CobblemonItems.BLACK_BELT;
            case "steel" -> CobblemonItems.METAL_COAT;
            case "ghost" -> CobblemonItems.SPELL_TAG;
            case "dark" -> CobblemonItems.BLACK_GLASSES;
            case "ground" -> CobblemonItems.SOFT_SAND;
            case "rock" -> CobblemonItems.HARD_STONE;
            case "electric" -> CobblemonItems.MAGNET;
            case "bug" -> CobblemonItems.SILVER_POWDER;
            case "grass" -> CobblemonItems.MIRACLE_SEED;
            case "dragon" -> CobblemonItems.DRAGON_FANG;
            case "flying" -> CobblemonItems.SHARP_BEAK;
            case "water" -> CobblemonItems.MYSTIC_WATER;
            case "normal" -> CobblemonItems.SILK_SCARF;
            default -> CobblemonItems.SILK_SCARF;
        };
    }

    public static Color getColorFromType(ElementalType type) {
        return getColorFromType(type.getName());
    }

    public static Color getColorFromType(Pokemon pokemon) {
        return getColorFromType(pokemon.getPrimaryType());
    }

    public static float calculatePokemonDamage(PokemonEntity pokemonEntity, Entity target, boolean isSpecial) {
        return calculatePokemonDamage(pokemonEntity, target, isSpecial, (float) CobblemonFightOrFlight.moveConfig().base_power, null, "");
    }

    public static float calculatePokemonDamage(PokemonEntity pokemonEntity, Entity target, boolean isSpecial, float movePower, ElementalType type, String moveName) {
        int attack = isSpecial ? pokemonEntity.getPokemon().getSpecialAttack() : pokemonEntity.getPokemon().getAttack();
        int maxStat = isSpecial ? CobblemonFightOrFlight.commonConfig().maximum_special_attack_stat : CobblemonFightOrFlight.commonConfig().maximum_attack_stat;
        boolean isUsingRangeAttack = PokemonUtils.shouldShoot(pokemonEntity);
        boolean isUsingMeleeAttack = PokemonUtils.shouldMelee(pokemonEntity);//Status moves might not be any of them in the future?
        PokemonMultipliers multipliers = new PokemonMultipliers(pokemonEntity);
        float attackModifier = CobblemonFightOrFlight.commonConfig().max_bonus_from_stat * Mth.sqrt((float) Math.min(attack, maxStat) / maxStat);
        float moveModifier = movePower / 40 * CobblemonFightOrFlight.moveConfig().move_power_multiplier;
        float minDmg = isUsingRangeAttack ? multipliers.getMinimumRangeAttackDamage() : multipliers.getMinimumAttackDamage();
        float maxDmg = isUsingRangeAttack ? multipliers.getMaximumRangeAttackDamage() : multipliers.getMaximumAttackDamage();
        float abilityMultiplier = getAbilityMultiplier(pokemonEntity, target, movePower, type, moveName, isUsingMeleeAttack);
        float STAB = getSTAB(pokemonEntity, type);
        //Defender abilities from the fof_ability_trigger datapack scale the incoming hit (Lightning Rod and friends).
        float defensiveAbilityMultiplier = AbilityTriggerManager.damageMultiplier(pokemonEntity, target, type, moveName);
        float multiplier = STAB * extraDamageFromEntityFeature(pokemonEntity, target, type) * getHeldItemDmgMultiplier(pokemonEntity, target) * abilityMultiplier * multipliers.getPlayerOwnedDamageMultiplier(isUsingRangeAttack, isUsingMeleeAttack) * defensiveAbilityMultiplier;
        float mobEffectBoost = getMobEffectBoost(pokemonEntity);
        PokemonInterface pokemonInterface = (PokemonInterface) pokemonEntity;
        if (pokemonInterface.usingBeam() || pokemonInterface.usingSound() || pokemonInterface.usingMagic()) {
            multiplier *= CobblemonFightOrFlight.moveConfig().indirect_attack_move_power_multiplier;
        }
        float value = Math.clamp(multiplier * (moveModifier * attackModifier + mobEffectBoost), minDmg, maxDmg);
        //CobblemonFightOrFlight.LOGGER.info("value:{} minDmg:{} maxDmg:{} attack:{} attackModifier:{} moveModifier:{} multiplier:{}", value, minDmg, maxDmg, attack, attackModifier, moveModifier, multiplier);
        return value;
    }

    public static float calculatePokemonDamage(PokemonEntity pokemonEntity, Entity target, Move move) {
        //TODO Special effect for Photon Geyser
        if (move == null) {
            CobblemonFightOrFlight.LOGGER.info("Null move detected");
            return CobblemonFightOrFlight.commonConfig().minimum_ranged_attack_damage;
        }
        if (PokemonUtils.isStatusMove(move)) {
            return 0f;
        }
        boolean isSpecial = PokemonUtils.isSpecialMove(move);
        float powerMultiplier = multiplierFromTypeChangingAbility(pokemonEntity, move);
        ElementalType elementalType = modifyElementalTypeByAbility(pokemonEntity, move);
        return calculatePokemonDamage(pokemonEntity, target, isSpecial, (float) (powerMultiplier * move.getPower()), elementalType, move.getName());
    }

    public static float multiplierFromTypeChangingAbility(PokemonEntity pokemonEntity, Move move) {
        if (move == null || pokemonEntity == null) {
            return 1f;
        }
        ElementalType moveType = move.getType();
        if (moveType != ElementalTypes.NORMAL) {
            if (PokemonUtils.abilityIs(pokemonEntity, "normalize")) {
                return 1.2f;
            }
        } else {
            if (PokemonUtils.abilityIs(pokemonEntity, "refrigerate")
                    || PokemonUtils.abilityIs(pokemonEntity, "galvanize")
                    || PokemonUtils.abilityIs(pokemonEntity, "pixilate")
                    || PokemonUtils.abilityIs(pokemonEntity, "aerilate")
                    || PokemonUtils.abilityIs(pokemonEntity, "dragonize")) {
                return 1.2f;
            }
        }
        return 1f;
    }

    /**
     * The type an attack of this Pokemon is actually treated as: the primary type for a plain melee hit,
     * otherwise the move type after type-changing abilities (galvanize, refrigerate, ...).
     */
    public static String resolvedMoveTypeName(PokemonEntity pokemonEntity, Move move) {
        if (move == null) {
            return pokemonEntity.getPokemon().getPrimaryType().getName();
        }
        return modifyElementalTypeByAbility(pokemonEntity, move).getName();
    }

    public static ElementalType modifyElementalTypeByAbility(PokemonEntity pokemonEntity, Move move) {
        if (move == null || pokemonEntity == null) {
            return ElementalTypes.NORMAL;
        }
        ElementalType moveType = move.getType();
        String moveName = move.getName();
        String abilityName = pokemonEntity.getPokemon().getAbility().getName();
        if (PokemonUtils.abilityIs(pokemonEntity, "normalize")) {
            return ElementalTypes.NORMAL;
        }
        if (Arrays.stream(CobblemonFightOrFlight.moveConfig().sound_based_moves).toList().contains(moveName)) {
            if (PokemonUtils.abilityIs(pokemonEntity, "liquidvoice")) {
                return ElementalTypes.WATER;
            }
        }
        if (ElementalTypes.NORMAL == moveType) {
            return switch (abilityName) {
                case "refrigerate" -> ElementalTypes.ICE;
                case "galvanize" -> ElementalTypes.ELECTRIC;
                case "pixilate" -> ElementalTypes.FAIRY;
                case "aerilate" -> ElementalTypes.FLYING;
                case "dragonize" -> ElementalTypes.DRAGON;
                default -> ElementalTypes.NORMAL;
            };
        }
        return moveType;
    }

    protected static float extraDamageFromEntityFeature(PokemonEntity pokemonEntity, Entity target, ElementalType moveType) {
        if (target.level().isClientSide || !(target instanceof LivingEntity livingEntity)) {
            return 1.0f;
        }
        ElementalType type = moveType == null ? pokemonEntity.getPokemon().getPrimaryType() : moveType;
        if (!(livingEntity instanceof PokemonEntity targetPokemon)) {
            if (ElementalTypes.WATER.equals(type) && livingEntity.isSensitiveToWater()) {
                return CobblemonFightOrFlight.commonConfig().water_type_super_effective_dmg_multiplier;
            }
            if (ElementalTypes.FIRE.equals(type) && livingEntity.fireImmune()) {
                return CobblemonFightOrFlight.commonConfig().fire_type_no_effect_dmg_multiplier;
            }
            return TypeEffectiveness.calcTypeEffectiveness(pokemonEntity, livingEntity);
        } else {
            return TypeEffectiveness.calcTypeEffectiveness(pokemonEntity, targetPokemon);
        }
    }

    public static int getMobEffectBoost(PokemonEntity pokemonEntity) {
        int strengthLevel = 0;
        int weaknessLevel = 0;
        if (pokemonEntity.hasEffect(MobEffects.DAMAGE_BOOST)) {
            var strengthEffect = pokemonEntity.getEffect(MobEffects.DAMAGE_BOOST);
            if (strengthEffect != null) {
                strengthLevel = strengthEffect.getAmplifier() + 1;
            }
        }
        if (pokemonEntity.hasEffect(MobEffects.WEAKNESS)) {
            var weaknessEffect = pokemonEntity.getEffect(MobEffects.WEAKNESS);
            if (weaknessEffect != null) {
                weaknessLevel = weaknessEffect.getAmplifier() + 1;
            }
        }
        return strengthLevel * 3 - weaknessLevel * 4;
    }

    public static float getSTAB(PokemonEntity pokemonEntity, ElementalType moveType) {
        float STAB;
        var primaryType = pokemonEntity.getPokemon().getPrimaryType();
        var secondaryType = pokemonEntity.getPokemon().getSecondaryType();
        if (secondaryType == null) {
            secondaryType = primaryType;
        }
        if (primaryType.equals(moveType) || secondaryType.equals(moveType)) {
            STAB = PokemonUtils.abilityIs(pokemonEntity, "adaptability") ? 2f : 1.5f;
        } else {
            STAB = 1.0f;
        }
        return STAB;
    }

    public static float getAbilityMultiplier(PokemonEntity pokemonEntity, Entity target, float movePower, ElementalType type, String moveName, boolean isMelee) {
        float offensive = getOffensiveAbilityMultiplier(pokemonEntity, target, movePower, type, moveName, isMelee);
        float defensive = getDefensiveAbilityMultiplier(pokemonEntity, target, movePower, type, moveName, isMelee);
        return offensive * defensive;
    }

    public static float getOffensiveAbilityMultiplier(PokemonEntity pokemonEntity, Entity target, float movePower, ElementalType type, String moveName, boolean isMelee) {
        if (PokemonUtils.canActivateSheerForce(pokemonEntity)) {
            return 1.3f;
        }
        if (movePower <= 61 && PokemonUtils.abilityIs(pokemonEntity, "technician")) {
            return 1.5f;
        }
        if (PokemonUtils.abilityIs(pokemonEntity, "reckless")) {
            return 1.2f;
        }

        if (PokemonUtils.abilityIs(pokemonEntity, "strongjaw") && Arrays.stream(CobblemonFightOrFlight.moveConfig().biting_moves).toList().contains(moveName)) {
            return 1.5f;
        } else if (PokemonUtils.abilityIs(pokemonEntity, "ironfist") && Arrays.stream(CobblemonFightOrFlight.moveConfig().punching_moves).toList().contains(moveName)) {
            return 1.2f;
        } else if (PokemonUtils.abilityIs(pokemonEntity, "megalauncher") && Arrays.stream(CobblemonFightOrFlight.moveConfig().pulse_moves).toList().contains(moveName)) {
            return 1.5f;
        } else if (PokemonUtils.abilityIs(pokemonEntity, "sharpness") && Arrays.stream(CobblemonFightOrFlight.moveConfig().slicing_moves).toList().contains(moveName)) {
            return 1.5f;
        } else if (PokemonUtils.abilityIs(pokemonEntity, "punkrock") && Arrays.stream(CobblemonFightOrFlight.moveConfig().sound_based_moves).toList().contains(moveName)) {
            return 1.5f;
        }
        if (type == ElementalTypes.FIRE && PokemonUtils.abilityIs(pokemonEntity, "firemane")) {
            return 1.5f;
        } else if (type == ElementalTypes.WATER && PokemonUtils.abilityIs(pokemonEntity, "waterbubble")) {
            return 1.5f;
        } else if (type == ElementalTypes.DRAGON && PokemonUtils.abilityIs(pokemonEntity, "dragonsmaw")) {
            return 1.5f;
        } else if (type == ElementalTypes.ROCK && PokemonUtils.abilityIs(pokemonEntity, "rocketpayload")) {
            return 1.5f;
        } else if (type == ElementalTypes.STEEL && (PokemonUtils.abilityIs(pokemonEntity, "steelworker") || PokemonUtils.abilityIs(pokemonEntity, "steelyspirit"))) {
            return 1.5f;
        } else if (type == ElementalTypes.ELECTRIC && (PokemonUtils.abilityIs(pokemonEntity, "transistor"))) {
            return 1.3f;
        }
        if (isMelee && PokemonUtils.abilityIs(pokemonEntity, "toughclaw")) {
            return 1.3f;
        }
        return 1f;
    }

    public static float getDefensiveAbilityMultiplier(PokemonEntity pokemonEntity, Entity target, float movePower, ElementalType type, String moveName, boolean isMelee) {
        if (target instanceof PokemonEntity targetPokemon) {
            if (type == ElementalTypes.FIRE && PokemonUtils.abilityIs(targetPokemon, "waterbubble")) {
                return 0.6667f;
            }
        }
        return 1f;
    }

    public static float getHeldItemDmgMultiplier(PokemonEntity pokemonEntity, Entity target) {
        if (!FOFHeldItemManager.canUseHeldItemDamageInfluencing()) {
            return 1f;
        }

        ItemStack heldItem = PokemonUtils.getHeldItem(pokemonEntity);
        if (!FOFHeldItemManager.canUse(pokemonEntity, heldItem.getItem())) {
            return 1f;
        }
        Move move = PokemonUtils.getMove(pokemonEntity);
        ElementalType type = null;
        if (move != null) {
            type = modifyElementalTypeByAbility(pokemonEntity, move);
        }

        if (heldItem.is(CobblemonItems.LIFE_ORB)) {
            return 1.3f;//Do you really like 5324/4096(1.2998046875)?
        }
        if (move != null) {
            float normalMultiplier = 1.1f;
            float choiceItemMultiplier = 1.5f;
            if (PokemonUtils.isPhysicalMove(move)) {
                if (heldItem.is(CobblemonItems.MUSCLE_BAND)) {
                    return normalMultiplier;
                } else if (heldItem.is(CobblemonItems.CHOICE_BAND)) {
                    return choiceItemMultiplier;
                }
            } else if (PokemonUtils.isSpecialMove(move)) {
                if (heldItem.is(CobblemonItems.WISE_GLASSES)) {
                    return normalMultiplier;
                } else if (heldItem.is(CobblemonItems.CHOICE_SPECS)) {
                    return choiceItemMultiplier;
                }
            }
        }
        //Type-enhancing item.
        if (type != null) {
            float typeEnhancingMultiplier = 1.2f;
            String typeName = type.getName().toLowerCase();
            Item requiredItem = getTypeEnhancingItem(typeName);
            //Who knows when they will make the soft sand also placeable without making it extends to CobblemonItem?
            //TODO write a better logic to solve the game crashing bug.
            if (Objects.equals(heldItem.getItemHolder().getRegisteredName(), requiredItem.arch$holder().getRegisteredName())) {
                return typeEnhancingMultiplier;
            }
        }
        return 1.0f;
    }

    public static boolean canChangeMove(PokemonEntity pokemonEntity, Player player) {
        if (((PokemonInterface) pokemonEntity).getMoveDuration() > 0) {
            if (player != null) {
                player.sendSystemMessage(Component.translatable("item.fightorflight.pokestaff.move.failed.busy", pokemonEntity.getPokemon().getDisplayName(false)));
            }
            return false;
        }
        ItemStack itemStack = PokemonUtils.getHeldItem(pokemonEntity);
        if (!PokemonUtils.isKlutz(pokemonEntity) && (itemStack.is(CobblemonItems.CHOICE_BAND) || itemStack.is(CobblemonItems.CHOICE_SCARF) || itemStack.is(CobblemonItems.CHOICE_SPECS))) {
            if (player != null) {
                player.sendSystemMessage(Component.translatable("item.fightorflight.pokestaff.move.failed.choice_item", pokemonEntity.getPokemon().getDisplayName(false)));
            }
            return false;
        }
        return true;
    }

    protected static void calculateTypeEffect(PokemonEntity pokemonEntity, Entity hurtTarget, String typeName, int pkmLevel) {
        if (PokemonUtils.isSheerForce(pokemonEntity)) {
            return;
        }
        if (hurtTarget instanceof
                LivingEntity livingHurtTarget) {
            int effectStrength = Math.max(pkmLevel / 10, 1);
            String type = typeName.toLowerCase();
            switch (type) {
                case "fire":
                    livingHurtTarget.setRemainingFireTicks(effectStrength * 20);
                    break;
                case "ice":
                    livingHurtTarget.setTicksFrozen(livingHurtTarget.getTicksFrozen() + effectStrength * 30);
                    break;
                case "poison":
                    livingHurtTarget.addEffect(new MobEffectInstance(MobEffects.POISON, effectStrength * 20, 0), pokemonEntity);
                    break;
                case "psychic":
                    livingHurtTarget.addEffect(new MobEffectInstance(MobEffects.LEVITATION, effectStrength * 20, 0), pokemonEntity);
                    break;
                case "fairy":
                case "fighting":
                case "steel":
                    livingHurtTarget.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, effectStrength * 20, 0), pokemonEntity);
                    break;
                case "ghost":
                case "dark":
                    livingHurtTarget.addEffect(new MobEffectInstance(MobEffects.DARKNESS, effectStrength * 25, 0), pokemonEntity);
                    break;
                case "ground":
                case "rock":
                    livingHurtTarget.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, effectStrength * 25, 0), pokemonEntity);
                    break;
                case "electric":
                    livingHurtTarget.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, effectStrength * 25, 0), pokemonEntity);
                    break;
                case "bug":
                    livingHurtTarget.addEffect(new MobEffectInstance(MobEffects.HUNGER, effectStrength * 25, 0), pokemonEntity);
                    break;
                case "grass":
                    pokemonEntity.addEffect(new MobEffectInstance(MobEffects.REGENERATION, effectStrength * 40, 0), pokemonEntity);
                    break;
                case "water":
                    livingHurtTarget.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, (effectStrength + 2) * 25, 0), pokemonEntity);
                    break;
                case "dragon", "flying":
                default:
                    break;
            }
        }
    }

    public static void applyTypeEffect(PokemonEntity pokemonEntity, Entity hurtTarget, String typeName) {
        if (pokemonEntity == null) {
            return;
        }
        Pokemon pokemon = pokemonEntity.getPokemon();
        int pkmLevel = pokemon.getLevel();

        calculateTypeEffect(pokemonEntity, hurtTarget, typeName, pkmLevel);
    }

    public static void applyTypeEffect(PokemonEntity pokemonEntity, Entity hurtTarget) {
        if (pokemonEntity == null) {
            return;
        }
        Pokemon pokemon = pokemonEntity.getPokemon();
        int pkmLevel = pokemon.getLevel();
        String primaryType = pokemon.getPrimaryType().getName();
        calculateTypeEffect(pokemonEntity, hurtTarget, primaryType, pkmLevel);
    }

    public static void applySFX(Level level, Move move, BlockPos blockPos) {
        if (move == null) {
            return;
        }
        level.playSound(null, blockPos, FOFSoundManager.getTypeSound(move.getTemplate().getElementalType()), SoundSource.HOSTILE);
    }

    public static void applyOnHitVisualEffect(PokemonEntity pokemonEntity, Entity hurtTarget, Move move) {
        if (move == null) {
            return;
        }
        String moveName = move.getName();
        applyOnHitVisualEffect(pokemonEntity, hurtTarget, moveName);
    }

    public static void applyOnHitVisualEffect(PokemonEntity pokemonEntity, Entity hurtTarget, String moveName) {
        int particleAmount = 4;
        boolean b1 = Arrays.stream(CobblemonFightOrFlight.visualEffectConfig().self_angry_moves).toList().contains(moveName);
        boolean b2 = Arrays.stream(CobblemonFightOrFlight.visualEffectConfig().target_soul_fire_moves).toList().contains(moveName);
        boolean b3 = Arrays.stream(CobblemonFightOrFlight.visualEffectConfig().target_soul_moves).toList().contains(moveName);
        boolean b4 = Arrays.stream(CobblemonFightOrFlight.visualEffectConfig().slicing_moves).toList().contains(moveName);
        boolean b5 = Arrays.stream(CobblemonFightOrFlight.moveConfig().magic_attack_moves).toList().contains(moveName);
        if (b1) {
            PokemonUtils.makeParticle(particleAmount, pokemonEntity, ParticleTypes.ANGRY_VILLAGER);
        }
        if (b2) {
            PokemonUtils.makeParticle(particleAmount, hurtTarget, ParticleTypes.SOUL_FIRE_FLAME);
        }
        if (b3) {
            PokemonUtils.makeParticle(particleAmount, hurtTarget, ParticleTypes.SOUL);
        }
        if (b4) {
            PokemonUtils.makeParticle(particleAmount, hurtTarget, ParticleTypes.SWEEP_ATTACK);
        }
        if (b5) {
            makeMagicAttackParticle(pokemonEntity, hurtTarget);
        }
        if (hurtTarget instanceof PokemonEntity targetPokemon) {
            float typeEffectivenessMultiplier = TypeEffectiveness.calcTypeEffectiveness(pokemonEntity, targetPokemon);
            if (typeEffectivenessMultiplier >= 1.3f) {
                //Filter/Solid Rock will reduce the damage,1.3 is to avoid the inaccuracy of float.
                PokemonUtils.makeParticle(particleAmount, hurtTarget, ParticleTypes.WAX_ON);
            } else if (typeEffectivenessMultiplier < 1f) {
                PokemonUtils.makeParticle(particleAmount, hurtTarget, ParticleTypes.SCRAPE);
            }
        }
    }

    public static void makeMagicAttackParticle(PokemonEntity pokemonEntity, Entity target) {
        int particleAmount = 8;
        Move move = PokemonUtils.getRangeAttackMove(pokemonEntity);
        if (move == null) {
            return;
        }
        makeTypeEffectParticle(particleAmount, pokemonEntity, modifyElementalTypeByAbility(pokemonEntity, move).getName());
        makeTypeEffectParticle(particleAmount, target, modifyElementalTypeByAbility(pokemonEntity, move).getName());
    }

    /**
     * Experimental gate for "the hit lands when the animation is over": only true when the option is on, the move
     * has a Cobblemon timeline whose animation length the server could measure, and we are on the server.
     */
    public static boolean shouldDelayHitUntilAnimationEnd(PokemonEntity pokemonEntity, Move move) {
        if (!CobblemonFightOrFlight.visualEffectConfig().delay_melee_hit_until_animation_end) {
            return false;
        }
        if (move == null || pokemonEntity.level().isClientSide) {
            return false;
        }
        MoveAnimationTiming.Result timing = MoveAnimationTiming.resolve(move.getName());
        if (GATE_LOGGED_MOVES.add(move.getName())) {
            // No delay number here: the authoritative delay is measured by MoveAnimationPlayback and logged by
            // scheduleDelayedMeleeHit. This line only answers "does this move wait at all".
            CobblemonFightOrFlight.LOGGER.info("[FOF] hit gate: move={} timeline={} shouldDelay={} registry={}",
                    move.getName(), timing.timelineId(), timing.shouldDelayHit(), MoveAnimationTiming.registrySize());
        }
        return timing.shouldDelayHit();
    }

    /**
     * Schedules the melee hit for the moment the move's animation should be done. The caller has already sent the
     * animation packet, so this only moves the damage (and everything that hangs off it) later.
     */
    public static void scheduleDelayedMeleeHit(PokemonEntity pokemonEntity, Entity hurtTarget, Move move) {
        scheduleDelayedMeleeHit(pokemonEntity, hurtTarget, move,
                MoveAnimationTiming.resolve(move.getName()).hitDelaySeconds());
    }

    /**
     * @param seconds delay measured by {@code MoveAnimationPlayback}, i.e. when the animation it just sent ends. This
     *                is preferred over {@link MoveAnimationTiming}: the playback walk is the one whose timing the
     *                animation actually follows.
     */
    public static void scheduleDelayedMeleeHit(PokemonEntity pokemonEntity, Entity hurtTarget, Move move, float seconds) {
        if (!PENDING_DELAYED_HITS.add(pokemonEntity.getId())) {
            traceOnce("skip-pending:" + move.getName(), "hit gate skipped (a hit is already in flight): move={}", move.getName());
            return;
        }
        if (pokemonEntity.getServer() == null) {
            PENDING_DELAYED_HITS.remove(pokemonEntity.getId());
            traceOnce("no-server:" + move.getName(), "hit gate could not schedule: move={} has no server", move.getName());
            return;
        }
        traceOnce("scheduled:" + move.getName(),
                "delayed hit scheduled: move={} seconds={} (timeline estimate {}s, used only when the animation could not be measured)",
                move.getName(), seconds, MoveAnimationTiming.resolve(move.getName()).hitDelaySeconds());
        // A charge move legitimately starts out of melee reach, up to charge_distance away, so the plain 8 block
        // guard would drop it.
        double maxDistance = 8.0D;
        if (PokemonUtils.isActiveChargeMove(move)) {
            maxDistance = Math.max(maxDistance, CobblemonFightOrFlight.moveConfig().charge_distance + 2.0D);
        }
        double maxDistanceSqr = maxDistance * maxDistance;
        // MinecraftServer#tell only submits the runnable to the server thread; it ignores TickTask#getTick and
        // therefore fires the same tick. Cobblemon's own tracker is the tick-driven scheduler its timelines use.
        ServerTaskTracker.INSTANCE.after(seconds, () -> {
            PENDING_DELAYED_HITS.remove(pokemonEntity.getId());
            traceOnce("firing:" + move.getName(), "delayed hit firing: move={} alive={} distanceSqr={}",
                    move.getName(), pokemonEntity.isAlive() && hurtTarget.isAlive(),
                    pokemonEntity.distanceToSqr(hurtTarget));
            if (!pokemonEntity.isAlive() || !hurtTarget.isAlive()) {
                return Unit.INSTANCE;
            }
            if (pokemonEntity.level() != hurtTarget.level()) {
                return Unit.INSTANCE;
            }
            // 8 blocks: the delayed hit should not reach a target that teleported or flew away meanwhile.
            if (pokemonEntity.distanceToSqr(hurtTarget) > maxDistanceSqr) {
                traceOnce("out-of-range:" + move.getName(), "delayed hit dropped (target moved away): move={}", move.getName());
                return Unit.INSTANCE;
            }
            pokemonAttack(pokemonEntity, hurtTarget);
            return Unit.INSTANCE;
        });
    }

    private static void traceOnce(String key, String message, Object... args) {
        if (TRACE_LOGGED.add(key)) {
            CobblemonFightOrFlight.LOGGER.info("[FOF] " + message, args);
        }
    }

    /**
     * The attack cooldown is still {@code base_move_duration} (1s by default), which is shorter than most
     * animations, so the AI would swing again before the previous hit lands. The caller swallows those attempts
     * while a hit is in flight.
     */
    public static boolean hasPendingDelayedHit(PokemonEntity pokemonEntity) {
        return PENDING_DELAYED_HITS.contains(pokemonEntity.getId());
    }

    /**
     * Same contract as {@link #scheduleDelayedMeleeHit}, but for effects that are not aimed at one entity
     * (self-centred AoE): there is no target to re-validate, only the caster.
     *
     * @return true when the action was handed to the scheduler (or swallowed because a hit is already in flight),
     * false when the caller should run it right away
     */
    public static boolean scheduleDelayedSelfAction(PokemonEntity pokemonEntity, Move move, Runnable action) {
        return scheduleDelayedSelfAction(pokemonEntity, move, action, 0.0f);
    }

    /**
     * @param measuredSeconds when the animation that was just sent ends; 0 falls back to the timeline estimate
     */
    public static boolean scheduleDelayedSelfAction(PokemonEntity pokemonEntity, Move move, Runnable action, float measuredSeconds) {
        if (move == null || !shouldDelayHitUntilAnimationEnd(pokemonEntity, move)) {
            return false;
        }
        if (!PENDING_DELAYED_HITS.add(pokemonEntity.getId())) {
            traceOnce("skip-pending:" + move.getName(), "hit gate skipped (a hit is already in flight): move={}", move.getName());
            return true;
        }
        float seconds = measuredSeconds > 0.05f
                ? measuredSeconds
                : MoveAnimationTiming.resolve(move.getName()).hitDelaySeconds();
        if (pokemonEntity.getServer() == null) {
            PENDING_DELAYED_HITS.remove(pokemonEntity.getId());
            return false;
        }
        traceOnce("scheduled-self:" + move.getName(), "delayed self action scheduled: move={} seconds={}", move.getName(), seconds);
        ServerTaskTracker.INSTANCE.after(seconds, () -> {
            PENDING_DELAYED_HITS.remove(pokemonEntity.getId());
            traceOnce("firing-self:" + move.getName(), "delayed self action firing: move={} alive={}",
                    move.getName(), pokemonEntity.isAlive() && !pokemonEntity.isRemoved());
            if (pokemonEntity.isAlive() && !pokemonEntity.isRemoved()) {
                action.run();
            }
            return Unit.INSTANCE;
        });
        return true;
    }

    public static void makeTypeEffectParticle(int particleAmount, Entity entity, String typeName) {
        if (typeName == null) {
            return;
        }
        if (CobblemonFightOrFlight.visualEffectConfig().use_vanilla_particle) {
            PokemonUtils.makeParticle(particleAmount, entity, getParticleFromType(typeName));
        }
        if (CobblemonFightOrFlight.visualEffectConfig().use_cobblemon_particle) {
            // particleAmount is a vanilla-particle count; the bedrock effect is one emitter that fires its own
            // built-in burst, so it is spawned once per call and the amount does not apply to this branch.
            BedrockParticleUtils.spawnAtEntity(entity.level(), getParticleFromTypeCobblemon(typeName), entity);
        }
    }

    public static void applyBeforeUseEffect(PokemonEntity pokemonEntity, LivingEntity hurtTarget, Move move) {
        Level level = pokemonEntity.level();
        if (move == null || level.isClientSide) {
            return;
        }
        String moveName = move.getName();
        boolean b1 = Arrays.stream(CobblemonFightOrFlight.moveConfig().extra_recharging_moves).toList().contains(moveName);
        if (canUseMove(pokemonEntity) && CobblemonFightOrFlight.commonConfig().activate_move_effect && MoveData.moveData.containsKey(moveName)) {
            for (MoveData data : MoveData.moveData.get(moveName)) {
                if (data.isBeforeUse()) {
                    data.invoke(pokemonEntity, hurtTarget);
                }
            }
        }
        if (b1) {
            doublePokemonAttackTime(pokemonEntity);
        }
    }

    public static void applyOnUseEffect(PokemonEntity pokemonEntity, LivingEntity hurtTarget, Move move) {
        Level level = pokemonEntity.level();
        if (move == null || hurtTarget == null || level.isClientSide) {
            return;
        }
        if (canUseMove(pokemonEntity) && CobblemonFightOrFlight.commonConfig().activate_move_effect && MoveData.moveData.containsKey(move.getName())) {
            if (TypeEffectiveness.calcTypeEffectiveness(pokemonEntity, hurtTarget) <= CobblemonFightOrFlight.commonConfig().no_effect_multiplier) {
                return;
            }
            for (MoveData data : MoveData.moveData.get(move.getName())) {
                if (data.isOnUse()) {
                    data.invoke(pokemonEntity, hurtTarget);
                }
            }
        }
    }

    public static void applyPostEffect(PokemonEntity pokemonEntity, LivingEntity hurtTarget, Move move, boolean targetIsHurt, float damageDealt) {
        Level level = pokemonEntity.level();
        if (move == null || level.isClientSide) {
            return;
        }
        String moveName = move.getName();
        //These effects might stack, so a chain of ifs might be needed.
        boolean b1 = Arrays.stream(CobblemonFightOrFlight.moveConfig().switch_moves).toList().contains(moveName);
        boolean b2 = PokemonUtils.isExplosiveMove(moveName);
        boolean b3 = Arrays.stream(CobblemonFightOrFlight.moveConfig().recoil_moves_allHP).toList().contains(moveName);
        boolean b4 = Arrays.stream(CobblemonFightOrFlight.moveConfig().hp_draining_moves_50).toList().contains(moveName);
        boolean b5 = Arrays.stream(CobblemonFightOrFlight.moveConfig().hp_draining_moves_75).toList().contains(moveName);
        boolean b6 = FOFHeldItemManager.canUse(pokemonEntity, CobblemonItems.LIFE_ORB);
        boolean b7 = Arrays.stream(CobblemonFightOrFlight.moveConfig().recoil_moves_25damage).toList().contains(moveName);
        boolean b8 = Arrays.stream(CobblemonFightOrFlight.moveConfig().recoil_moves_33damage).toList().contains(moveName);
        boolean b9 = Arrays.stream(CobblemonFightOrFlight.moveConfig().recoil_moves_50damage).toList().contains(moveName);
        //float dmg = calculatePokemonDamage(pokemonEntity, hurtTarget, move);
        if (b1) {
            pokemonRecallWithAnimation(pokemonEntity);
        }
        if (b2) {
            pokemonExplode(pokemonEntity, level);
        }
        if (b3) {
            pokemonRecoilSelf(pokemonEntity, 1.0f);
        }

        if (b4 || b5) {
            boolean hasBigRoot = FOFHeldItemManager.canUse(pokemonEntity, CobblemonItems.BIG_ROOT);
            float percent = (b4 ? 0.5f : 0.75f) * (hasBigRoot ? 1.3f : 1.0f);
            pokemonEntity.heal(damageDealt * percent);
        }

        if (b6) {
            var abilityName = pokemonEntity.getPokemon().getAbility().getName();
            if (!(abilityName.equals("sheerforce") || abilityName.equals("magicguard"))) {
                pokemonRecoilSelf(pokemonEntity, 0.1f);
            }
        }

        if (CobblemonFightOrFlight.commonConfig().activate_type_effect) {
            applyTypeEffect(pokemonEntity, hurtTarget, modifyElementalTypeByAbility(pokemonEntity, move).getName());
        }

        if (shouldTakeRecoilDamage(pokemonEntity)) {
            if (b7 || b8 || b9) {
                float recoilValue;
                if (b7) {
                    recoilValue = damageDealt / 4f;
                } else if (b8) {
                    recoilValue = damageDealt / 3f;
                } else {
                    recoilValue = damageDealt / 2f;
                }
                recoilValue *= CobblemonFightOrFlight.moveConfig().recoil_damage_multiplier;
                pokemonEntityDecreaseHealth(pokemonEntity, recoilValue);
            }
        }

        if (canUseMove(pokemonEntity) && CobblemonFightOrFlight.commonConfig().activate_move_effect && MoveData.moveData.containsKey(move.getName())) {
            if (!(AbilityTriggerManager.damageMultiplier(pokemonEntity, hurtTarget, modifyElementalTypeByAbility(pokemonEntity, move), moveName) <= CobblemonFightOrFlight.commonConfig().no_effect_multiplier || TypeEffectiveness.calcTypeEffectiveness(pokemonEntity, hurtTarget) <= CobblemonFightOrFlight.commonConfig().no_effect_multiplier)) {
                for (MoveData data : MoveData.moveData.get(move.getName())) {
                    if (data.isOnHit() && targetIsHurt) {
                        data.invoke(pokemonEntity, hurtTarget);
                    }
                }
            }
        }

        if (!PokemonUtils.isSheerForce(pokemonEntity)) {
            if (FOFHeldItemManager.canUse(pokemonEntity, CobblemonItems.SHELL_BELL)) {
                float healAmount = damageDealt / 8;
                pokemonEntity.heal(healAmount > 1 ? healAmount : 1);
            }
        }
    }

    public static void pokemonRecallWithAnimation(PokemonEntity pokemonEntity) {
        if (pokemonEntity.getOwner() != null) {
            pokemonEntity.recallWithAnimation();
        }
    }

    public static void addProjectileEntity(PokemonEntity pokemonEntity, LivingEntity target, AbstractPokemonProjectile projectile, Move move) {
        if (move == null) {
            addProjectileEntity(pokemonEntity, target, projectile);
            return;
        }
        projectile.setElementalType(modifyElementalTypeByAbility(pokemonEntity, move).getName());
        projectile.setMoveName(move.getName());
        projectile.setTargetId(target.getId());
        projectile.setDamage(calculatePokemonDamage(pokemonEntity, target, move));
        pokemonEntity.level().addFreshEntity(projectile);
    }

    public static void addProjectileEntity(PokemonEntity pokemonEntity, LivingEntity target, AbstractPokemonProjectile projectile) {
        projectile.setElementalType(pokemonEntity.getPokemon().getPrimaryType().getName());
        projectile.setMoveName("");
        projectile.setTargetId(target.getId());
        projectile.setDamage(calculatePokemonDamage(pokemonEntity, target, true));
        pokemonEntity.level().addFreshEntity(projectile);
    }

    public static void shootProjectileEntity(LivingEntity target, AbstractPokemonProjectile projectile) {
        //The aim has to start where the projectile actually is: the muzzle point is offset from the body
        //center (see AbstractPokemonProjectile#initPosition), so using the shooter position here would shift
        //the whole flight path sideways.
        double d = target.getX() - projectile.getX();
        double e = target.getY(0.5) - projectile.getY();
        double f = target.getZ() - projectile.getZ();
        float velocity = 1.2f;
        projectile.accurateShoot(d, e, f, velocity, 0.1f);
    }

    public static void pokemonPerformRangedAttack(PokemonEntity pokemonEntity, LivingEntity target) {
        if (pokemonEntity == null || target == null) {
            return;
        }
        Move move = PokemonUtils.getRangeAttackMove(pokemonEntity);
        // Play the move's own animation alongside the shot (no delay before firing). Moves whose timeline only has
        // species label animations fall back to the generic special action, as before.
        if (move == null || !MoveAnimationPlayback.play(pokemonEntity, move, target).played()) {
            PokemonUtils.sendAnimationPacket(pokemonEntity, "special");
        }
        int currentTick = pokemonEntity.tickCount;
        if (canUseMove(pokemonEntity) && move != null) {
            String moveName = move.getName();
            boolean b1 = Arrays.stream(CobblemonFightOrFlight.moveConfig().single_bullet_moves).toList().contains(moveName);
            boolean b2 = Arrays.stream(CobblemonFightOrFlight.moveConfig().multiple_bullet_moves).toList().contains(moveName);
            boolean b3 = Arrays.stream(CobblemonFightOrFlight.moveConfig().single_tracing_bullet_moves).toList().contains(moveName);
            boolean b4 = Arrays.stream(CobblemonFightOrFlight.moveConfig().multiple_tracing_bullet_moves).toList().contains(moveName);
            boolean b5 = Arrays.stream(CobblemonFightOrFlight.moveConfig().single_beam_moves).toList().contains(moveName);
            boolean b6 = PokemonUtils.isExplosiveMove(moveName);
            boolean b7 = Arrays.stream(CobblemonFightOrFlight.moveConfig().sound_based_moves).toList().contains(moveName);
            boolean b8 = Arrays.stream(CobblemonFightOrFlight.moveConfig().magic_attack_moves).toList().contains(moveName);
            boolean b9 = Arrays.stream(CobblemonFightOrFlight.moveConfig().delayed_aoe_at_target_position).toList().contains(moveName);
            boolean b10 = Arrays.stream(CobblemonFightOrFlight.moveConfig().double_arrow_moves).toList().contains(moveName);
            boolean b11 = Arrays.stream(CobblemonFightOrFlight.moveConfig().multiple_arrow_moves).toList().contains(moveName);
            int strikeCount = b11 || b4 || b2 ? calculateAttackNumber(pokemonEntity, moveName) : 1;
            if (b10) {
                for (int i = 0; i < 2; ++i) {
                    ((PokemonInterface) pokemonEntity).addMoveEvent(new FOFShootArrowEvent(currentTick, i * 5, pokemonEntity, target, move));
                }
            } else if (b11) {
                for (int i = 0; i < strikeCount; ++i) {
                    ((PokemonInterface) pokemonEntity).addMoveEvent(new FOFShootArrowEvent(currentTick, i * 5, pokemonEntity, target, move));
                }
            } else if (b3 || b4) {
                for (int i = 0; i < strikeCount; ++i) {
                    ((PokemonInterface) pokemonEntity).addMoveEvent(new FOFShootTracingBulletEvent(currentTick, i * 5, pokemonEntity, target, move));
                }
            } else if (b1 || b2) {
                for (int i = 0; i < strikeCount; ++i) {
                    ((PokemonInterface) pokemonEntity).addMoveEvent(new FOFShootBulletEvent(currentTick, i * 5, pokemonEntity, target, move));
                }
            } else if (b5 || b7 || b8) {
                if (!PokemonUtils.pokemonTryForceEncounter(pokemonEntity, target)) {
                    float damageDealt = calculatePokemonDamage(pokemonEntity, target, move);
                    boolean success = target.hurt(pokemonEntity.damageSources().indirectMagic(pokemonEntity, pokemonEntity), damageDealt);
                    PokemonUtils.setHurtByPlayer(pokemonEntity, target);
                    applyOnHitVisualEffect(pokemonEntity, target, move);
                    applySFX(pokemonEntity.level(), move, pokemonEntity.blockPosition());
                    applyPostEffect(pokemonEntity, target, move, success, damageDealt);
                    AbilityTriggerManager.onMoveHit(pokemonEntity, target, modifyElementalTypeByAbility(pokemonEntity, move).getName(), move.getName(), success);
                }
            } else if (b6) {
                //Should not be processed here.
            } else if (b9) {
                createAOE(pokemonEntity, target, move);
            } else {
                ((PokemonInterface) pokemonEntity).addMoveEvent(new FOFShootArrowEvent(currentTick, 0, pokemonEntity, target, move));
            }
            if (canUseMove(pokemonEntity) && CobblemonFightOrFlight.commonConfig().activate_move_effect) {
                applyOnUseEffect(pokemonEntity, target, move);
            }
        } else {
            ((PokemonInterface) pokemonEntity).addMoveEvent(new FOFShootArrowEvent(currentTick, 0, pokemonEntity, target, move));
        }
    }

    public static void createAOE(PokemonEntity pokemonEntity, LivingEntity target, Move move) {
        if (move == null) {
            return;
        }
        var aoe = AbstractPokemonAreaEffect.tryToCreate(pokemonEntity, target, move);
        if (aoe != null) {
            aoe.setElementalType(modifyElementalTypeByAbility(pokemonEntity, move).getName());
            pokemonEntity.level().addFreshEntity(aoe);
        }
    }

    public static void spreadSpikes(PokemonEntity pokemonEntity, String type) {
        if (pokemonEntity == null || type == null || !CobblemonFightOrFlight.moveConfig().enable_spikes) {
            return;
        }

        RandomSource rand = pokemonEntity.level().random;
        int count = rand.nextIntBetweenInclusive(6, 8);
        double horizontal = 1 + pokemonEntity.getBbWidth() / 2;
        float velocity = 0.5f;

        if (PokemonUtils.getTarget(pokemonEntity) instanceof LivingEntity target) {
            double x = target.getX() - pokemonEntity.getX();
            double z = target.getZ() - pokemonEntity.getZ();
            spreadFanShape(x, z, count, 3, pokemonEntity, type, rand, velocity);
        } else {
            spreadAround(horizontal, count, pokemonEntity, type, rand, velocity);
        }
    }

    protected static void spreadFanShape(double xf, double zf, int count, int level, PokemonEntity pokemonEntity, String type, RandomSource rand, float velocity) {
        float length = Mth.sqrt((float) (xf * xf + zf * zf));
        if (level > count) {
            level = 1;
        }
        List<Integer> lis = new ArrayList<>();
        int tmp = count;
        for (int i = 0; i < level - 1; ++i) {
            int max = count / level;
            int n = rand.nextIntBetweenInclusive(1, max);
            lis.add(n);
            tmp -= n;
        }
        lis.add(tmp);
        for (int n = 0; n < level; ++n) {
            for (int i = 0; i < lis.get(n); ++i) {
                float mul = (1f + n) / length;
                float rad = FOFUtils.toRad(45f * (rand.nextFloat() - 0.5));
                AbstractPokemonSpike spike = createSpike(pokemonEntity.level(), pokemonEntity, type);
                //CobblemonFightOrFlight.LOGGER.info("{}-{}", spike.getBlockY(), spike.getY());
                spike.accurateShoot(mul * (xf * Mth.cos(rad) - zf * Mth.sin(rad)), 0, mul * (xf * Mth.sin(rad) + zf * Mth.cos(rad)), velocity, 0.1f);

                pokemonEntity.level().addFreshEntity(spike);
            }
        }
    }

    protected static void spreadAround(double r, int count, PokemonEntity pokemonEntity, String type, RandomSource rand, float velocity) {
        for (int i = 0; i < count; ++i) {
            AbstractPokemonSpike spike = createSpike(pokemonEntity.level(), pokemonEntity, type);
            if (spike == null) {
                return;
            }
            float rad = FOFUtils.toRad(360f / count * (i + (rand.nextFloat() - 0.5) / 2));
            spike.accurateShoot(r * Mth.cos(rad), 0, r * Mth.sin(rad), velocity, 0.1f);
            pokemonEntity.level().addFreshEntity(spike);
        }
    }

    protected static AbstractPokemonSpike createSpike(Level level, LivingEntity shooter, String type) {
        if (type == null) {
            return null;
        }
        switch (type) {
            case "spikes" -> {
                PokemonSpike spike = new PokemonSpike(level, shooter);
                spike.setElementalType("ground");
                return spike;
            }
            case "toxic_spikes" -> {
                PokemonSpike spike = new PokemonSpike(level, shooter);
                spike.setElementalType("poison");
                return spike;
            }
            case "stealth_rock" -> {
                PokemonFloatingSpike spike = new PokemonFloatingSpike(level, shooter);
                spike.setElementalType("rock");
                return spike;
            }
            case "sticky_web" -> {
                PokemonStickyWeb spike = new PokemonStickyWeb(level, shooter);
                spike.setElementalType("bug");
                return spike;
            }
        }
        return null;
    }

    public static void pokemonExplode(PokemonEntity entity, Level level) {
        if (!level.isClientSide) {
            FOFExplosion explosion = FOFExplosion.createExplosion(entity, entity, entity.getX(), entity.getY(), entity.getZ(), true, false);
            if (explosion != null) {
                explosion.explode();
                explosion.finalizeExplosion();
            } else {
                CobblemonFightOrFlight.LOGGER.warn("Failed to create the explosion");
            }
        }
    }

    public static void dealAoEDamage(PokemonEntity pokemonEntity, Entity centerEntity, boolean shouldHurtAlly, boolean decreaseOverDistance, boolean hasDirectContact) {
        if (pokemonEntity == null) {
            return;
        }
        Move move = PokemonUtils.getMove(pokemonEntity);
        if (move == null) {
            CobblemonFightOrFlight.LOGGER.warn("No move for aoe.");
            return;
        }
        double radius = getAoERadius(pokemonEntity, move);
        //CobblemonFightOrFlight.LOGGER.info(Double.toString(radius));
        List<LivingEntity> list = centerEntity.level().getEntitiesOfClass(LivingEntity.class, centerEntity.getBoundingBox().inflate(radius - centerEntity.getBbWidth() / 2));
        Iterator<LivingEntity> it = list.iterator();
        applySFX(pokemonEntity.level(), move, pokemonEntity.blockPosition());
        while (true) {
            LivingEntity livingEntity;
            do {
                if (!it.hasNext()) {
                    return;
                }
                livingEntity = it.next();
            } while (centerEntity.distanceTo(livingEntity) > CobblemonFightOrFlight.moveConfig().max_AoE_radius);
            if (livingEntity == pokemonEntity || !(shouldHurtAlly && shouldHurtAllyMob(pokemonEntity, livingEntity))) {
                continue;
            }
            float dmgMultiplier;
            if (decreaseOverDistance) {
                float distance = centerEntity.distanceTo(livingEntity);
                if (distance < CobblemonFightOrFlight.moveConfig().min_AoE_radius) {
                    dmgMultiplier = 1.0f;
                } else {
                    //TODO unfinished
                    double maxR = radius - CobblemonFightOrFlight.moveConfig().min_AoE_radius;
                    double rd = distance - CobblemonFightOrFlight.moveConfig().min_AoE_radius;
                    dmgMultiplier = (float) Mth.lerp(rd / maxR, CobblemonFightOrFlight.moveConfig().min_AoE_damage_multiplier, 1f);//Will be replaced when I have enough free time
                }
            } else {
                dmgMultiplier = 1f;
            }
            var dmgSource = hasDirectContact ? centerEntity.damageSources().mobAttack(pokemonEntity) : centerEntity.damageSources().indirectMagic(pokemonEntity, pokemonEntity);
            float damage = calculatePokemonDamage(pokemonEntity, livingEntity, move) * dmgMultiplier;
            boolean bl = livingEntity.hurt(dmgSource, damage);
            if (bl) {
                PokemonUtils.setHurtByPlayer(pokemonEntity, livingEntity);
                applyOnHitVisualEffect(pokemonEntity, livingEntity, move);
                makeTypeEffectParticle(10, livingEntity, modifyElementalTypeByAbility(pokemonEntity, move).getName());
                applyPostEffect(pokemonEntity, livingEntity, move, true, damage);
                AbilityTriggerManager.onMoveHit(pokemonEntity, livingEntity, modifyElementalTypeByAbility(pokemonEntity, move).getName(), move.getName(), true);
            }
        }
    }

    public static void dealAoEDamage(PokemonEntity pokemonEntity, Entity centerEntity, boolean shouldHurtAlly, boolean hasDirectContact) {
        if (pokemonEntity != null) {
            Move move = PokemonUtils.getMove(pokemonEntity);
            if (move != null) {
                dealAoEDamage(pokemonEntity, centerEntity, shouldHurtAlly, true, hasDirectContact);
            } else {
                CobblemonFightOrFlight.LOGGER.warn("[FOF]:Failed to get move for aoe damage");
            }
        }
    }

    public static void pokemonEntityDecreaseHealth(PokemonEntity pokemonEntity, float value) {
        Pokemon pokemon = pokemonEntity.getPokemon();
        float curHealth = pokemonEntity.getHealth();
        float health = curHealth - value;
        if (health > 0) {
            pokemonEntity.setHealth(curHealth);
        } else {
            pokemonEntity.setHealth(0);
        }
        PokemonUtils.entityHpToPokemonHp(pokemonEntity, value, false);
        if (pokemonEntity.getHealth() == 0f) {
            pokemon.setCurrentHealth(0);
        }
    }

    public static void pokemonRecoilSelf(PokemonEntity pokemonEntity, float percent) {
        if (pokemonEntity == null) {
            return;
        }
        float maxHealth = pokemonEntity.getMaxHealth();
        pokemonEntityDecreaseHealth(pokemonEntity, maxHealth * percent);
    }

    public static float getAoERadius(PokemonEntity entity, Move move) {
        Pokemon pokemon = entity.getPokemon();
        boolean isSpecial = PokemonUtils.isSpecialMove(move);
        int stat = isSpecial ? pokemon.getSpecialAttack() : pokemon.getAttack();
        int requiredStat = isSpecial ? CobblemonFightOrFlight.commonConfig().maximum_special_attack_stat : CobblemonFightOrFlight.commonConfig().maximum_attack_stat;
        return Math.min(Mth.lerp(((float) stat) / requiredStat, CobblemonFightOrFlight.moveConfig().min_AoE_radius, CobblemonFightOrFlight.moveConfig().max_AoE_radius), CobblemonFightOrFlight.moveConfig().max_AoE_radius);
    }

    public static int getAttackTime(PokemonEntity pokemonEntity) {
        return ((PokemonInterface) pokemonEntity).getAttackTime();
    }

    public static int calculateAttackTime(PokemonEntity pokemonEntity, double distance) {
        if (pokemonEntity == null) {
            return 0;
        }
        boolean isMelee = PokemonUtils.shouldMelee(pokemonEntity);
        float attackSpeedModifier = Math.max(0.1f, 1 - pokemonEntity.getSpeed() / CobblemonFightOrFlight.commonConfig().speed_stat_limit);
        float f = (isMelee ? 0.2f : (float) Math.sqrt(distance) / PokemonUtils.getAttackRadius()) * attackSpeedModifier;
        if (isMelee) {
            return Mth.floor(20 * Mth.lerp(f, CobblemonFightOrFlight.commonConfig().minimum_melee_attack_interval, CobblemonFightOrFlight.commonConfig().maximum_melee_attack_interval));
        } else {
            return Mth.floor(20 * Mth.lerp(f, CobblemonFightOrFlight.commonConfig().minimum_ranged_attack_interval, CobblemonFightOrFlight.commonConfig().maximum_ranged_attack_interval));
        }
    }

    public static void refreshAttackTime(PokemonEntity pokemonEntity, int attackTime) {
        ((PokemonInterface) pokemonEntity).setAttackTime(attackTime);
        ((PokemonInterface) pokemonEntity).setMaxAttackTime(attackTime);
    }

    public static void resetAttackTime(PokemonEntity pokemonEntity, double distance) {
        int attackTime = calculateAttackTime(pokemonEntity, distance);
        refreshAttackTime(pokemonEntity, attackTime);
    }

    public static int calculateMoveDuration(PokemonEntity pokemonEntity, double distance) {
        if (pokemonEntity == null) {
            return 0;
        }

        return CobblemonFightOrFlight.commonConfig().base_move_duration;
    }

    public static void refreshMoveDuration(PokemonEntity pokemonEntity, int moveDuration) {
        ((PokemonInterface) pokemonEntity).setMoveDuration(moveDuration);
        ((PokemonInterface) pokemonEntity).setMoveDurationOriginal(moveDuration);
    }

    public static void resetMoveDuration(PokemonEntity pokemonEntity, double distance) {
        int moveDuration = calculateMoveDuration(pokemonEntity, distance);
        refreshMoveDuration(pokemonEntity, moveDuration);
    }

    public static void doublePokemonAttackTime(PokemonEntity pokemonEntity) {
        if (PokemonUtils.getTarget(pokemonEntity) != null) {
            int originalAttackTime = ((PokemonInterface) pokemonEntity).getMaxAttackTime();
            refreshAttackTime(pokemonEntity, originalAttackTime * 2);
            int newMoveDuration = ((PokemonInterface) pokemonEntity).getMoveDurationOriginal() * 2;
            refreshMoveDuration(pokemonEntity, newMoveDuration);
        }
    }

    public static double getChargeContactGap(PokemonEntity pokemonEntity, Entity target) {
        return (pokemonEntity.getBbWidth() + target.getBbWidth()) * 0.5 + 0.15;
    }

    public static double getHorizontalDistance(Entity from, Entity to) {
        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    public static Vec3 getChargeDirection(PokemonEntity pokemonEntity, LivingEntity target) {
        double dx = target.getX() - pokemonEntity.getX();
        double dz = target.getZ() - pokemonEntity.getZ();
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 1.0E-4) {
            Vec3 look = pokemonEntity.getLookAngle();
            double lookLength = Math.sqrt(look.x * look.x + look.z * look.z);
            return lookLength < 1.0E-4 ? new Vec3(0.0, 0.0, 1.0) : new Vec3(look.x / lookLength, 0.0, look.z / lookLength);
        }
        return new Vec3(dx / length, 0.0, dz / length);
    }

    public static double getNaturalChargeTravel(PokemonEntity pokemonEntity, LivingEntity target) {
        return Math.min(CobblemonFightOrFlight.moveConfig().charge_distance, getHorizontalDistance(pokemonEntity, target) - getChargeContactGap(pokemonEntity, target));
    }

    public static double getChargeTravel(PokemonEntity pokemonEntity, LivingEntity target) {
        double naturalTravel = getNaturalChargeTravel(pokemonEntity, target);
        double minimum = Math.min(Math.max(0.0f, CobblemonFightOrFlight.moveConfig().min_charge_distance), CobblemonFightOrFlight.moveConfig().charge_distance);
        return Math.max(naturalTravel, minimum);
    }

    /**
     * True when the minimum charge distance raised the travel, i.e. the charge will pass the target instead of
     * stopping in front of it.
     */
    public static boolean isMinChargeForced(PokemonEntity pokemonEntity, LivingEntity target) {
        return getChargeTravel(pokemonEntity, target) > getNaturalChargeTravel(pokemonEntity, target) + 1.0E-4;
    }

    /**
     * Checks that the target can be reached by a charge. The corridor must be clear enough and the charge must
     * really cover the distance to the target, otherwise a blocked charge would turn into a long range hit.
     */
    public static boolean canChargeToTarget(PokemonEntity pokemonEntity, LivingEntity target) {
        if (pokemonEntity == null || target == null || pokemonEntity.level().isClientSide) {
            return false;
        }
        if (((PokemonInterface) pokemonEntity).isCharging()) {
            return false;
        }
        double horizontal = getHorizontalDistance(pokemonEntity, target);
        double contactGap = getChargeContactGap(pokemonEntity, target);
        if (horizontal > CobblemonFightOrFlight.moveConfig().charge_distance + contactGap) {
            return false;
        }
        double travel = getChargeTravel(pokemonEntity, target);
        if (travel <= 0.01) {
            return false;
        }
        Vec3 start = pokemonEntity.position().add(0.0, pokemonEntity.getBbHeight() * 0.5, 0.0);
        Vec3 end = start.add(getChargeDirection(pokemonEntity, target).scale(travel));
        BlockHitResult hitResult = pokemonEntity.level().clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, pokemonEntity));
        if (hitResult.getType() == HitResult.Type.BLOCK) {
            double blockedTravel = start.distanceTo(hitResult.getLocation()) - pokemonEntity.getBbWidth() * 0.5;
            return blockedTravel >= travel - 0.75;
        }
        return true;
    }

    public static boolean startChargeAttack(PokemonEntity pokemonEntity, LivingEntity target, Move move) {
        if (!canChargeToTarget(pokemonEntity, target)) {
            return false;
        }
        double travel = getChargeTravel(pokemonEntity, target);
        double naturalTravel = getNaturalChargeTravel(pokemonEntity, target);
        if (travel <= 0.05) {
            return false;
        }
        //When the minimum distance raised the travel, the Pokemon keeps going and passes the target.
        boolean passTarget = travel > naturalTravel + 1.0E-4;
        int fullTicks = Math.max(1, CobblemonFightOrFlight.moveConfig().charge_ticks);
        double speed = Math.max(0.05, CobblemonFightOrFlight.moveConfig().charge_distance / fullTicks);
        int ticks = Math.max(1, Math.min(fullTicks, Mth.ceil(travel / speed)));
        //Keep the move "in use" for the whole charge so the attack cooldown does not start ticking mid-charge.
        //Use the actual charge length: a short charge should not leave the charge slowdown running behind it.
        refreshMoveDuration(pokemonEntity, ticks);
        ((PokemonInterface) pokemonEntity).startCharge(getChargeDirection(pokemonEntity, target), travel, ticks, target, move, passTarget);
        return true;
    }

    public record ChargeHitResult(boolean hitAny, boolean onceEffectsApplied) {
    }

    /**
     * Damages every target inside the charge hit box for the movement of one tick. A target is only hit once
     * per charge, and the recoil/draining/switch part of the post effect is applied at most once.
     */
    public static ChargeHitResult applyChargeDamage(PokemonEntity pokemonEntity, Vec3 from, Vec3 to, Vec3 direction, Move move, Set<UUID> alreadyHit, boolean onceEffectsPending) {
        if (pokemonEntity == null || move == null || pokemonEntity.level().isClientSide) {
            return new ChargeHitResult(false, false);
        }
        float radius = PokemonUtils.getChargeHitRadius(pokemonEntity, move);
        float height = PokemonUtils.getChargeHitHeight(pokemonEntity, move);
        double feetY = pokemonEntity.getY();
        AABB searchArea = new AABB(
                Math.min(from.x, to.x) - radius - 2.0,
                feetY - 0.5,
                Math.min(from.z, to.z) - radius - 2.0,
                Math.max(from.x, to.x) + radius + 2.0,
                feetY + height,
                Math.max(from.z, to.z) + radius + 2.0);
        List<LivingEntity> candidates = pokemonEntity.level().getEntitiesOfClass(LivingEntity.class, searchArea);
        LivingEntity firstVictim = null;
        boolean onceApplied = false;
        for (LivingEntity victim : candidates) {
            if (!pokemonEntity.isAlive() || pokemonEntity.isRemoved()) {
                break;
            }
            if (victim == pokemonEntity || !victim.isAlive() || victim.isSpectator() || alreadyHit.contains(victim.getUUID())) {
                continue;
            }
            if (!shouldHurtAllyMob(pokemonEntity, victim)) {
                continue;
            }
            double closest = distanceToSegmentXZ(victim.getX(), victim.getZ(), from.x, from.z, to.x, to.z);
            if (closest > radius + victim.getBbWidth() * 0.5) {
                continue;
            }
            if (victim.getBoundingBox().maxY < feetY - 0.5 || victim.getBoundingBox().minY > feetY + height) {
                continue;
            }
            float damage = calculatePokemonDamage(pokemonEntity, victim, move) * CobblemonFightOrFlight.moveConfig().charge_damage_multiplier;
            if (damage <= 0.0f) {
                continue;
            }
            boolean hurt = victim.hurt(pokemonEntity.level().damageSources().mobAttack(pokemonEntity), damage);
            alreadyHit.add(victim.getUUID());
            if (!hurt) {
                continue;
            }
            if (firstVictim == null) {
                firstVictim = victim;
            }
            PokemonUtils.setHurtByPlayer(pokemonEntity, victim);
            AbilityTriggerManager.onMoveHit(pokemonEntity, victim, modifyElementalTypeByAbility(pokemonEntity, move).getName(), move.getName(), true);
            pokemonEntity.setLastHurtMob(victim);
            applyOnHitVisualEffect(pokemonEntity, victim, move);
            makeTypeEffectParticle(10, victim, modifyElementalTypeByAbility(pokemonEntity, move).getName());
            victim.knockback(0.5, -direction.x, -direction.z);
            if (onceEffectsPending && !onceApplied) {
                //Recoil, draining, switch moves and Shell Bell only trigger once per charge.
                applyPostEffect(pokemonEntity, victim, move, true, damage);
                onceApplied = true;
            } else {
                if (CobblemonFightOrFlight.commonConfig().activate_type_effect) {
                    applyTypeEffect(pokemonEntity, victim, modifyElementalTypeByAbility(pokemonEntity, move).getName());
                }
                List<MoveData> dataList = MoveData.moveData.get(move.getName());
                if (canUseMove(pokemonEntity) && dataList != null) {
                    for (MoveData data : dataList) {
                        if (data.isOnHit()) {
                            data.invoke(pokemonEntity, victim);
                        }
                    }
                }
            }
        }
        return new ChargeHitResult(firstVictim != null, onceApplied);
    }

    /**
     * Spawns a cloud of type-coloured particles inside the current charge hit box, so the range is visible.
     */
    public static void spawnChargeHitParticles(PokemonEntity pokemonEntity, Move move) {
        if (move == null || !(pokemonEntity.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        float radius = PokemonUtils.getChargeHitRadius(pokemonEntity, move);
        float height = PokemonUtils.getChargeHitHeight(pokemonEntity, move);
        SimpleParticleType particle = getParticleFromType(modifyElementalTypeByAbility(pokemonEntity, move).getName());
        int count = Mth.clamp((int) (8.0f + radius * 10.0f + height * 4.0f), 8, 48);
        serverLevel.sendParticles(particle,
                pokemonEntity.getX(),
                pokemonEntity.getY() + height * 0.5,
                pokemonEntity.getZ(),
                count,
                radius,
                height * 0.45,
                radius,
                0.0);
    }

    private static double distanceToSegmentXZ(double px, double pz, double ax, double az, double bx, double bz) {
        double dx = bx - ax;
        double dz = bz - az;
        double lengthSqr = dx * dx + dz * dz;
        if (lengthSqr < 1.0E-8) {
            return Math.sqrt((px - ax) * (px - ax) + (pz - az) * (pz - az));
        }
        double t = ((px - ax) * dx + (pz - az) * dz) / lengthSqr;
        t = Math.max(0.0, Math.min(1.0, t));
        double cx = ax + dx * t;
        double cz = az + dz * t;
        return Math.sqrt((px - cx) * (px - cx) + (pz - cz) * (pz - cz));
    }

    /**
     *
     * @param pokemonEntity The Pokemon that is using melee attack
     * @param hurtTarget    The target that will be attacked
     * @return If the Pokemon has finished the attack and dealt damage.
     */
    public static boolean pokemonAttack(PokemonEntity pokemonEntity, Entity hurtTarget) {
        Pokemon pokemon = pokemonEntity.getPokemon();
        float hurtDamage;
        float hurtKnockback = 1f;
        Move move = PokemonUtils.getMeleeMove(pokemonEntity);
        if (move != null) {
            traceOnce("enter:" + move.getName(), "pokemonAttack enter: move={} tick={} target={}",
                    move.getName(), pokemonEntity.tickCount, hurtTarget.getId());
        }
        if (canUseMove(pokemonEntity) && move != null) {
            if (PokemonUtils.isActiveChargeMove(move) && hurtTarget instanceof LivingEntity livingTarget
                    && (!pokemonEntity.isWithinMeleeAttackRange(livingTarget) || isMinChargeForced(pokemonEntity, livingTarget))) {
                if (startChargeAttack(pokemonEntity, livingTarget, move)) {
                    PokemonUtils.updateMoveEvolutionProgress(pokemon, move.getTemplate());
                    applyOnUseEffect(pokemonEntity, livingTarget, move);
                    applySFX(pokemonEntity.level(), move, pokemonEntity.blockPosition());
                    return true;
                }
                if (!pokemonEntity.isWithinMeleeAttackRange(livingTarget)) {
                    //The corridor is blocked and the target is out of melee reach: the charge whiffs.
                    return false;
                }
            }
            boolean b1 = PokemonUtils.isExplosiveMove(move.getName());
            if (b1) {
                hurtDamage = 0f;
            } else {
                hurtDamage = calculatePokemonDamage(pokemonEntity, hurtTarget, move);
            }
            if (hurtTarget instanceof LivingEntity livingEntity) {
                makeTypeEffectParticle(10, livingEntity, modifyElementalTypeByAbility(pokemonEntity, move).getName());
                PokemonUtils.updateMoveEvolutionProgress(pokemon, move.getTemplate());
                if (canUseMove(pokemonEntity) && CobblemonFightOrFlight.commonConfig().activate_move_effect) {
                    applyOnUseEffect(pokemonEntity, livingEntity, move);
                }
            }
        } else {
            if (CobblemonFightOrFlight.commonConfig().activate_type_effect) {
                applyTypeEffect(pokemonEntity, hurtTarget);
            }
            makeTypeEffectParticle(6, hurtTarget, pokemonEntity.getPokemon().getPrimaryType().getName());
            hurtDamage = calculatePokemonDamage(pokemonEntity, hurtTarget, false);
        }
        applyOnHitVisualEffect(pokemonEntity, hurtTarget, move);
        applySFX(pokemonEntity.level(), move, pokemonEntity.blockPosition());
        PokemonUtils.setHurtByPlayer(pokemonEntity, hurtTarget);

        boolean flag = hurtTarget.hurt(pokemonEntity.level().damageSources().mobAttack(pokemonEntity), hurtDamage);
        if (flag) {
            if (hurtTarget instanceof LivingEntity livingEntity) {
                AbilityTriggerManager.onMoveHit(pokemonEntity, livingEntity, resolvedMoveTypeName(pokemonEntity, move), move == null ? "" : move.getName(), true);
                if (CobblemonFightOrFlight.commonConfig().activate_type_effect) {
                    pokemonEntity.setDeltaMovement(pokemonEntity.getDeltaMovement().multiply(0.6D, 1.0D, 0.6D));
                }
                if (canUseMove(pokemonEntity) && CobblemonFightOrFlight.commonConfig().activate_move_effect) {
                    applyPostEffect(pokemonEntity, livingEntity, move, true, hurtDamage);
                }
                livingEntity.knockback(CobblemonFightOrFlight.commonConfig().activate_type_effect ? hurtKnockback * 0.5F : 0.5F, Mth.sin(pokemonEntity.getYRot() * ((float) Math.PI / 180F)), -Mth.cos(pokemonEntity.getYRot() * ((float) Math.PI / 180F)));
            }

            pokemonEntity.setLastHurtMob(hurtTarget);
        }
        return flag;
    }

    /**
     *
     * @param pokemonEntity
     * @return If the Pokemon has the right to use move.
     */
    public static boolean canUseMove(PokemonEntity pokemonEntity) {
        if (pokemonEntity.getOwner() != null) {
            return true;
        }
        if (CobblemonFightOrFlight.commonConfig().wild_alpha_can_use_move && PokemonUtils.isAlpha(pokemonEntity)) {
            return true;
        }
        return CobblemonFightOrFlight.commonConfig().wild_pokemon_can_use_move;
    }

    /**
     *
     * @param pokemonEntity The attacker
     * @param target        The target that might be hurt
     * @return If the Pokemon should hurt the target
     */
    public static boolean shouldHurtAllyMob(PokemonEntity pokemonEntity, LivingEntity target) {
        if (pokemonEntity == null || target == null) {
            return true;
        }
        boolean b = false;
        if (pokemonEntity.getOwner() instanceof Player owner) {
            if (CobblemonFightOrFlight.commonConfig().pvp_immunity) {
                b = target instanceof Player;
            }
            if (CobblemonFightOrFlight.commonConfig().friendly_fire_immunity_team) {
                b = b || FOFUtils.teamCheck(pokemonEntity, target);
            }
            if (CobblemonFightOrFlight.commonConfig().friendly_fire_immunity_owner) {
                b = b || owner.equals(target);
                if (target instanceof TamableAnimal tar) {
                    b = b || owner.equals(tar.getOwner());
                }
            }
            return !b;
        }
        return true;
    }

    /**
     *
     * @param pokemonEntity The Pokemon that was attacked
     * @param attacker      The attacker
     * @return If the Pokemon should be hurt by this attack.
     */
    public static boolean shouldBeHurtByAllyMob(PokemonEntity pokemonEntity, LivingEntity attacker) {
        if (pokemonEntity == null || attacker == null) {
            return true;
        }
        if (pokemonEntity.getOwner() instanceof Player owner) {
            if (CobblemonFightOrFlight.commonConfig().pvp_immunity && attacker instanceof Player) {
                return false;
            }
            if (CobblemonFightOrFlight.commonConfig().friendly_fire_immunity_owner && owner.equals(attacker)) {
                return false;
            }
            if (CobblemonFightOrFlight.commonConfig().friendly_fire_immunity_team && FOFUtils.teamCheck(pokemonEntity, attacker)) {
                return false;
            }
        }
        return true;
    }

    public static int getFactionCode(PokemonEntity pokemonEntity, ServerPlayer player) {
        if (player == null || pokemonEntity == null) {
            return 0;
        }
        if (player.equals(pokemonEntity.getOwner())) {
            return 1;
        }
        LivingEntity pokemonTarget = pokemonEntity.getTarget();
        if (player.equals(pokemonTarget) || (pokemonTarget instanceof TamableAnimal tamableAnimal && player.equals(tamableAnimal.getOwner()))) {
            return 2;
        }
        if (pokemonEntity.getPokemon().isAlpha()) {
            return 3;
        }
        return 0;
    }

    //It is only used by range attack currently, so moves like Population Bomb and Triple Axel is not listed here.
    public static int calculateAttackNumber(PokemonEntity pokemonEntity, String moveName) {
        boolean isSkillLink = PokemonUtils.abilityIs(pokemonEntity, "skilllink");
        boolean hasLoadedDice = PokemonUtils.getHeldItem(pokemonEntity).is(CobblemonItems.LOADED_DICE);
        if (isSkillLink) {
            return 5;
        }
        if (hasLoadedDice) {
            return pokemonEntity.getRandom().nextIntBetweenInclusive(4, 5);
        }
        return pokemonEntity.getRandom().nextIntBetweenInclusive(2, 5);
    }

    public static boolean isUsingRecoilMove(String moveName) {
        boolean b1 = Arrays.stream(CobblemonFightOrFlight.moveConfig().recoil_moves_25damage).toList().contains(moveName);
        boolean b2 = Arrays.stream(CobblemonFightOrFlight.moveConfig().recoil_moves_33damage).toList().contains(moveName);
        boolean b3 = Arrays.stream(CobblemonFightOrFlight.moveConfig().recoil_moves_50damage).toList().contains(moveName);
        return b1 || b2 || b3;
    }

    public static boolean shouldTakeRecoilDamage(PokemonEntity pokemonEntity) {
        return !PokemonUtils.abilityIs(pokemonEntity, "magicguard") && !PokemonUtils.abilityIs(pokemonEntity, "rockhead");
    }
}
