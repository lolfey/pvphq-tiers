package com.lolfey.pvphqtiers;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;

import java.util.List;

/**
 * Development-only: opens TiersScreen for a few sample players over the title
 * screen and saves a screenshot of each, so the layout can be checked without
 * driving the game by hand. Enabled with -Dpvphqtiers.screenshot=true.
 */
final class DevScreenshotHarness {

    private static final List<String> SAMPLES = List.of("littlesquirt34", "Derptaz", "Svoen", "nosuchplayer12345");

    private static int tick;
    private static int index;

    private DevScreenshotHarness() {}

    static void install() {
        ClientTickEvents.END_CLIENT_TICK.register(DevScreenshotHarness::onTick);
    }

    private static void onTick(MinecraftClient client) {
        tick++;

        // Let the title screen settle before the first lookup.
        if (tick < 100 || index >= SAMPLES.size()) return;

        int phase = (tick - 100) % 80;
        if (phase == 0) {
            String name = SAMPLES.get(index);
            PvphqTiersClient.LOGGER.info("[harness] opening {}", name);
            TiersScreen screen = new TiersScreen(name);
            client.setScreen(screen);
            PvphqApi.lookup(name).whenComplete((profile, failure) -> client.execute(() -> {
                if (client.currentScreen == screen) screen.accept(profile, failure);
            }));
        } else if (phase == 60) {
            String name = SAMPLES.get(index);
            ScreenshotRecorder.saveScreenshot(client.runDirectory, "harness-" + name + ".png",
                    client.getFramebuffer(), 1, text -> PvphqTiersClient.LOGGER.info("[harness] {}", text.getString()));
            index++;
            if (index >= SAMPLES.size()) {
                PvphqTiersClient.LOGGER.info("[harness] done");
            }
        }
    }
}
