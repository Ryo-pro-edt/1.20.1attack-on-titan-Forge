package odmgear;

import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(OdmGear.ID)
public class OdmGear {
    public static final String ID = "odmgear";

    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    public static final RegistryObject<Item> GEAR = ITEMS.register("odm_gear", OdmGearItem::new);
    public static final RegistryObject<Item> CANISTER = ITEMS.register("gas_canister", GasCanisterItem::new);

    public static final ForgeConfigSpec CONFIG;
    public static final ForgeConfigSpec.IntValue GAS_CAPACITY;
    public static final ForgeConfigSpec.IntValue HOOK_GAS_COST;
    public static final ForgeConfigSpec.DoubleValue RANGE;
    public static final ForgeConfigSpec.DoubleValue REEL_FORCE;
    public static final ForgeConfigSpec.DoubleValue BOOST_FORCE;
    public static final ForgeConfigSpec.DoubleValue MAX_SPEED;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        GAS_CAPACITY = b.comment("Gas capacity. The booster burns 1 per tick (20 per second).")
                .defineInRange("gasCapacity", 1200, 20, 1_000_000);
        HOOK_GAS_COST = b.comment("Gas used each time a hook is fired.")
                .defineInRange("hookGasCost", 4, 0, 10_000);
        RANGE = b.comment("Wire range in blocks.").defineInRange("range", 64.0, 8.0, 160.0);
        REEL_FORCE = b.comment("Pull of one wire, in blocks per tick squared (gravity is 0.08).")
                .defineInRange("reelForce", 0.11, 0.0, 1.0);
        BOOST_FORCE = b.comment("Thrust of the gas booster, in blocks per tick squared.")
                .defineInRange("boostForce", 0.17, 0.0, 1.0);
        MAX_SPEED = b.comment("Top speed in blocks per tick (2.0 = 40 blocks per second).")
                .defineInRange("maxSpeed", 2.0, 0.2, 8.0);
        CONFIG = b.build();
    }

    public OdmGear() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        bus.addListener(OdmGear::fillTabs);
        Net.register();
        MinecraftForge.EVENT_BUS.register(ServerLogic.class);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, CONFIG);
    }

    private static void fillTabs(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.COMBAT || e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            e.accept(GEAR.get());
            e.accept(CANISTER.get());
        }
    }
}
