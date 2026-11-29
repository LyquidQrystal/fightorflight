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
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Editor row for the {@code String[]} config options: shows a short summary and opens a dedicated
 * picker screen with registry backed autocompletion, instead of a comma separated text box.
 */
public class StringTagListEntry extends TooltipListEntry<List<String>> {

    private static final int BUTTON_HEIGHT = 20;
    private static final int EDIT_WIDTH = 64;
    private static final int RESET_WIDTH = 48;

    private final String fieldName;
    private final FofConfigValueSource source;
    private final Supplier<List<String>> defaultValue;
    private final Consumer<List<String>> saveConsumer;
    private final Component fieldLabel;
    private final List<String> original;
    private List<String> value;
    private boolean requiresRestart;
    private final Button editButton;
    private final Button resetButton;

    public StringTagListEntry(Component label, String fieldName, List<String> initial, List<String> original,
                              Supplier<List<String>> defaultValue, Consumer<List<String>> saveConsumer,
                              Component[] tooltip, FofConfigValueSource source) {
        super(label, () -> Optional.ofNullable(tooltip));
        this.fieldName = fieldName;
        this.fieldLabel = label;
        this.value = new ArrayList<>(initial);
        // Cloth compares an entry against the value it had when the screen opened, not against the
        // model default; doing the same keeps "reset to default then save" possible after a save.
        this.original = new ArrayList<>(original);
        this.defaultValue = defaultValue;
        this.saveConsumer = saveConsumer;
        this.source = source;
        this.editButton = Button.builder(ConfigText.button("list.edit", "Edit"), button -> openEditor())
                .bounds(0, 0, EDIT_WIDTH, BUTTON_HEIGHT)
                .build();
        this.resetButton = Button.builder(ConfigText.button("reset", "Reset"), button -> setValue(new ArrayList<>(defaultValue.get())))
                .bounds(0, 0, RESET_WIDTH, BUTTON_HEIGHT)
                .build();
        updateEditButton();
    }

    private void openEditor() {
        Minecraft.getInstance().setScreen(new TagListEditorScreen(
                Minecraft.getInstance().screen, fieldLabel, source, value, this::setValue));
    }

    public void setValue(List<String> value) {
        this.value = new ArrayList<>(value);
        updateEditButton();
    }

    @Override
    public List<String> getValue() {
        return List.copyOf(value);
    }

    @Override
    public Optional<List<String>> getDefaultValue() {
        return Optional.of(new ArrayList<>(defaultValue.get()));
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
        return !value.equals(original);
    }

    @Override
    public void save() {
        saveConsumer.accept(List.copyOf(value));
    }

    @Override
    public List<? extends GuiEventListener> children() {
        return List.of(editButton, resetButton);
    }

    @Override
    public List<? extends NarratableEntry> narratables() {
        return List.of(editButton, resetButton);
    }

    @Override
    public int getItemHeight() {
        return 24;
    }

    private void updateEditButton() {
        editButton.setMessage(ConfigText.button("list.edit", "Edit")
                .copy().append(Component.literal(" (" + value.size() + ")")));
    }

    @Override
    public void render(GuiGraphics graphics, int index, int y, int x, int entryWidth, int entryHeight,
                       int mouseX, int mouseY, boolean isHovered, float delta) {
        super.render(graphics, index, y, x, entryWidth, entryHeight, mouseX, mouseY, isHovered, delta);
        var font = Minecraft.getInstance().font;
        graphics.drawString(font, getDisplayedFieldName(), x + 4, y + entryHeight / 2 - 4, 0xFFFFFF, false);

        int controlsWidth = EDIT_WIDTH + RESET_WIDTH + 8;
        int textX = x + 4 + Math.min(font.width(getDisplayedFieldName()) + 8, Math.max(0, entryWidth / 2));
        int textWidth = Math.max(0, x + entryWidth - controlsWidth - textX - 4);
        String summary = value.isEmpty()
                ? ConfigText.button("list.empty", "empty").getString()
                : String.join(", ", value);
        graphics.drawString(font, font.plainSubstrByWidth(summary, textWidth), textX,
                y + entryHeight / 2 - 4, 0x9E9E9E, false);

        int resetX = x + entryWidth - RESET_WIDTH;
        resetButton.setX(resetX);
        resetButton.setY(y + (entryHeight - BUTTON_HEIGHT) / 2);
        resetButton.setWidth(RESET_WIDTH);
        // Reset always means "back to the default in the config model", so it stays clickable whenever
        // the row differs from that default, even if nothing has been edited in this session yet.
        resetButton.active = !value.equals(defaultValue.get());
        resetButton.render(graphics, mouseX, mouseY, delta);

        int editX = resetX - 4 - EDIT_WIDTH;
        editButton.setX(editX);
        editButton.setY(y + (entryHeight - BUTTON_HEIGHT) / 2);
        editButton.setWidth(EDIT_WIDTH);
        editButton.render(graphics, mouseX, mouseY, delta);

        if (requiresRestart) {
            graphics.drawString(font, "*", x + entryWidth - controlsWidth - 12, y + entryHeight / 2 - 4, 0xFFAA00, false);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (editButton.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        return resetButton.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        boolean handled = editButton.mouseReleased(mouseX, mouseY, button);
        handled |= resetButton.mouseReleased(mouseX, mouseY, button);
        return handled;
    }

    public String fieldName() {
        return fieldName;
    }

    public FofConfigValueSource source() {
        return source;
    }
}
