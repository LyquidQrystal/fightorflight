package me.rufia.fightorflight.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import me.rufia.fightorflight.utils.BedrockParticleUtils;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.Collection;

/**
 * Debug command for the Cobblemon bedrock particle bridge, e.g.
 * {@code /fofparticle thunder_target} or {@code /fofparticle cobblemon:heal_sparkles @e[type=cobblemon:pokemon,limit=1]}.
 * <p>
 * The effect id comes from the {@code identifier} field inside Cobblemon's
 * {@code assets/cobblemon/bedrock/particles/**}{@code .particle.json} files; ids are flat, so the folder name is
 * not part of the id.
 */
public final class FOFParticleCommand {
    private FOFParticleCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("fofparticle")
                .requires(source -> source.hasPermission(2))
                .then(Commands.argument("effect", ResourceLocationArgument.id())
                        .executes(context -> spawnAtSource(context, context.getSource().getPosition()))
                        .then(Commands.argument("targets", EntityArgument.entities())
                                .executes(FOFParticleCommand::spawnAtEntities))));
    }

    private static int spawnAtSource(CommandContext<CommandSourceStack> context, Vec3 fallback) {
        CommandSourceStack source = context.getSource();
        ResourceLocation effect = ResourceLocationArgument.getId(context, "effect");
        Vec3 position = source.getEntity() instanceof Entity entity
                ? BedrockParticleUtils.bodyCentre(entity)
                : fallback;
        boolean sent = BedrockParticleUtils.spawn(source.getLevel(), effect.toString(), position);
        if (!sent) {
            source.sendFailure(Component.literal("Could not spawn bedrock particle " + effect));
            return 0;
        }
        return 1;
    }

    private static int spawnAtEntities(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerLevel level = source.getLevel();
        ResourceLocation effect = ResourceLocationArgument.getId(context, "effect");
        Collection<? extends Entity> targets = EntityArgument.getEntities(context, "targets");
        int spawned = 0;
        for (Entity target : targets) {
            if (BedrockParticleUtils.spawnAtEntity(level, effect.toString(), target)) {
                spawned++;
            }
        }
        if (spawned == 0) {
            source.sendFailure(Component.literal("Could not spawn bedrock particle " + effect));
            return 0;
        }
        return spawned;
    }
}