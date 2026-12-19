package pangch.pangchMagicMod.spell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import pangch.pangchMagicMod.PangchMagicMod;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/** 마법을 쓰며 쌓은 실력. 틱마다 처리하지 않고 시전할 때만 쓰므로 배열로 모으지 않고 플레이어에 붙여 둔다. */
public final class Growth {

    public static final int MAX_SLOTS = 20;
    // 임시 값: 완전히 익숙해지는 시전 횟수
    static final int RUNE_MASTERY = 200;
    static final int SPELL_MASTERY = 100;
    /** 임시 값. 구절이 짧아지고, 제작자로서 구절을 직접 쓸 수 있게 되는 횟수 */
    public static final int FAMILIAR_USES = 100;
    /** 임시 값. 정밀도 = √(연습량 / 10)이라 오를수록 다음 단계가 멀어진다. */
    private static final double PRACTICE_SCALE = 10;

    private static final Codec<Growth> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.DOUBLE.fieldOf("practice").forGetter(growth -> growth.practice),
            Codec.unboundedMap(Rune.CODEC, Codec.INT).fieldOf("runes").forGetter(growth -> growth.runes),
            Codec.unboundedMap(Codec.STRING, Codec.INT).fieldOf("spells").forGetter(growth -> growth.spells)
    ).apply(instance, Growth::new));

    private static final AttachmentType<Growth> GROWTH = AttachmentRegistry.create(PangchMagicMod.id("growth"),
            builder -> builder.initializer(() -> new Growth(0, Map.of(), Map.of())).persistent(CODEC).copyOnDeath());
    /** 본인의 클라이언트에 알리는 슬롯 수. 제작 화면과 고르는 화면에 쓴다. */
    public static final AttachmentType<Integer> SLOTS = AttachmentRegistry.create(PangchMagicMod.id("slots"),
            builder -> builder.copyOnDeath().syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));

    /** 남의 마법서로 먼저 깨달은 룬 */
    // shortcut: 룬 목록 코덱을 함께 써서 27개까지만 담긴다, 이렇게 깨달을 룬이 그보다 많아지면 전용 코덱을 만든다
    private static final AttachmentType<List<Rune>> LEARNED = AttachmentRegistry.create(PangchMagicMod.id("learned_runes"),
            builder -> builder.persistent(Rune.LIST_CODEC).copyOnDeath().syncWith(Rune.LIST_STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

    /** 구절을 직접 쓸 수 있는 룬. 본인의 클라이언트에 알려 입력 칸을 연다. */
    private static final AttachmentType<List<Rune>> FAMILIAR = AttachmentRegistry.create(PangchMagicMod.id("familiar_runes"),
            builder -> builder.copyOnDeath().syncWith(Rune.LIST_STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

    double practice;
    /** 룬마다 시전한 횟수 */
    final Map<Rune, Integer> runes = new EnumMap<>(Rune.class);
    /** 마법마다 시전한 횟수. 룬 구성이 키라서 마법을 고치면 처음부터 쌓인다. */
    // shortcut: 써 본 마법이 모두 쌓인다, 플레이어 데이터가 커지면 오래 쓰지 않은 것부터 지운다
    final Map<String, Integer> spells = new HashMap<>();

    private Growth(double practice, Map<Rune, Integer> runes, Map<String, Integer> spells) {
        this.practice = practice;
        this.runes.putAll(runes);
        this.spells.putAll(spells);
    }

    static void init() {
        ServerPlayerEvents.JOIN.register(player -> {
            player.setAttached(SLOTS, of(player).earnedSlots());
            player.setAttached(FAMILIAR, of(player).familiarRunes());
        });
    }

    static Growth of(ServerPlayer player) {
        return player.getAttachedOrCreate(GROWTH);
    }

    /** 쓸 수 있는 슬롯 수. 클라이언트에서는 본인만 정확하다. */
    public static int slots(Player player) {
        return player.getAttachedOrElse(SLOTS, 1);
    }

    /** 배운 룬인지. 정밀도가 1 오를 때마다 슬롯이 늘므로, 클라이언트도 아는 슬롯 수로 판단한다. */
    public static boolean knows(Player player, Rune rune) {
        return player.isCreative() || slots(player) > rune.precision() || player.getAttachedOrElse(LEARNED, List.of()).contains(rune);
    }

    public static boolean knows(Player player, List<Rune> spell) {
        for (Rune rune : spell) if (!knows(player, rune)) return false;
        return true;
    }

    /** 이 룬의 구절을 직접 쓸 수 있는지 */
    public static boolean canRephrase(Player player, Rune rune) {
        return player.isCreative() || player.getAttachedOrElse(FAMILIAR, List.of()).contains(rune);
    }

    /** 정밀도가 모자라도 마법에 든 룬을 모두 깨닫는다. */
    public static void learn(ServerPlayer player, List<Rune> spell) {
        for (Rune rune : spell) {
            if (knows(player, rune)) continue;
            List<Rune> learned = new ArrayList<>(player.getAttachedOrElse(LEARNED, List.of()));
            learned.add(rune);
            player.setAttached(LEARNED, List.copyOf(learned));
            tellLearned(player, rune);
        }
    }

    private static void tellLearned(ServerPlayer player, Rune rune) {
        player.sendSystemMessage(Component.translatable("message.pangch-magic-mod.learned_rune", rune.displayName()));
    }

    /** 영창을 마칠 때마다 는다. 같은 마법만 반복하면 정밀도는 점점 적게 오른다. */
    static void practice(ServerPlayer player, List<Rune> spell, double danger) {
        Growth growth = of(player);
        // 같은 룬을 많이 넣어 빨리 익히지 못하게 종류만 센다.
        EnumSet<Rune> kinds = EnumSet.copyOf(spell);
        for (Rune rune : kinds) {
            if (growth.runes.merge(rune, 1, Integer::sum) != FAMILIAR_USES) continue;
            player.setAttached(FAMILIAR, growth.familiarRunes());
            player.sendSystemMessage(Component.translatable("message.pangch-magic-mod.familiar_rune", rune.displayName()));
        }
        int before = growth.spells.getOrDefault(key(spell), 0);
        growth.spells.put(key(spell), before + 1);
        growth.practice += kinds.size() * danger * Math.max(0.1, 1 - (double) before / SPELL_MASTERY);

        int slots = growth.earnedSlots();
        if (slots > slots(player)) {
            for (Rune rune : Rune.values()) if (rune.precision() < slots && !knows(player, rune)) tellLearned(player, rune);
            player.setAttached(SLOTS, slots);
            player.sendSystemMessage(Component.translatable("message.pangch-magic-mod.more_slots", slots));
        }
    }

    /** 룬과 마법이 모두 익숙하면 영창 없이 시전한다. */
    boolean isSilent(List<Rune> spell) {
        if (spells.getOrDefault(key(spell), 0) < SPELL_MASTERY) return false;
        for (Rune rune : spell) if (runeMastery(rune) < 1) return false;
        return true;
    }

    /** 룬이 익숙해지면 최대 60%, 정밀도가 오르면 거기서 다시 최대 50% 짧아진다. */
    int phraseTicks(Rune rune) {
        double precise = Math.min(1, precision() / (MAX_SLOTS - 1));
        return (int) Math.round(CastSystem.TICKS_PER_PHRASE * (1 - 0.6 * runeMastery(rune)) * (1 - 0.5 * precise));
    }

    /** 제작자가 쓴 구절이 먼저다. 책에 적힌 말이므로 시전자의 숙련도와 상관없이 그대로 읊는다. */
    Component phrase(Rune rune, Map<Rune, String> custom) {
        String line = custom.get(rune);
        return line != null ? Component.literal(line).withColor(rune.color()) : rune.phrase(uses(rune) >= FAMILIAR_USES);
    }

    public static Component describe(ServerPlayer player) {
        return Component.translatable("commands.pangch-magic-mod.see_growth",
                String.format(Locale.ROOT, "%.1f", of(player).precision()), slots(player));
    }

    private double runeMastery(Rune rune) {
        return Math.min(1, (double) uses(rune) / RUNE_MASTERY);
    }

    private int uses(Rune rune) {
        return runes.getOrDefault(rune, 0);
    }

    private List<Rune> familiarRunes() {
        return runes.keySet().stream().filter(rune -> uses(rune) >= FAMILIAR_USES).toList();
    }

    /** 마력정밀도 */
    private double precision() {
        return Math.sqrt(practice / PRACTICE_SCALE);
    }

    private int earnedSlots() {
        return Math.min(MAX_SLOTS, 1 + (int) precision());
    }

    static String key(List<Rune> spell) {
        return spell.stream().map(Rune::getSerializedName).collect(Collectors.joining(","));
    }
}
