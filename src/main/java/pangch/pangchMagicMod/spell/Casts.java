package pangch.pangchMagicMod.spell;

import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** 실행 중인 마법 컴포넌트. 배열 인덱스가 엔티티 ID이고, spell이 null이면 빈 자리다. */
public final class Casts {

    /** 임시 값. 갈래가 갈래를 낳아 서버를 멈추지 못하게 한 사람이 동시에 실행하는 수를 막는다. */
    static final int MAX_PER_CASTER = 256;
    static final LivingEntity[] NOBODY = {};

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
    /** 영창하는 동안 들고 있어야 하는 마법서나 스크롤 */
    ItemStack[] book = new ItemStack[16];
    /** 스크롤로 쓴 마법. 스크롤에 담긴 마나로 실행되어 시전자의 마나를 쓰지 않는다. */
    boolean[] scroll = new boolean[16];
    /** 스크롤에 적힌 좌표. 없으면 null이다. */
    GlobalPos[] destination = new GlobalPos[16];
    double[] costScale = new double[16];
    /** 연산마다 따로 늘어나는 반복 배율. 맨 끝에는 지금까지 쓴 마나가 있다. */
    double[][] ledger = new double[16][];
    /** 변수와 계산. 계산 연산이 없는 마법은 null이다. */
    CodeState[] code = new CodeState[16];
    /** 다음에 실행할 연산의 위치 */
    int[] next = new int[16];
    /** 지금이 몇 번째 실행인지. REPEAT마다 는다. */
    int[] run = new int[16];
    int[] waitTicks = new int[16];
    /** HOLD, BANISH, TRACK처럼 시간을 끄는 연산이 끝날 때까지 남은 틱 */
    int[] holdTicks = new int[16];
    /** 지난 틱에 웅크리고 있었는지. 새로 웅크리는 순간만 신호로 본다. */
    boolean[] crouching = new boolean[16];

    Element[] element = new Element[16];
    /** 마법이 나가는 몸. 보통 시전자이고, 분신이 쏘면 그 분신, 반사되면 반사한 쪽이다. 이 몸은 마법에 맞지 않는다. */
    LivingEntity[] body = new LivingEntity[16];
    /** 지금의 대상들. 없으면 빈 배열이다. */
    LivingEntity[][] targets = new LivingEntity[16][];
    /** 투사체가 날 수 있는 남은 틱. 0이면 날아가는 투사체가 없다. */
    int[] flightTicks = new int[16];
    /** x, y, z가 정해졌는지 */
    boolean[] placed = new boolean[16];
    /** 투사체의 위치이자 마법이 미치는 자리 */
    double[] x = new double[16];
    double[] y = new double[16];
    double[] z = new double[16];
    /** 투사체의 틱당 이동 거리이자 STEP이 나아가는 방향 */
    double[] vx = new double[16];
    double[] vy = new double[16];
    double[] vz = new double[16];
    /** 갈래가 벌어진 각도(라디안)와 위아래로 흔들린 정도 */
    float[] yaw = new float[16];
    float[] pitch = new float[16];
    /** 바라보는 높이와 상관없이 수평으로 쏜다. */
    boolean[] horizontal = new boolean[16];
    boolean[] homing = new boolean[16];
    boolean[] spirit = new boolean[16];
    /** 마법마다 {@link Form#SIZE}개씩 놓인 모양. 음수면 속성의 타고난 값이다. */
    float[] form = new float[16 * Form.SIZE];
    /** 타고난 모양으로 돌아간 정도. 0이면 만든 그대로다. */
    float[] drift = new float[16];
    /** 틱마다 drift가 느는 양 */
    float[] loosening = new float[16];
    /** 모양에서 나온 피해 배율. 모양으로 맞히지 않았으면 1이다. */
    double[] force = new double[16];
    /** 다른 마법이나 막에 부딪히고 남은 위력의 비율. 0이면 지워진 투사체다. */
    double[] might = new double[16];
    /** 날아가는 투사체가 이미 꿰뚫은 생물 */
    LivingEntity[][] struck = new LivingEntity[16][];
    /** 처음 맞힌 생물을 꿰뚫고 나간 갈래인지 */
    boolean[] pierced = new boolean[16];
    /** 손에 쥐었던 무기를 던지는 중인지. 쥐고 있던 동안 흐트러진 모양 그대로 날아간다. */
    boolean[] wielded = new boolean[16];
    /** 쥔 무기로 때린 갈래인지. 다음에 쏘는 연산은 이미 맞힌 것으로 친다. */
    boolean[] melee = new boolean[16];
    /** 무기를 다시 휘두를 수 있을 때까지 남은 틱 */
    int[] restTicks = new int[16];
    /** 하늘에 띄운 눈. 마법이 끝나면 시야를 돌려놓고 없앤다. */
    Entity[] eye = new Entity[16];

    int start(ServerPlayer player, Spell newSpell, int vitalsId, double newCostScale) {
        int id = 0;
        while (id < spell.length && spell[id] != null) id++;
        if (id == spell.length) grow(id * 2);
        spell[id] = newSpell;
        caster[id] = player;
        level[id] = player.level();
        vitals[id] = vitalsId;
        scroll[id] = false;
        destination[id] = null;
        costScale[id] = newCostScale;
        ledger[id] = new double[Op.COUNT + 1];
        Arrays.fill(ledger[id], 0, Op.COUNT, 1);
        next[id] = 0;
        run[id] = 1;
        waitTicks[id] = 0;
        holdTicks[id] = 0;
        element[id] = Element.MANA;
        body[id] = player;
        targets[id] = NOBODY;
        flightTicks[id] = 0;
        placed[id] = false;
        yaw[id] = 0;
        pitch[id] = 0;
        horizontal[id] = false;
        homing[id] = false;
        spirit[id] = false;
        Arrays.fill(form, id * Form.SIZE, (id + 1) * Form.SIZE, Form.NATURAL);
        drift[id] = 0;
        loosening[id] = 0;
        force[id] = 1;
        might[id] = 1;
        struck[id] = NOBODY;
        pierced[id] = false;
        wielded[id] = false;
        melee[id] = false;
        restTicks[id] = 0;
        return id;
    }

    /** 지금까지의 상태를 이어받아 남은 연산을 따로 실행하는 갈래를 만든다. 한 사람이 실행하는 마법이 너무 많으면 -1을 준다. */
    int fork(int from) {
        int count = 0;
        for (ServerPlayer player : caster) if (player == caster[from]) count++;
        if (count >= MAX_PER_CASTER) return -1;

        int id = start(caster[from], spell[from], vitals[from], costScale[from]);
        scroll[id] = scroll[from];
        destination[id] = destination[from];
        ledger[id] = ledger[from].clone();
        if (code[from] != null) code[id] = new CodeState(code[from]);
        next[id] = next[from];
        run[id] = run[from];
        element[id] = element[from];
        body[id] = body[from];
        targets[id] = targets[from];
        placed[id] = placed[from];
        x[id] = x[from];
        y[id] = y[from];
        z[id] = z[from];
        vx[id] = vx[from];
        vy[id] = vy[from];
        vz[id] = vz[from];
        yaw[id] = yaw[from];
        pitch[id] = pitch[from];
        horizontal[id] = horizontal[from];
        homing[id] = homing[from];
        spirit[id] = spirit[from];
        System.arraycopy(form, from * Form.SIZE, form, id * Form.SIZE, Form.SIZE);
        drift[id] = drift[from];
        loosening[id] = loosening[from];
        force[id] = force[from];
        might[id] = might[from];
        struck[id] = struck[from];
        pierced[id] = pierced[from];
        wielded[id] = wielded[from];
        melee[id] = melee[from];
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

    /** 스크롤은 구절 대신 마법의 이름만 떠오르며 작동한다. */
    void startScroll(int id, List<Rune> glyphs, Component name, ItemStack stack, GlobalPos writtenPlace) {
        chant[id] = glyphs.toArray(Rune[]::new);
        lines[id] = new Component[]{name};
        phrase[id] = 0;
        book[id] = stack;
        scroll[id] = true;
        destination[id] = writtenPlace;
    }

    void endChant(int id) {
        chant[id] = null;
        lines[id] = null;
        book[id] = null;
    }

    void release(int id) {
        // 영창을 마친 마법진은 스스로 사라지고, 끊긴 마법진은 바로 지운다.
        if (chant[id] != null) caster[id].removeAttached(PlayerCasts.CIRCLE);
        endChant(id);
        if (eye[id] != null) CastMoves.closeEye(this, id);
        if (CastWeapons.isHeld(this, id)) {
            holdTicks[id] = 0;
            CastWeapons.show(this, caster[id]);
        }
        spell[id] = null;
        // 나간 플레이어나 닫힌 월드를 붙잡아 두지 않는다.
        caster[id] = null;
        level[id] = null;
        body[id] = null;
        targets[id] = null;
        struck[id] = null;
        code[id] = null;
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
        scroll = Arrays.copyOf(scroll, size);
        destination = Arrays.copyOf(destination, size);
        costScale = Arrays.copyOf(costScale, size);
        ledger = Arrays.copyOf(ledger, size);
        code = Arrays.copyOf(code, size);
        next = Arrays.copyOf(next, size);
        run = Arrays.copyOf(run, size);
        waitTicks = Arrays.copyOf(waitTicks, size);
        holdTicks = Arrays.copyOf(holdTicks, size);
        crouching = Arrays.copyOf(crouching, size);
        element = Arrays.copyOf(element, size);
        body = Arrays.copyOf(body, size);
        targets = Arrays.copyOf(targets, size);
        flightTicks = Arrays.copyOf(flightTicks, size);
        placed = Arrays.copyOf(placed, size);
        x = Arrays.copyOf(x, size);
        y = Arrays.copyOf(y, size);
        z = Arrays.copyOf(z, size);
        vx = Arrays.copyOf(vx, size);
        vy = Arrays.copyOf(vy, size);
        vz = Arrays.copyOf(vz, size);
        yaw = Arrays.copyOf(yaw, size);
        pitch = Arrays.copyOf(pitch, size);
        horizontal = Arrays.copyOf(horizontal, size);
        homing = Arrays.copyOf(homing, size);
        spirit = Arrays.copyOf(spirit, size);
        form = Arrays.copyOf(form, size * Form.SIZE);
        drift = Arrays.copyOf(drift, size);
        loosening = Arrays.copyOf(loosening, size);
        force = Arrays.copyOf(force, size);
        might = Arrays.copyOf(might, size);
        struck = Arrays.copyOf(struck, size);
        pierced = Arrays.copyOf(pierced, size);
        wielded = Arrays.copyOf(wielded, size);
        melee = Arrays.copyOf(melee, size);
        restTicks = Arrays.copyOf(restTicks, size);
        eye = Arrays.copyOf(eye, size);
    }
}
