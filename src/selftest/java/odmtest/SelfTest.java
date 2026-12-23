package odmtest;

import com.mojang.blaze3d.platform.InputConstants;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;
import odmgear.OdmGearItem;
import odmgear.OdmState;
import org.lwjgl.glfw.GLFW;

/** Drives the real game with key presses, logs "ODMTEST PASS/FAIL ...", then quits. Never shipped. */
@Mod("odmtest")
public class SelfTest {
    /** Runs action after delay ticks; with a condition, repeats action every 20 ticks until it holds. */
    private record Step(int delay, Runnable action, BooleanSupplier until, String what) {}

    private static final int Z = GLFW.GLFW_KEY_Z, C = GLFW.GLFW_KEY_C, SPACE = GLFW.GLFW_KEY_SPACE, SHIFT = GLFW.GLFW_KEY_LEFT_SHIFT;
    private final Minecraft mc = Minecraft.getInstance();
    private final List<Step> steps = new ArrayList<>();
    private int next, countdown, titleTicks, failures;
    private boolean creating, played;
    private int waited;
    private String lastPos;
    // measurements
    private Vec3 startPos;
    private double maxY, maxRope, minRope, maxSpeed;
    private int gasBefore;
    private boolean measureRope;
    private Vec3 anchor;

    public SelfTest() {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            script();
            MinecraftForge.EVENT_BUS.addListener(this::tick);
        }
    }

    private void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        if (mc.level == null) {
            if (played && next < steps.size()) {
                log("FAIL disconnected before step " + next + " (" + lastPos + ")");
                next = steps.size();
                mc.stop();
            }
            if (!creating && mc.getOverlay() == null && mc.screen != null && ++titleTicks > 20) {
                creating = true;
                log("creating world from screen " + mc.screen.getClass().getName());
                mc.createWorldOpenFlows().createFreshLevel("odmtest", new LevelSettings("odmtest", GameType.SURVIVAL, false,
                        Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT), new WorldOptions(1, false, false),
                        r -> r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
            }
            return;
        }
        if (mc.player == null || next >= steps.size()) return;
        LocalPlayer p = mc.player;
        played = true;
        lastPos = pos() + " health " + p.getHealth() + " ground " + p.onGround();
        maxY = Math.max(maxY, p.getY());
        maxSpeed = Math.max(maxSpeed, p.getDeltaMovement().length());
        if (measureRope && anchor != null) {
            double d = p.position().add(0, 0.9, 0).distanceTo(anchor);
            maxRope = Math.max(maxRope, d);
            minRope = Math.min(minRope, d);
        }
        if (countdown-- > 0) return;
        Step s = steps.get(next);
        if (s.until != null) {
            if (s.until.getAsBoolean()) {
                next++;
                waited = 0;
            } else if (waited > 600) {
                log("FAIL gave up waiting for " + s.what);
                failures++;
                next = steps.size();
                mc.stop();
            } else if (waited++ % 20 == 0) {
                s.action.run();
            }
            return;
        }
        next++;
        try {
            s.action.run();
        } catch (Throwable t) {
            failures++;
            log("FAIL step " + next + " threw " + t);
            t.printStackTrace();
        }
        countdown = next < steps.size() ? steps.get(next).delay : 0;
    }

    private void at(int wait, Runnable r) { steps.add(new Step(wait, r, null, null)); }

    private void until(String what, BooleanSupplier done, Runnable r) { steps.add(new Step(0, r, done, what)); }

    private boolean isBlock(int x, int y, int z, net.minecraft.world.level.block.Block block) {
        return mc.level.getBlockState(new net.minecraft.core.BlockPos(x, y, z)).is(block);
    }

    /** Teleports home and waits until the player stands there. */
    private void goHome(int yaw, int pitch) {
        at(1, () -> home(yaw, pitch));
        until("home", () -> mc.player.onGround() && mc.player.position().distanceTo(new Vec3(0.5, 200, 0.5)) < 0.5, () -> home(yaw, pitch));
        at(5, () -> {});
    }

    private void script() {
        at(80, () -> {
            MinecraftServer server = mc.getSingleplayerServer();
            server.setFlightAllowed(false);   // behave like a dedicated server: hovering would get us kicked
            if (mc.screen != null) { log("closing screen " + mc.screen.getClass().getName()); mc.setScreen(null); }
            cmd("forceload add -32 -96 32 150", "time set 6000", "gamerule doDaylightCycle false", "weather clear",
                    "gamerule sendCommandFeedback false", "gamerule fallDamage true", "gamerule doMobSpawning false",
                    "effect give @a minecraft:water_breathing 600 0 true");
            for (String id : new String[] {"odm_gear", "gas_canister"}) {
                check("recipe " + id, mc.level.getRecipeManager().byKey(new ResourceLocation("odmgear", id)).isPresent());
            }
        });
        until("stage", () -> isBlock(0, 235, 30, net.minecraft.world.level.block.Blocks.STONE_BRICKS)
                && isBlock(0, 235, 120, net.minecraft.world.level.block.Blocks.STONE), () -> {
            cmd("fill -20 199 -80 20 199 30 minecraft:grass_block", "fill -20 200 30 20 240 30 minecraft:stone_bricks",
                    "fill -12 235 100 12 235 135 minecraft:stone");
            home(0, -25);
        });
        goHome(0, -25);
        // no gear: the keys must do nothing
        at(20, () -> keys(true, Z, C));
        at(10, () -> { check("no gear, no wire", !state().hooked()); keys(false, Z, C); });
        until("gear", () -> gas() == 1200, () -> cmd("item replace entity @a armor.legs with odmgear:odm_gear"));
        at(1, () -> { mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); });
        goHome(0, 10);
        at(1, () -> { shot("0_back"); mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT); });
        at(4, () -> { shot("0_front"); mc.options.setCameraType(CameraType.FIRST_PERSON); });
        goHome(0, -25);
        at(10, () -> { check("gear worn, full gas " + gas(), gas() == 1200); shot("1_first_person"); });

        // reel in to the wall
        at(5, () -> { begin(); keys(true, Z, C); });
        at(3, () -> { check("both wires attached", state().left() != null && state().right() != null); shot("2_wires"); });
        at(15, () -> { mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); });
        at(3, () -> shot("3_third_person"));
        at(22, () -> {
            check("reeled to the wall " + pos(), mc.player.getZ() > 24 && mc.player.getY() > 204);
            check("hooks cost gas " + gas(), gas() == 1192);
            check("speed capped " + r(maxSpeed), maxSpeed > 0.6 && maxSpeed <= 2.01);
            startPos = mc.player.position();
        });
        // hang there longer than the 80-tick floating kick
        at(110, () -> check("clings to the wall, not kicked " + pos(), mc.player.position().distanceTo(startPos) < 4 && mc.player.getY() > 204));
        at(1, () -> keys(false, Z, C));
        at(2, () -> check("released", !state().hooked()));
        at(60, () -> check("landed, health " + mc.player.getHealth(), mc.player.onGround()));

        // booster: jump, press again in mid-air
        at(1, () -> cmd("effect give @a instant_health 1 10"));
        goHome(180, -20);
        at(1, () -> { begin(); keys(true, SPACE); });
        at(4, () -> { check("holding jump from the ground does not vent", !state().boosting()); keys(false, SPACE); });
        at(1, () -> keys(true, SPACE));
        at(20, () -> { check("boosting", state().boosting()); shot("4_boost"); });
        at(20, () -> {
            check("boost climbs to " + r(maxY - 200) + " blocks", maxY > 210);
            check("boost burned " + (gasBefore - gas()) + " gas in 40 ticks", Math.abs(gasBefore - gas() - 40) <= 6);
            keys(false, SPACE);
        });
        at(2, () -> check("boost stops on release", !state().boosting()));

        // running dry
        at(1, () -> cmd("item replace entity @a armor.legs with odmgear:odm_gear{Gas:12}"));
        goHome(180, -20);
        until("low gas", () -> gas() == 12, () -> {});
        at(1, () -> { begin(); keys(true, SPACE); });
        at(3, () -> keys(false, SPACE));
        at(1, () -> keys(true, SPACE));
        at(35, () -> { check("empty tank " + gas() + " stops boost", gas() == 0 && !state().boosting()); keys(false, SPACE); });
        at(5, () -> keys(true, Z));
        at(5, () -> { check("empty tank, no wire", !state().hooked()); keys(false, Z); });

        // canister
        at(40, () -> cmd("item replace entity @a weapon.mainhand with odmgear:gas_canister 2"));
        at(10, () -> KeyMapping.click(mc.options.keyUse.getKey()));
        at(10, () -> check("canister refills to " + gas() + ", left " + mc.player.getMainHandItem().getCount(),
                gas() == 1200 && mc.player.getMainHandItem().getCount() == 1));

        // swing with the winch locked
        at(1, () -> { cmd("item replace entity @a weapon.mainhand with air", "tp @a 0 220 100 0 -37"); });
        until("swing start", () -> mc.player.getY() > 212 && mc.player.getZ() > 95, () -> cmd("tp @a 0 220 100 0 -37"));
        at(0, () -> keys(true, SHIFT, Z));
        at(9, () -> {
            anchor = state().left() == null ? null : state().left().at();
            check("swing wire attached", anchor != null);
            maxRope = 0; minRope = 999; measureRope = true; maxSpeed = 0; shot("5_swing");
        });
        at(70, () -> {
            measureRope = false;
            check("rope stays taut " + r(minRope) + ".." + r(maxRope) + " speed " + r(maxSpeed), maxRope - minRope < 3 && maxSpeed > 0.4);
        });
        // anchor block destroyed
        at(1, () -> cmd("fill -12 235 100 12 235 135 air"));
        at(6, () -> { check("wire drops when its block is gone", !state().hooked()); keys(false, SHIFT, Z); });

        // one puff of gas, then a long fall: vanilla alone kicks after 80 ticks when flight is not allowed
        goHome(0, -25);
        until("high up", () -> mc.player.getY() > 280, () -> cmd("tp @a 0 300 60 0 0"));
        at(2, () -> keys(true, SPACE));
        at(5, () -> keys(false, SPACE));
        at(50, () -> log("coasting: " + pos() + ", " + serverView()));
        at(45, () -> check("long fall after boosting is not kicked: " + serverView(), mc.player.getY() < 250));
        // teleporting keeps the fall distance, so landing at home would kill
        at(1, () -> cmd("effect give @a minecraft:resistance 30 255 true"));
        at(3, () -> {});
        // mobs: a floating cow in front of the wall
        until("cow", () -> cow() != null, () -> cmd("kill @e[type=cow]", "summon cow 0.5 205 20 {NoAI:1b,NoGravity:1b}"));
        goHome(12, -12);
        at(1, () -> keys(true, Z, C));
        at(4, () -> { check("12 degrees off the cow: wires go to the wall", state().hooked() && !onCow(0) && !onCow(1)); keys(false, Z, C); });
        goHome(0, -12);
        at(1, () -> { gasBefore = gas(); keys(true, Z, C); });
        at(4, () -> { check("both wires in the cow", onCow(0) && onCow(1)); mc.options.setCameraType(CameraType.FIRST_PERSON); });
        at(5, () -> shot("6_cow"));
        at(35, () -> {
            check("reeled to the cow, distance " + r(mc.player.distanceTo(cow())), mc.player.distanceTo(cow()) < 4);
            check("hooking a mob costs gas once " + (gasBefore - gas()), gasBefore - gas() == 8);
            cmd("tp @e[type=cow] 12.5 212 5");
        });
        at(50, () -> {
            check("follows the moved cow, distance " + r(mc.player.distanceTo(cow())), onCow(0) && mc.player.distanceTo(cow()) < 5);
            cmd("kill @e[type=cow]");
        });
        at(8, () -> { check("wires leave the dead cow", !onCow(0) && !onCow(1)); keys(false, Z, C); });
        until("cow gone", () -> cow() == null, () -> {});
        until("hidden cow", () -> cow() != null, () -> cmd("kill @e[type=cow]", "summon cow 0.5 205 33 {NoAI:1b,NoGravity:1b}"));
        goHome(0, -7);
        at(1, () -> keys(true, Z));
        at(4, () -> { check("a cow behind the wall is not hooked", state().hooked() && !onCow(0)); keys(false, Z); cmd("kill @e[type=cow]"); });
        // gear taken off while hooked
        goHome(0, -25);
        at(20, () -> keys(true, Z));
        at(12, () -> { check("hooked again, health " + mc.player.getHealth(), state().hooked()); cmd("item replace entity @a armor.legs with air"); });
        at(6, () -> { check("taking the gear off drops the wire", !state().hooked()); keys(false, Z); });

        at(20, () -> {
            log("DONE failures=" + failures);
            mc.stop();
        });
    }

    private void home(int yaw, int pitch) { cmd("tp @a 0 200 0 " + yaw + " " + pitch); }

    private void begin() {
        gasBefore = gas();
        maxY = mc.player.getY();
        maxSpeed = 0;
    }

    private void cmd(String... commands) {
        MinecraftServer server = mc.getSingleplayerServer();
        server.execute(() -> {
            for (String c : commands) {
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), c);
            }
        });
    }

    private void keys(boolean down, int... codes) {
        for (int code : codes) {
            KeyMapping.set(InputConstants.Type.KEYSYM.getOrCreate(code), down);
        }
    }

    private String serverView() {
        var sp = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
        Object floating = net.minecraftforge.fml.util.ObfuscationReflectionHelper.getPrivateValue(
                net.minecraft.server.network.ServerGamePacketListenerImpl.class, sp.connection, "f_9736_");
        Object ticks = net.minecraftforge.fml.util.ObfuscationReflectionHelper.getPrivateValue(
                net.minecraft.server.network.ServerGamePacketListenerImpl.class, sp.connection, "f_9737_");
        return "server y " + r(sp.getY()) + " floating=" + floating + " ticks=" + ticks;
    }

    private net.minecraft.world.entity.Entity cow() {
        for (var e : mc.level.entitiesForRendering()) {
            if (e instanceof net.minecraft.world.entity.animal.Cow && e.isAlive() && e.getY() > 190) return e;
        }
        return null;
    }

    private boolean onCow(int side) {
        return state().hook(side) != null && state().hook(side).isOnMob();
    }

    private int gas() {
        var worn = OdmGearItem.worn(mc.player);
        return worn.isEmpty() ? -1 : OdmGearItem.gas(worn);
    }

    private OdmState state() {
        try {
            Field wires = Class.forName("odmgear.client.ClientLogic").getDeclaredField("WIRES");
            wires.setAccessible(true);
            Object mine = ((Map<?, ?>) wires.get(null)).get(mc.player.getId());
            if (mine == null) return OdmState.IDLE;
            Field state = mine.getClass().getDeclaredField("state");
            state.setAccessible(true);
            return (OdmState) state.get(mine);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private void shot(String name) {
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), m -> {});
    }

    private void check(String what, boolean ok) {
        if (!ok) failures++;
        log((ok ? "PASS " : "FAIL ") + what);
    }

    private String pos() {
        Vec3 p = mc.player.position();
        return r(p.x) + "," + r(p.y) + "," + r(p.z);
    }

    private static String r(double d) { return String.format("%.2f", d); }

    private static void log(String s) { System.out.println("ODMTEST " + s); }
}
