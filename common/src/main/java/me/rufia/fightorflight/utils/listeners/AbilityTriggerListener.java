package me.rufia.fightorflight.utils.listeners;

import com.google.gson.Gson;
import com.google.gson.stream.JsonReader;
import me.rufia.fightorflight.CobblemonFightOrFlight;
import me.rufia.fightorflight.data.abilitytrigger.AbilityTriggerManager;
import me.rufia.fightorflight.data.abilitytrigger.FOFAbilityTrigger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;

public class AbilityTriggerListener extends SimplePreparableReloadListener<Map<ResourceLocation, FOFAbilityTrigger>> {
    private static final String DIRECTORY = "fof_ability_trigger";

    @Override
    protected Map<ResourceLocation, FOFAbilityTrigger> prepare(ResourceManager resourceManager, ProfilerFiller profiler) {
        Map<ResourceLocation, FOFAbilityTrigger> map = new HashMap<>();
        CobblemonFightOrFlight.LOGGER.info("[FOF] Preparing to read ability trigger data");
        for (var entry : resourceManager.listResources(DIRECTORY, fileName -> fileName.getPath().endsWith(".json")).entrySet()) {
            var resourceLocation = entry.getKey();
            var resource = entry.getValue();
            try (JsonReader reader = new JsonReader(new InputStreamReader(resource.open()))) {
                FOFAbilityTrigger trigger = new Gson().fromJson(reader, FOFAbilityTrigger.class);
                if (trigger != null) {
                    map.put(resourceLocation, trigger);
                }
            } catch (Exception e) {
                CobblemonFightOrFlight.LOGGER.warn("[FOF] Failed to read ability trigger {}", resourceLocation, e);
            }
        }
        return map;
    }

    @Override
    protected void apply(Map<ResourceLocation, FOFAbilityTrigger> map, ResourceManager resourceManager, ProfilerFiller profiler) {
        AbilityTriggerManager.install(map);
    }
}
