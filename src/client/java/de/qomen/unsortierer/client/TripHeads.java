package de.qomen.unsortierer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.object.skull.SkullModelBase;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.SkullBlockRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.level.block.SkullBlock;

public final class TripHeads {
    private TripHeads() { }
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void register() {
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) ->
                helper.register(new DragonHeadLayer((RenderLayerParent) renderer, context.getModelSet())));
    }

    private static final class DragonHeadLayer<S extends LivingEntityRenderState, M extends EntityModel<S>> extends RenderLayer<S, M> {
        private final SkullModelBase dragon;
        DragonHeadLayer(RenderLayerParent<S, M> parent, EntityModelSet models) {
            super(parent);
            dragon = SkullBlockRenderer.createModel(models, SkullBlock.Types.DRAGON);
        }
        @Override
        public void submit(PoseStack pose, SubmitNodeCollector collector, int light, S state, float yaw, float pitch) {
            if (!ClientOverlays.tripActive() || state.isInvisible || !((TripState) state).unsortierer$isMob()) return;
            pose.pushPose();
            M model = getParentModel();
            model.root().translateAndRotate(pose);
            if (model instanceof HeadedModel headed) {
                headed.translateToHead(pose);
            } else if (model.root().hasChild("head")) {
                model.root().getChild("head").translateAndRotate(pose);
            } else {
                // Blobs and models without a head bone still get a head on top.
                pose.translate(0, 1.5F - state.boundingBoxHeight / Math.max(.1F, state.scale), 0);
            }
            pose.scale(1.1875F, 1.1875F, 1.1875F);
            SkullBlockRenderer.submitSkull(state.ageInTicks, pose, collector, light, dragon,
                    SkullBlockRenderer.getSkullRenderType(SkullBlock.Types.DRAGON, null), state.outlineColor, null);
            pose.popPose();
        }
    }
}
