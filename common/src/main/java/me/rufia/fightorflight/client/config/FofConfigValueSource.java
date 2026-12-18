package me.rufia.fightorflight.client.config;

import com.cobblemon.mod.common.api.abilities.Abilities;
import com.cobblemon.mod.common.api.moves.Moves;
import com.cobblemon.mod.common.api.pokemon.Natures;
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.pokemon.PokemonSizeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Where the suggestions for a String[] config option come from, plus how a single value is
 * validated. Values in the config are matched case sensitively against lowercase registries,
 * so every suggestion is emitted lower case.
 */
public enum FofConfigValueSource {
    SPECIES("species"),
    MOVE("move"),
    NATURE("nature"),
    ABILITY("ability"),
    BIOME("biome"),
    ENTITY_TYPE("entity_type"),
    ENTITY_EXP("entity_experience"),
    ASPECT("aspect"),
    SIZE("size"),
    FREE("free");

    private static final Set<String> SPECIES_FIELDS = Set.of("always_aggro", "never_aggro", "provoke_only_aggro", "always_flee");
    private static final Set<String> ABILITY_FIELDS = Set.of("aggro_reducing_abilities", "mold_breaker_like_ablilities");
    private static final Set<String> ENTITY_EXP_FIELDS = Set.of("mob_kill_exp_list");

    private final String id;

    FofConfigValueSource(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public Component label() {
        return Component.translatableWithFallback("text.fightorflight.config.source." + id, ConfigText.humanize(id));
    }

    /**
     * Suggestion source by field name. Names in this project are consistent enough that a few
     * patterns cover every list option, but explicit names win.
     */
    public static FofConfigValueSource forField(String fieldName) {
        if (SPECIES_FIELDS.contains(fieldName)) {
            return SPECIES;
        }
        if (ABILITY_FIELDS.contains(fieldName)) {
            return ABILITY;
        }
        if (ENTITY_EXP_FIELDS.contains(fieldName)) {
            return ENTITY_EXP;
        }
        String name = fieldName.toLowerCase(Locale.ROOT);
        if (name.contains("sizer") || name.contains("size_")) {
            return SIZE;
        }
        if (name.contains("biome")) {
            return BIOME;
        }
        if (name.contains("nature")) {
            return NATURE;
        }
        if (name.contains("abil")) {
            return ABILITY;
        }
        if (name.contains("aspect")) {
            return ASPECT;
        }
        if (name.contains("whitelist")) {
            return ENTITY_TYPE;
        }
        if (name.contains("move") || name.contains("aoe")) {
            return MOVE;
        }
        return FREE;
    }

    public List<String> suggestions() {
        List<String> values = new ArrayList<>();
        try {
            switch (this) {
                case SPECIES -> {
                    for (var species : PokemonSpecies.getSpecies()) {
                        values.add(species.getName().toLowerCase(Locale.ROOT));
                    }
                }
                case MOVE -> values.addAll(Moves.names());
                case NATURE -> {
                    for (var nature : Natures.all()) {
                        values.add(nature.getName().getPath());
                    }
                }
                case ABILITY -> {
                    for (var ability : Abilities.all()) {
                        values.add(ability.getName());
                    }
                }
                case BIOME -> {
                    Minecraft client = Minecraft.getInstance();
                    if (client.level != null) {
                        Registry<Biome> biomes = client.level.registryAccess().registryOrThrow(Registries.BIOME);
                        for (ResourceLocation id : biomes.keySet()) {
                            values.add(id.toString());
                        }
                    }
                }
                case ENTITY_TYPE, ENTITY_EXP -> {
                    for (ResourceLocation id : BuiltInRegistries.ENTITY_TYPE.keySet()) {
                        values.add(id.toString());
                    }
                }
                case SIZE -> {
                    for (PokemonSizeCategory category : PokemonSizeCategory.values()) {
                        values.add(category.name());
                    }
                }
                case ASPECT, FREE -> {
                }
            }
        } catch (RuntimeException e) {
            // Registries are not ready on the main menu; the editor stays usable with free text.
            return List.of();
        }
        values.sort(String.CASE_INSENSITIVE_ORDER);
        return values;
    }

    public boolean isKnown(String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        try {
            return switch (this) {
                case SPECIES -> PokemonSpecies.getByName(value) != null;
                case MOVE -> Moves.getByName(value) != null;
                case NATURE -> Natures.getNature(value) != null;
                case ABILITY -> Abilities.get(value) != null;
                case BIOME -> value.startsWith("#") || biomeExists(value);
                case ENTITY_TYPE -> {
                    ResourceLocation id = ResourceLocation.tryParse(value);
                    yield id != null && BuiltInRegistries.ENTITY_TYPE.containsKey(id);
                }
                case ENTITY_EXP -> isEntityExpEntry(value);
                case SIZE -> {
                    boolean known = false;
                    for (PokemonSizeCategory category : PokemonSizeCategory.values()) {
                        if (category.name().equalsIgnoreCase(value)) {
                            known = true;
                            break;
                        }
                    }
                    yield known;
                }
                case ASPECT, FREE -> true;
            };
        } catch (RuntimeException e) {
            return true;
        }
    }

    /**
     * Entries are {@code "entity_id=experience"}: the id half must be a known entity type and the value
     * half a non-negative integer.
     */
    private static boolean isEntityExpEntry(String value) {
        int separator = value.indexOf('=');
        if (separator <= 0 || separator == value.length() - 1) {
            return false;
        }
        ResourceLocation id = ResourceLocation.tryParse(value.substring(0, separator).trim().toLowerCase(Locale.ROOT));
        if (id == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(id)) {
            return false;
        }
        try {
            return Integer.parseInt(value.substring(separator + 1).trim()) >= 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /**
     * True when each list entry is a {@code value=suffix} pair; the editor then fills the value half from
     * the clicked suggestion and leaves the suffix for the player to type.
     */
    public boolean entryTakesValue() {
        return this == ENTITY_EXP;
    }

    private static boolean biomeExists(String value) {
        ResourceLocation id = ResourceLocation.tryParse(value);
        if (id == null) {
            return false;
        }
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) {
            return true;
        }
        return client.level.registryAccess().registryOrThrow(Registries.BIOME).containsKey(id);
    }

    public static List<String> flatten(Collection<?> values) {
        List<String> result = new ArrayList<>();
        for (Object value : values) {
            if (value != null) {
                result.add(value.toString());
            }
        }
        return result;
    }
}
