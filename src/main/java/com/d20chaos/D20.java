package com.d20chaos;

import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class D20 implements ModInitializer {
    public static final String MOD_ID = "d20";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        D20Items.initialize();
        D20Entities.initialize();
        DiceDeathSavingThrow.register();

        LOGGER.info("D20 Chaos initialized");
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
