package me.rufia.fightorflight.client.config;

import me.rufia.fightorflight.mixin.ScreenInvoker;
import me.shedaniel.clothconfig2.gui.AbstractConfigScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Adds the third footer button the config screens need: "Cancel" is only clickable while nothing was
 * edited, once there are edits it is greyed out and the player has to pick "Discard changes" or
 * "Save and exit". Cloth itself only ships the latter two, and relabels its cancel button between
 * "Cancel" and "Cancel and discard", so the labels and enabled states are enforced here every tick.
 */
public final class ConfigFooter {

    private static final int BUTTON_WIDTH = 100;
    private static ConfigFooter active;

    private final Screen screen;
    private final AbstractConfigScreen clothScreen;
    private final Button cancelButton;
    private AbstractWidget discardButton;

    private ConfigFooter(Screen screen, AbstractConfigScreen clothScreen) {
        this.screen = screen;
        this.clothScreen = clothScreen;
        this.cancelButton = Button.builder(ConfigText.button("footer.cancel", "Cancel"), button -> screen.onClose())
                .bounds(0, 0, BUTTON_WIDTH, 20)
                .build();
    }

    /**
     * Called from the screen's after-init hook, so it also runs again after a window resize.
     */
    public static void install(Screen screen) {
        if (!(screen instanceof AbstractConfigScreen clothScreen)) {
            return;
        }
        ConfigFooter footer = new ConfigFooter(screen, clothScreen);
        footer.locateClothButtons();
        if (footer.discardButton == null) {
            active = null;
            return;
        }
        ((ScreenInvoker) screen).fof$addRenderableWidget(footer.cancelButton);
        footer.layout();
        footer.update();
        active = footer;
    }

    public static void tick(Minecraft client) {
        ConfigFooter footer = active;
        if (footer == null) {
            return;
        }
        if (client.screen != footer.screen) {
            active = null;
            return;
        }
        footer.layout();
        footer.update();
    }

    /**
     * Cloth's footer buttons are plain widgets without a public accessor, so they are matched by the
     * labels Cloth gives them. If the labels ever change this simply does nothing instead of breaking
     * the screen.
     */
    private void locateClothButtons() {
        String save = Component.translatable("text.cloth-config.save_and_done").getString();
        String saveBlocked = Component.translatable("text.cloth-config.error_cannot_save").getString();
        String cancel = Component.translatable("gui.cancel").getString();
        String discard = Component.translatable("text.cloth-config.cancel_discard").getString();

        for (GuiEventListener child : screen.children()) {
            if (!(child instanceof AbstractWidget widget)) {
                continue;
            }
            String label = widget.getMessage().getString();
            if (label.equals(cancel) || label.equals(discard)) {
                discardButton = widget;
            } else if (label.equals(save) || label.equals(saveBlocked)) {
                // Cloth's save button; kept as the "save and exit" action.
                widget.setMessage(ConfigText.button("footer.save", "Save and exit"));
            }
        }
    }

    private void layout() {
        if (discardButton == null) {
            return;
        }
        cancelButton.setWidth(BUTTON_WIDTH);
        cancelButton.setHeight(discardButton.getHeight());
        cancelButton.setX(discardButton.getX() - BUTTON_WIDTH - 4);
        cancelButton.setY(discardButton.getY());
    }

    private void update() {
        boolean edited = clothScreen.isEdited();
        cancelButton.active = !edited;
        cancelButton.setMessage(ConfigText.button("footer.cancel", "Cancel"));
        if (discardButton != null) {
            // Cloth flips this label between "Cancel" and "Cancel and discard" every tick.
            discardButton.setMessage(ConfigText.button("footer.discard", "Discard changes"));
            discardButton.active = edited;
        }
    }
}
