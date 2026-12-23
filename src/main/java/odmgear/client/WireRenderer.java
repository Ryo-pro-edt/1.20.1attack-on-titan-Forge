package odmgear.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import odmgear.Hook;
import odmgear.OdmGear;
import org.joml.Matrix4f;

/** Draws every player's wires from the hips to the hooks. */
@Mod.EventBusSubscriber(modid = OdmGear.ID, value = Dist.CLIENT)
public final class WireRenderer {
    private static final int SEGMENTS = 12;

    private WireRenderer() {}

    @SubscribeEvent
    public static void render(RenderLevelStageEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || mc.level == null || ClientLogic.WIRES.isEmpty()) {
            return;
        }
        float partial = e.getPartialTick();
        double now = mc.level.getGameTime() + (double) partial;
        Vec3 camera = e.getCamera().getPosition();
        PoseStack pose = e.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        boolean drawn = false;
        for (Player player : mc.level.players()) {
            ClientLogic.Wires wires = ClientLogic.WIRES.get(player.getId());
            if (wires == null || !wires.state.hooked()) {
                continue;
            }
            float yaw = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot);
            Vec3 forward = Vec3.directionFromRotation(0, yaw);
            Vec3 right = new Vec3(-forward.z, 0, forward.x);
            Vec3 waist = player.getPosition(partial).add(0, 0.85, 0).add(forward.scale(0.1));
            for (int side = 0; side < 2; side++) {
                Hook hook = wires.state.hook(side);
                Vec3 anchor = hook == null ? null : hook.position(mc.level, partial);
                if (anchor == null) {
                    continue;
                }
                Vec3 from = waist.add(right.scale(side == 0 ? -0.3 : 0.3));
                Vec3 to = from.lerp(anchor, wires.flown(side, from, anchor, now));
                line(mc, buffers, pose, camera, from, to, 0.012, 0.20f);
                Vec3 along = to.subtract(from);
                if (along.lengthSqr() > 0.2) {
                    line(mc, buffers, pose, camera, to.subtract(along.normalize().scale(0.35)), to, 0.05, 0.55f);
                }
                drawn = true;
            }
        }
        if (drawn) {
            buffers.endBatch(RenderType.leash());
        }
    }

    /** Two ribbons crossed at right angles. leash() is a triangle strip, so each needs its own getBuffer. */
    private static void line(Minecraft mc, MultiBufferSource buffers, PoseStack pose, Vec3 camera,
            Vec3 from, Vec3 to, double halfWidth, float shade) {
        Vec3 direction = to.subtract(from);
        if (direction.lengthSqr() < 1.0e-4) {
            return;
        }
        direction = direction.normalize();
        Vec3 reference = Math.abs(direction.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 a = direction.cross(reference).normalize();
        Vec3 b = direction.cross(a);
        Matrix4f matrix = pose.last().pose();
        for (Vec3 across : new Vec3[] {a, b}) {
            VertexConsumer out = buffers.getBuffer(RenderType.leash());
            for (int i = 0; i <= SEGMENTS; i++) {
                Vec3 world = from.lerp(to, (double) i / SEGMENTS);
                int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(world.subtract(direction.scale(0.1))));
                Vec3 p = world.subtract(camera);
                // Widen with distance so a far wire does not shimmer away.
                Vec3 w = across.scale(halfWidth * Math.max(1, p.length() / 12));
                vertex(out, matrix, p.add(w), shade, light);
                vertex(out, matrix, p.subtract(w), shade, light);
            }
        }
    }

    private static void vertex(VertexConsumer out, Matrix4f matrix, Vec3 p, float shade, int light) {
        out.vertex(matrix, (float) p.x, (float) p.y, (float) p.z).color(shade, shade, shade * 1.05f, 1f).uv2(light).endVertex();
    }
}
