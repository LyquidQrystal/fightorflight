package me.rufia.fightorflight.command;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import me.rufia.fightorflight.CobblemonFightOrFlight;
import me.rufia.fightorflight.utils.MoveAnimationTiming;
import me.rufia.fightorflight.utils.PokemonUtils;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * Prints what {@link MoveAnimationTiming} works out for a move: the timeline duration, the measured animation
 * length and the resulting hit delay. With no argument it dumps the state that explains a missing delay: the
 * config flag, the size of the server-side timeline registry, and the current move of every Pokemon nearby.
 */
public final class FOFAnimationTimingCommand {
    private FOFAnimationTimingCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("fofanimtime")
                .requires(source -> source.hasPermission(2))
                .executes(context -> reportState(context.getSource()))
                .then(Commands.argument("move", StringArgumentType.word())
                        .executes(context -> {
                            CommandSourceStack source = context.getSource();
                            source.sendSystemMessage(Component.literal(
                                    MoveAnimationTiming.describe(StringArgumentType.getString(context, "move"))));
                            return 1;
                        })));
    }

    private static int reportState(CommandSourceStack source) {
        source.sendSystemMessage(Component.literal("delay_melee_hit_until_animation_end = "
                + CobblemonFightOrFlight.visualEffectConfig().delay_melee_hit_until_animation_end));
        source.sendSystemMessage(Component.literal("play_move_action_effect_animation = "
                + CobblemonFightOrFlight.visualEffectConfig().play_move_action_effect_animation));
        source.sendSystemMessage(Component.literal("server-side action_effects registry size = "
                + MoveAnimationTiming.registrySize()));

        List<PokemonEntity> nearby = source.getLevel().getEntitiesOfClass(PokemonEntity.class,
                AABB.ofSize(source.getPosition(), 32.0, 32.0, 32.0));
        if (nearby.isEmpty()) {
            source.sendSystemMessage(Component.literal("no pokemon within 32 blocks"));
            return 1;
        }
        for (PokemonEntity pokemon : nearby.stream().limit(6).toList()) {
            String moveName = PokemonUtils.getCurrentMoveName(pokemon);
            source.sendSystemMessage(Component.literal(
                    pokemon.getName().getString() + " [" + moveName + "] " + MoveAnimationTiming.describe(moveName)));
        }
        return nearby.size();
    }
}