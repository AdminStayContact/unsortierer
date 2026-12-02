package de.qomen.unsortierer.mixin.client;

import de.qomen.unsortierer.ChatCommands;
import de.qomen.unsortierer.MovementRules;
import de.qomen.unsortierer.client.ClientPranks;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends ClientInput {
    @Inject(method = "tick", at = @At("TAIL"))
    private void unsortierer$movement(CallbackInfo callback) {
        var state = ClientPranks.movement();
        Minecraft client = Minecraft.getInstance();
        boolean onGround = client == null || client.player == null || client.player.onGround();
        boolean flying = client != null && client.player != null && client.player.getAbilities().flying;
        keyPresses = MovementRules.apply(keyPresses, state, onGround, flying, ClientPranks.now());
        var mapping = ClientPranks.mirrorMapping();
        if (mapping != null) keyPresses = mapping.apply(keyPresses);
        if (state == ChatCommands.Movement.MIRRORED || state == ChatCommands.Movement.RUNNING) {
            float forward = (keyPresses.forward() ? 1 : 0) - (keyPresses.backward() ? 1 : 0);
            float left = (keyPresses.left() ? 1 : 0) - (keyPresses.right() ? 1 : 0);
            moveVector = new Vec2(left, forward).normalized();
        }
        if (state == ChatCommands.Movement.FROZEN) moveVector = Vec2.ZERO;
    }
}
