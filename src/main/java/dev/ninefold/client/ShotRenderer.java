package dev.ninefold.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.ninefold.ArenaShot;
import dev.ninefold.NineFold;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public class ShotRenderer extends EntityRenderer<ArenaShot> {
    public ShotRenderer(EntityRendererProvider.Context ctx) { super(ctx); }

    @Override public void render(ArenaShot s, float yaw, float partial, PoseStack pose, MultiBufferSource buf, int light) {
        String key = switch (s.weapon().kind) {
            case ROCKET -> "rocket"; case GRENADE -> "grenade"; case STICKY -> "sticky"; default -> "dart";
        };
        var v = s.getDeltaMovement();
        pose.pushPose();
        if (v.lengthSqr() > 1e-4) {
            pose.mulPose(Axis.YP.rotationDegrees((float) Math.toDegrees(Math.atan2(v.x, v.z))));
            pose.mulPose(Axis.XP.rotationDegrees((float) -Math.toDegrees(Math.atan2(v.y, v.horizontalDistance()))));
        }
        Minecraft.getInstance().getItemRenderer().renderStatic(new ItemStack(NineFold.SHOT_ITEMS.get(key).get()),
                ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buf, s.level(), s.getId());
        pose.popPose();
    }

    @Override public ResourceLocation getTextureLocation(ArenaShot s) { return InventoryMenu.BLOCK_ATLAS; }
}
