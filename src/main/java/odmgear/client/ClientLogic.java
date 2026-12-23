package odmgear.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import odmgear.Hook;
import odmgear.Net;
import odmgear.OdmGear;
import odmgear.OdmGearItem;
import odmgear.OdmState;
import org.lwjgl.glfw.GLFW;

/** Keys and flight physics of the local player, plus what is known about everyone else's wires. */
@Mod.EventBusSubscriber(modid = OdmGear.ID, value = Dist.CLIENT)
public final class ClientLogic {
    static final KeyMapping[] HOOK_KEYS = {
            key("key.odmgear.hook_left", GLFW.GLFW_KEY_Z), key("key.odmgear.hook_right", GLFW.GLFW_KEY_C)};

    /** Speed of the hook leaving the gear, in blocks per tick. */
    private static final double HOOK_SPEED = 8;
    /** Where to look for an anchor: {degrees outward, degrees up}, best first. */
    private static final float[][] AIM = {{8, 0}, {4, 0}, {0, 0}, {14, 4}, {8, 10}, {0, 10}, {20, 8}, {14, 18}};

    /** One player's wires as drawn: the state, and when each hook was fired (level game time). */
    static final class Wires {
        OdmState state = OdmState.IDLE;
        final long[] fired = new long[2];

        void set(OdmState next, long now) {
            for (int side = 0; side < 2; side++) {
                if (next.hook(side) != null && !next.hook(side).equals(state.hook(side))) {
                    fired[side] = now;
                }
            }
            state = next;
        }

        /** How far the hook has flown towards its anchor, 0 to 1. */
        double flown(int side, Vec3 from, Vec3 anchor, double now) {
            double distance = Math.max(0.1, from.distanceTo(anchor));
            return Mth.clamp((now - fired[side]) * HOOK_SPEED / distance, 0, 1);
        }
    }

    static final Map<Integer, Wires> WIRES = new HashMap<>();

    private static final BlockPos[] anchorBlock = new BlockPos[2];
    /** Current rope length per side; negative until the hook has bitten. */
    private static final double[] rope = {-1, -1};
    static final boolean[] targetInRange = new boolean[2];
    private static boolean wasOnGround = true;
    private static boolean jumpWasDown;
    private static boolean boostArmed;
    /** True from the first pull or thrust until touching down: air drag is reduced meanwhile. */
    private static boolean flying;

    private ClientLogic() {}

    private static KeyMapping key(String name, int code) {
        return new KeyMapping(name, KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, code, "key.categories.odmgear");
    }

    public static void receive(int entityId, OdmState state) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        if (mc.player != null && mc.player.getId() == entityId) {
            // The server overruled us. Only ever take away: a newer request may be on its way.
            OdmState mine = local().state;
            local().set(new OdmState(state.left() == null ? null : mine.left(),
                    state.right() == null ? null : mine.right(), mine.boosting() && state.boosting()), mc.level.getGameTime());
            boostArmed &= state.boosting();
            return;
        }
        if (state.active()) {
            WIRES.computeIfAbsent(entityId, id -> new Wires()).set(state, mc.level.getGameTime());
        } else {
            WIRES.remove(entityId);
        }
    }

    static Wires local() {
        return WIRES.computeIfAbsent(Minecraft.getInstance().player.getId(), id -> new Wires());
    }

    @SubscribeEvent
    public static void loggedOut(ClientPlayerNetworkEvent.LoggingOut e) {
        reset();
    }

    /** Respawning or changing dimension replaces the local player. */
    @SubscribeEvent
    public static void cloned(ClientPlayerNetworkEvent.Clone e) {
        reset();
    }

    private static void reset() {
        WIRES.clear();
        rope[0] = rope[1] = -1;
        boostArmed = flying = false;
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase == TickEvent.Phase.END && e.side.isClient()) {
            Wires wires = WIRES.get(e.player.getId());
            if (wires != null && wires.state.boosting()) {
                vent(e.player);
            }
        }
        if (!(e.player instanceof LocalPlayer player) || player != Minecraft.getInstance().player) {
            return;
        }
        if (e.phase == TickEvent.Phase.START) {
            wasOnGround = player.onGround();
        } else {
            update(player);
        }
    }

    /** A jet of gas from the small of the back, laid along the path flown this tick so it stays unbroken. */
    private static void vent(Player player) {
        Vec3 back = Vec3.directionFromRotation(0, player.yBodyRot).scale(-0.45).add(0, 0.8, 0);
        Vec3 before = new Vec3(player.xo, player.yo, player.zo);
        Vec3 jet = player.getLookAngle().scale(-0.12).add(0, -0.08, 0);
        var random = player.getRandom();
        for (int i = 0; i < 4; i++) {
            Vec3 at = before.lerp(player.position(), (i + random.nextDouble()) / 4).add(back);
            player.level().addParticle(ParticleTypes.CLOUD, at.x, at.y, at.z,
                    jet.x + random.nextGaussian() * 0.02, jet.y + random.nextGaussian() * 0.02, jet.z + random.nextGaussian() * 0.02);
        }
    }

    private static void update(LocalPlayer player) {
        Minecraft mc = Minecraft.getInstance();
        Wires wires = local();
        OdmState old = wires.state;
        ItemStack gear = OdmGearItem.worn(player);
        long now = player.level().getGameTime();
        boolean usable = !gear.isEmpty() && player.isAlive() && !player.isSpectator() && !player.isPassenger()
                && !player.getAbilities().flying && !player.isFallFlying() && !player.isSleeping();
        boolean jumpDown = mc.options.keyJump.isDown() && mc.screen == null;

        OdmState next = OdmState.IDLE;
        if (usable) {
            Hook[] hooks = new Hook[2];
            Hook mob = aimAtMob(player);
            for (int side = 0; side < 2; side++) {
                hooks[side] = updateHook(player, gear, side, old.hook(side), mob);
            }
            boolean hooked = hooks[0] != null || hooks[1] != null;
            if (player.onGround() || !jumpDown || player.isInWater()) {
                boostArmed = false;
            } else if ((!jumpWasDown && !wasOnGround) || hooked) {
                // A fresh press in mid-air, so that holding jump to hop along does not waste gas.
                boostArmed = true;
            }
            next = new OdmState(hooks[0], hooks[1], boostArmed && hasGas(player, gear, 1));
        } else {
            boostArmed = flying = false;
            targetInRange[0] = targetInRange[1] = false;
        }
        jumpWasDown = jumpDown;

        if (!next.equals(old)) {
            wires.set(next, now);
            Net.sendToServer(next);
        }
        for (int side = 0; side < 2; side++) {
            if (next.hook(side) == null) {
                rope[side] = -1;
            }
        }
        if (usable) {
            fly(player, wires, now);
        }
    }

    private static boolean hasGas(Player player, ItemStack gear, int amount) {
        return player.getAbilities().instabuild || OdmGearItem.gas(gear) >= amount;
    }

    /** Hold the key to stay attached; while held without an anchor it keeps looking for one. */
    private static Hook updateHook(LocalPlayer player, ItemStack gear, int side, Hook hook, Hook mob) {
        boolean held = HOOK_KEYS[side].isDown() && Minecraft.getInstance().screen == null;
        if (hook != null) {
            targetInRange[side] = true;
            Vec3 anchor = hook.position(player.level());
            boolean gone = anchor == null || !hook.isOnMob() && player.level().getBlockState(anchorBlock[side])
                    .getCollisionShape(player.level(), anchorBlock[side]).isEmpty();
            return held && !gone && player.position().distanceTo(anchor) <= OdmGear.RANGE.get() + 12 ? hook : null;
        }
        BlockHitResult hit = mob != null ? null : aimAtBlock(player, side);
        targetInRange[side] = mob != null || hit != null;
        if (!held || !targetInRange[side] || !hasGas(player, gear, OdmGear.HOOK_GAS_COST.get())) {
            return null;
        }
        rope[side] = -1;
        if (mob != null) {
            return mob;
        }
        anchorBlock[side] = hit.getBlockPos();
        return Hook.onBlock(hit.getLocation());
    }

    /**
     * The nearest visible mob under the crosshair, with some leeway that grows with distance.
     * It takes precedence over blocks: otherwise the outward spread of the wires would miss it.
     */
    private static Hook aimAtMob(LocalPlayer player) {
        double range = OdmGear.RANGE.get();
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(range));
        Hook best = null;
        double bestDistance = range;
        for (LivingEntity mob : player.level().getEntitiesOfClass(LivingEntity.class,
                new AABB(eye, end).inflate(2), m -> Hook.canHold(m) && !m.isInvisibleTo(player))) {
            AABB box = mob.getBoundingBox();
            double leeway = 0.2 + 0.015 * eye.distanceTo(box.getCenter());
            Vec3 near = box.contains(eye) ? null : box.inflate(leeway).clip(eye, end).orElse(null);
            if (near == null) {
                continue;
            }
            Vec3 point = new Vec3(Mth.clamp(near.x, box.minX, box.maxX), Mth.clamp(near.y, box.minY, box.maxY),
                    Mth.clamp(near.z, box.minZ, box.maxZ));
            double distance = eye.distanceTo(point);
            if (distance < bestDistance && clip(player, eye, point).getType() == HitResult.Type.MISS) {
                best = Hook.onMob(mob, point);
                bestDistance = distance;
            }
        }
        return best;
    }

    private static BlockHitResult clip(LocalPlayer player, Vec3 from, Vec3 to) {
        return player.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
    }

    private static BlockHitResult aimAtBlock(LocalPlayer player, int side) {
        Vec3 eye = player.getEyePosition();
        float outward = side == 0 ? -1 : 1;
        for (float[] offset : AIM) {
            float pitch = Math.max(-90, player.getXRot() - offset[1]);
            Vec3 direction = Vec3.directionFromRotation(pitch, player.getYRot() + outward * offset[0]);
            BlockHitResult hit = clip(player, eye, eye.add(direction.scale(OdmGear.RANGE.get())));
            if (hit.getType() == HitResult.Type.BLOCK) {
                return hit;
            }
        }
        return null;
    }

    /** Runs after vanilla movement for this tick, so it shapes the velocity used by the next one. */
    private static void fly(LocalPlayer player, Wires wires, long now) {
        Vec3 v = player.getDeltaMovement();
        Vec3 waist = player.position().add(0, 0.9, 0);
        Vec3 pull = Vec3.ZERO;
        boolean attached = false;
        // Sneaking locks the winch: swing on a rope of fixed length.
        boolean reeling = !player.isShiftKeyDown();

        for (int side = 0; side < 2; side++) {
            Hook hook = wires.state.hook(side);
            Vec3 anchor = hook == null ? null : hook.position(player.level());
            if (anchor == null || wires.flown(side, waist, anchor, now) < 1) {
                continue;
            }
            attached = true;
            Vec3 toAnchor = anchor.subtract(waist);
            double distance = Math.max(0.01, toAnchor.length());
            Vec3 direction = toAnchor.scale(1 / distance);
            if (rope[side] < 0) {
                rope[side] = distance;
                if (player.onGround() && reeling && toAnchor.y > 0) {
                    v = new Vec3(v.x, Math.max(v.y, 0.42), v.z);
                }
            }
            if (reeling) {
                rope[side] = Math.min(rope[side], distance);
                pull = pull.add(direction.scale(OdmGear.REEL_FORCE.get() * Math.min(1, distance / 5)));
            }
            // Measured against the mob, so that one running or flying off drags the player along.
            Entity mob = hook.mob(player.level());
            Vec3 drift = mob == null ? Vec3.ZERO : mob.position().subtract(mob.xo, mob.yo, mob.zo);
            double away = drift.subtract(v).dot(direction);
            if (distance > rope[side] && away > 0) {
                v = v.add(direction.scale(away));
            }
            if (distance > rope[side] + 0.05) {
                v = v.add(direction.scale(Math.min(0.3, (distance - rope[side]) * 0.2)));
            }
            if (reeling && distance < 3) {
                v = v.scale(0.8);
            }
        }

        boolean boosting = wires.state.boosting();
        if (attached || boosting) {
            flying = true;
        } else if (player.onGround() || player.isInWater() || player.onClimbable()) {
            flying = false;
        }
        if (!flying) {
            return;
        }

        if (!wasOnGround && !player.onGround() && !player.isInWater()) {
            // Vanilla has just multiplied horizontal speed by 0.91; give most of it back.
            double keep = (attached || boosting ? 0.985 : 0.975) / 0.91;
            v = new Vec3(v.x * keep, v.y, v.z * keep);
            Vec3 forward = Vec3.directionFromRotation(0, player.getYRot());
            Vec3 left = new Vec3(forward.z, 0, -forward.x);
            v = v.add(forward.scale(player.zza * 0.02)).add(left.scale(player.xxa * 0.03));
        }
        v = v.add(pull);
        if (boosting) {
            Vec3 thrust = player.getLookAngle().add(0, 0.6, 0);
            if (pull.lengthSqr() > 1.0e-6) {
                thrust = thrust.add(pull.normalize().scale(0.7));
            }
            v = v.add(thrust.normalize().scale(OdmGear.BOOST_FORCE.get()));
        }
        double speed = v.length();
        double max = OdmGear.MAX_SPEED.get();
        // Free fall may exceed the limit; only the gear's own push is capped.
        if (speed > max && (attached || boosting)) {
            v = v.scale(max / speed);
        }
        player.setDeltaMovement(v);
    }
}
