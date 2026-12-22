package dev.ninefold.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.ninefold.NineFold;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = NineFold.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    static final KeyMapping RELOAD = key("reload", InputConstants.KEY_R);
    static final KeyMapping LAST = key("last_weapon", InputConstants.KEY_Q);
    static final KeyMapping TEAM = key("team_menu", InputConstants.KEY_U);
    static final KeyMapping LOADOUT = key("loadout_menu", InputConstants.KEY_B);

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.ninefold." + name, KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, code, "key.categories.ninefold");
    }

    @SubscribeEvent static void keys(RegisterKeyMappingsEvent e) {
        e.register(RELOAD); e.register(LAST); e.register(TEAM); e.register(LOADOUT);
    }
    @SubscribeEvent static void overlays(RegisterGuiOverlaysEvent e) { e.registerAboveAll("hud", Hud::render); }

    @SubscribeEvent static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(NineFold.SHOT.get(), ShotRenderer::new);
        e.registerEntityRenderer(NineFold.BUILDING.get(), BuildingRenderer::new);
    }
    @SubscribeEvent static void layerDefs(EntityRenderersEvent.RegisterLayerDefinitions e) {
        BuildingRenderer.definitions(e);
        GearLayer.definitions(e);
    }
    @SubscribeEvent static void layers(EntityRenderersEvent.AddLayers e) {
        for (String skin : e.getSkins()) {
            PlayerRenderer r = e.getSkin(skin);
            if (r != null) r.addLayer(new GearLayer(r, e.getEntityModels()));
        }
    }
}
