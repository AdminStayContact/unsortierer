package de.qomen.unsortierer.mixin.client;

import com.mojang.blaze3d.platform.InputConstants;
import de.qomen.unsortierer.client.ClientChaos;
import de.qomen.unsortierer.client.ClientPranks;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerScreen.class)
public abstract class ContainerInteractionMixin {
    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void unsortierer$click(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> callback) {
        if (ClientChaos.busy() || ClientPranks.frozen()) callback.setReturnValue(false);
    }

    @Inject(method = "mouseReleased", at = @At("HEAD"), cancellable = true)
    private void unsortierer$release(MouseButtonEvent event, CallbackInfoReturnable<Boolean> callback) {
        if (ClientChaos.busy() || ClientPranks.frozen()) callback.setReturnValue(false);
    }

    @Inject(method = "mouseDragged", at = @At("HEAD"), cancellable = true)
    private void unsortierer$drag(MouseButtonEvent event, double x, double y, CallbackInfoReturnable<Boolean> callback) {
        if (ClientChaos.busy() || ClientPranks.frozen()) callback.setReturnValue(false);
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void unsortierer$key(KeyEvent event, CallbackInfoReturnable<Boolean> callback) {
        if (event.key() == InputConstants.KEY_ESCAPE) return;
        if (ClientChaos.busy() || ClientPranks.frozen()) callback.setReturnValue(false);
    }
}
