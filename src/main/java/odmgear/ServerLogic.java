package odmgear;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

/**
 * Movement itself runs on the client, as all player movement does. The server owns the gas,
 * checks what the client asks for, protects from fall damage, and tells other players.
 */
public final class ServerLogic {
    /** Fall distance forgiven while wearing the gear, on top of the vanilla 3 blocks. */
    private static final float SAFE_FALL = 10f;
    private static final int GAS_STEP = 5;
    /** ServerGamePacketListenerImpl.aboveGroundTickCount: dedicated servers kick at 80. */
    private static final Field FLOATING_TICKS =
            ObfuscationReflectionHelper.findField(ServerGamePacketListenerImpl.class, "f_9737_");

    private static final class Session {
        OdmState state = OdmState.IDLE;
        int burned;
        /** Launched by the gear and not landed yet. */
        boolean airborne;
    }

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    private ServerLogic() {}

    static void handle(ServerPlayer player, OdmState wanted) {
        Session session = SESSIONS.computeIfAbsent(player.getUUID(), id -> new Session());
        OdmState old = session.state;
        OdmState granted = OdmState.IDLE;
        ItemStack gear = OdmGearItem.worn(player);
        if (canUse(player, gear)) {
            Hook left = grantHook(player, gear, old.left(), wanted.left());
            Hook right = grantHook(player, gear, old.right(), wanted.right());
            granted = new OdmState(left, right, wanted.boosting() && hasGas(player, gear, 1));
        }
        session.state = granted;
        if (!granted.equals(old)) {
            Net.sendToWatchers(player, granted);
        }
        if (!granted.equals(wanted)) {
            Net.sendTo(player, player.getId(), granted);
        }
    }

    private static Hook grantHook(ServerPlayer player, ItemStack gear, Hook old, Hook wanted) {
        if (wanted == null || wanted.equals(old)) {
            return wanted;
        }
        int cost = OdmGear.HOOK_GAS_COST.get();
        if (!inReach(player, wanted) || !hasGas(player, gear, cost)) {
            return null;
        }
        Entity mob = wanted.mob(player.level());
        // The hook has to be in the mob, not somewhere off to its side.
        if (mob != null && !mob.getBoundingBox().inflate(1).contains(mob.position().add(wanted.at()))) {
            return null;
        }
        burn(player, gear, cost);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 0.6f, 1.5f);
        Vec3 point = wanted.position(player.level());
        player.level().playSound(null, point.x, point.y, point.z,
                SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 1f, 0.8f);
        return wanted;
    }

    /** False too for a mob that is dead or gone. Written so that a NaN position fails the test. */
    private static boolean inReach(Player player, Hook hook) {
        Vec3 point = hook.position(player.level());
        return point != null && player.position().distanceTo(point) <= OdmGear.RANGE.get() + 16;
    }

    private static boolean canUse(Player player, ItemStack gear) {
        return !gear.isEmpty() && player.isAlive() && !player.isSpectator() && !player.isPassenger();
    }

    private static boolean hasGas(Player player, ItemStack gear, int amount) {
        return player.getAbilities().instabuild || OdmGearItem.gas(gear) >= amount;
    }

    private static void burn(Player player, ItemStack gear, int amount) {
        if (!player.getAbilities().instabuild && amount > 0) {
            OdmGearItem.setGas(gear, OdmGearItem.gas(gear) - amount);
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer player)) {
            return;
        }
        Session session = SESSIONS.get(player.getUUID());
        if (session == null) {
            return;
        }
        session.airborne = session.state.active() || (session.airborne && !player.onGround());
        if (session.airborne) {
            // Also while coasting: at this speed a client can outrun chunk loading and stall in mid-air.
            resetFloating(player);
        }
        if (!session.state.active()) {
            return;
        }
        ItemStack gear = OdmGearItem.worn(player);
        OdmState state = session.state;
        OdmState next = !canUse(player, gear) ? OdmState.IDLE : new OdmState(
                state.left() != null && inReach(player, state.left()) ? state.left() : null,
                state.right() != null && inReach(player, state.right()) ? state.right() : null,
                state.boosting() && hasGas(player, gear, 1));
        if (!next.equals(state)) {
            session.state = next;
            Net.sendToWatchers(player, next);
            Net.sendTo(player, player.getId(), next);
        }
        if (!next.active()) {
            return;
        }
        player.resetFallDistance();
        if (next.boosting()) {
            // Written to the item in steps, as every change re-sends the equipment to nearby players.
            if (++session.burned >= GAS_STEP) {
                burn(player, gear, session.burned);
                session.burned = 0;
            }
            if (player.tickCount % 4 == 0) {
                player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.2f, 1.6f);
            }
        }
    }

    private static void resetFloating(ServerPlayer player) {
        try {
            FLOATING_TICKS.setInt(player.connection, 0);
        } catch (IllegalAccessException ex) {
            throw new IllegalStateException(ex);
        }
    }

    @SubscribeEvent
    public static void fall(LivingFallEvent e) {
        if (e.getEntity() instanceof Player player && !OdmGearItem.worn(player).isEmpty()) {
            e.setDistance(Math.max(0, e.getDistance() - SAFE_FALL));
        }
    }

    @SubscribeEvent
    public static void startTracking(PlayerEvent.StartTracking e) {
        if (e.getEntity() instanceof ServerPlayer watcher && e.getTarget() instanceof ServerPlayer target) {
            Session session = SESSIONS.get(target.getUUID());
            Net.sendTo(watcher, target.getId(), session == null ? OdmState.IDLE : session.state);
        }
    }

    @SubscribeEvent
    public static void changeDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        SESSIONS.remove(e.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent e) {
        SESSIONS.remove(e.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        SESSIONS.remove(e.getEntity().getUUID());
    }
}
