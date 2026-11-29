package me.rufia.fightorflight.client.config;

import me.shedaniel.clothconfig2.gui.entries.TooltipListEntry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A Cloth entry that is just a row of buttons. Used for the per category actions
 * (reset category, toggle the modified-only filter).
 */
public class ActionRowEntry extends TooltipListEntry<Void> {

    public record Action(Component label, Runnable onPress) {
    }

    private static final int BUTTON_HEIGHT = 20;
    private static final int BUTTON_WIDTH = 96;

    private final List<Button> buttons = new ArrayList<>();
    private boolean requiresRestart;
    private java.util.function.Supplier<Boolean> editedSupplier = () -> false;

    public ActionRowEntry(Component label, Action... actions) {
        super(label, Optional::empty);
        for (Action action : actions) {
            buttons.add(Button.builder(action.label(), button -> action.onPress().run())
                    .bounds(0, 0, BUTTON_WIDTH, BUTTON_HEIGHT)
                    .build());
        }
    }

    /**
     * Lets the screen report "there are pending changes" through this always visible row: Cloth derives
     * its save button state and the discard label from every entry's {@code isEdited()}, and its own
     * entries only compare against the value they were built with.
     */
    public void setEditedSupplier(java.util.function.Supplier<Boolean> editedSupplier) {
        this.editedSupplier = editedSupplier;
    }

    @Override
    public Void getValue() {
        return null;
    }

    @Override
    public Optional<Void> getDefaultValue() {
        return Optional.empty();
    }

    @Override
    public boolean isRequiresRestart() {
        return requiresRestart;
    }

    @Override
    public void setRequiresRestart(boolean requiresRestart) {
        this.requiresRestart = requiresRestart;
    }

    @Override
    public boolean isEdited() {
        return editedSupplier.get();
    }

    @Override
    public void save() {
        // Buttons act immediately, there is nothing to commit.
    }

    @Override
    public List<? extends GuiEventListener> children() {
        return buttons;
    }

    @Override
    public List<? extends NarratableEntry> narratables() {
        return buttons;
    }

    @Override
    public int getItemHeight() {
        return 24;
    }

    @Override
    public void render(GuiGraphics graphics, int index, int y, int x, int entryWidth, int entryHeight,
                       int mouseX, int mouseY, boolean isHovered, float delta) {
        super.render(graphics, index, y, x, entryWidth, entryHeight, mouseX, mouseY, isHovered, delta);
        Component name = getDisplayedFieldName();
        if (!name.getString().isEmpty()) {
            graphics.drawString(Minecraft.getInstance().font, name, x + 4, y + entryHeight / 2 - 4, 0xFFFFFF, false);
        }
        int buttonX = x + entryWidth;
        for (int i = buttons.size() - 1; i >= 0; i--) {
            Button button = buttons.get(i);
            buttonX -= BUTTON_WIDTH;
            button.setX(buttonX);
            button.setY(y + (entryHeight - BUTTON_HEIGHT) / 2);
            button.setWidth(BUTTON_WIDTH);
            button.render(graphics, mouseX, mouseY, delta);
            buttonX -= 4;
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (Button widget : buttons) {
            if (widget.mouseClicked(mouseX, mouseY, button)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        boolean handled = false;
        for (Button widget : buttons) {
            handled |= widget.mouseReleased(mouseX, mouseY, button);
        }
        return handled;
    }
}
