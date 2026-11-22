package net.silentchaos512.lib.client.key;

import net.minecraft.client.Minecraft;

public final class InputUtils {
    private InputUtils() {
        throw new IllegalAccessError("Utility class");
    }

    public static boolean isShiftDown() {
        return Minecraft.getInstance().hasShiftDown();
    }

    public static boolean isControlDown() {
        return Minecraft.getInstance().hasControlDown();
    }

    public static boolean isAltDown() {
        return Minecraft.getInstance().hasAltDown();
    }
}
