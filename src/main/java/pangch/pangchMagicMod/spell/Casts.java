package pangch.pangchMagicMod.spell;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** 실행 중인 마법 컴포넌트. 배열 인덱스가 엔티티 ID이고, spell이 null이면 빈 자리다. */
public final class Casts {

    Spell[] spell = new Spell[16];
    ServerPlayer[] caster = new ServerPlayer[16];
    ServerLevel[] level = new ServerLevel[16];
    /** 시전자의 {@link pangch.pangchMagicMod.vitals.Vitals} ID */
    int[] vitals = new int[16];
    /** 영창할 구절. null이면 영창을 마쳤거나 영창이 없는 마법이다. */
    Rune[][] chant = new Rune[16][];
    /** 룬마다 읊을 말. chant와 순서가 같다. */
    Component[][] lines = new Component[16][];
    /** 다음에 읊을 구절의 위치 */
    int[] phrase = new int[16];
    /** 영창하는 동안 들고 있어야 하는 마법서 */
    ItemStack[] book = new ItemStack[16];
    /** 머리 위에 뜨는 구절 */
    Display.TextDisplay[] bubble = new Display.TextDisplay[16];
    double[] costScale = new double[16];
    /** 연산마다 따로 늘어나는 반복 배율. [마법 ID × Op.COUNT + 연산 코드] */
    double[] repeatScale = new double[16 * Op.COUNT];
    /** 다음에 실행할 연산의 위치 */
    int[] next = new int[16];
    /** 지금이 몇 번째 실행인지. REPEAT마다 는다. */
    int[] run = new int[16];
    LivingEntity[] target = new LivingEntity[16];
    int[] waitTicks = new int[16];
    /** 투사체가 날 수 있는 남은 틱. 0이면 날아가는 투사체가 없다. */
    int[] flightTicks = new int[16];
    double[] x = new double[16];
    double[] y = new double[16];
    double[] z = new double[16];
    /** 틱당 이동 거리 */
    double[] vx = new double[16];
    double[] vy = new double[16];
    double[] vz = new double[16];

    int start(ServerPlayer player, Spell newSpell, int vitalsId, double newCostScale) {
        int id = 0;
        while (id < spell.length && spell[id] != null) id++;
        if (id == spell.length) grow(id * 2);
        spell[id] = newSpell;
        caster[id] = player;
        level[id] = player.level();
        vitals[id] = vitalsId;
        costScale[id] = newCostScale;
        Arrays.fill(repeatScale, id * Op.COUNT, (id + 1) * Op.COUNT, 1);
        next[id] = 0;
        run[id] = 1;
        waitTicks[id] = 0;
        flightTicks[id] = 0;
        return id;
    }

    void startChant(int id, List<Rune> runes, Map<Rune, String> phrases, ItemStack spellBook) {
        chant[id] = runes.toArray(Rune[]::new);
        Growth growth = Growth.of(caster[id]);
        lines[id] = new Component[runes.size()];
        for (int i = 0; i < runes.size(); i++) lines[id][i] = growth.phrase(runes.get(i), phrases);
        phrase[id] = 0;
        book[id] = spellBook;
    }

    void endChant(int id) {
        chant[id] = null;
        lines[id] = null;
        book[id] = null;
        if (bubble[id] != null) bubble[id].discard();
        bubble[id] = null;
    }

    void release(int id) {
        // 영창을 마친 마법진은 스스로 사라지고, 끊긴 마법진은 바로 지운다.
        if (chant[id] != null) caster[id].removeAttached(PlayerCasts.CIRCLE);
        endChant(id);
        spell[id] = null;
        // 나간 플레이어나 닫힌 월드를 붙잡아 두지 않는다.
        caster[id] = null;
        level[id] = null;
        target[id] = null;
    }

    private void grow(int size) {
        spell = Arrays.copyOf(spell, size);
        caster = Arrays.copyOf(caster, size);
        level = Arrays.copyOf(level, size);
        vitals = Arrays.copyOf(vitals, size);
        chant = Arrays.copyOf(chant, size);
        lines = Arrays.copyOf(lines, size);
        phrase = Arrays.copyOf(phrase, size);
        book = Arrays.copyOf(book, size);
        bubble = Arrays.copyOf(bubble, size);
        costScale = Arrays.copyOf(costScale, size);
        repeatScale = Arrays.copyOf(repeatScale, size * Op.COUNT);
        next = Arrays.copyOf(next, size);
        run = Arrays.copyOf(run, size);
        target = Arrays.copyOf(target, size);
        waitTicks = Arrays.copyOf(waitTicks, size);
        flightTicks = Arrays.copyOf(flightTicks, size);
        x = Arrays.copyOf(x, size);
        y = Arrays.copyOf(y, size);
        z = Arrays.copyOf(z, size);
        vx = Arrays.copyOf(vx, size);
        vy = Arrays.copyOf(vy, size);
        vz = Arrays.copyOf(vz, size);
    }
}
