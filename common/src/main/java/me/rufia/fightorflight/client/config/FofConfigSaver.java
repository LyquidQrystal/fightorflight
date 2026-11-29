package me.rufia.fightorflight.client.config;

import me.rufia.fightorflight.CobblemonFightOrFlight;
import me.shedaniel.autoconfig.AutoConfig;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Writes the edited models back to disk through autoconfig, after keeping a one generation backup
 * of the previous file.
 */
public final class FofConfigSaver {

    private FofConfigSaver() {
    }

    public static void save(FofConfigPage page) {
        backup(page);
        AutoConfig.getConfigHolder(page.modelClass()).save();
        FofConfigApplyHooks.afterSave(page);
    }

    public static void resetAll() {
        for (FofConfigPage page : FofConfigPage.values()) {
            reset(page);
        }
    }

    public static void reset(FofConfigPage page) {
        Object model = AutoConfig.getConfigHolder(page.modelClass()).getConfig();
        Object defaults = page.newDefaults();
        for (Field field : ConfigFields.all(page.modelClass())) {
            ConfigFields.write(field, model, ConfigFields.copy(ConfigFields.read(field, defaults)));
        }
        save(page);
    }

    public static Path configDirectory() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config");
    }

    private static void backup(FofConfigPage page) {
        Path file = configDirectory().resolve(page.fileName() + ".json5");
        if (!Files.exists(file)) {
            return;
        }
        try {
            Files.copy(file, file.resolveSibling(file.getFileName() + ".bak"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            CobblemonFightOrFlight.LOGGER.warn("Could not back up {}: {}", file, e.toString());
        }
    }
}
