package me.rufia.fightorflight.client.config;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Entry point of the in game config editor: pick one of the three config files, open the folder or
 * reset everything.
 */
public class FofConfigHubScreen extends Screen {

    private final Screen parent;
    private int noteLocalY = 180;

    public FofConfigHubScreen(Screen parent) {
        super(ConfigText.button("hub.title", "Fight or Flight Config"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int buttonWidth = 220;
        int x = (width - buttonWidth) / 2;
        int y = 56;
        for (FofConfigPage page : FofConfigPage.values()) {
            int count = ConfigFields.all(page.modelClass()).size();
            Component label = Component.translatable(page.titleKey())
                    .copy().append(Component.literal(" (" + count + ")"));
            addRenderableWidget(Button.builder(label, b -> FofConfigScreens.open(this, page, java.util.Map.of(), false, null))
                    .bounds(x, y, buttonWidth, 20).build());
            y += 24;
        }

        y += 8;
        int half = (buttonWidth - 8) / 2;
        addRenderableWidget(Button.builder(ConfigText.button("hub.open_folder", "Open config folder"),
                        b -> Util.getPlatform().openPath(FofConfigSaver.configDirectory()))
                .bounds(x, y, half, 20).build());
        addRenderableWidget(Button.builder(ConfigText.button("hub.reset_all", "Reset everything"),
                        b -> Minecraft.getInstance().setScreen(new ConfirmScreen(this::confirmReset,
                                ConfigText.button("hub.reset_all", "Reset everything"),
                                ConfigText.button("hub.reset_all.confirm",
                                        "Reset all three config files to their default values?"),
                                ConfigText.button("hub.reset_all.yes", "Reset"),
                                ConfigText.button("cancel", "Cancel"))))
                .bounds(x + half + 8, y, half, 20).build());

        y += 28;
        addRenderableWidget(Button.builder(ConfigText.button("hub.close", "Close"), b -> onClose())
                .bounds(x, y, buttonWidth, 20).build());
        noteLocalY = y + 28;
    }

    private void confirmReset(boolean confirmed) {
        if (confirmed) {
            FofConfigSaver.resetAll();
        }
        Minecraft.getInstance().setScreen(new FofConfigHubScreen(parent));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, 24, 0xFFFFFF);
        graphics.drawCenteredString(font,
                ConfigText.button("hub.note_local", "Changes apply to this instance only"),
                width / 2, noteLocalY, 0x9E9E9E);
        graphics.drawCenteredString(font,
                ConfigText.button("hub.note_server", "A multiplayer server keeps its own config file"),
                width / 2, height - 40, 0x707070);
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
