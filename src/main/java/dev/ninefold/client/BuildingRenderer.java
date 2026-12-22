package dev.ninefold.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.ninefold.ArenaBuilding;
import dev.ninefold.NineFold;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.EntityRenderersEvent;
import java.util.Locale;

/** Original multi-part models. In model space +y is up and +z is the front; units are 1/16 block. */
public class BuildingRenderer extends EntityRenderer<ArenaBuilding> {
    private static final String[] NAMES = {"turret", "supply", "pad"};
    private final ModelPart[] models = new ModelPart[3];

    public BuildingRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        for (int i = 0; i < 3; i++) models[i] = ctx.bakeLayer(layer(NAMES[i]));
    }

    private static ModelLayerLocation layer(String n) { return new ModelLayerLocation(new ResourceLocation(NineFold.ID, n), "main"); }

    private static void box(PartDefinition root, String name, float x, float y, float z, float w, float h, float d) {
        root.addOrReplaceChild(name, CubeListBuilder.create().texOffs(0, 0).addBox(x, y, z, w, h, d), PartPose.ZERO);
    }

    static void definitions(EntityRenderersEvent.RegisterLayerDefinitions e) {
        e.registerLayerDefinition(layer("turret"), () -> {
            var m = new MeshDefinition();
            var r = m.getRoot();
            box(r, "leg_l", -7, 0, -6, 2, 2, 12);
            box(r, "leg_r", 5, 0, -6, 2, 2, 12);
            box(r, "brace", -5, 1, -1, 10, 1, 2);
            box(r, "post", -1.5f, 2, -1.5f, 3, 9, 3);
            box(r, "head", -4, 11, -4, 8, 5, 8);
            box(r, "barrel_l", -3, 12, 4, 2, 2, 8);
            box(r, "barrel_r", 1, 12, 4, 2, 2, 8);
            box(r, "drum", 4, 11, -3, 3, 4, 5);
            box(r, "sight", -1, 16, -2, 2, 2, 4);
            return LayerDefinition.create(m, 64, 64);
        });
        e.registerLayerDefinition(layer("supply"), () -> {
            var m = new MeshDefinition();
            var r = m.getRoot();
            box(r, "base", -7, 0, -5, 14, 2, 10);
            box(r, "cabinet", -5, 2, -4, 10, 12, 7);
            box(r, "screen", -3, 8, 3, 6, 4, 1);
            box(r, "tray", -4, 4, 3, 8, 1, 3);
            box(r, "canister_l", -8, 3, -3, 3, 9, 4);
            box(r, "canister_r", 5, 3, -3, 3, 9, 4);
            box(r, "mast", -1, 14, -2, 2, 4, 2);
            box(r, "lamp", -2, 18, -3, 4, 2, 4);
            return LayerDefinition.create(m, 64, 64);
        });
        e.registerLayerDefinition(layer("pad"), () -> {
            var m = new MeshDefinition();
            var r = m.getRoot();
            box(r, "disc", -7, 0, -7, 14, 2, 14);
            box(r, "ring_n", -5, 2, 4, 10, 1, 1);
            box(r, "ring_s", -5, 2, -5, 10, 1, 1);
            box(r, "ring_w", -5, 2, -4, 1, 1, 8);
            box(r, "ring_e", 4, 2, -4, 1, 1, 8);
            box(r, "pylon_a", -7, 2, -7, 2, 5, 2);
            box(r, "pylon_b", 5, 2, 5, 2, 5, 2);
            return LayerDefinition.create(m, 64, 64);
        });
    }

    @Override public void render(ArenaBuilding b, float yaw, float partial, PoseStack pose, MultiBufferSource buf, int light) {
        int index = switch (b.kind()) { case TURRET -> 0; case SUPPLY -> 1; default -> 2; };
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-b.getYRot()));
        float s = 1 + 0.1f * (b.tier() - 1);
        pose.scale(s, s, s);
        float shade = b.sapped() ? 0.45f : 1f;
        models[index].render(pose, buf.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(b))), light,
                OverlayTexture.NO_OVERLAY, shade, shade, shade, 1);
        pose.popPose();
        super.render(b, yaw, partial, pose, buf, light);
    }

    @Override public ResourceLocation getTextureLocation(ArenaBuilding b) {
        return new ResourceLocation(NineFold.ID, "textures/entity/building_" + b.team().name().toLowerCase(Locale.ROOT) + ".png");
    }
}
