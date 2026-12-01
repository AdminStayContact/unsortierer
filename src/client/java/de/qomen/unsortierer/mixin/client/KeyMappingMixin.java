package de.qomen.unsortierer.mixin.client;

import de.qomen.unsortierer.client.ClientPranks;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(KeyMapping.class)
public abstract class KeyMappingMixin {
    @Shadow @Final private String name;
    @Shadow private int clickCount;

    @Inject(method = "isDown", at = @At("HEAD"), cancellable = true)
    private void unsortierer$keyState(CallbackInfoReturnable<Boolean> callback) {
        Boolean override = ClientPranks.keyOverride(name);
        if (override != null) callback.setReturnValue(override);
    }

    @Inject(method = "consumeClick", at = @At("HEAD"), cancellable = true)
    private void unsortierer$click(CallbackInfoReturnable<Boolean> callback) {
        if (Boolean.FALSE.equals(ClientPranks.keyOverride(name))) {
            // Discard blocked presses instead of replaying them after the minute expires.
            clickCount = 0;
            callback.setReturnValue(false);
        }
    }
}
