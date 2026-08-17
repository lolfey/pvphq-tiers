package com.lolfey.pvphqtiers;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.MinecraftClient;
import net.minecraft.command.CommandSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class PvphqTiersClient implements ClientModInitializer {

    public static final String MOD_ID = "pvphqtiers";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitializeClient() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommandManager.literal("hqtiers")
                        .executes(context -> openSelf(context.getSource()))
                        .then(ClientCommandManager.argument("username", StringArgumentType.word())
                                .suggests((context, builder) ->
                                        CommandSource.suggestMatching(context.getSource().getPlayerNames(), builder))
                                .executes(PvphqTiersClient::openArgument))));

        if (Boolean.getBoolean("pvphqtiers.screenshot")) {
            DevScreenshotHarness.install();
        }

        LOGGER.info("PVPHQ Tiers ready — /hqtiers <username>");
    }

    private static int openArgument(CommandContext<FabricClientCommandSource> context) {
        return open(context.getSource(), StringArgumentType.getString(context, "username"));
    }

    private static int openSelf(FabricClientCommandSource source) {
        return open(source, source.getPlayer().getGameProfile().name());
    }

    private static int open(FabricClientCommandSource source, String username) {
        MinecraftClient client = source.getClient();
        TiersScreen screen = new TiersScreen(username);

        // The chat screen closes itself right after dispatching, so opening ours has
        // to wait for the next tick or it gets replaced by null.
        client.execute(() -> client.setScreen(screen));

        PvphqApi.lookup(username).whenComplete((profile, failure) -> client.execute(() -> {
            if (client.currentScreen == screen) {
                screen.accept(profile, failure);
            }
        }));

        return 1;
    }
}
