package me.rufia.fightorflight.client.config;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Picker for a String[] config option: the current values on the left, registry suggestions on the
 * right. Unknown values are kept (datapacks may add them) but highlighted.
 */
public class TagListEditorScreen extends Screen {

    private static final int ROW_HEIGHT = 16;
    private static final int PANEL_TOP = 60;
    private static final int BOTTOM_BAR = 34;

    private final Screen parent;
    private final FofConfigValueSource source;
    private final List<String> items;
    private final Consumer<List<String>> onDone;
    private final List<String> suggestions;
    private final boolean entryTakesValue;

    private EditBox input;
    private EditBox search;
    private String filter = "";
    private int leftScroll;
    private int rightScroll;
    private int leftX;
    private int rightX;
    private int panelWidth;
    private int panelBottom;

    public TagListEditorScreen(Screen parent, Component fieldLabel, FofConfigValueSource source,
                               List<String> initial, Consumer<List<String>> onDone) {
        super(fieldLabel);
        this.parent = parent;
        this.source = source;
        this.items = new ArrayList<>(initial);
        this.onDone = onDone;
        this.suggestions = source.suggestions();
        this.entryTakesValue = source.entryTakesValue();
    }

    @Override
    protected void init() {
        panelWidth = (width - 48) / 2;
        leftX = 16;
        rightX = leftX + panelWidth + 16;
        panelBottom = height - BOTTOM_BAR - 26;

        search = new EditBox(font, rightX, PANEL_TOP - 22, panelWidth, 18,
                ConfigText.button("list.search", "Search values"));
        search.setMaxLength(64);
        search.setValue(filter);
        search.setResponder(value -> {
            filter = value;
            rightScroll = 0;
        });
        addRenderableWidget(search);

        input = new EditBox(font, leftX, height - BOTTOM_BAR - 24, panelWidth - 60, 18,
                ConfigText.button("list.add_hint", "Type a value and press Enter"));
        input.setMaxLength(256);
        input.setResponder(value -> {
            // Suggestions follow what the player types, so the right list narrows down as well.
            // For "entity_id=experience" entries only the id half filters the suggestions.
            String needle = entryTakesValue ? entryId(value) : value;
            if (!needle.isBlank() && search != null && !search.getValue().equals(needle)) {
                search.setValue(needle);
            }
        });
        addRenderableWidget(input);

        addRenderableWidget(Button.builder(ConfigText.button("list.add", "Add"), button -> addFromInput())
                .bounds(leftX + panelWidth - 56, height - BOTTOM_BAR - 24, 56, 18).build());

        int bottomY = height - BOTTOM_BAR + 2;
        int x = leftX;
        x = addActionButton(x, bottomY, ConfigText.button("list.dedupe", "Dedupe"), this::dedupe);
        x = addActionButton(x, bottomY, ConfigText.button("list.sort", "Sort"), this::sort);
        addActionButton(x, bottomY, ConfigText.button("list.clear", "Clear"), this::clear);

        addRenderableWidget(Button.builder(ConfigText.button("cancel", "Cancel"), b -> onClose())
                .bounds(width - 16 - 120 - 8 - 100, bottomY, 100, 20).build());
        addRenderableWidget(Button.builder(ConfigText.button("done", "Done"), b -> {
            onDone.accept(new ArrayList<>(items));
            onClose();
        }).bounds(width - 16 - 120, bottomY, 120, 20).build());
    }

    private int addActionButton(int x, int y, Component label, Runnable action) {
        addRenderableWidget(Button.builder(label, b -> action.run()).bounds(x, y, 64, 20).build());
        return x + 68;
    }

    private void addFromInput() {
        String raw = input == null ? "" : input.getValue();
        if (raw.isBlank()) {
            return;
        }
        if (entryTakesValue) {
            // Keep the whole "entity_id=experience" pair together even if the player typed spaces around '='.
            addValue(raw.trim().replaceAll("\\s*=\\s*", "="));
        } else {
            for (String token : raw.split("[,\\s]+")) {
                addValue(token.trim());
            }
        }
        input.setValue("");
    }

    private void addValue(String value) {
        if (value.isEmpty()) {
            return;
        }
        if (entryTakesValue) {
            // One entry per entity id: re-adding the same id replaces its experience instead of duplicating it.
            String id = entryId(value);
            for (int i = 0; i < items.size(); i++) {
                if (entryId(items.get(i)).equalsIgnoreCase(id)) {
                    items.set(i, value);
                    return;
                }
            }
            items.add(value);
            return;
        }
        for (String existing : items) {
            if (existing.equalsIgnoreCase(value)) {
                return;
            }
        }
        items.add(value);
    }

    private static String entryId(String entry) {
        int separator = entry.indexOf('=');
        return separator < 0 ? entry : entry.substring(0, separator);
    }

    private boolean isListed(String value) {
        return items.stream().anyMatch(item -> entryTakesValue
                ? entryId(item).equalsIgnoreCase(value)
                : item.equalsIgnoreCase(value));
    }

    private void dedupe() {
        LinkedHashSet<String> unique = new LinkedHashSet<>(items);
        items.clear();
        items.addAll(unique);
    }

    private void sort() {
        items.sort(String.CASE_INSENSITIVE_ORDER);
    }

    private void clear() {
        items.clear();
    }

    private List<String> filteredSuggestions() {
        if (filter.isBlank()) {
            return suggestions;
        }
        String needle = filter.toLowerCase(Locale.ROOT);
        List<String> result = new ArrayList<>();
        for (String suggestion : suggestions) {
            if (suggestion.toLowerCase(Locale.ROOT).contains(needle)) {
                result.add(suggestion);
            }
        }
        return result;
    }

    private int visibleRows() {
        return Math.max(1, (panelBottom - PANEL_TOP) / ROW_HEIGHT);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);

        graphics.drawCenteredString(font, title, width / 2, 12, 0xFFFFFF);
        graphics.drawCenteredString(font, entryTakesValue
                        ? ConfigText.button("list.hint_value", "Click an entity to fill the id, type the experience after '=' and press Enter")
                        : ConfigText.button("list.hint", "Click a suggestion to add it, click a value to remove it"),
                width / 2, 30, 0x9E9E9E);

        graphics.fill(leftX - 4, PANEL_TOP - 4, leftX + panelWidth + 4, panelBottom + 4, 0x66000000);
        graphics.fill(rightX - 4, PANEL_TOP - 4, rightX + panelWidth + 4, panelBottom + 4, 0x66000000);

        graphics.drawString(font, ConfigText.button("list.current", "Current")
                .copy().append(" (" + items.size() + ")"), leftX, PANEL_TOP - 16, 0xFFFFFF, false);
        graphics.drawString(font, source.label().copy()
                .append(" (" + filteredSuggestions().size() + ")"), rightX, PANEL_TOP - 16, 0xFFFFFF, false);

        renderItems(graphics, mouseX, mouseY);
        renderSuggestions(graphics, mouseX, mouseY);

        int unknown = 0;
        for (String item : items) {
            if (!source.isKnown(item)) {
                unknown++;
            }
        }
        if (unknown > 0) {
            graphics.drawString(font, ConfigText.button("list.unknown", "Unrecognised values")
                    .copy().append(": " + unknown), leftX, panelBottom + 6, 0xFFAA00, false);
        }
    }

    private void renderItems(GuiGraphics graphics, int mouseX, int mouseY) {
        int rows = visibleRows();
        leftScroll = Math.max(0, Math.min(leftScroll, Math.max(0, items.size() - rows)));
        for (int i = 0; i < rows; i++) {
            int index = leftScroll + i;
            if (index >= items.size()) {
                break;
            }
            String item = items.get(index);
            int y = PANEL_TOP + i * ROW_HEIGHT;
            boolean hovered = isInside(mouseX, mouseY, leftX, y, panelWidth, ROW_HEIGHT);
            if (hovered) {
                graphics.fill(leftX, y, leftX + panelWidth, y + ROW_HEIGHT, 0x44FFFFFF);
            }
            int color = source.isKnown(item) ? 0xFFFFFF : 0xFFAA00;
            graphics.drawString(font, trim(item, panelWidth - 16), leftX + 4, y + 4, color, false);
            graphics.drawString(font, "x", leftX + panelWidth - 10, y + 4, hovered ? 0xFF5555 : 0x9E9E9E, false);
        }
        if (items.isEmpty()) {
            graphics.drawString(font, ConfigText.button("list.empty", "empty"), leftX + 4, PANEL_TOP + 4, 0x9E9E9E, false);
        }
    }

    private void renderSuggestions(GuiGraphics graphics, int mouseX, int mouseY) {
        List<String> filtered = filteredSuggestions();
        int rows = visibleRows();
        rightScroll = Math.max(0, Math.min(rightScroll, Math.max(0, filtered.size() - rows)));
        for (int i = 0; i < rows; i++) {
            int index = rightScroll + i;
            if (index >= filtered.size()) {
                break;
            }
            String suggestion = filtered.get(index);
            int y = PANEL_TOP + i * ROW_HEIGHT;
            boolean hovered = isInside(mouseX, mouseY, rightX, y, panelWidth, ROW_HEIGHT);
            boolean already = isListed(suggestion);
            if (hovered) {
                graphics.fill(rightX, y, rightX + panelWidth, y + ROW_HEIGHT, 0x44FFFFFF);
            }
            graphics.drawString(font, trim(suggestion, panelWidth - 8), rightX + 4, y + 4,
                    already ? 0x666666 : 0xFFFFFF, false);
        }
        if (filtered.isEmpty()) {
            graphics.drawString(font, ConfigText.button("list.no_suggestions", "Type the value manually"),
                    rightX + 4, PANEL_TOP + 4, 0x9E9E9E, false);
        }
    }

    private String trim(String text, int maxWidth) {
        return font.width(text) <= maxWidth ? text : font.plainSubstrByWidth(text, Math.max(0, maxWidth - 8)) + "...";
    }

    private static boolean isInside(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button == 0) {
            if (isInside(mouseX, mouseY, leftX, PANEL_TOP, panelWidth, panelBottom - PANEL_TOP)) {
                int index = leftScroll + (int) ((mouseY - PANEL_TOP) / ROW_HEIGHT);
                if (index >= 0 && index < items.size()) {
                    items.remove(index);
                    return true;
                }
            }
            if (isInside(mouseX, mouseY, rightX, PANEL_TOP, panelWidth, panelBottom - PANEL_TOP)) {
                List<String> filtered = filteredSuggestions();
                int index = rightScroll + (int) ((mouseY - PANEL_TOP) / ROW_HEIGHT);
                if (index >= 0 && index < filtered.size()) {
                    String suggestion = filtered.get(index);
                    if (entryTakesValue) {
                        input.setValue(suggestion + "=");
                        input.setFocused(true);
                        if (search != null) {
                            search.setValue(suggestion);
                        }
                    } else {
                        addValue(suggestion);
                    }
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int step = (int) Math.signum(scrollY);
        if (step == 0) {
            return false;
        }
        if (isInside(mouseX, mouseY, leftX, PANEL_TOP, panelWidth, panelBottom - PANEL_TOP)) {
            leftScroll = Math.max(0, leftScroll - step * 3);
            return true;
        }
        if (isInside(mouseX, mouseY, rightX, PANEL_TOP, panelWidth, panelBottom - PANEL_TOP)) {
            rightScroll = Math.max(0, rightScroll - step * 3);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (input != null && input.isFocused() && (keyCode == 257 || keyCode == 335)) {
            addFromInput();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
