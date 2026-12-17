package com.example.elementalblades.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

/** Клавиши меню скиллов (перенастраиваются в Управлении, категория "Стихийные мечи"). */
public final class ModKeys {
    public static final String CATEGORY = "key.categories.elementalblades";

    /** Z / X / C — применить скилл 1 / 2 / 3. */
    public static final KeyMapping[] CAST = {
            key("cast1", GLFW.GLFW_KEY_Z),
            key("cast2", GLFW.GLFW_KEY_X),
            key("cast3", GLFW.GLFW_KEY_C)
    };

    private ModKeys() {
    }

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.elementalblades." + name, KeyConflictContext.IN_GAME,
                InputConstants.Type.KEYSYM, code, CATEGORY);
    }
}
