package de.qomen.unsortierer.mixin.client;

import de.qomen.unsortierer.client.ClientPranks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    @Shadow private double accumulatedDX;
    @Shadow private double accumulatedDY;

    @Inject(method = "turnPlayer", at = @At("HEAD"), cancellable = true)
    private void unsortierer$camera(double elapsed, CallbackInfo callback) {
        if (ClientPranks.frozen()) {
            accumulatedDX = 0;
            accumulatedDY = 0;
            callback.cancel();
        }
    }

    @ModifyArgs(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
    private void unsortierer$mirror(Args args) {
        var mapping = ClientPranks.mirrorMapping();
        if (mapping == null) return;
        var delta = mapping.mouse(args.get(0), args.get(1));
        args.set(0, delta.x());
        args.set(1, delta.y());
    }

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void unsortierer$scroll(long window, double x, double y, CallbackInfo callback) {
        Minecraft client = Minecraft.getInstance();
        if (ClientPranks.frozen() && client != null && client.gui.screen() == null) callback.cancel();
    }
}
