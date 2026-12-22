package dev.ninefold.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.ninefold.NineFold;
import dev.ninefold.core.*;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.EntityRenderersEvent;
import java.util.Locale;

/** Team uniform over the player model plus class-specific headgear and back gear. */
public class GearLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private final PlayerModel<AbstractClientPlayer> uniform;
    private final ModelPart[][] gear = new ModelPart[ClassType.values().length][2];

    public GearLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, EntityModelSet set) {
        super(parent);
        uniform = new PlayerModel<>(set.bakeLayer(layer("uniform")), false);
        for (ClassType c : ClassType.values()) {
            ModelPart root = set.bakeLayer(layer("gear_" + c.id()));
            gear[c.ordinal()][0] = root.getChild("head");
            gear[c.ordinal()][1] = root.getChild("body");
        }
    }

    private static ModelLayerLocation layer(String n) { return new ModelLayerLocation(new ResourceLocation(NineFold.ID, n), "main"); }

    // head boxes and body boxes as {x, y, z, width, height, depth}; y grows downwards in player space
    private static float[][][] shapes(ClassType c) {
        return switch (c) {
            case RUNNER -> new float[][][]{{{-4.5f,-7,-4.5f,9,2,9},{-3,-6,-7,6,1,3}}, {{-4,9,-3,8,2,1}}};
            case BOMBARDIER -> new float[][][]{{{-5,-9,-5,10,4,10},{-5.5f,-5,-5.5f,11,1,11}}, {{-3,1,2,6,9,3},{-1,-2,3,2,4,2}}};
            case TORCH -> new float[][][]{{{-3,-4,-6,6,5,2},{-5,-6,-2,1,4,4},{4,-6,-2,1,4,4}}, {{-4,1,2,3,9,3},{1,1,2,3,9,3}}};
            case BLASTER -> new float[][][]{{{-4.5f,-9.5f,-4.5f,9,2,9},{1,-5,-5,3,3,1}}, {{-4.5f,3,-3,9,2,1},{-3,2,-4,2,4,1},{1,2,-4,2,4,1}}};
            case BULWARK -> new float[][][]{{{-4.5f,-8.5f,-4.5f,9,1,9}}, {{-5,0,-3.5f,10,8,1},{-5,0,2.5f,10,8,1},{-7,-1,-3,3,3,6},{4,-1,-3,3,3,6}}};
            case BUILDER -> new float[][][]{{{-4.5f,-10,-4.5f,9,3,9},{-5,-7,-7,10,1,3},{-1,-11,-3,2,1,6}}, {{-4.5f,9,-3,9,2,6},{2,11,-4,2,3,2}}};
            case MENDER -> new float[][][]{{{-3,-3,-5,6,3,1},{-1,-10,-4.5f,2,2,1}}, {{-4,0,2,8,10,3},{-1,2,5,2,6,1},{-3,4,5,6,2,1}}};
            case MARKSMAN -> new float[][][]{{{-6,-7,-6,12,1,12},{-4,-10,-4,8,3,8}}, {{3,-1,2,2,13,2},{-4,6,2,6,4,2}}};
            case SHADE -> new float[][][]{{{-4.5f,-9,-4.5f,9,2,9},{-6,-7,-6,12,1,12},{-4.25f,-3,-4.5f,8.5f,3,1}}, {{-1,0,-2.6f,2,7,1},{-4.5f,9,-2.5f,9,5,5}}};
        };
    }

    static void definitions(EntityRenderersEvent.RegisterLayerDefinitions e) {
        e.registerLayerDefinition(layer("uniform"), () -> LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(0.3f), false), 64, 64));
        for (ClassType c : ClassType.values()) {
            e.registerLayerDefinition(layer("gear_" + c.id()), () -> {
                var mesh = new MeshDefinition();
                float[][][] s = shapes(c);
                String[] names = {"head", "body"};
                for (int i = 0; i < 2; i++) {
                    var cubes = CubeListBuilder.create().texOffs(0, 0);
                    for (float[] b : s[i]) cubes.addBox(b[0], b[1], b[2], b[3], b[4], b[5]);
                    mesh.getRoot().addOrReplaceChild(names[i], cubes, PartPose.ZERO);
                }
                return LayerDefinition.create(mesh, 64, 64);
            });
        }
    }

    @Override public void render(PoseStack pose, MultiBufferSource buf, int light, AbstractClientPlayer player,
                                 float swing, float amount, float partial, float age, float yaw, float pitch) {
        var s = ClientData.STATES.get(player.getUUID());
        if (s == null || s.cls() < 0 || player.isInvisible()) return;
        ClassType cls = ClassType.byId(s.cls());
        Team team = Team.byId(s.team());
        // enemies see the disguise: the chosen class wearing their own colours
        if (s.disguise() >= 0 && ClientData.myTeam().enemyOf(team)) {
            cls = ClassType.byId(s.disguise());
            team = team.opposite();
        }
        String t = team.name().toLowerCase(Locale.ROOT);
        getParentModel().copyPropertiesTo(uniform);
        uniform.hat.visible = uniform.jacket.visible = uniform.leftSleeve.visible = uniform.rightSleeve.visible = false;
        uniform.leftPants.visible = uniform.rightPants.visible = false;
        VertexConsumer cloth = buf.getBuffer(RenderType.entityCutoutNoCull(
                new ResourceLocation(NineFold.ID, "textures/entity/uniform_" + cls.id() + "_" + t + ".png")));
        uniform.renderToBuffer(pose, cloth, light, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
        VertexConsumer metal = buf.getBuffer(RenderType.entityCutoutNoCull(
                new ResourceLocation(NineFold.ID, "textures/entity/building_" + t + ".png")));
        ModelPart head = gear[cls.ordinal()][0], body = gear[cls.ordinal()][1];
        head.copyFrom(getParentModel().head);
        body.copyFrom(getParentModel().body);
        head.render(pose, metal, light, OverlayTexture.NO_OVERLAY);
        body.render(pose, metal, light, OverlayTexture.NO_OVERLAY);
    }
}
