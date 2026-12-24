package com.example;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class RotationManager {
    private static boolean active;
    private static float yaw;
    private static float pitch;
    private static int ticksLeft;

    private RotationManager() {}

    public static void setLookAt(Player player, Vec3 targetPos, int holdTicks) {
        if (player == null || targetPos == null) return;
        Vec3 eyePos = player.getEyePosition(1.0F);
        double dx = targetPos.x - eyePos.x;
        double dy = targetPos.y - eyePos.y;
        double dz = targetPos.z - eyePos.z;
        double horiz = Math.sqrt(dx * dx + dz * dz);

        yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        pitch = Mth.clamp((float) (-Math.toDegrees(Math.atan2(dy, horiz))), -90.0F, 90.0F);
        ticksLeft = Math.max(1, holdTicks);
        active = true;
    }

    public static void tick() {
        if (!active) return;
        if (--ticksLeft <= 0) {
            active = false;
        }
    }

    public static void clear() {
        active = false;
        ticksLeft = 0;
    }

    public static boolean isActive() {
        return active;
    }

    public static float getYaw() {
        return yaw;
    }

    public static float getPitch() {
        return pitch;
    }
}
