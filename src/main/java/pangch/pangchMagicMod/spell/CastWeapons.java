package pangch.pangchMagicMod.spell;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.SwingAnimationType;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.Vec3;

/** 손에 쥔 무기. {@link Op#WIELD}를 실행한 마법이 holdTicks 동안 손에 머무른다. */
final class CastWeapons {

    // 임시 값
    private static final double ARM = 1.8;
    private static final int STRIKE_TICKS = 14;
    /** 던지는 속도가 마법에 적혀 있지 않을 때의 초당 블록 */
    private static final double THROW_SPEED = 30;
    /** 피해를 입을 때마다 흐트러지는 정도 */
    private static final float JOLT = 0.3f;

    static boolean isHeld(Casts c, int id) {
        return c.spell[id] != null && c.holdTicks[id] > 0 && c.spell[id].ops()[c.next[id] - 1] == Op.WIELD;
    }

    static void wield(Casts c, int id, double seconds) {
        Form.shape(c, id);
        c.wielded[id] = true;
        c.restTicks[id] = 0;
        c.holdTicks[id] = CastEffects.ticks(seconds);
        show(c, c.caster[id]);
        c.caster[id].sendOverlayMessage(Component.translatable("message.pangch-magic-mod.wielding",
                Component.keybind("key.attack"), Component.keybind("key.pangch-magic-mod.cast"), Component.keybind("key.pangch-magic-mod.cancel")));
    }

    /** 한 틱 더 쥐고 있는다. 시간이 다 됐으면 false */
    static boolean hold(Casts c, int id) {
        if (c.restTicks[id] > 0) c.restTicks[id]--;
        float before = c.drift[id];
        Form.loosen(c, id, true);
        if (--c.holdTicks[id] <= 0) return false;
        if (c.drift[id] != before && c.holdTicks[id] % 5 == 0) show(c, c.caster[id]);
        return true;
    }

    /** 피해를 입으면 크게 흐트러진다. 더 흐트러질 것이 없으면 놓쳐서 false */
    static boolean endure(Casts c, int id) {
        if (c.drift[id] >= 1) return false;
        c.drift[id] = Math.min(1, c.drift[id] + JOLT);
        show(c, c.caster[id]);
        return true;
    }

    /** 쥔 무기를 알린다. 여럿을 쥐었으면 하나만 보이고, 없으면 지운다. */
    static void show(Casts c, ServerPlayer player) {
        int id = held(c, player);
        if (id < 0) player.removeAttached(Weapon.HELD);
        else player.setAttached(Weapon.HELD, new Weapon(c.element[id], Form.now(c, id, Form.LENGTH), Form.now(c, id, Form.WIDTH),
                Form.now(c, id, Form.THICKNESS), Form.now(c, id, Form.POINT)));
    }

    private static int held(Casts c, ServerPlayer player) {
        for (int id = 0; id < c.spell.length; id++) if (c.caster[id] == player && isHeld(c, id)) return id;
        return -1;
    }

    /** 모양에 따라 찌르거나 휘두르고, 닿은 생물에게 남은 연산을 실행한다. 무기는 손에 남는다. */
    static void strike(Casts c, ServerPlayer player) {
        int id = held(c, player);
        if (id < 0 || c.restTicks[id] > 0 || Afflictions.isHeld(player)) return;
        boolean thrusts = Form.thrusts(c, id);
        c.restTicks[id] = (int) Math.round(STRIKE_TICKS / Form.speed(c, id));
        player.swing(InteractionHand.MAIN_HAND, new SwingAnimation(thrusts ? SwingAnimationType.STAB : SwingAnimationType.WHACK, c.restTicks[id]), true);

        double reach = ARM + Math.max(Form.now(c, id, Form.LENGTH), Form.now(c, id, Form.WIDTH));
        int branch = c.fork(id);
        if (branch < 0) return;
        c.wielded[branch] = false;
        c.pierced[branch] = true;
        c.force[branch] = Form.force(c, id);
        CastAim.strike(c, branch, reach, thrusts);
        c.struck[branch] = c.targets[branch];
        c.melee[branch] = true;
        if (c.targets[branch].length == 0) c.release(branch);
    }

    /** 쥔 무기를 모두 던진다. 쥔 것이 없으면 false */
    static boolean release(Casts c, ServerPlayer player) {
        boolean released = false;
        for (int id = 0; id < c.spell.length; id++) {
            if (c.caster[id] != player || !isHeld(c, id)) continue;
            c.holdTicks[id] = 0;
            if (!shootsNext(c.spell[id], c.next[id])) CastAim.shoot(c, id, THROW_SPEED);
            released = true;
        }
        if (released) show(c, player);
        return released;
    }

    /** 무기를 쥔 뒤에 쏘는 연산이 따로 있는지 */
    private static boolean shootsNext(Spell spell, int next) {
        for (int i = next; i < spell.ops().length; i++) {
            byte op = spell.ops()[i];
            if (op == Op.SHOOT || op == Op.DROP) return true;
            if (!Op.isMath(op) && !Op.aims(op)) return false;
        }
        return false;
    }
}
