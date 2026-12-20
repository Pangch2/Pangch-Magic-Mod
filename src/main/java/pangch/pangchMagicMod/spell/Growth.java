package pangch.pangchMagicMod.spell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import pangch.pangchMagicMod.PangchMagicMod;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** 마법을 쓰며 쌓은 실력. 틱마다 처리하지 않고 시전할 때만 쓰므로 배열로 모으지 않고 플레이어에 붙여 둔다. */
public final class Growth {

    public static final int MAX_SLOTS = 20;
    // 임시 값: 완전히 익숙해지는 시전 횟수
    static final int RUNE_MASTERY = 200;
    static final int SPELL_MASTERY = 100;
    /** 임시 값. 구절이 짧아지고, 제작자로서 구절을 직접 쓸 수 있게 되는 횟수 */
    public static final int FAMILIAR_USES = 100;
    // 임시 값: 고대 마법서를 이해하고, 스크롤의 마법을 노드와 코드로 읽는 정밀도
    private static final int NODE_PRECISION = 5;
    private static final int TEXT_PRECISION = 10;
    /** 임시 값. 정밀도 = √(연습량 / 10)이라 오를수록 다음 단계가 멀어진다. */
    private static final double PRACTICE_SCALE = 10;

    /** 임시 값. 속성 룬을 깨닫는 이해도. 흔한 경험 한 가지만으로는 이르지 못한다. */
    static final double UNDERSTOOD = 20;
    /** 임시 값. 같은 경험은 20초에 한 번만 센다. 한 번 불붙어 여러 번 다치는 것은 한 번의 경험이다. */
    private static final int LESSON_TICKS = 20 * 20;

    static final Codec<Growth> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.DOUBLE.fieldOf("practice").forGetter(growth -> growth.practice),
            Codec.unboundedMap(Rune.CODEC, Codec.INT).fieldOf("runes").forGetter(growth -> growth.runes),
            Codec.unboundedMap(Codec.STRING, Codec.INT).fieldOf("spells").forGetter(growth -> growth.spells),
            Codec.unboundedMap(Lesson.CODEC, Codec.INT).optionalFieldOf("lessons").forGetter(growth -> Optional.of(growth.lessons))
    ).apply(instance, Growth::new));

    private static final AttachmentType<Growth> GROWTH = AttachmentRegistry.create(PangchMagicMod.id("growth"),
            builder -> builder.initializer(() -> new Growth(0, Map.of(), Map.of(), Optional.of(Map.of()))).persistent(CODEC).copyOnDeath());
    /** 본인의 클라이언트에 알리는 슬롯 수. 제작 화면과 고르는 화면에 쓴다. */
    public static final AttachmentType<Integer> SLOTS = AttachmentRegistry.create(PangchMagicMod.id("slots"),
            builder -> builder.copyOnDeath().syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));

    /** 남의 마법서로 먼저 깨달은 룬 */
    // shortcut: 룬 목록 코덱을 함께 써서 27개까지만 담긴다, 이렇게 깨달을 룬이 그보다 많아지면 전용 코덱을 만든다
    private static final AttachmentType<List<Rune>> LEARNED = AttachmentRegistry.create(PangchMagicMod.id("learned_runes"),
            builder -> builder.persistent(Rune.LIST_CODEC).copyOnDeath().syncWith(Rune.LIST_STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

    /** 룬 말고 가장 나중에 깨달은 제작 방식의 순서. 앞의 방식은 함께 열린다. */
    private static final AttachmentType<Integer> METHOD = AttachmentRegistry.create(PangchMagicMod.id("method"),
            builder -> builder.persistent(Codec.INT).copyOnDeath().syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));

    /** 구절을 직접 쓸 수 있는 룬. 본인의 클라이언트에 알려 입력 칸을 연다. */
    private static final AttachmentType<List<Rune>> FAMILIAR = AttachmentRegistry.create(PangchMagicMod.id("familiar_runes"),
            builder -> builder.copyOnDeath().syncWith(Rune.LIST_STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

    double practice;
    /** 룬마다 시전한 횟수 */
    final Map<Rune, Integer> runes = new EnumMap<>(Rune.class);
    /** 마법마다 시전한 횟수. 룬 구성이 키라서 마법을 고치면 처음부터 쌓인다. */
    // shortcut: 써 본 마법이 모두 쌓인다, 플레이어 데이터가 커지면 오래 쓰지 않은 것부터 지운다
    final Map<String, Integer> spells = new HashMap<>();

    /** 속성을 겪거나 본 횟수 */
    final Map<Lesson, Integer> lessons = new EnumMap<>(Lesson.class);
    /** 속성마다의 이해도. 저장하지 않고 lessons에서 계산한다. */
    final double[] understanding = new double[Element.values().length];
    /** 각 경험을 마지막으로 센 시각 */
    private final Map<Lesson, Long> learnedAt = new EnumMap<>(Lesson.class);
    /** 이해도가 생기기 전에 저장된 기록인지 */
    final boolean beforeLessons;

    private Growth(double practice, Map<Rune, Integer> runes, Map<String, Integer> spells, Optional<Map<Lesson, Integer>> lessons) {
        this.practice = practice;
        this.runes.putAll(runes);
        this.spells.putAll(spells);
        this.lessons.putAll(lessons.orElse(Map.of()));
        this.lessons.forEach((lesson, times) -> understanding[lesson.element.ordinal()] += lesson.worth(times));
        this.beforeLessons = lessons.isEmpty();
    }

    static void init() {
        ServerPlayerEvents.JOIN.register(player -> {
            player.setAttached(SLOTS, of(player).earnedSlots());
            player.setAttached(FAMILIAR, of(player).familiarRunes());
            // 속성 룬을 정밀도로 깨닫던 때의 사람이 이미 쓰던 룬을 잃지 않게 한다.
            if (of(player).beforeLessons && of(player).precision() >= 5) learn(player, List.of(Rune.FIRE, Rune.ICE, Rune.LIGHTNING, Rune.WIND, Rune.NATURE));
        });
        Lesson.init();
    }

    /** 속성을 겪거나 보았다. 충분히 이해하면 그 속성의 룬을 깨닫는다. */
    static void experience(ServerPlayer player, Lesson lesson) {
        if (player.isCreative() || player.isSpectator()) return;
        Growth growth = of(player);
        long now = player.level().getGameTime();
        Long last = growth.learnedAt.get(lesson);
        if (last != null && now - last < LESSON_TICKS) return;
        growth.learnedAt.put(lesson, now);
        int times = growth.lessons.merge(lesson, 1, Integer::sum);
        growth.understanding[lesson.element.ordinal()] += lesson.worth(times) - lesson.worth(times - 1);
        if (growth.understanding[lesson.element.ordinal()] < UNDERSTOOD) return;
        for (Rune rune : Rune.values()) if (rune.element() == lesson.element) learn(player, List.of(rune));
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

    public static boolean knows(Player player, CraftMethod method) {
        return player.isCreative() || player.getAttachedOrElse(METHOD, 0) >= method.ordinal();
    }

    /** 노드나 코드를 이해하는 마력정밀도 */
    public static int neededPrecision(CraftMethod method) {
        return method == CraftMethod.NODE ? NODE_PRECISION : TEXT_PRECISION;
    }

    /** 스크롤의 마법을 노드나 코드로 읽을 수 있는 경지인지. 짜는 법을 깨닫지 못했어도 읽을 수는 있다. */
    public static boolean canRead(Player player, CraftMethod method) {
        return player.isCreative() || slots(player) > neededPrecision(method);
    }

    static void learn(ServerPlayer player, CraftMethod method) {
        if (knows(player, method)) return;
        player.setAttached(METHOD, method.ordinal());
        player.sendSystemMessage(Component.translatable("message.pangch-magic-mod.learned_method", method.displayName()));
    }

    /** 고대 마법서를 읽는다. 다음 방식을 이해할 만큼 마력이 정밀하면 깨닫고 true를 준다. */
    public static boolean study(ServerPlayer player) {
        int known = player.getAttachedOrElse(METHOD, 0);
        // 마법진은 쓸 곳을 정할 때까지 건너뛴다.
        CraftMethod next = known == 0 ? CraftMethod.NODE : known < CraftMethod.TEXT.ordinal() ? CraftMethod.TEXT : null;
        if (next == null) {
            player.sendOverlayMessage(Component.translatable("message.pangch-magic-mod.nothing_to_study"));
            return false;
        }
        int needed = neededPrecision(next);
        if (!player.isCreative() && of(player).precision() < needed) {
            player.sendOverlayMessage(Component.translatable("message.pangch-magic-mod.too_hard_to_study", needed));
            return false;
        }
        player.setAttached(METHOD, next.ordinal());
        player.sendSystemMessage(Component.translatable("message.pangch-magic-mod.learned_method", next.displayName()));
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
            ServerPlayNetworking.send(player, new LearnedPayload(rune));
        }
    }

    /** 영창을 마칠 때마다 는다. 같은 마법만 반복하면 정밀도는 점점 적게 오른다. */
    static void practice(ServerPlayer player, List<Rune> spell, String key, double danger) {
        Growth growth = of(player);
        // 같은 룬을 많이 넣어 빨리 익히지 못하게 종류만 센다.
        EnumSet<Rune> kinds = EnumSet.copyOf(spell);
        for (Rune rune : kinds) {
            if (growth.runes.merge(rune, 1, Integer::sum) != FAMILIAR_USES) continue;
            player.setAttached(FAMILIAR, growth.familiarRunes());
            player.sendSystemMessage(Component.translatable("message.pangch-magic-mod.familiar_rune", rune.displayName()));
        }
        int before = growth.spells.getOrDefault(key, 0);
        growth.spells.put(key, before + 1);
        growth.practice += kinds.size() * danger * Math.max(0.1, 1 - (double) before / SPELL_MASTERY);

        int slots = growth.earnedSlots();
        if (slots > slots(player)) raiseSlots(player, slots);
    }

    private static void raiseSlots(ServerPlayer player, int slots) {
        for (Rune rune : Rune.values()) if (rune.precision() < slots && !knows(player, rune)) ServerPlayNetworking.send(player, new LearnedPayload(rune));
        player.setAttached(SLOTS, slots);
        player.sendSystemMessage(Component.translatable("message.pangch-magic-mod.more_slots", slots));
    }

    /** 커맨드로 마력정밀도를 정한다. 낮춰도 따로 깨달은 룬, 방식, 익숙함은 남는다. */
    public static void setPrecision(ServerPlayer player, double precision) {
        Growth growth = of(player);
        growth.practice = precision * precision * PRACTICE_SCALE;
        int slots = growth.earnedSlots();
        if (slots > slots(player)) raiseSlots(player, slots);
        else player.setAttached(SLOTS, slots);
    }

    /** 룬과 마법이 모두 익숙하면 영창 없이 시전한다. */
    boolean isSilent(List<Rune> spell, String key) {
        if (spells.getOrDefault(key, 0) < SPELL_MASTERY) return false;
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

    /** 어려운 모양에 더 드는 마나와 흐트러짐에 곱하는 배율 (임시 값). 정밀도는 모든 속성에 조금, 이해도는 그 속성에만 크게 듣는다. */
    static double control(ServerPlayer player, Element element) {
        return 1 / (1 + 0.02 * of(player).precision() + 0.03 * of(player).understanding[element.ordinal()]);
    }

    /** 마력정밀도 */
    private double precision() {
        return Math.sqrt(practice / PRACTICE_SCALE);
    }

    private int earnedSlots() {
        return Math.min(MAX_SLOTS, 1 + (int) precision());
    }

    /** 룬이 아닌 방식은 같은 룬을 읊어도 수치가 다를 수 있어 내용까지 구별한다. */
    static String key(List<Rune> runes, Spell spell) {
        String key = runes.stream().map(Rune::getSerializedName).collect(Collectors.joining(","));
        return spell.method() == CraftMethod.RUNE ? key : key + "#" + Integer.toHexString(31 * Arrays.hashCode(spell.ops()) + Arrays.hashCode(spell.args()));
    }
}
