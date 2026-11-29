package me.rufia.fightorflight.client.config;

import me.rufia.fightorflight.CobblemonFightOrFlight;
import dev.architectury.event.events.client.ClientTickEvent;
import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.clothconfig2.api.AbstractConfigListEntry;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import me.shedaniel.clothconfig2.gui.AbstractConfigScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Builds the config screens from the autoconfig models by reflection, so every option in the model
 * shows up without a hand written screen.
 */
public final class FofConfigScreens {

    private static boolean initialized;
    private static boolean hubPending;
    private static int hubWaitTicks;
    private static Screen hubParent;

    private FofConfigScreens() {
    }

    public static void openHub(Screen parent) {
        Minecraft.getInstance().setScreen(new FofConfigHubScreen(parent));
    }

    /**
     * Registers the deferred opener. Called from both client entry points, so the hub can be opened
     * from a chat command without racing the chat screen.
     */
    public static void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        ClientTickEvent.CLIENT_POST.register(client -> {
            if (!hubPending) {
                return;
            }
            // The chat screen closes itself after the command runs; wait until it is really gone so the
            // hub cannot be dropped, but never wait forever.
            if (client.screen != null && hubWaitTicks < 40) {
                hubWaitTicks++;
                return;
            }
            hubPending = false;
            hubWaitTicks = 0;
            Screen parent = hubParent;
            hubParent = null;
            CobblemonFightOrFlight.LOGGER.debug("[FOF] opening the config hub now (screen before: {})",
                    client.screen == null ? "none" : client.screen.getClass().getSimpleName());
            client.setScreen(new FofConfigHubScreen(parent));
        });
    }

    /**
     * Opens the hub on the next client tick. A chat command cannot open a screen synchronously:
     * {@code ChatScreen} closes itself right after the command runs and would drop the new screen,
     * which looks like the command silently doing nothing.
     */
    public static void openHubDeferred(Screen parent) {
        CobblemonFightOrFlight.LOGGER.debug("[FOF] queueing the config hub for the next client tick (parent: {})",
                parent == null ? "none" : parent.getClass().getSimpleName());
        hubParent = parent;
        hubPending = true;
    }

    public static void open(Screen parent, FofConfigPage page, Map<String, Object> overrides, boolean onlyModified,
                            String selectedCategory) {
        Minecraft.getInstance().setScreen(create(parent, page, overrides, onlyModified, selectedCategory));
    }

    public static Screen create(Screen parent, FofConfigPage page, Map<String, Object> overrides, boolean onlyModified,
                                String selectedCategory) {
        Object model = AutoConfig.getConfigHolder(page.modelClass()).getConfig();
        Object defaults = page.newDefaults();

        ConfigBuilder builder = ConfigBuilder.create()
                .setParentScreen(parent)
                .setTitle(Component.translatable(page.titleKey()));
        builder.setSavingRunnable(() -> FofConfigSaver.save(page));
        ConfigEntryBuilder entryBuilder = builder.entryBuilder();

        Map<String, AbstractConfigListEntry<?>> entriesByName = new LinkedHashMap<>();

        Map<String, Object> onDisk = new LinkedHashMap<>();
        for (Field field : ConfigFields.all(page.modelClass())) {
            onDisk.put(field.getName(), normalize(ConfigFields.read(field, model)));
        }
        Supplier<Boolean> dirty = () -> isDirty(entriesByName, onDisk);

        LinkedHashMap<String, List<Field>> categories = new LinkedHashMap<>();
        for (Field field : ConfigFields.all(page.modelClass())) {
            categories.computeIfAbsent(ConfigFields.category(field), key -> new ArrayList<>()).add(field);
        }

        Supplier<Map<String, Object>> staged = () -> {
            Map<String, Object> values = new LinkedHashMap<>();
            entriesByName.forEach((name, entry) -> values.put(name, entry.getValue()));
            return values;
        };

        for (Map.Entry<String, List<Field>> categoryEntry : categories.entrySet()) {
            String rawCategory = categoryEntry.getKey();
            List<Field> categoryFields = categoryEntry.getValue();
            ConfigCategory category = builder.getOrCreateCategory(ConfigText.categoryTitle(rawCategory));
            String categoryTitle = ConfigText.categoryTitle(rawCategory).getString();
            String description = ConfigText.categoryDescription(rawCategory);
            if (!description.isEmpty()) {
                category.setDescription(new Component[]{ConfigText.categoryTooltip(rawCategory)});
            }

            ActionRowEntry actions = new ActionRowEntry(Component.empty(),
                    new ActionRowEntry.Action(ConfigText.button("action.only_modified", "Only modified"),
                            () -> open(parent, page, staged.get(), !onlyModified, categoryTitle)),
                    new ActionRowEntry.Action(ConfigText.button("action.reset_category", "Reset tab"),
                            () -> {
                                Map<String, Object> values = staged.get();
                                for (Field field : categoryFields) {
                                    values.put(field.getName(), ConfigFields.copy(ConfigFields.read(field, defaults)));
                                }
                                open(parent, page, values, onlyModified, categoryTitle);
                            }));
            actions.setEditedSupplier(dirty);
            category.addEntry(actions);

            for (Field field : categoryFields) {
                AbstractConfigListEntry<?> entry = buildEntry(page, field, entryBuilder, model, defaults, overrides);
                if (entry == null) {
                    continue;
                }
                entriesByName.put(field.getName(), entry);
                // The "modified only" view uses the same rule as the reset button: anything that is not
                // the config default counts as modified.
                if (!onlyModified || differsFromDefault(entry, ConfigFields.read(field, defaults))) {
                    category.addEntry(entry);
                }
            }
        }

        FofConfigValidation.wire(page, entriesByName);
        Screen screen = builder.build();
        if (selectedCategory != null && screen instanceof AbstractConfigScreen configScreen) {
            List<String> order = new ArrayList<>(categories.keySet());
            for (int i = 0; i < order.size(); i++) {
                if (ConfigText.categoryTitle(order.get(i)).getString().equals(selectedCategory)) {
                    configScreen.selectedCategoryIndex = i;
                    break;
                }
            }
        }
        return screen;
    }

    @SuppressWarnings("unchecked")
    private static AbstractConfigListEntry<?> buildEntry(FofConfigPage page, Field field, ConfigEntryBuilder builder,
                                                         Object model, Object defaults, Map<String, Object> overrides) {
        Component label = ConfigText.name(page, field);
        Component[] tooltip = ConfigText.tooltip(page, field);
        boolean requiresRestart = ConfigFields.requiresRestart(page, field);
        Object current = overrides.containsKey(field.getName())
                ? overrides.get(field.getName())
                : ConfigFields.read(field, model);

        java.util.function.Consumer<Object> save = value -> ConfigFields.write(field, model, value);

        switch (ConfigFields.kind(field)) {
            case BOOLEAN -> {
                var toggle = builder.startBooleanToggle(label, (Boolean) current)
                        .setDefaultValue(() -> (Boolean) ConfigFields.read(field, defaults))
                        .setTooltip(tooltip)
                        .setSaveConsumer(value -> save.accept(value));
                if (requiresRestart) {
                    toggle.requireRestart();
                }
                return toggle.build();
            }
            case INT -> {
                var entry = builder.startIntField(label, (Integer) current)
                        .setDefaultValue(() -> (Integer) ConfigFields.read(field, defaults))
                        .setTooltip(tooltip)
                        .setSaveConsumer(value -> save.accept(value));
                if (requiresRestart) {
                    entry.requireRestart();
                }
                return entry.build();
            }
            case FLOAT -> {
                var entry = builder.startFloatField(label, (Float) current)
                        .setDefaultValue(() -> (Float) ConfigFields.read(field, defaults))
                        .setTooltip(tooltip)
                        .setSaveConsumer(value -> save.accept(value));
                if (requiresRestart) {
                    entry.requireRestart();
                }
                return entry.build();
            }
            case DOUBLE -> {
                var entry = builder.startDoubleField(label, (Double) current)
                        .setDefaultValue(() -> (Double) ConfigFields.read(field, defaults))
                        .setTooltip(tooltip)
                        .setSaveConsumer(value -> save.accept(value));
                if (requiresRestart) {
                    entry.requireRestart();
                }
                return entry.build();
            }
            case STRING -> {
                var entry = builder.startStrField(label, (String) current)
                        .setDefaultValue(() -> (String) ConfigFields.read(field, defaults))
                        .setTooltip(tooltip)
                        .setSaveConsumer(value -> save.accept(value));
                if (requiresRestart) {
                    entry.requireRestart();
                }
                return entry.build();
            }
            case STRING_LIST -> {
                List<String> initial = toList(current);
                List<String> onDisk = toList(ConfigFields.read(field, model));
                List<String> defaultList = toList(ConfigFields.read(field, defaults));
                StringTagListEntry entry = new StringTagListEntry(label, field.getName(), initial, onDisk,
                        () -> defaultList,
                        value -> save.accept(value.toArray(new String[0])),
                        tooltip,
                        FofConfigValueSource.forField(field.getName()));
                entry.setRequiresRestart(requiresRestart);
                return entry;
            }
            default -> {
                return null;
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static List<String> toList(Object value) {
        if (value instanceof String[] array) {
            return new ArrayList<>(Arrays.asList(array));
        }
        if (value instanceof List<?> list) {
            return new ArrayList<>((List<String>) list);
        }
        return new ArrayList<>();
    }

    /**
     * True when any staged value differs from the value that was loaded from disk, which is what
     * "edited" has to mean for the save button: a value reset back to the default still has to be
     * written if the file holds something else.
     */
    private static boolean isDirty(Map<String, AbstractConfigListEntry<?>> entries, Map<String, Object> onDisk) {
        for (Map.Entry<String, AbstractConfigListEntry<?>> entry : entries.entrySet()) {
            if (differs(entry.getValue(), onDisk.get(entry.getKey()))) {
                return true;
            }
        }
        return false;
    }

    private static boolean differs(AbstractConfigListEntry<?> entry, Object onDisk) {
        return !Objects.equals(normalize(entry.getValue()), onDisk);
    }

    private static boolean differsFromDefault(AbstractConfigListEntry<?> entry, Object defaultValue) {
        return !Objects.equals(normalize(entry.getValue()), normalize(defaultValue));
    }

    private static Object normalize(Object value) {
        if (value instanceof String[] array) {
            return new ArrayList<>(Arrays.asList(array));
        }
        return value;
    }
}
