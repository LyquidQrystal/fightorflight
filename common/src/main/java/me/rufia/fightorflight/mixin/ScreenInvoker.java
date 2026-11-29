package me.rufia.fightorflight.mixin;

import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Gives the config screens access to {@code Screen#addRenderableWidget}, which is protected and
 * therefore cannot be called on someone else's Screen instance.
 */
@Mixin(Screen.class)
public interface ScreenInvoker {

    @Invoker("addRenderableWidget")
    GuiEventListener fof$addRenderableWidget(GuiEventListener widget);
}
