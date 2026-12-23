package odmgear;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Right click to refill the worn gear. */
public class GasCanisterItem extends Item {
    public GasCanisterItem() {
        super(new Item.Properties().stacksTo(16));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        ItemStack gear = OdmGearItem.worn(player);
        if (gear.isEmpty() || OdmGearItem.gas(gear) >= OdmGear.GAS_CAPACITY.get()) {
            return InteractionResultHolder.pass(held);
        }
        if (!level.isClientSide) {
            OdmGearItem.setGas(gear, OdmGear.GAS_CAPACITY.get());
            if (!player.getAbilities().instabuild) {
                held.shrink(1);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.5f, 0.7f);
        }
        player.getCooldowns().addCooldown(this, 10);
        return InteractionResultHolder.sidedSuccess(held, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.odmgear.canister").withStyle(ChatFormatting.GRAY));
    }
}
