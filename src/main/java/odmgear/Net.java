package odmgear;

import java.util.Optional;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class Net {
    private static final String VERSION = "2";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(OdmGear.ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    /** Client to server: my gear is now doing this. */
    public record Request(OdmState state) {}

    /** Server to client: that player's gear is doing this. Sent to the player itself only to overrule it. */
    public record Update(int entityId, OdmState state) {}

    private Net() {}

    static void register() {
        CHANNEL.registerMessage(0, Request.class, (m, buf) -> m.state.write(buf),
                buf -> new Request(OdmState.read(buf)), (m, ctx) -> {
                    ctx.get().enqueueWork(() -> {
                        ServerPlayer sender = ctx.get().getSender();
                        if (sender != null) {
                            ServerLogic.handle(sender, m.state);
                        }
                    });
                    ctx.get().setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1, Update.class, Net::writeUpdate,
                buf -> new Update(buf.readVarInt(), OdmState.read(buf)), (m, ctx) -> {
                    ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                            () -> () -> odmgear.client.ClientLogic.receive(m.entityId, m.state)));
                    ctx.get().setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    private static void writeUpdate(Update m, FriendlyByteBuf buf) {
        buf.writeVarInt(m.entityId);
        m.state.write(buf);
    }

    public static void sendToServer(OdmState state) {
        CHANNEL.sendToServer(new Request(state));
    }

    static void sendToWatchers(ServerPlayer player, OdmState state) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> player), new Update(player.getId(), state));
    }

    static void sendTo(ServerPlayer receiver, int entityId, OdmState state) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> receiver), new Update(entityId, state));
    }
}
