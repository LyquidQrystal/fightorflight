package me.rufia.fightorflight.utils;

import com.bedrockk.molang.runtime.MoLangRuntime;
import com.cobblemon.mod.common.api.molang.ExpressionLike;
import com.cobblemon.mod.common.api.moves.Move;
import com.cobblemon.mod.common.api.moves.animations.ActionEffectTimeline;
import com.cobblemon.mod.common.api.moves.animations.keyframes.ActionEffectKeyframe;
import com.cobblemon.mod.common.api.moves.animations.keyframes.AnimationActionEffectKeyframe;
import com.cobblemon.mod.common.api.moves.animations.keyframes.EntityMoLangActionEffectKeyframe;
import com.cobblemon.mod.common.api.moves.animations.keyframes.EntityParticlesActionEffectKeyframe;
import com.cobblemon.mod.common.api.moves.animations.keyframes.ParallelActionEffectKeyframe;
import com.cobblemon.mod.common.api.moves.animations.keyframes.PauseActionEffectKeyframe;
import com.cobblemon.mod.common.api.moves.animations.keyframes.SequenceActionEffectKeyframe;
import com.cobblemon.mod.common.api.scheduling.ServerTaskTracker;
import com.cobblemon.mod.common.entity.PosableEntity;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.net.messages.client.animation.PlayPosableAnimationPacket;
import com.cobblemon.mod.common.net.messages.client.effect.RunPosableMoLangPacket;
import com.cobblemon.mod.common.net.messages.client.effect.SpawnSnowstormEntityParticlePacket;
import kotlin.Unit;
import me.rufia.fightorflight.CobblemonFightOrFlight;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Plays a move's own Cobblemon animation on a world {@link PokemonEntity}, instead of the generic
 * {@code physical}/{@code special}/{@code status} label the mod used to send.
 * <p>
 * Two kinds of keyframes matter, and they are not interchangeable:
 * <ul>
 *     <li>{@code entity_molang} carrying {@code q.play_animation(q.bedrock_stateful('<move>', 'actor'))} — this is
 *     how Cobblemon plays a stateful move animation. It resolves against the global bedrock animation repository
 *     ({@code animation.<move>.actor}), so it works for every species, and it is executed on the client's posable
 *     runtime through {@link RunPosableMoLangPacket}, which is the packet this mod already uses for particles.</li>
 *     <li>{@code animation} with a label set such as {@code [aerialace, cut, physical]} — these names are looked up
 *     in the <em>species' own</em> animation list, so they only work for species that define them (most do not;
 *     e.g. staraptor has 16 animations and none of those three). Kept as a secondary path.</li>
 * </ul>
 * Keyframes whose {@code entityCondition} is a real battle condition ({@code q.entity.is_user == false && ...})
 * are the target's reaction and are skipped: a world entity has no "was this hit" state. Sounds and particles
 * are left to the mod's own effects so nothing doubles.
 */
public final class MoveAnimationPlayback {
    private static final int DEFAULT_VISIBILITY_RANGE = 64;
    private static final float MIN_DELAY_SECONDS = 0.01f;
    private static final String PLAY_ANIMATION = "play_animation";
    private static final java.util.regex.Pattern STATEFUL =
            java.util.regex.Pattern.compile("bedrock_stateful\\(\\s*'([^']+)'\\s*(?:,\\s*'([^']+)')?");
    private static final MoLangRuntime RUNTIME = new MoLangRuntime();
    private static final Set<String> TRACE_LOGGED = ConcurrentHashMap.newKeySet();

    private MoveAnimationPlayback() {
    }

    /**
     * Result of {@link #play}: whether an actor animation was sent, and when that animation's motion ends
     * (seconds from now), which is what the damage should wait for.
     */
    public record Result(boolean played, float actorAnimationEnd) {
    }

    /**
     * @return a result with {@code played == false} when the move has no usable actor animation, i.e. the caller
     * should fall back to the generic mode
     */
    public static Result play(PokemonEntity pokemon, Move move) {
        return play(pokemon, move, null);
    }

    /**
     * @param target the entity the move is aimed at; when given, the timeline's target-side keyframes (the ones
     *               gated on {@code q.entity.is_user == false}) are played on it as well, so the cast is not cut
     *               in half
     */
    public static Result play(PokemonEntity pokemon, Move move, Entity target) {
        if (!CobblemonFightOrFlight.visualEffectConfig().play_move_action_effect_animation) {
            return new Result(false, 0.0f);
        }
        if (move == null || pokemon.level().isClientSide) {
            return new Result(false, 0.0f);
        }
        ActionEffectTimeline timeline = MoveAnimationTiming.findTimeline(move.getName());
        if (timeline == null) {
            return new Result(false, 0.0f);
        }
        boolean[] played = {false};
        float[] actorEnd = {0.0f};
        walk(pokemon, target, timeline.getTimeline(), 0.0f, move.getName(), played, actorEnd);
        if (!played[0] && TRACE_LOGGED.add("none:" + move.getName())) {
            CobblemonFightOrFlight.LOGGER.info("[FOF] timeline for {} has no usable actor animation keyframe", move.getName());
        }
        return new Result(played[0], actorEnd[0]);
    }

    /**
     * Walks the keyframes in order, keeping the timeline's own clock: {@code pause} advances it, everything else
     * fires at the current time.
     *
     * @return the time cursor after this list
     */
    private static float walk(PokemonEntity actor, Entity target, List<ActionEffectKeyframe> frames, float cursor,
                              String moveName, boolean[] played, float[] actorEnd) {
        for (ActionEffectKeyframe frame : frames) {
            if (frame instanceof PauseActionEffectKeyframe pause) {
                cursor += resolveSeconds(pause.getPause());
                continue;
            }
            if (frame instanceof SequenceActionEffectKeyframe sequence) {
                cursor = walk(actor, target, sequence.getKeyframes(), cursor, moveName, played, actorEnd);
                continue;
            }
            if (frame instanceof ParallelActionEffectKeyframe parallel) {
                walk(actor, target, parallel.getKeyframes(), cursor, moveName, played, actorEnd);
                continue;
            }
            if (frame instanceof EntityMoLangActionEffectKeyframe molang) {
                Side side = sideOf(molang.getEntityCondition());
                Entity anchor = side == Side.ACTOR ? actor : side == Side.TARGET && target instanceof PosableEntity ? target : null;
                if (anchor == null) {
                    continue;
                }
                Set<String> expressions = new LinkedHashSet<>();
                for (String expression : molang.getExpressions()) {
                    if (expression.toLowerCase(Locale.ROOT).contains(PLAY_ANIMATION)) {
                        expressions.add(expression);
                    }
                }
                if (expressions.isEmpty()) {
                    continue;
                }
                if (side == Side.ACTOR) {
                    played[0] = true;
                    // The hit waits for this animation, so its end is measured here, where the keyframe is actually
                    // scheduled. Doing it in a second walker is what let the hit and the animation drift apart.
                    for (String expression : expressions) {
                        java.util.regex.Matcher matcher = STATEFUL.matcher(expression);
                        while (matcher.find()) {
                            String name = matcher.group(1);
                            String variant = matcher.group(2);
                            if (variant != null && !"actor".equalsIgnoreCase(variant)) {
                                continue;
                            }
                            float start = cursor;
                            MoveAnimationTiming.motionEndSeconds(name)
                                    .ifPresent(length -> actorEnd[0] = Math.max(actorEnd[0], start + length.floatValue()));
                        }
                    }
                }
                if (TRACE_LOGGED.add("molang:" + side + ":" + moveName + "@" + cursor)) {
                    CobblemonFightOrFlight.LOGGER.info("[FOF] stateful animation: side={} move={} at={}s expr={}",
                            side, moveName, cursor, expressions);
                }
                sendMolang(anchor, expressions, cursor);
                continue;
            }
            if (frame instanceof EntityParticlesActionEffectKeyframe particles) {
                Side side = sideOf(particles.getEntityCondition());
                if (side == Side.SKIP) {
                    continue;
                }
                ResourceLocation effectId = ResourceLocation.tryParse(particles.getEffect());
                Entity anchor = side == Side.ACTOR ? actor : target;
                if (effectId == null || anchor == null) {
                    continue;
                }
                float delay = cursor + resolveSeconds(particles.getDelay());
                if (anchor instanceof PosableEntity) {
                    if (TRACE_LOGGED.add("particles:" + side + ":" + moveName + "@" + delay)) {
                        CobblemonFightOrFlight.LOGGER.info("[FOF] particle keyframe: side={} move={} effect={} at={}s",
                                side, moveName, effectId, delay);
                    }
                    sendParticles(anchor, effectId, particles.getLocators(), delay);
                } else if (anchor instanceof LivingEntity living) {
                    // Players and vanilla mobs have no posable model, so the locator-based packet is dropped by the
                    // client. Fall back to a point burst at the body centre, which needs no model at all.
                    if (TRACE_LOGGED.add("particles-fallback:" + side + ":" + moveName + "@" + delay)) {
                        CobblemonFightOrFlight.LOGGER.info("[FOF] particle keyframe (position fallback): side={} move={} effect={} at={}s",
                                side, moveName, effectId, delay);
                    }
                    runAt(delay, () -> BedrockParticleUtils.spawn(living.level(), effectId.toString(),
                            BedrockParticleUtils.bodyCentre(living), 64.0D), "particles-pos", effectId);
                }
                continue;
            }
            if (frame instanceof AnimationActionEffectKeyframe) {
                // Label animations ("animation": ["firefang", "bite", "fang", "physical"]) are looked up in the
                // species' own animation list, so for most species they resolve to the generic physical/special
                // action rather than the move's animation, and their length is not knowable server side. They are
                // intentionally not played here: the caller falls back to the plain generic mode instead.
                continue;
            }
        }
        return cursor;
    }

    private enum Side {
        ACTOR,
        TARGET,
        SKIP
    }

    /**
     * The default {@code entityCondition} is {@code q.entity.is_user} (the actor). {@code is_user == false} marks
     * the target's half of the timeline; a world fight has no miss/hurt bookkeeping, so "will hit" is assumed.
     * Anything else is a battle-only condition and is skipped.
     */
    private static Side sideOf(ExpressionLike condition) {
        if (condition == null) {
            return Side.ACTOR;
        }
        String text = condition.toString().replace(" ", "").trim();
        if (text.isEmpty() || "true".equals(text) || "q.entity.is_user".equals(text)) {
            return Side.ACTOR;
        }
        // Target-side check first: "q.entity.is_user == false" is the target's half of the timeline.
        if (text.contains("is_user==false")) {
            return Side.TARGET;
        }
        // Actor conditions are often decorated with battle-only state, e.g.
        // "q.entity.is_user == true && q.missed(q.entity.uuid) == false". A world fight has no miss bookkeeping, so
        // "will hit" is assumed and the condition counts as actor.
        if (text.contains("is_user==true")) {
            return Side.ACTOR;
        }
        return Side.SKIP;
    }

    private static void sendMolang(Entity entity, Set<String> expressions, float delaySeconds) {
        runAt(delaySeconds, () -> {
            List<ServerPlayer> receivers = receivers(entity, DEFAULT_VISIBILITY_RANGE);
            if (receivers == null) {
                return;
            }
            new RunPosableMoLangPacket(entity.getId(), expressions).sendToPlayers(receivers);
            if (TRACE_LOGGED.add("sent-molang:" + expressions)) {
                CobblemonFightOrFlight.LOGGER.info("[FOF] stateful animation {} sent to {} players", expressions, receivers.size());
            }
        }, "molang", expressions);
    }

    private static void sendParticles(Entity entity, ResourceLocation effectId, List<String> locators, float delaySeconds) {
        runAt(delaySeconds, () -> {
            List<ServerPlayer> receivers = receivers(entity, DEFAULT_VISIBILITY_RANGE);
            if (receivers == null) {
                return;
            }
            new SpawnSnowstormEntityParticlePacket(effectId, entity.getId(), locators, null, List.of())
                    .sendToPlayers(receivers);
            if (TRACE_LOGGED.add("sent-particles:" + effectId)) {
                CobblemonFightOrFlight.LOGGER.info("[FOF] particle keyframe {} sent to {} players", effectId, receivers.size());
            }
        }, "particles", effectId);
    }

    /**
     * @return the players to send to, or {@code null} when the entity is gone or nobody is close enough
     */
    private static List<ServerPlayer> receivers(Entity entity, int range) {
        if (!entity.isAlive() || !(entity.level() instanceof ServerLevel level)) {
            return null;
        }
        Vec3 position = entity.position();
        List<ServerPlayer> receivers = level.getPlayers(player -> player.distanceToSqr(position) <= (double) range * range);
        return receivers.isEmpty() ? null : receivers;
    }

    private static void runAt(float delaySeconds, Runnable task, String kind, Object detail) {
        if (delaySeconds <= MIN_DELAY_SECONDS) {
            task.run();
            return;
        }
        if (TRACE_LOGGED.add("defer:" + kind + detail)) {
            CobblemonFightOrFlight.LOGGER.info("[FOF] {} animation deferred by {}s", kind, delaySeconds);
        }
        ServerTaskTracker.INSTANCE.after(delaySeconds, () -> {
            task.run();
            return Unit.INSTANCE;
        });
    }

    private static float resolveSeconds(ExpressionLike like) {
        if (like == null) {
            return 0.0f;
        }
        try {
            return (float) like.resolveDouble(RUNTIME);
        } catch (RuntimeException e) {
            return 0.0f;
        }
    }
}