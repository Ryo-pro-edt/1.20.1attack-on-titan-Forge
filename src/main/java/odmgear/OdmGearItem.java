package odmgear;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

/** Worn in the leggings slot. Never wears out; its item bar shows the remaining gas instead. */
public class OdmGearItem extends ArmorItem {
    private static final String GAS = "Gas";

    public OdmGearItem() {
        super(Material.INSTANCE, Type.LEGGINGS, new Item.Properties());
    }

    /** The gear the player is wearing, or an empty stack. */
    public static ItemStack worn(Player player) {
        ItemStack stack = player.getItemBySlot(EquipmentSlot.LEGS);
        return stack.getItem() instanceof OdmGearItem ? stack : ItemStack.EMPTY;
    }

    /** Freshly crafted gear has no tag yet and counts as full. */
    public static int gas(ItemStack stack) {
        int max = OdmGear.GAS_CAPACITY.get();
        return stack.hasTag() && stack.getTag().contains(GAS) ? Math.min(max, stack.getTag().getInt(GAS)) : max;
    }

    public static void setGas(ItemStack stack, int gas) {
        stack.getOrCreateTag().putInt(GAS, Math.max(0, Math.min(OdmGear.GAS_CAPACITY.get(), gas)));
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return OdmGear.CONFIG.isLoaded() && gas(stack) < OdmGear.GAS_CAPACITY.get();
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13f * gas(stack) / OdmGear.GAS_CAPACITY.get());
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x6FD3F2;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        if (OdmGear.CONFIG.isLoaded()) {
            lines.add(Component.translatable("tooltip.odmgear.gas", gas(stack), OdmGear.GAS_CAPACITY.get())
                    .withStyle(ChatFormatting.AQUA));
        }
        lines.add(Component.translatable("tooltip.odmgear.hooks", Component.keybind("key.odmgear.hook_left"),
                Component.keybind("key.odmgear.hook_right")).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.odmgear.boost", Component.keybind("key.jump"))
                .withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.odmgear.hold", Component.keybind("key.sneak"))
                .withStyle(ChatFormatting.GRAY));
    }

    @Override
    public String getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, String type) {
        return "odmgear:textures/models/armor/odm_gear.png";
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new odmgear.client.GearModel.Extensions());
    }

    private enum Material implements ArmorMaterial {
        INSTANCE;

        @Override public int getDurabilityForType(Type type) { return 0; }
        @Override public int getDefenseForType(Type type) { return 3; }
        @Override public int getEnchantmentValue() { return 0; }
        @Override public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_CHAIN; }
        @Override public Ingredient getRepairIngredient() { return Ingredient.EMPTY; }
        @Override public String getName() { return "odmgear:odm_gear"; }
        @Override public float getToughness() { return 0; }
        @Override public float getKnockbackResistance() { return 0; }
    }
}
