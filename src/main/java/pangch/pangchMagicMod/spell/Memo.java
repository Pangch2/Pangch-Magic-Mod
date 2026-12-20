package pangch.pangchMagicMod.spell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringUtil;
import net.minecraft.world.entity.player.Player;
import pangch.pangchMagicMod.PangchMagicMod;

import java.util.ArrayList;
import java.util.List;

/** 책 없이 기억한 코드. 슬롯 하나를 차지하고, 그 슬롯에서는 마법서에 적힌 마법보다 먼저다. */
public record Memo(String name, String source) {

    public static final int MAX_NAME_LENGTH = 24;
    private static final Memo EMPTY = new Memo("", "");
    private static final Codec<Memo> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.string(0, MAX_NAME_LENGTH).fieldOf("name").forGetter(Memo::name),
            Codec.string(0, Code.MAX_LENGTH).fieldOf("source").forGetter(Memo::source)
    ).apply(instance, Memo::new));
    public static final StreamCodec<FriendlyByteBuf, Memo> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(MAX_NAME_LENGTH), Memo::name, ByteBufCodecs.stringUtf8(Code.MAX_LENGTH), Memo::source, Memo::new);

    private static final AttachmentType<List<Memo>> MEMORY = AttachmentRegistry.create(PangchMagicMod.id("memory"),
            builder -> builder.persistent(CODEC.listOf(0, Growth.MAX_SLOTS)).copyOnDeath()
                    .syncWith(STREAM_CODEC.apply(ByteBufCodecs.list(Growth.MAX_SLOTS)), AttachmentSyncPredicate.targetOnly()));

    static void init() {
    }

    /** 슬롯에 기억한 코드. 없으면 비어 있다. */
    public static Memo of(Player player, int slot) {
        List<Memo> memory = player.getAttachedOrElse(MEMORY, List.of());
        return slot < memory.size() ? memory.get(slot) : EMPTY;
    }

    public boolean isEmpty() {
        return source.isEmpty();
    }

    /** 코드를 읽어 마법으로 바꾼다. cast로 부르는 다른 마법은 지금 기억하고 있는 것을 쓴다. */
    public static Spell compile(Player player, String source) throws Code.CodeException {
        return Code.compile(source, name -> {
            for (Memo memo : player.getAttachedOrElse(MEMORY, List.<Memo>of())) if (!memo.isEmpty() && memo.name.equals(name)) return memo.source;
            return null;
        }, rune -> Growth.knows(player, rune));
    }

    /** 코드가 비어 있으면 슬롯을 비운다. 화면에서 이미 검사했지만 서버가 다시 검사하고, 틀린 코드는 기억하지 않는다. */
    public static void save(ServerPlayer player, int slot, Memo memo) {
        if (slot < 0 || slot >= Growth.slots(player) || !Growth.knows(player, CraftMethod.TEXT)) return;
        Memo kept = EMPTY;
        if (!memo.source.isBlank()) {
            String name = StringUtil.filterText(memo.name).strip();
            try {
                compile(player, memo.source);
            } catch (Code.CodeException e) {
                player.sendSystemMessage(e.reason());
                return;
            }
            if (name.isEmpty()) return;
            kept = new Memo(name, memo.source);
        }
        List<Memo> memory = new ArrayList<>(player.getAttachedOrElse(MEMORY, List.of()));
        while (memory.size() <= slot) memory.add(EMPTY);
        memory.set(slot, kept);
        player.setAttached(MEMORY, List.copyOf(memory));
        player.sendOverlayMessage(Component.translatable("message.pangch-magic-mod." + (kept.isEmpty() ? "code_forgotten" : "code_memorized"), slot + 1));
    }
}
