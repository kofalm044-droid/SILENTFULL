package com.example.mixin;

import com.example.RotationManager;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Connection.class)
public abstract class ConnectionRotationMixin {

    @ModifyVariable(
            method = "doSendPacket",
            at = @At("HEAD"),
            argsOnly = true,
            require = 0
    )
    private Packet<?> silent$overrideMovePacket(Packet<?> packet) {
        if (!RotationManager.isActive() || !(packet instanceof ServerboundMovePlayerPacket move)) {
            return packet;
        }

        float yaw = RotationManager.getYaw();
        float pitch = RotationManager.getPitch();

        if (move instanceof ServerboundMovePlayerPacket.PosRot posRot) {
            return new ServerboundMovePlayerPacket.PosRot(
                    posRot.getX(0.0),
                    posRot.getY(0.0),
                    posRot.getZ(0.0),
                    yaw,
                    pitch,
                    posRot.isOnGround(),
                    posRot.horizontalCollision()
            );
        }
        if (move instanceof ServerboundMovePlayerPacket.Rot rot) {
            return new ServerboundMovePlayerPacket.Rot(
                    yaw,
                    pitch,
                    rot.isOnGround(),
                    rot.horizontalCollision()
            );
        }
        return packet;
    }
}
