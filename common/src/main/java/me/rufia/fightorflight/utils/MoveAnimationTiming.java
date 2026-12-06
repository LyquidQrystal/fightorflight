package me.rufia.fightorflight.utils;

import com.bedrockk.molang.runtime.MoLangRuntime;
import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.molang.ExpressionLike;
import com.cobblemon.mod.common.api.moves.animations.ActionEffectTimeline;
import com.cobblemon.mod.common.api.moves.animations.ActionEffects;
import com.cobblemon.mod.common.api.moves.animations.keyframes.ActionEffectKeyframe;
import com.cobblemon.mod.common.api.moves.animations.keyframes.AnimationActionEffectKeyframe;
import com.cobblemon.mod.common.api.moves.animations.keyframes.EntityMoLangActionEffectKeyframe;
import com.cobblemon.mod.common.api.moves.animations.keyframes.ParallelActionEffectKeyframe;
import com.cobblemon.mod.common.api.moves.animations.keyframes.PauseActionEffectKeyframe;
import com.cobblemon.mod.common.api.moves.animations.keyframes.SequenceActionEffectKeyframe;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import me.rufia.fightorflight.CobblemonFightOrFlight;
import net.minecraft.resources.ResourceLocation;

import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Works out, on the server, how long a move's Cobblemon action-effect timeline takes until its last animation
 * would have finished playing.
 * <p>
 * Cobblemon never tells the server when a client-side animation ends: the animation keyframe only sends
 * {@code PlayPosableAnimationPacket} and completes immediately, so {@code ActionEffectTimeline.run()}'s future
 * completes after the timeline's own pauses, not after the animation. The two numbers can differ in both
 * directions ({@code flamethrower} delays its animation by 1.25s, so the animation outlives the timeline;
 * {@code aerialace} runs a 2.58s animation inside a 3.15s timeline). This class rebuilds the missing number from
 * data the server actually has: the timeline object from Cobblemon's server-side {@code ActionEffects} registry,
 * plus the {@code animation_length} of the referenced animation read out of the Cobblemon jar on the classpath.
 * <p>
 * Limits: only the animations Cobblemon ships under {@code generic/animations/moves} (19 of the 135 move
 * timelines) can be measured this way. Every other move resolves its animation names against the species model on
 * the client, whose length the server does not have, so those fall back to the timeline's own duration.
 */
public final class MoveAnimationTiming {
    private static final String MOVE_ANIMATION_DIR = "assets/cobblemon/bedrock/generic/animations/moves/";
    private static final String ANIMATION_PREFIX = "animation.";

    private static final MoLangRuntime RUNTIME = new MoLangRuntime();
    private static final java.util.regex.Pattern BEDROCK_STATEFUL =
            java.util.regex.Pattern.compile("bedrock_stateful\\(\\s*'([^']+)'\\s*(?:,\\s*'([^']+)')?");
    private static final Map<String, Optional<Double>> ANIMATION_LENGTHS = new ConcurrentHashMap<>();

    private MoveAnimationTiming() {
    }

    /**
     * @param timelineSeconds   when the timeline's own keyframe chain finishes (sum of its pauses)
     * @param animationSeconds  when the last animation keyframe would finish, 0 when nothing could be measured
     * @param animationNames    the measured animation names, for the command output
     */
    public record Result(String moveName, ResourceLocation timelineId, int keyframes, float timelineSeconds,
                         float animationSeconds, List<String> animationNames, boolean stateful) {
        /**
         * Server-side delay between the cast and "the animation is done". Falls back to the timeline duration
         * when no animation length could be measured.
         */
        public float hitDelaySeconds() {
            return animationSeconds > 0.0f ? animationSeconds : timelineSeconds;
        }

        public boolean measured() {
            return animationSeconds > 0.0f;
        }

        /**
         * True when there is something worth waiting for: either a measured animation length, or a stateful
         * {@code q.play_animation(...)} keyframe whose animation the client will play (its length is species
         * dependent, so the timeline duration is the best available estimate).
         */
        public boolean shouldDelayHit() {
            return measured() || stateful;
        }
    }

    /**
     * @return the move's cobblemon timeline, or {@code null} when the server has no entry for it
     */
    public static ActionEffectTimeline findTimeline(String moveName) {
        if (moveName == null || moveName.isEmpty()) {
            return null;
        }
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(CobblemonFightOrFlight.COBBLEMON_MOD_ID, moveName.toLowerCase(java.util.Locale.ROOT));
        return lookupTimeline(id);
    }

    public static Result resolve(String moveName) {
        if (moveName == null || moveName.isEmpty()) {
            return new Result(String.valueOf(moveName), null, 0, 0.0f, 0.0f, List.of(), false);
        }
        String normalized = moveName.toLowerCase(java.util.Locale.ROOT);
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(CobblemonFightOrFlight.COBBLEMON_MOD_ID, normalized);
        ActionEffectTimeline timeline = lookupTimeline(id);
        if (timeline == null) {
            return new Result(moveName, null, 0, 0.0f, 0.0f, List.of(), false);
        }
        Cursor cursor = new Cursor();
        List<String> measuredAnimations = new ArrayList<>();
        walk(timeline.getTimeline(), cursor, normalized, measuredAnimations);
        return new Result(moveName, id, timeline.getTimeline().size(), cursor.time, cursor.maxAnimationEnd,
                measuredAnimations, cursor.hasStateful);
    }

    /**
     * @return how many timelines the server-side registry holds; 0 means the data pack was not loaded, which is
     * the first thing to check when nothing seems to happen
     */
    public static int registrySize() {
        try {
            return ActionEffects.INSTANCE.getActionEffects().size();
        } catch (RuntimeException e) {
            return -1;
        }
    }

    public static String describe(String moveName) {
        Result result = resolve(moveName);
        if (result.timelineId() == null) {
            return moveName + ": no cobblemon action_effect timeline";
        }
        return String.format(java.util.Locale.ROOT,
                "%s: timeline=%s keyframes=%d timelineSeconds=%.2f animationSeconds=%.2f hitDelay=%.2f measured=%s %s",
                moveName, result.timelineId(), result.keyframes(), result.timelineSeconds(),
                result.animationSeconds(), result.hitDelaySeconds(),
                result.measured(), result.animationNames());
    }

    private static ActionEffectTimeline lookupTimeline(ResourceLocation id) {
        try {
            return ActionEffects.INSTANCE.getActionEffects().get(id);
        } catch (RuntimeException e) {
            CobblemonFightOrFlight.LOGGER.warn("[FOF] could not read action effects: {}", e.toString());
            return null;
        }
    }

    private static void walk(List<ActionEffectKeyframe> frames, Cursor cursor, String moveName, List<String> measuredAnimations) {
        for (ActionEffectKeyframe frame : frames) {
            if (frame instanceof PauseActionEffectKeyframe pause) {
                cursor.time += (float) resolveSeconds(pause.getPause());
            } else if (frame instanceof AnimationActionEffectKeyframe animation) {
                float delay = animation.getDelay() == null ? 0.0f : (float) resolveSeconds(animation.getDelay());
                for (String rawName : animation.getAnimation()) {
                    // generic_move.json names the animation with molang ("q.move.name"), so substitute the move name.
                    String name = "q.move.name".equals(rawName) ? moveName : rawName;
                    if (name.startsWith("q.")) {
                        // Other molang names (q.move.damage_category) never map to a shipped animation file.
                        continue;
                    }
                    Optional<Double> length = animationLength(name);
                    if (length.isPresent()) {
                        float end = cursor.time + delay + length.get().floatValue();
                        if (end > cursor.maxAnimationEnd) {
                            cursor.maxAnimationEnd = end;
                        }
                        if (!measuredAnimations.contains(name)) {
                            measuredAnimations.add(name);
                        }
                    }
                }
            } else if (frame instanceof SequenceActionEffectKeyframe sequence) {
                walk(sequence.getKeyframes(), cursor, moveName, measuredAnimations);
            } else if (frame instanceof ParallelActionEffectKeyframe parallel) {
                // Parallel branches all start at the same instant and the slowest one decides the end.
                Cursor local = new Cursor();
                local.time = cursor.time;
                walk(parallel.getKeyframes(), local, moveName, measuredAnimations);
                cursor.maxAnimationEnd = Math.max(cursor.maxAnimationEnd, local.maxAnimationEnd);
                cursor.hasStateful |= local.hasStateful;
            } else if (frame instanceof EntityMoLangActionEffectKeyframe molang) {
                for (String expression : molang.getExpressions()) {
                    if (!expression.toLowerCase(java.util.Locale.ROOT).contains("play_animation")) {
                        continue;
                    }
                    cursor.hasStateful = true;
                    // q.play_animation(q.bedrock_stateful('bulldoze', 'actor')) — measure the real animation so the
                    // hit lands with it instead of falling back to the (much longer) timeline duration.
                    java.util.regex.Matcher matcher = BEDROCK_STATEFUL.matcher(expression);
                    while (matcher.find()) {
                        String name = matcher.group(1);
                        String variant = matcher.group(2);
                        // The target's reaction starts after the hit; it must not push the hit itself later.
                        if (variant != null && !"actor".equalsIgnoreCase(variant)) {
                            continue;
                        }
                        Optional<Double> length = animationLength(name);
                        if (length.isPresent()) {
                            // The animation starts where the keyframe sits in the timeline, so its end is
                            // cursor + length, not length alone.
                            float end = cursor.time + length.get().floatValue();
                            if (end > cursor.maxAnimationEnd) {
                                cursor.maxAnimationEnd = end;
                            }
                            if (!measuredAnimations.contains(name)) {
                                measuredAnimations.add(name);
                            }
                        }
                    }
                }
            }
            // Fork keyframes pick a branch from a molang condition; not evaluated here on purpose.
        }
    }

    private static double resolveSeconds(ExpressionLike like) {
        if (like == null) {
            return 0.0;
        }
        try {
            return like.resolveDouble(RUNTIME);
        } catch (RuntimeException e) {
            return 0.0;
        }
    }

    /**
     * @return length of the animation's motion (last keyframe), i.e. where the pose stops changing. Falls back to
     * {@code animation_length} when the file has no usable keyframe times.
     */
    public static Optional<Double> motionEndSeconds(String animationName) {
        return animationLength(animationName);
    }

    /**
     * Length of {@code assets/cobblemon/bedrock/generic/animations/moves/<name>.animation.json}. The json keys
     * are {@code animation.<name>.<variant>}, so the length is the longest variant.
     */
    private static Optional<Double> animationLength(String animationName) {
        return ANIMATION_LENGTHS.computeIfAbsent(animationName, name -> {
            URL resource = Cobblemon.class.getResource("/" + MOVE_ANIMATION_DIR + name + ".animation.json");
            if (resource == null) {
                return Optional.empty();
            }
            try (InputStream stream = resource.openStream()) {
                String json = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
                JsonObject root = JsonParser.parseString(json).getAsJsonObject();
                JsonObject animations = root.has("animations") ? root.getAsJsonObject("animations") : null;
                if (animations == null || animations.isEmpty()) {
                    return Optional.empty();
                }
                double longest = -1.0;
                for (Map.Entry<String, JsonElement> entry : animations.entrySet()) {
                    String key = entry.getKey();
                    boolean sameAnimation = animations.size() == 1
                            || key.startsWith(ANIMATION_PREFIX + name + ".")
                            || key.equals(ANIMATION_PREFIX + name);
                    if (!sameAnimation) {
                        continue;
                    }
                    JsonObject animation = entry.getValue().getAsJsonObject();
                    // animation_length includes the trailing hold where the model just sits on its last pose;
                    // the last keyframe is where the motion actually stops, which is what the hit should wait for.
                    double motionEnd = lastKeyframeTime(animation);
                    if (motionEnd <= 0.0 && animation.has("animation_length")) {
                        motionEnd = animation.get("animation_length").getAsDouble();
                    }
                    longest = Math.max(longest, motionEnd);
                }
                return longest > 0.0 ? Optional.of(longest) : Optional.empty();
            } catch (Exception e) {
                CobblemonFightOrFlight.LOGGER.warn("[FOF] could not read animation {}: {}", animationName, e.toString());
                return Optional.empty();
            }
        });
    }

    /**
     * Latest keyframe time anywhere in the animation (bones, particles, sounds). Times are the numeric keys of the
     * per-bone maps, e.g. {@code "bones": {"root_part": {"rotation": {"1.25": {...}}}}}.
     */
    private static double lastKeyframeTime(JsonElement element) {
        double last = 0.0;
        if (element == null) {
            return last;
        }
        if (element.isJsonArray()) {
            for (JsonElement child : element.getAsJsonArray()) {
                last = Math.max(last, lastKeyframeTime(child));
            }
            return last;
        }
        if (!element.isJsonObject()) {
            return last;
        }
        for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) {
            try {
                last = Math.max(last, Double.parseDouble(entry.getKey()));
            } catch (NumberFormatException ignored) {
                last = Math.max(last, lastKeyframeTime(entry.getValue()));
            }
        }
        return last;
    }

    private static final class Cursor {
        private float time;
        private float maxAnimationEnd;
        private boolean hasStateful;
    }
}