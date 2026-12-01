package de.qomen.unsortierer.mixin.client;

import de.qomen.unsortierer.client.TripState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(LivingEntityRenderState.class)
public class TripRenderStateMixin implements TripState {
    @Unique private boolean unsortierer$mob;
    public boolean unsortierer$isMob() { return unsortierer$mob; }
    public void unsortierer$setMob(boolean value) { unsortierer$mob = value; }
}
