package com.example.exoticenvironment;

import com.example.exoticenvironment.critter.CritterManager;
import com.example.exoticenvironment.critter.CritterRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;

public class ExoticEnvironmentClient implements ClientModInitializer {
    public static final String MOD_ID = "exoticenvironment";

    @Override
    public void onInitializeClient() {
        EEConfig.get();
        ClientTickEvents.END_CLIENT_TICK.register(CritterManager::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(CritterRenderer::render);
    }
}
