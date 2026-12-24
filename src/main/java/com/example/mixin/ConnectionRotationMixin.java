package com.example.mixin;

import com.example.RotationManager;
import net.minecraft.network.Connection;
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
    private net.minecraft.network.protocol.Packet<?> silent$overrideMovePacket(
            net.minecraft.network.protocol.Packet<?> packet
    ) {
        if (!RotationManager.isActive() || !(packet instanceof ServerboundMovePlayerPacket)) {
            return packet;
        }
        return packet;
    }
}
