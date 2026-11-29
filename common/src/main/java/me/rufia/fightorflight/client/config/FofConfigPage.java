package me.rufia.fightorflight.client.config;

import me.rufia.fightorflight.config.FightOrFlightCommonConfigModel;
import me.rufia.fightorflight.config.FightOrFlightMoveConfigModel;
import me.rufia.fightorflight.config.FightOrFlightVisualEffectConfigModel;
import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.annotation.Config;

/**
 * One editable config file of the mod, bound to its autoconfig model class.
 */
public enum FofConfigPage {
    COMMON("common", FightOrFlightCommonConfigModel.class),
    MOVES("moves", FightOrFlightMoveConfigModel.class),
    VISUAL("visual", FightOrFlightVisualEffectConfigModel.class);

    private final String id;
    private final Class<? extends ConfigData> modelClass;
    private final String fileName;

    FofConfigPage(String id, Class<? extends ConfigData> modelClass) {
        this.id = id;
        this.modelClass = modelClass;
        Config annotation = modelClass.getAnnotation(Config.class);
        this.fileName = annotation != null ? annotation.name() : id;
    }

    public String id() {
        return id;
    }

    public Class<? extends ConfigData> modelClass() {
        return modelClass;
    }

    /**
     * File name without the json5 extension, taken from {@link Config#name()}.
     */
    public String fileName() {
        return fileName;
    }

    public String titleKey() {
        return "text.fightorflight.config.page." + id;
    }

    public String fieldKey(String fieldName) {
        return "text.fightorflight.config." + id + "." + fieldName;
    }

    public String tooltipKey(String fieldName) {
        return fieldKey(fieldName) + ".tooltip";
    }

    /**
     * A fresh model instance, used for default values and "reset to default".
     */
    public Object newDefaults() {
        try {
            return modelClass.getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot create default config for " + id, e);
        }
    }

    public static FofConfigPage byId(String id) {
        for (FofConfigPage page : values()) {
            if (page.id.equals(id)) {
                return page;
            }
        }
        return COMMON;
    }
}
