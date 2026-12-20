package dev.flixclient.client;

import net.fabricmc.api.ClientModInitializer;

public final class FlixClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        System.out.println("[Flix Client] Mod initialized");
    }
}
