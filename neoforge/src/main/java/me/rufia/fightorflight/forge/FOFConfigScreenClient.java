package me.rufia.fightorflight.forge;

import me.rufia.fightorflight.CobblemonFightOrFlight;
import me.rufia.fightorflight.client.config.FofConfigHubScreen;
import me.rufia.fightorflight.client.config.FofConfigScreens;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/**
 * Client only entry point: exposes the config editor as the "Config" button in the mods list.
 */
@Mod(value = CobblemonFightOrFlight.MODID, dist = Dist.CLIENT)
public final class FOFConfigScreenClient {

    public FOFConfigScreenClient(IEventBus modEventBus, ModContainer modContainer) {
        FofConfigScreens.init();
        modContainer.registerExtensionPoint(IConfigScreenFactory.class,
                (container, parent) -> new FofConfigHubScreen(parent));
    }
}
