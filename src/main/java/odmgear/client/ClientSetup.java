package odmgear.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import odmgear.OdmGear;
import odmgear.OdmGearItem;

@Mod.EventBusSubscriber(modid = OdmGear.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ClientSetup {
    private ClientSetup() {}

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent e) {
        for (var key : ClientLogic.HOOK_KEYS) {
            e.register(key);
        }
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions e) {
        e.registerLayerDefinition(GearModel.LAYER, GearModel::createLayer);
    }

    @SubscribeEvent
    public static void overlays(RegisterGuiOverlaysEvent e) {
        e.registerAboveAll("odm_gear", ClientSetup::drawHud);
    }

    private static void drawHud(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.player.isSpectator()) {
            return;
        }
        ItemStack gear = OdmGearItem.worn(mc.player);
        if (gear.isEmpty()) {
            return;
        }

        // Brackets beside the crosshair: grey = no anchor in reach, green = ready, orange = attached.
        if (mc.options.getCameraType().isFirstPerson()) {
            for (int side = 0; side < 2; side++) {
                int out = side == 0 ? -1 : 1;
                int color = ClientLogic.local().state.hook(side) != null ? 0xFFFFAA33
                        : ClientLogic.targetInRange[side] ? 0xFF66FF66 : 0x80AAAAAA;
                int x = width / 2 + out * 14;
                int y = height / 2;
                g.fill(x, y - 5, x + 1, y + 5, color);
                int inner = x - out * 2;
                g.fill(Math.min(x, inner), y - 5, Math.max(x, inner) + 1, y - 4, color);
                g.fill(Math.min(x, inner), y + 4, Math.max(x, inner) + 1, y + 5, color);
            }
        }

        // Gas gauge to the right of the hotbar, clear of a left-handed player's offhand slot.
        int max = OdmGear.GAS_CAPACITY.get();
        int gas = OdmGearItem.gas(gear);
        int x = width / 2 + 124;
        int y = height - 10;
        int barWidth = 50;
        int color = gas * 5 < max ? 0xFFFF5555 : 0xFF6FD3F2;
        g.drawString(mc.font, Component.translatable("hud.odmgear.gas", gas * 100 / max), x, y - 11, color);
        g.fill(x - 1, y - 1, x + barWidth + 1, y + 5, 0xC0000000);
        g.fill(x, y, x + barWidth * gas / max, y + 4, color);
    }
}
