package odmgear;

import net.minecraft.network.FriendlyByteBuf;

/** What one player's gear is doing: where each hook sits (null = stowed) and whether gas is venting. */
public record OdmState(Hook left, Hook right, boolean boosting) {
    public static final OdmState IDLE = new OdmState(null, null, false);

    public Hook hook(int side) {
        return side == 0 ? left : right;
    }

    public boolean hooked() {
        return left != null || right != null;
    }

    public boolean active() {
        return hooked() || boosting;
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeByte((left != null ? 1 : 0) | (right != null ? 2 : 0) | (boosting ? 4 : 0));
        if (left != null) {
            left.write(buf);
        }
        if (right != null) {
            right.write(buf);
        }
    }

    public static OdmState read(FriendlyByteBuf buf) {
        int flags = buf.readByte();
        Hook left = (flags & 1) != 0 ? Hook.read(buf) : null;
        Hook right = (flags & 2) != 0 ? Hook.read(buf) : null;
        return new OdmState(left, right, (flags & 4) != 0);
    }
}
