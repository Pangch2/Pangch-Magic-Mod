package pangch.pangchMagicMod.craft;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import pangch.pangchMagicMod.PangchMagicMod;
import pangch.pangchMagicMod.spell.Node;

import java.util.List;

/** 노드 화면에서 짠 마법을 들고 있는 마법서의 슬롯에 적어 달라는 요청 */
public record SaveNodesPayload(int slot, List<Node> nodes) implements CustomPacketPayload {

    public static final Type<SaveNodesPayload> TYPE = new Type<>(PangchMagicMod.id("save_nodes"));
    public static final StreamCodec<FriendlyByteBuf, SaveNodesPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SaveNodesPayload::slot, Node.LIST_STREAM_CODEC, SaveNodesPayload::nodes, SaveNodesPayload::new);

    @Override
    public Type<SaveNodesPayload> type() {
        return TYPE;
    }
}
