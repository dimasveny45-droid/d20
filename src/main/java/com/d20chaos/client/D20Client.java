package com.d20chaos.client;

import com.d20chaos.D20Entities;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;

public class D20Client implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // Mojang mappings (используемые шаблоном) называют этот рендерер ThrownItemRenderer.
        EntityRenderers.register(D20Entities.D20_DICE, ThrownItemRenderer::new);
    }
}
