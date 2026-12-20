package pangch.pangchMagicMod.spell;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import pangch.pangchMagicMod.PangchMagicMod;

import java.util.ArrayList;
import java.util.List;

/** 막을 옮기고, 막에 걸리는 것을 가려낸다. */
public final class BarrierSystem {

    public static final AttachmentType<List<Veil>> VEILS = AttachmentRegistry.create(PangchMagicMod.id("veils"),
            builder -> builder.syncWith(Veil.CODEC.apply(ByteBufCodecs.list()), AttachmentSyncPredicate.all()));

    private static final double SPHERE_RADIUS = 1.7;
    private static final int WALL_TICKS = 12 * 20;
    /** 몸을 따라다니는 판이 몸에서 떨어진 거리 */
    public static final double PLATE_DISTANCE = 1.1;

    /** 붙임 데이터는 접속하기 전에 등록해야 동기화된다. 부르기만 해도 이 클래스가 로드되어 등록된다. */
    static void init() {
    }

    /** 모양이 넓으면 크고 약하게, 좁으면 작고 튼튼하게 세운다. */
    static void raise(Barriers b, Casts c, int cast, byte op, double arg) {
        ServerPlayer owner = c.caster[cast];
        double spread = Form.spread(c, cast);
        double strength = (op == Op.TOWER ? 80 : op == Op.WALL ? 60 : 40) * Form.thickness(c.form, cast, c.element[cast]) / (spread * spread);
        double height = (op == Op.WALL ? 4 : op == Op.TOWER ? 3 : 2.4) / Math.sqrt(spread);
        int id = switch (op) {
            case Op.WALL -> b.add(owner, op, WALL_TICKS, arg / 2 * spread, height, strength);
            case Op.SHIELD, Op.TOWER -> b.add(owner, op, (int) (arg * 20), 1.1 * spread, height, strength);
            // 몸을 감싸는 구는 몸보다 작아질 수 없다.
            default -> b.add(owner, op, (int) (arg * 20), Math.max(1.3, SPHERE_RADIUS * spread), 0, strength);
        };
        follow(b, id, op == Op.WALL ? 2.5 : PLATE_DISTANCE);
        show(b, owner);
    }

    /** 막이 power만큼의 피해를 받아 낸다. 버티면 0, 깨지면 뚫고 나간 위력을 준다. */
    static double strike(Barriers b, int id, double power) {
        if (power <= 0) return 0;
        ServerPlayer owner = b.owner[id];
        b.durability[id] -= power;
        if (b.durability[id] > 0) {
            show(b, owner);
            return 0;
        }
        double through = Math.max(1.0E-3, -b.durability[id]);
        Vec3 at = new Vec3(b.x[id], b.y[id], b.z[id]);
        CastEffects.send(b.level[id], EffectPayload.SHATTER, b.op[id] == Op.ORB ? Element.ICE : Element.MANA, b.half[id], at, at, owner);
        drop(b, id);
        return through;
    }

    /** 주인이 지금 펼친 막을 모두 알린다. 세우거나 없애거나 닳을 때만 부른다. */
    private static void show(Barriers b, ServerPlayer owner) {
        List<Veil> veils = new ArrayList<>();
        for (int id = 0; id < b.ticks.length; id++) {
            if (b.ticks[id] > 0 && b.owner[id] == owner) {
                veils.add(new Veil(b.op[id], (float) b.half[id], (float) b.height[id], (float) (b.durability[id] / b.fullDurability[id]), new Vec3(b.x[id], b.y[id], b.z[id]), new Vec3(b.nx[id], 0, b.nz[id])));
            }
        }
        if (veils.isEmpty()) owner.removeAttached(VEILS);
        else owner.setAttached(VEILS, List.copyOf(veils));
    }

    static void drop(Barriers b, int id) {
        ServerPlayer owner = b.owner[id];
        b.release(id);
        show(b, owner);
    }

    static void tick(Barriers b) {
        for (int id = 0; id < b.ticks.length; id++) {
            if (b.ticks[id] == 0) continue;
            ServerPlayer owner = b.owner[id];
            if (--b.ticks[id] == 0 || owner.isRemoved() || owner.isDeadOrDying() || owner.level() != b.level[id]) {
                drop(b, id);
                continue;
            }
            if (b.op[id] != Op.WALL) follow(b, id, PLATE_DISTANCE);
            if (b.op[id] == Op.ORB) owner.clearFire();
        }
    }

    /** 막에 무언가 걸린 자리를 번쩍이게 한다. */
    static void flash(Barriers b, int id, Vec3 at) {
        CastEffects.send(b.level[id], b.op[id], b.op[id] == Op.ORB ? Element.ICE : Element.MANA, 1, at, at, b.owner[id]);
    }

    private static void follow(Barriers b, int id, double ahead) {
        ServerPlayer owner = b.owner[id];
        Vec3 center = owner.getBoundingBox().getCenter();
        Vec3 look = CastAim.flatLook(owner);
        boolean plate = isPlate(b.op[id]);
        b.x[id] = center.x + (plate ? look.x * ahead : 0);
        b.y[id] = plate ? owner.getY() + b.height[id] / 2 - 0.3 : center.y;
        b.z[id] = center.z + (plate ? look.z * ahead : 0);
        b.nx[id] = look.x;
        b.nz[id] = look.z;
    }

    private static boolean isPlate(byte op) {
        return op == Op.SHIELD || op == Op.TOWER || op == Op.WALL;
    }

    /** from에서 to로 가는 마법이 가장 먼저 걸리는 막. 없으면 -1이다. */
    static int crossed(Barriers b, ServerLevel level, Vec3 from, Vec3 to, Element element) {
        int nearest = -1;
        for (int id = 0; id < b.ticks.length; id++) {
            if (b.ticks[id] == 0 || b.level[id] != level || b.op[id] == Op.SHIELD || b.op[id] == Op.ORB && element != Element.FIRE) continue;
            double at = fraction(b, id, from, to);
            if (at <= 1 && (nearest < 0 || at < fraction(b, nearest, from, to))) nearest = id;
        }
        return nearest;
    }

    /** from에서 to로 가는 길의 어디에서 막의 바깥쪽에 닿는지. 닿지 않거나 안쪽에서 나가는 길이면 1보다 크다. */
    static double fraction(Barriers b, int id, Vec3 from, Vec3 to) {
        Vec3 path = to.subtract(from);
        double dx = from.x - b.x[id];
        double dy = from.y - b.y[id];
        double dz = from.z - b.z[id];
        if (isPlate(b.op[id])) {
            double before = dx * b.nx[id] + dz * b.nz[id];
            double approach = path.x * b.nx[id] + path.z * b.nz[id];
            if (before <= 0 || before + approach > 0) return 2;
            double at = -before / approach;
            double side = (dz + path.z * at) * b.nx[id] - (dx + path.x * at) * b.nz[id];
            return Math.abs(side) <= b.half[id] && Math.abs(dy + path.y * at) <= b.height[id] / 2 ? at : 2;
        }
        double outside = dx * dx + dy * dy + dz * dz - b.half[id] * b.half[id];
        double toward = dx * path.x + dy * path.y + dz * path.z;
        double length = path.lengthSqr();
        double root = toward * toward - length * outside;
        return outside <= 0 || toward >= 0 || root < 0 ? 2 : (-toward - Math.sqrt(root)) / length;
    }

    /** 마법이 아닌 피해를 막는지. 막은 만큼 막이 닳는다. 마법은 날아오는 길에서 {@link #crossed}로 막는다. */
    static boolean blocks(Barriers b, LivingEntity entity, DamageSource source, float amount) {
        for (int id = 0; id < b.ticks.length; id++) {
            if (b.ticks[id] == 0 || b.owner[id] != entity) continue;
            if (b.op[id] == Op.ORB && source.is(DamageTypeTags.IS_FIRE)) return true;
            Vec3 from = source.getSourcePosition();
            if ((b.op[id] == Op.SHIELD || b.op[id] == Op.TOWER) && from != null && !source.is(CastEffects.SPELL)
                    && (from.x - entity.getX()) * b.nx[id] + (from.z - entity.getZ()) * b.nz[id] > 0) {
                flash(b, id, new Vec3(b.x[id], b.y[id], b.z[id]));
                strike(b, id, amount);
                return true;
            }
        }
        return false;
    }
}
