package com.neko.autofisher.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.neko.autofisher.FishingConfig;
import com.neko.autofisher.FishingController;
import com.neko.autofisher.FishingNativeCapture;
import com.neko.autofisher.NekoFisherFishing;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

public final class NekoFisherFishingClient implements ClientModInitializer {
    public static final FishingController CONTROLLER = new FishingController();
    private static final FishingNativeCapture NATIVE_CAPTURE = new FishingNativeCapture();
    private static KeyMapping toggleKey;
    private boolean pausedForScreen;

    @Override
    public void onInitializeClient() {
        toggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.fisherfishing.toggle", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F8, KeyMapping.Category.MISC));
        ClientTickEvents.END_CLIENT_TICK.register(this::onClientTick);
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, NekoFisherFishing.id("native_capture"),
                (graphics, tickCounter) -> NATIVE_CAPTURE.onRenderFrame());
        NekoFisherFishing.LOGGER.info("Neko Auto Fisher Fabric client initialized");
    }

    private void onClientTick(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            CONTROLLER.disable(); NATIVE_CAPTURE.reset(); pausedForScreen = false; return;
        }
        while (toggleKey.consumeClick()) {
            if (mc.gui.screen() != null) continue;
            CONTROLLER.toggle(); NATIVE_CAPTURE.reset();
            boolean enabled = CONTROLLER.isEnabled();
            mc.player.sendOverlayMessage(Component.literal(enabled ? "[Auto Fisher] ENABLED" : "[Auto Fisher] DISABLED"));
            NekoFisherFishing.LOGGER.info("[Auto Fisher] {}", enabled ? "ON" : "OFF");
        }
        if (!CONTROLLER.isEnabled()) return;
        if (mc.gui.screen() != null) {
            if (!pausedForScreen) { CONTROLLER.pause(); NATIVE_CAPTURE.resetForScreen(); pausedForScreen = true; }
            return;
        }
        if (pausedForScreen) { CONTROLLER.resume(); NATIVE_CAPTURE.resetForScreen(); pausedForScreen = false; return; }
        if (!mc.player.getMainHandItem().is(Items.FISHING_ROD)) {
            CONTROLLER.disable(); NATIVE_CAPTURE.reset();
            mc.player.sendOverlayMessage(Component.literal("[Auto Fisher] Fishing rod required!")); return;
        }
        if (CONTROLLER.getState() == FishingController.State.CASTING
                && FishingConfig.stopWhenInventoryFull() && mc.player.getInventory().getFreeSlot() < 0) {
            CONTROLLER.disable(); NATIVE_CAPTURE.reset();
            mc.player.sendOverlayMessage(Component.literal("[Auto Fisher] Inventory full - stopped"));
            NekoFisherFishing.LOGGER.info("[Auto Fisher] Inventory full; automation stopped"); return;
        }
        FishingNativeCapture.Observation observation = NATIVE_CAPTURE.getObservation();
        boolean hookPresent = mc.player.fishing != null;
        CONTROLLER.tick(observation.hudVisible(), observation.insideGreen(), hookPresent,
                () -> { NATIVE_CAPTURE.reset(); rightClick(mc); }, () -> rightClick(mc));
    }

    private void rightClick(Minecraft mc) {
        if (mc.player == null || mc.gameMode == null || mc.gui.screen() != null
                || !mc.player.getMainHandItem().is(Items.FISHING_ROD)) return;
        mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
        NekoFisherFishing.LOGGER.info("[Auto Fisher] Right-click executed");
    }
}
