package pangch.pangchMagicMod.spell;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/** 대상과 자리, 갈래를 정하는 연산이 마인크래프트 월드를 읽는 경계 */
final class CastAim {

    private static final int MAX_FLIGHT_TICKS = 100;
    private static final double DROP_SPEED = 1.6;
    /** 한 틱에 대상 쪽으로 방향을 트는 정도 */
    private static final double HOMING_TURN = 0.25;
    /** 자동 조준은 시야 중심에서 20도 안쪽만 잡는다. */
    private static final double AIM_CONE = Math.cos(Math.toRadians(20));
    /** 부채꼴의 반각 */
    private static final double CONE_ANGLE = 40;
    private static final double MAX_CONE_ANGLE = 85;
    /** 임시 값. 피해를 주지 않는 투사체의 위력 */
    static final double MIN_POWER = 4;
    /** 임시 값. 물속의 불이 틱마다 남기는 위력의 비율 */
    private static final double DROWNING = 0.7;
    private static final double SWING_CONE = Math.cos(Math.toRadians(60));
    private static final float FAN_STEP = (float) Math.toRadians(12);
    private static final float VOLLEY_SWAY = 0.07f;
    /** 잇따라 나가는 갈래 사이의 간격 */
    private static final int VOLLEY_TICKS = 2;
    static final double PILLAR_HEIGHT = 24;
    private static final Predicate<Entity> TARGETABLE = entity -> entity instanceof LivingEntity living && living.isAlive() && living.isPickable()
            && !living.isSpectator() && !living.hasEffect(Afflictions.BANISHED);

    /** 마법을 쓴 몸은 맞지 않는다. 시전자와 그 분신은 마법이 반사되어 돌아올 때만 맞는다. */
    private static Predicate<Entity> targetable(Casts c, int id) {
        LivingEntity body = c.body[id];
        ServerPlayer caster = c.caster[id];
        boolean reflected = body != caster && !PhantomSystem.isOwnedBy(body, caster);
        return entity -> entity != body && TARGETABLE.test(entity) && (reflected || entity != caster && !PhantomSystem.isOwnedBy(entity, caster));
    }

    static boolean isPresent(Casts c, int id, LivingEntity entity) {
        return entity.isAlive() && entity.level() == c.level[id];
    }

    /** 첫 번째 대상. 없으면 null이다. */
    static LivingEntity target(Casts c, int id) {
        for (LivingEntity entity : c.targets[id]) if (isPresent(c, id, entity)) return entity;
        return null;
    }

    static Vec3 center(Entity entity) {
        return entity.getBoundingBox().getCenter();
    }

    static Vec3 flatLook(Entity entity) {
        return Vec3.directionFromRotation(0, entity.getYRot());
    }

    /** 마법이 미치는 중심. 대상이 하나면 그 생물을 따라가고, 자리도 정해지지 않았으면 마법을 쓴 몸이다. */
    static Vec3 center(Casts c, int id) {
        LivingEntity target = c.targets[id].length == 1 ? target(c, id) : null;
        if (target != null) return center(target);
        return c.placed[id] ? new Vec3(c.x[id], c.y[id], c.z[id]) : center(c.body[id]);
    }

    static void place(Casts c, int id, Vec3 at) {
        c.x[id] = at.x;
        c.y[id] = at.y;
        c.z[id] = at.z;
        c.placed[id] = true;
    }

    /** from에서 마법이 닿은 생물들을 대상으로 잡는다. 막은 생물은 빠지고, 되돌린 생물 대신 마법을 쓴 몸이 맞는다. */
    private static void reach(Casts c, int id, Vec3 from, List<LivingEntity> found) {
        Barriers barriers = PlayerCasts.BARRIERS;
        Set<LivingEntity> reached = new LinkedHashSet<>();
        int held = -1;
        for (LivingEntity entity : found) {
            int barrier = BarrierSystem.crossed(barriers, c.level[id], from, center(entity), c.element[id]);
            // 여럿이 한 막 뒤에 있어도 막은 한 번만 맞는다.
            if (barrier >= 0 && barrier != held) {
                if (BarrierSystem.strike(barriers, barrier, power(c, id)) > 0) barrier = -1;
                else held = barrier;
            }
            if (barrier < 0) {
                reached.add(entity);
                continue;
            }
            BarrierSystem.flash(barriers, barrier, from.lerp(center(entity), BarrierSystem.fraction(barriers, barrier, from, center(entity))));
            if (barriers.op[barrier] == Op.MIRROR) reached.add(c.body[id]);
        }
        c.targets[id] = reached.toArray(LivingEntity[]::new);
    }

    static void look(Casts c, int id, double range) {
        LivingEntity body = c.body[id];
        HitResult hit = ProjectileUtil.getHitResultOnViewVector(body, targetable(c, id), range);
        place(c, id, hit.getLocation());
        c.force[id] = 1;
        c.might[id] = 1;
        reach(c, id, body.getEyePosition(), hit instanceof EntityHitResult entityHit ? List.of((LivingEntity) entityHit.getEntity()) : List.of());
    }

    static void aim(Casts c, int id, double range) {
        LivingEntity body = c.body[id];
        LivingEntity current = target(c, id);
        if (current != null && current != body && current != c.caster[id]) return;

        Vec3 eye = body.getEyePosition();
        Vec3 look = body.getLookAngle();
        LivingEntity best = null;
        double bestAlignment = AIM_CONE;
        for (LivingEntity entity : c.level[id].getEntitiesOfClass(LivingEntity.class, body.getBoundingBox().inflate(range), targetable(c, id))) {
            double alignment = center(entity).subtract(eye).normalize().dot(look);
            if (alignment > bestAlignment && body.hasLineOfSight(entity)) {
                best = entity;
                bestAlignment = alignment;
            }
        }
        c.targets[id] = best == null ? Casts.NOBODY : new LivingEntity[]{best};
    }

    // ---- 투사체 ----

    /** 투사체가 나가는 자리 */
    private static Vec3 origin(Casts c, int id) {
        LivingEntity body = c.body[id];
        if (c.horizontal[id]) return center(body);
        return c.spirit[id] ? spirit(body) : body.getEyePosition();
    }

    /** 정령이 떠 있는 오른쪽 어깨 위 */
    static Vec3 spirit(LivingEntity body) {
        Vec3 look = flatLook(body);
        return body.getEyePosition().add(-look.z * 0.9, 0.7, look.x * 0.9);
    }

    static void showSpirit(Casts c, int id) {
        Vec3 at = spirit(c.body[id]);
        CastEffects.send(c, id, Op.SPIRIT, 1, at, at);
    }

    /** 대상이나 바라보는 쪽. 갈래라면 거기서 벌어진다. */
    private static Vec3 direction(Casts c, int id, Vec3 from) {
        LivingEntity body = c.body[id];
        LivingEntity target = target(c, id);
        Vec3 ahead = c.horizontal[id] ? flatLook(body)
                : target == null || target == body || target == c.caster[id] ? body.getLookAngle()
                : center(target).subtract(from).normalize();
        return c.yaw[id] == 0 && c.pitch[id] == 0 ? ahead : ahead.yRot(c.yaw[id]).add(0, c.pitch[id], 0).normalize();
    }

    private static void launch(Casts c, int id, Vec3 from, Vec3 direction, double blocksPerTick) {
        place(c, id, from);
        if (!c.wielded[id]) Form.shape(c, id);
        c.wielded[id] = false;
        steer(c, id, direction.scale(blocksPerTick * Form.speed(c, id)));
        c.struck[id] = Casts.NOBODY;
        c.might[id] = 1;
        c.flightTicks[id] = MAX_FLIGHT_TICKS;
    }

    private static void steer(Casts c, int id, Vec3 velocity) {
        c.vx[id] = velocity.x;
        c.vy[id] = velocity.y;
        c.vz[id] = velocity.z;
    }

    static void shoot(Casts c, int id, double blocksPerSecond) {
        Vec3 from = origin(c, id);
        if (c.spirit[id]) showSpirit(c, id);
        launch(c, id, from, direction(c, id, from), blocksPerSecond / 20);
    }

    /** 천장이 있으면 그 아래에서 떨어진다. */
    static void drop(Casts c, int id, double height) {
        Vec3 at = center(c, id).add(0, 0.1, 0);
        Vec3 top = clip(c.level[id], at, at.add(0, height, 0)).getLocation().subtract(0, 0.1, 0);
        c.targets[id] = Casts.NOBODY;
        launch(c, id, top, new Vec3(0, -1, 0), DROP_SPEED);
    }

    private static BlockHitResult clip(ServerLevel level, Vec3 from, Vec3 to) {
        return clip(level, from, to, ClipContext.Fluid.NONE);
    }

    private static BlockHitResult clip(ServerLevel level, Vec3 from, Vec3 to, ClipContext.Fluid fluid) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, fluid, CollisionContext.empty()));
    }

    private static boolean isInWater(ServerLevel level, Vec3 at) {
        return level.getFluidState(BlockPos.containing(at)).is(FluidTags.WATER);
    }

    /** 투사체를 한 틱 움직인다. 맞으면 true이고, 맞거나 빗나가면 flightTicks가 0이 된다. */
    static boolean fly(Casts c, int id) {
        if (c.might[id] <= 0) {
            c.flightTicks[id] = 0;
            return false;
        }
        ServerLevel level = c.level[id];
        LivingEntity body = c.body[id];
        Vec3 from = new Vec3(c.x[id], c.y[id], c.z[id]);
        double speed = Form.speed(c, id);
        Form.loosen(c, id, false);
        // 흐트러진 모양은 그만큼 느려지거나 빨라진다.
        Vec3 velocity = new Vec3(c.vx[id], c.vy[id], c.vz[id]).scale(Form.speed(c, id) / speed);
        LivingEntity target = target(c, id);
        if (c.homing[id] && target != null && target != body) {
            Vec3 turned = velocity.normalize().lerp(center(target).subtract(from).normalize(), HOMING_TURN).normalize();
            velocity = turned.scale(velocity.length());
        }
        steer(c, id, velocity);
        Vec3 to = from.add(velocity);
        c.flightTicks[id]--;
        // 로드되지 않은 청크로 나가면 멈춘다. 그대로 검사하면 청크를 강제로 불러온다.
        if (!level.hasChunksAt(BlockPos.containing(from), BlockPos.containing(to))) {
            c.flightTicks[id] = 0;
            return false;
        }

        Element element = c.element[id];
        boolean submerged = isInWater(level, from);
        // 냉기는 수면을 얼리며 멈추고, 전기는 물에 닿자마자 퍼진다.
        BlockHitResult block = clip(level, from, to, element == Element.LIGHTNING || element == Element.ICE && !submerged ? ClipContext.Fluid.WATER : ClipContext.Fluid.NONE);
        boolean blocked = block.getType() != HitResult.Type.MISS;
        if (blocked) to = block.getLocation();
        Barriers barriers = PlayerCasts.BARRIERS;
        int barrier = BarrierSystem.crossed(barriers, level, from, to, c.element[id]);
        if (barrier >= 0) {
            // 막의 바로 앞에서 멈춰야 여기서 터지는 범위 마법도 막에 걸린다.
            to = from.lerp(to, BarrierSystem.fraction(barriers, barrier, from, to)).subtract(velocity.normalize().scale(0.05));
        }
        List<LivingEntity> hit = swept(c, id, from, to);

        place(c, id, to);
        CastEffects.send(c, id, Op.SHOOT, size(c, id), from, to);
        if (!hit.isEmpty()) {
            int left = 1 + Form.pierce(c, id) - c.struck[id].length;
            c.targets[id] = hit.subList(0, Math.clamp(left, 1, hit.size())).toArray(LivingEntity[]::new);
            c.force[id] = Form.force(c, id) * c.might[id];
            if (!bursts(c, id)) touchTerrain(c, id, to);
            if (left > hit.size() && !blocked && barrier < 0 && c.flightTicks[id] > 0 && !bursts(c, id)) pierce(c, id);
            c.flightTicks[id] = 0;
            return true;
        }
        if (barrier >= 0) {
            double power = Math.max(MIN_POWER, power(c, id) * Form.force(c, id) * c.might[id]);
            double through = BarrierSystem.strike(barriers, barrier, power);
            if (through > 0) {
                // 막을 깨뜨리고 남은 위력으로 계속 날아간다.
                c.might[id] *= through / power;
                return false;
            }
            BarrierSystem.flash(barriers, barrier, to);
        }
        if (barrier >= 0 && barriers.op[barrier] == Op.MIRROR) {
            // 되돌린 쪽이 쏜 것처럼 되어, 이번에는 시전자가 맞을 수 있다.
            c.body[id] = barriers.owner[barrier];
            c.targets[id] = new LivingEntity[]{body};
            steer(c, id, center(body).subtract(to).normalize().scale(velocity.length()));
        } else if (blocked || barrier >= 0) {
            c.flightTicks[id] = 0;
            if (barrier < 0 && !bursts(c, id)) touchTerrain(c, id, to.add(velocity.normalize().scale(0.1)));
        } else if (element == Element.FIRE && submerged) {
            // 물속에서는 불이 빠르게 약해진다.
            c.might[id] = c.might[id] < 0.1 ? 0 : c.might[id] * DROWNING;
        }
        return false;
    }

    /** 범위가 없는 마법은 위력만큼 주변의 지형과 반응한다. */
    private static void touchTerrain(Casts c, int id, Vec3 at) {
        TerrainSystem.touch(c, id, at, Math.min(4, 1 + power(c, id) / 8));
    }

    /** 지금의 대상에게 줄 피해의 합. 막과 다른 마법에 부딪힐 때의 위력이 된다. */
    static double power(Casts c, int id) {
        byte[] ops = c.spell[id].ops();
        double power = 0;
        for (int i = c.next[id]; i < ops.length && !Op.startsAnew(ops[i]); i++) {
            // 코드가 계산해서 정하는 피해는 미리 알 수 없어 약한 마법으로 친다.
            if (ops[i] == Op.DAMAGE) power += ops[i - 1] == Op.TAKE ? MIN_POWER : c.spell[id].args()[i];
        }
        return power;
    }

    /** 모양이 from에서 to로 지나가며 새로 닿은 생물. 가까운 순서다. */
    // shortcut: 벽에는 모양의 가운데만 부딪힌다, 넓은 칼날이 벽을 스치는 것이 어색하면 양 끝도 검사한다
    private static List<LivingEntity> swept(Casts c, int id, Vec3 from, Vec3 to) {
        Vec3 ahead = to.subtract(from).normalize();
        double flat = ahead.horizontalDistance();
        // 폭은 나아가는 쪽의 옆으로, 두께는 그 둘에 수직으로 뻗는다.
        Vec3 side = flat < 1.0E-4 ? new Vec3(1, 0, 0) : new Vec3(-ahead.z / flat, 0, ahead.x / flat);
        Vec3 up = side.cross(ahead);
        double width = Form.now(c, id, Form.WIDTH) / 2;
        double thickness = Form.now(c, id, Form.THICKNESS) / 2;
        double x = Math.abs(side.x) * width + Math.abs(up.x) * thickness;
        double y = Math.abs(side.y) * width + Math.abs(up.y) * thickness;
        double z = Math.abs(side.z) * width + Math.abs(up.z) * thickness;
        LivingEntity[] struck = c.struck[id];
        List<LivingEntity> found = within(c, id, new AABB(from, to).inflate(x, y, z), entity -> {
            for (LivingEntity before : struck) if (before == entity) return false;
            AABB box = entity.getBoundingBox().inflate(x, y, z);
            return box.contains(from) || box.clip(from, to).isPresent();
        });
        if (found.size() > 1) found.sort(Comparator.comparingDouble(entity -> entity.getBoundingBox().distanceToSqr(from)));
        return found;
    }

    /** 손에 쥔 무기가 닿은 생물을 대상으로 잡는다. 찌르면 바라보는 줄에 선 생물이, 휘두르면 앞쪽 60도 안의 생물이 맞는다. */
    static void strike(Casts c, int id, double reach, boolean thrusts) {
        LivingEntity body = c.body[id];
        Vec3 from = body.getEyePosition();
        Vec3 look = body.getLookAngle();
        Vec3 to = clip(c.level[id], from, from.add(look.scale(reach))).getLocation();
        List<LivingEntity> found;
        if (thrusts) {
            found = swept(c, id, from, to);
        } else {
            found = within(c, id, AABB.ofSize(from, reach * 2, reach * 2, reach * 2), entity -> {
                Vec3 nearest = center(entity).subtract(from);
                return entity.getBoundingBox().distanceToSqr(from) <= reach * reach && nearest.normalize().dot(look) > SWING_CONE && body.hasLineOfSight(entity);
            });
            if (found.size() > 1) found.sort(Comparator.comparingDouble(entity -> entity.getBoundingBox().distanceToSqr(from)));
        }
        reach(c, id, from, found.subList(0, Math.min(found.size(), 1 + Form.pierce(c, id))));
        CastEffects.send(c, id, Op.WIELD, reach, from, to);
    }

    /** 부딪힌 자리에서 바로 터지는 투사체는 꿰뚫고 나가지 못한다. */
    static boolean bursts(Casts c, int id) {
        byte[] ops = c.spell[id].ops();
        return c.next[id] < ops.length && (ops[c.next[id]] == Op.AREA || ops[c.next[id]] == Op.PILLAR || ops[c.next[id]] == Op.STRIKE);
    }

    /** 방금 맞힌 생물을 꿰뚫고 계속 날아가는 갈래를 만든다. 한 시전이므로 반복 배율을 함께 쓴다. */
    private static void pierce(Casts c, int id) {
        int fork = c.fork(id);
        if (fork < 0) return;
        c.ledger[fork] = c.ledger[id];
        c.flightTicks[fork] = c.flightTicks[id];
        c.pierced[fork] = true;
        c.targets[fork] = Casts.NOBODY;
        c.struck[fork] = Arrays.copyOf(c.struck[id], c.struck[id].length + c.targets[id].length);
        System.arraycopy(c.targets[id], 0, c.struck[fork], c.struck[id].length, c.targets[id].length);
    }

    /** 바로 다음에 터질 범위. 투사체와 부푸는 구체는 이만큼 크게 보인다. */
    static double size(Casts c, int id) {
        Spell spell = c.spell[id];
        int next = c.next[id];
        return next < spell.ops().length && spell.ops()[next] == Op.AREA ? Math.max(1, spell.args()[next]) : 1;
    }

    // ---- 여럿을 잡는 연산 ----

    private static List<LivingEntity> within(Casts c, int id, AABB box, Predicate<LivingEntity> test) {
        Predicate<Entity> targetable = targetable(c, id);
        return c.level[id].getEntitiesOfClass(LivingEntity.class, box, entity -> targetable.test(entity) && test.test(entity));
    }

    /** 범위의 크기 배율을 주고, 넓어진 만큼 약하게, 좁아진 만큼 강하게 한다. */
    private static double shapeArea(Casts c, int id) {
        double spread = Form.spread(c, id);
        c.force[id] = c.might[id] / Math.sqrt(spread);
        return spread;
    }

    /** op는 같은 범위를 다르게 그리려고 구별한다. */
    static void area(Casts c, int id, byte op, double size) {
        double radius = size * shapeArea(c, id);
        Vec3 at = center(c, id);
        place(c, id, at);
        reach(c, id, at, within(c, id, AABB.ofSize(at, radius * 2, radius * 2, radius * 2),
                entity -> entity.getBoundingBox().distanceToSqr(at) <= radius * radius));
        CastEffects.send(c, id, op, radius, at, at);
        TerrainSystem.touch(c, id, at, radius);
    }

    static void pillar(Casts c, int id, double size) {
        double radius = size * shapeArea(c, id);
        Vec3 at = center(c, id);
        place(c, id, at);
        AABB box = new AABB(at.x - radius, at.y - 2, at.z - radius, at.x + radius, at.y + PILLAR_HEIGHT, at.z + radius);
        reach(c, id, at, within(c, id, box, entity -> Mth.lengthSquared(entity.getX() - at.x, entity.getZ() - at.z) <= radius * radius));
        CastEffects.send(c, id, Op.PILLAR, radius, at, at);
        TerrainSystem.touch(c, id, at, radius);
    }

    static void cone(Casts c, int id, double range) {
        Vec3 from = origin(c, id);
        Vec3 ahead = direction(c, id, from);
        LivingEntity body = c.body[id];
        double spread = shapeArea(c, id);
        double edge = Math.cos(Math.toRadians(Math.min(MAX_CONE_ANGLE, CONE_ANGLE * spread)));
        reach(c, id, from, within(c, id, AABB.ofSize(from, range * 2, range * 2, range * 2), entity -> {
            Vec3 toward = center(entity).subtract(from);
            return toward.length() <= range && toward.normalize().dot(ahead) > edge && body.hasLineOfSight(entity);
        }));
        CastEffects.send(c, id, Op.CONE, spread, from, from.add(ahead.scale(range)));
        TerrainSystem.touch(c, id, from.add(ahead.scale(range / 2)), range / 2);
    }

    static void ray(Casts c, int id, double range) {
        Vec3 from = origin(c, id);
        Vec3 wanted = from.add(direction(c, id, from).scale(range));
        Vec3 open = clip(c.level[id], from, wanted).getLocation();
        Barriers barriers = PlayerCasts.BARRIERS;
        int barrier = BarrierSystem.crossed(barriers, c.level[id], from, open, c.element[id]);
        c.might[id] = 1;
        shapeArea(c, id);
        if (barrier >= 0 && BarrierSystem.strike(barriers, barrier, power(c, id) * c.force[id]) > 0) barrier = -1;
        Vec3 to = barrier < 0 ? open : from.lerp(open, BarrierSystem.fraction(barriers, barrier, from, open));
        c.struck[id] = Casts.NOBODY;
        List<LivingEntity> found = Form.isShaped(c.form, id) ? swept(c, id, from, to)
                : within(c, id, new AABB(from, to).inflate(1), entity -> entity.getBoundingBox().inflate(0.3).clip(from, to).isPresent());
        place(c, id, to);
        c.targets[id] = found.toArray(LivingEntity[]::new);
        CastEffects.send(c, id, Op.RAY, range, from, to);
        if (barrier >= 0) BarrierSystem.flash(barriers, barrier, to);
        else touchTerrain(c, id, to.add(to.subtract(from).normalize().scale(0.1)));
        if (barrier >= 0 && barriers.op[barrier] == Op.MIRROR) {
            found.add(c.body[id]);
            c.targets[id] = found.toArray(LivingEntity[]::new);
            CastEffects.send(c, id, Op.RAY, range, to, center(c.body[id]));
        }
    }

    static void kin(Casts c, int id, double radius) {
        LivingEntity target = target(c, id);
        if (target == null) return;
        Vec3 at = center(target);
        place(c, id, at);
        reach(c, id, center(c.body[id]), within(c, id, target.getBoundingBox().inflate(radius), entity -> entity.getType() == target.getType()));
        CastEffects.send(c, id, Op.KIN, radius, at, at);
    }

    static void step(Casts c, int id, double distance) {
        if (!c.placed[id]) {
            Vec3 look = flatLook(c.body[id]);
            c.vx[id] = look.x;
            c.vz[id] = look.z;
            place(c, id, c.body[id].position());
        }
        c.targets[id] = Casts.NOBODY;
        place(c, id, ground(c.level[id], new Vec3(c.x[id] + c.vx[id] * distance, c.y[id], c.z[id] + c.vz[id] * distance)));
    }

    static void scatter(Casts c, int id, double radius) {
        RandomSource random = c.caster[id].getRandom();
        double angle = random.nextDouble() * Math.TAU;
        // 제곱근을 씌워야 가운데로 몰리지 않는다.
        double distance = Math.sqrt(random.nextDouble()) * radius;
        Vec3 at = center(c, id).add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance);
        c.targets[id] = Casts.NOBODY;
        place(c, id, ground(c.level[id], at));
    }

    /** 바로 위아래의 땅. 가까이에 땅이 없으면 그 자리다. */
    static Vec3 ground(ServerLevel level, Vec3 at) {
        if (!level.hasChunkAt(BlockPos.containing(at))) return at;
        BlockHitResult hit = clip(level, at.add(0, 2.5, 0), at.add(0, -8, 0));
        return hit.getType() == HitResult.Type.MISS ? at : hit.getLocation();
    }

    // ---- 갈래 ----

    static void fan(Casts c, int id, int count) {
        float first = -FAN_STEP * (count - 1) / 2;
        for (int i = 1; i < count; i++) {
            int fork = c.fork(id);
            if (fork < 0) break;
            c.yaw[fork] += first + FAN_STEP * i;
        }
        c.yaw[id] += first;
    }

    static void ring(Casts c, int id, int count) {
        c.horizontal[id] = true;
        for (int i = 1; i < count; i++) {
            int fork = c.fork(id);
            if (fork < 0) break;
            c.yaw[fork] += Mth.TWO_PI * i / count;
        }
    }

    static void volley(Casts c, int id, int count) {
        RandomSource random = c.caster[id].getRandom();
        for (int i = 1; i < count; i++) {
            int fork = c.fork(id);
            if (fork < 0) break;
            c.yaw[fork] += (random.nextFloat() * 2 - 1) * VOLLEY_SWAY;
            c.pitch[fork] += (random.nextFloat() * 2 - 1) * VOLLEY_SWAY;
            c.waitTicks[fork] = i * VOLLEY_TICKS;
        }
    }
}
