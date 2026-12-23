package odmgear;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Where a hook sits: a fixed point in the world, or a point on a mob, relative to the mob's position. */
public record Hook(int entityId, Vec3 at) {
    private static final int BLOCK = -1;

    public static Hook onBlock(Vec3 point) {
        return new Hook(BLOCK, point);
    }

    public static Hook onMob(Entity mob, Vec3 point) {
        return new Hook(mob.getId(), point.subtract(mob.position()));
    }

    public boolean isOnMob() {
        return entityId != BLOCK;
    }

    /** What wires can hold on to besides blocks: any living thing except players. */
    public static boolean canHold(Entity entity) {
        return entity instanceof LivingEntity && !(entity instanceof Player) && entity.isAlive();
    }

    /** The mob this hook sits in, or null if it is in a block or the mob is dead or gone. */
    public Entity mob(Level level) {
        Entity entity = isOnMob() ? level.getEntity(entityId) : null;
        return entity != null && canHold(entity) ? entity : null;
    }

    /** Current position in the world, or null if the mob it was in is dead or gone. */
    public Vec3 position(Level level) {
        return position(level, 1);
    }

    public Vec3 position(Level level, float partialTick) {
        if (!isOnMob()) {
            return at;
        }
        Entity mob = mob(level);
        return mob == null ? null : mob.getPosition(partialTick).add(at);
    }

    void write(FriendlyByteBuf buf) {
        buf.writeVarInt(entityId);
        buf.writeDouble(at.x).writeDouble(at.y).writeDouble(at.z);
    }

    static Hook read(FriendlyByteBuf buf) {
        return new Hook(buf.readVarInt(), new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()));
    }
}
