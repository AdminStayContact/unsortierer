package de.qomen.unsortierer.smoke;

import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicInteger;

/** Submits real vanilla dragon-head models through the transformed client classes. */
final class TripRenderSmoke {
    private TripRenderSmoke() { }

    static void verify(ClassLoader game) throws Exception {
        Class<?> modelsClass = Class.forName("net.minecraft.client.model.geom.EntityModelSet", true, game);
        Class<?> layerLocation = Class.forName("net.minecraft.client.model.geom.ModelLayerLocation", true, game);
        Class<?> modelLayers = Class.forName("net.minecraft.client.model.geom.ModelLayers", true, game);
        Class<?> modelPart = Class.forName("net.minecraft.client.model.geom.ModelPart", true, game);
        Object models = modelsClass.getMethod("vanilla").invoke(null);
        Class<?> parent = Class.forName("net.minecraft.client.renderer.entity.RenderLayerParent", true, game);
        Class<?> layerClass = Class.forName("de.qomen.unsortierer.client.TripHeads$DragonHeadLayer", true, game);
        var constructor = layerClass.getDeclaredConstructor(parent, modelsClass);
        constructor.setAccessible(true);
        Class<?> living = Class.forName("net.minecraft.client.renderer.entity.state.LivingEntityRenderState", true, game);
        Class<?> marker = Class.forName("de.qomen.unsortierer.client.TripState", true, game);
        Class<?> poseClass = Class.forName("com.mojang.blaze3d.vertex.PoseStack", true, game);
        Class<?> collectorClass = Class.forName("net.minecraft.client.renderer.SubmitNodeCollector", true, game);
        Class<?> overlays = Class.forName("de.qomen.unsortierer.client.ClientOverlays", true, game);
        AtomicInteger submits = new AtomicInteger();
        Object collector = Proxy.newProxyInstance(game, new Class<?>[]{collectorClass}, (proxy, method, args) -> {
            if (method.getName().equals("order")) return proxy;
            if (method.getName().equals("submitModel")) submits.incrementAndGet();
            return null;
        });
        var submit = layerClass.getDeclaredMethod("submit", poseClass, collectorClass, int.class, living, float.class, float.class);
        submit.setAccessible(true);
        // Villager is explicitly requested; cow exercises an animal, slime the no-head fallback.
        String[][] cases = {
                {"VILLAGER", "net.minecraft.client.model.npc.VillagerModel", "VillagerRenderState"},
                {"COW", "net.minecraft.client.model.animal.cow.CowModel", "CowRenderState"},
                {"SLIME", "net.minecraft.client.model.monster.slime.SlimeModel", "SlimeRenderState"}
        };
        for (String[] sample : cases) {
            Object location = modelLayers.getField(sample[0]).get(null);
            Object root = modelsClass.getMethod("bakeLayer", layerLocation).invoke(models, location);
            Object model = Class.forName(sample[1], true, game).getConstructor(modelPart).newInstance(root);
            Object modelParent = Proxy.newProxyInstance(game, new Class<?>[]{parent}, (proxy, method, args) -> model);
            Object layer = constructor.newInstance(modelParent, models);
            Object state = Class.forName("net.minecraft.client.renderer.entity.state." + sample[2], true, game).getConstructor().newInstance();
            living.getField("scale").setFloat(state, 1F);
            living.getField("boundingBoxHeight").setFloat(state, 1.8F);
            marker.getMethod("unsortierer$setMob", boolean.class).invoke(state, true);
            Object pose = poseClass.getConstructor().newInstance();
            overlays.getMethod("stop").invoke(null);
            submits.set(0);
            submit.invoke(layer, pose, collector, 0xF000F0, state, 0F, 0F);
            if (submits.get() != 0) throw new AssertionError("Trip rendered while inactive: " + sample[0]);
            overlays.getMethod("trip").invoke(null);
            submit.invoke(layer, pose, collector, 0xF000F0, state, 0F, 0F);
            if (submits.get() != 1) throw new AssertionError("Dragon head missing: " + sample[0]);
            marker.getMethod("unsortierer$setMob", boolean.class).invoke(state, false);
            submit.invoke(layer, pose, collector, 0xF000F0, state, 0F, 0F);
            if (submits.get() != 1) throw new AssertionError("Non-mob received a dragon head");
            marker.getMethod("unsortierer$setMob", boolean.class).invoke(state, true);
            living.getField("isInvisible").setBoolean(state, true);
            submit.invoke(layer, pose, collector, 0xF000F0, state, 0F, 0F);
            if (submits.get() != 1) throw new AssertionError("Invisible mob revealed");
        }
        overlays.getMethod("stop").invoke(null);
        System.out.println("UNSORTIERER_TRIP_SMOKE_OK: villager, cow and slime dragon-head submission");
    }
}
