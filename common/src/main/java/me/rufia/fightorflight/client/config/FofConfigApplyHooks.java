package me.rufia.fightorflight.client.config;

import me.rufia.fightorflight.utils.TargetingWhitelist;

/**
 * Some config values feed caches that are built once. Refreshing them here keeps the screen's
 * promise that a save takes effect immediately; options that cannot be refreshed safely are marked
 * as "needs restart" in {@link ConfigFields} instead.
 */
public final class FofConfigApplyHooks {

    private FofConfigApplyHooks() {
    }

    public static void afterSave(FofConfigPage page) {
        if (page == FofConfigPage.COMMON) {
            // The targeting whitelists are copied into static sets at startup.
            TargetingWhitelist.reload();
        }
    }
}
