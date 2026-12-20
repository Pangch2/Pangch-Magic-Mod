package pangch.pangchMagicMod.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import pangch.pangchMagicMod.spell.EffectPayload;
import pangch.pangchMagicMod.spell.Element;
import pangch.pangchMagicMod.spell.Op;

/** 실행된 연산을 입체 도형과 입자로 그린다. 모양은 연산이, 재질과 색은 계열이, 크기와 밝기는 위력이 정한다. */
final class OpEffects {

    /** 계열이 눈에 보이는 성질 (임시 값) */
    private enum Matter {
        MANA(Shape.GEM, Cell.PIXEL, 0.1f, 0xFFFFFF, 0.002f, false, 8),
        FIRE(Shape.CUBE, Cell.FLAME, 0.26f, 0xFFDF5A, -0.006f, true, 10),
        ICE(Shape.SPIKE, Cell.SHARD, 0.2f, 0x9CCBFF, 0.012f, false, 14),
        LIGHTNING(Shape.SPIKE, Cell.PIXEL, 0.08f, 0xFFFFFF, 0, true, 5),
        WIND(Shape.BLADE, Cell.GUST, 0.28f, 0xFFFFFF, -0.001f, false, 9),
        NATURE(Shape.GEM, Cell.LEAF, 0.2f, 0x3E8F38, 0.006f, false, 18);

        /** 날아가는 덩어리와 터진 조각 */
        final Shape shape;
        final Cell cell;
        final float size;
        /** 계열색과 섞어 얼룩을 만드는 색 */
        final int tone;
        final float gravity;
        final boolean glow;
        final int life;

        Matter(Shape shape, Cell cell, float size, int tone, float gravity, boolean glow, int life) {
            this.shape = shape;
            this.cell = cell;
            this.size = size;
            this.tone = tone;
            this.gravity = gravity;
            this.glow = glow;
            this.life = life;
        }

        static Matter of(Element element) {
            return VALUES[element.ordinal()];
        }

        private static final Matter[] VALUES = values();
    }

    /** 임시 값. 이 위력부터 강한 마법으로 보고 빛나게 한다. */
    private static final float GLOW_POWER = 20;
    /** 범위가 이만큼 넓으면 강한 마법으로 본다. */
    private static final float GLOW_RADIUS = 5;
    private static final double CLEAR_VIEW = 2;
    private static final int SAND = 0xE0C88E;
    private static final int WATER = 0x4F8FE8;
    private static final RandomSource RANDOM = RandomSource.create();

    /** offset만큼 옮겨서 그린다. 분신이 본체의 마법을 따라 낼 때 쓴다. */
    static void play(ClientLevel level, EffectPayload effect, Vec3 offset) {
        Element element = effect.element();
        float power = effect.power();
        Vec3 from = effect.from().add(offset);
        Vec3 to = effect.to().add(offset);
        switch (effect.op()) {
            case Op.SHOOT -> bolt(level, element, from, to, power, effect);
            case Op.DAMAGE -> hit(level, element, to, power);
            case Op.AREA -> boom(level, element, to, power);
            case Op.STRIKE -> {
                boom(level, element, to, power);
                for (int i = 0; i < 8; i++) {
                    float angle = RANDOM.nextFloat() * Mth.TWO_PI;
                    arc(level, to, to.add(Mth.sin(angle) * power, jitter(0.4), Mth.cos(angle) * power), 0.16f, 7, element.color);
                }
            }
            case Op.DISPEL -> {
                boom(level, element, to, power);
                shell(level, element, to, power, 120, true);
            }
            case Op.PILLAR -> pillar(level, element, to, power);
            case Op.CONE -> cone(level, element, from, to.subtract(from), 0.6 * power);
            case Op.RAY -> ray(level, element, from, to);
            case Op.KIN -> {
                shell(level, element, to, power * 0.6f, 150, true);
                ring(level, element, to, 4, true);
            }
            case Op.GROW -> grow(level, element, to, from, (int) (power * 20));
            case Op.BLINK -> blink(level, element, from, to);
            case Op.MIRAGE, Op.TWIN, Op.PUPPET -> puff(level, element, to, 24, 0.06);
            case Op.SPIRIT -> {
                SpellEffects.PARTICLES.add(level, Matter.of(element).shape, to.x, to.y, to.z, 0, 0, 0, 0, 0.4f, 0.4f, ARGB.opaque(element.color), 24);
                for (int i = scaled(10); i > 0; i--) speck(level, element, to.add(jitter(0.15), jitter(0.15), jitter(0.15)), new Vec3(jitter(0.02), 0.01, jitter(0.02)), 1, 10 + RANDOM.nextInt(12));
            }
            case Op.HOLD -> held(level, element, from, to);
            case Op.WIELD -> slash(level, element, from, to, power, effect);
            case Op.FREEZE -> {
                puff(level, Element.ICE, to, 30, 0.1);
                ring(level, Element.ICE, to, 2.4f, false);
            }
            case Op.STUN -> {
                for (int i = 0; i < 5; i++) arc(level, around(to, 0.9), around(to, 0.9), 0.1f, 8, Element.LIGHTNING.color);
            }
            case Op.ROOT -> {
                for (int i = scaled(30); i > 0; i--) speck(level, element, to.add(jitter(0.6), -0.8, jitter(0.6)), new Vec3(0, 0.05 + 0.08 * RANDOM.nextDouble(), 0), 1, 12);
            }
            case Op.BLIND -> sand(level, to, 1, 50);
            case Op.DRY -> sand(level, to, power, (int) Math.min(500, 80 * power));
            case Op.SILENCE, Op.BANISH -> {
                shell(level, element, to, 1.6f, 50, true);
                ring(level, element, to, 3, true);
            }
            case Op.MORPH -> {
                for (int i = scaled(60); i > 0; i--) pixel(level, around(to, 0.7), 0xF4F0FF, 0.3f, 10 + RANDOM.nextInt(14), jitter(0.05), 0.03, jitter(0.05));
            }
            case Op.BUFF -> {
                for (int i = 0; i < 12; i++) arc(level, around(to, 0.8), around(to, 1.2), 0.12f, 10, element.color);
                ring(level, element, to, 4, true);
            }
            case Op.BLAZE -> puff(level, element, to, 60, 0.12);
            case Op.CLEANSE -> puff(level, Element.ICE, to, 40, 0.16);
            case Op.TRACK -> {
                Vec3 step = to.subtract(from).multiply(1, 0, 1);
                if (step.lengthSqr() > 1e-4) {
                    step = step.normalize();
                    SpellEffects.PARTICLES.add(level, Cell.FOOT, to.x, to.y + 0.03, to.z, step.x, 0, step.z, 0, 0.7f, ARGB.opaque(element.color), true, Math.max(20, (int) power));
                }
            }
            case EffectPayload.STEAM -> steam(level, to, power);
            case EffectPayload.UPDRAFT -> Updrafts.add(level, from, power, (float) (to.y - from.y));
            case EffectPayload.ARC -> {
                arc(level, from, to, 0.14f, 8, element.color);
                arc(level, from, to, 0.07f, 6, 0xFFFFFF);
            }
            case EffectPayload.DRIP -> {
                for (int i = scaled(Mth.ceil(5 * power)); i > 0; i--) SpellEffects.PARTICLES.add(level, Cell.PIXEL, to.x + jitter(0.35), to.y + jitter(0.7), to.z + jitter(0.35), 0, 0, 0, 0.02f, 0.09f, shade(WATER), false, 12);
            }
            case EffectPayload.AURA -> {
                for (int i = scaled(Mth.ceil(4 * power)); i > 0; i--) speck(level, element, to.add(jitter(0.45), jitter(0.8), jitter(0.45)), new Vec3(jitter(0.02), 0.02, jitter(0.02)), 0.8f, Matter.of(element).life + RANDOM.nextInt(6));
                if (element == Element.LIGHTNING) arc(level, around(to, 0.6), around(to, 0.6), 0.06f, 5, element.color);
            }
            case EffectPayload.CLASH -> {
                ring(level, element, to, 1 + Mth.sqrt(power) * 0.5f, true);
                puff(level, element, to, 20, 0.15);
            }
            case EffectPayload.SHATTER -> {
                ring(level, element, to, power * 2, true);
                debris(level, element, to, 14, 0.25, 0.4f);
                shell(level, element, to, power, 50, false);
            }
            case Op.MIRROR, Op.ORB, Op.SHIELD, Op.TOWER, Op.WALL -> {
                ring(level, element, to, 1.8f, true);
                puff(level, element, to, 14, 0.1);
            }
        }
    }

    // ---- 모양 ----

    /** 한 틱 동안 날아가는 머리와 꼬리, 떨어져 나오는 부스러기 */
    private static void bolt(ClientLevel level, Element element, Vec3 from, Vec3 to, float power, EffectPayload effect) {
        // 투사체는 눈에서 출발하므로 1인칭 화면을 가리지 않게 가까운 입자는 만들지 않는다.
        if (nearCamera(from)) return;
        Vec3 step = to.subtract(from);
        float scale = Mth.sqrt(power);
        boolean glow = power >= GLOW_RADIUS || Matter.of(element).glow;
        int color = ARGB.opaque(element.color);
        SpellParticles particles = SpellEffects.PARTICLES;
        particles.add(level, Cell.STREAK, from.x, from.y, from.z, step.x, step.y, step.z, 0, 0.16f * scale, color, glow, 8);
        // 길쭉하거나 납작하면 정해진 모양 그대로, 둥글면 계열의 덩어리를 그 크기로 그린다.
        boolean formed = effect.point() >= 0.5f && Math.max(effect.length(), effect.width()) > effect.thickness() * 1.5f;
        if (formed) {
            particles.addFormed(level, from, step, effect.length(), Math.max(0.12f, effect.width()), Math.max(0.12f, effect.thickness()), false, color, 2);
        } else {
            float size = Math.max(0.5f * scale, (effect.width() + effect.thickness()) / 2);
            particles.add(level, Matter.of(element).shape, from.x, from.y, from.z, step.x, step.y, step.z, 0, size, size, color, 2);
            if (effect.point() < 0.25f && effect.length() > 0) particles.add(level, Shape.SPHERE, from.x, from.y, from.z, step.x, step.y, step.z, 0, size * 1.3f, size * 1.3f, color, 2);
        }
        if (power >= GLOW_RADIUS) particles.add(level, Cell.SPARK, from.x, from.y, from.z, step.x, step.y, step.z, 0, 3 * scale, color, true, 2);
        if (element == Element.LIGHTNING) arc(level, from, to, 0.12f, 5, element.color);
        for (int i = scaled(Math.min(40, Mth.ceil(step.length() * 5 * scale))); i > 0; i--) {
            Vec3 at = from.add(step.scale(RANDOM.nextDouble())).add(jitter(0.12 * scale), jitter(0.12 * scale), jitter(0.12 * scale));
            speck(level, element, at, new Vec3(jitter(0.03), jitter(0.03), jitter(0.03)), Math.min(2, scale), Matter.of(element).life + RANDOM.nextInt(8));
        }
    }

    private static void hit(ClientLevel level, Element element, Vec3 at, float power) {
        float strength = (float) Math.log10(1 + power);
        boolean glow = power >= GLOW_POWER || Matter.of(element).glow;
        if (!nearCamera(at)) {
            // 맞은 몸에 가리지 않게 카메라 쪽으로 당긴다.
            Vec3 front = at.add(camera().subtract(at).normalize().scale(0.8));
            int color = ARGB.opaque(element.color);
            SpellParticles particles = SpellEffects.PARTICLES;
            particles.add(level, Cell.FLASH, front.x, front.y, front.z, 0, 0, 0, 0, 1 + 1.2f * strength, 0xFFFFFFFF, glow, 6);
            particles.add(level, Cell.SHOCK, front.x, front.y, front.z, 0, 0, 0, 0, 1 + 2 * strength, color, glow, 9);
            if (power >= GLOW_POWER) particles.add(level, Cell.SPARK, front.x, front.y, front.z, 0, 0, 0, 0, 2 + 3 * strength, color, true, 8);
        }
        if (element == Element.LIGHTNING) for (int i = 0; i < 4; i++) arc(level, around(at, 0.5), around(at, 1.3), 0.1f, 6, element.color);
        debris(level, element, at, Math.min(12, 4 + (int) (4 * strength)), 0.12 + 0.08 * strength, 0.22f + 0.1f * strength);
        double speed = 0.05 + 0.08 * strength * RANDOM.nextDouble();
        for (int i = scaled(Math.min(200, 15 + (int) (40 * strength))); i > 0; i--) {
            speck(level, element, at, new Vec3(RANDOM.nextGaussian() * speed, RANDOM.nextGaussian() * speed + 0.05, RANDOM.nextGaussian() * speed),
                    0.6f + 0.6f * strength * RANDOM.nextFloat(), Matter.of(element).life + RANDOM.nextInt(12));
        }
    }

    /** 범위 전체로 퍼지는 폭발. 입자는 범위의 끝에서 사라진다. */
    private static void boom(ClientLevel level, Element element, Vec3 at, float radius) {
        boolean strong = radius >= GLOW_RADIUS;
        ring(level, element, at, radius * 2, strong);
        if (!nearCamera(at)) {
            SpellParticles particles = SpellEffects.PARTICLES;
            particles.add(level, Cell.FLASH, at.x, at.y, at.z, 0, 0, 0, 0, 1.5f + radius, 0xFFFFFFFF, true, 7);
            if (strong) particles.add(level, Cell.SPARK, at.x, at.y, at.z, 0, 0, 0, 0, Math.min(8, radius * 2.5f), ARGB.opaque(element.color), true, 10);
        }
        shell(level, element, at, radius, (int) Math.min(350, 20 + radius * radius * 6), false);
        debris(level, element, at, (int) Math.min(24, 5 + radius * 2), Math.min(0.9, radius * 0.11), Math.min(0.7f, 0.22f + radius * 0.06f));
    }

    /** 사방으로 튀어 오르며 작아지는 빛나는 조각 */
    private static void debris(ClientLevel level, Element element, Vec3 at, int count, double speed, float size) {
        for (int i = scaled(count); i > 0; i--) {
            Vec3 velocity = new Vec3(RANDOM.nextGaussian(), RANDOM.nextGaussian() + 0.6, RANDOM.nextGaussian()).normalize().scale(speed * (0.5 + 0.5 * RANDOM.nextDouble()));
            SpellEffects.PARTICLES.add(level, Matter.of(element).shape, at.x, at.y, at.z, velocity.x, velocity.y, velocity.z,
                    0.015f, size * (0.6f + 0.4f * RANDOM.nextFloat()), 0, ARGB.opaque(element.color), 10 + RANDOM.nextInt(8));
        }
    }

    /** 중심에서 radius까지 퍼지거나, 거꾸로 빨려드는 입자 */
    private static void shell(ClientLevel level, Element element, Vec3 at, float radius, int count, boolean inward) {
        for (int i = scaled(count); i > 0; i--) {
            Vec3 direction = new Vec3(RANDOM.nextGaussian(), RANDOM.nextGaussian(), RANDOM.nextGaussian()).normalize();
            int life = 9 + RANDOM.nextInt(7);
            Vec3 velocity = direction.scale(radius * (0.6 + 0.4 * RANDOM.nextDouble()) / life);
            speck(level, element, inward ? at.add(velocity.scale(life)) : at, inward ? velocity.reverse() : velocity, 1 + radius * 0.08f, life);
        }
    }

    private static void ring(ClientLevel level, Element element, Vec3 at, float size, boolean glow) {
        SpellEffects.PARTICLES.add(level, Cell.SHOCK, at.x, at.y, at.z, 0, 0, 0, 0, size, ARGB.opaque(element.color), glow, 10);
    }

    /** 사방으로 조금 흩어지는 입자 */
    private static void puff(ClientLevel level, Element element, Vec3 at, int count, double speed) {
        for (int i = scaled(count); i > 0; i--) {
            speck(level, element, around(at, 0.6), new Vec3(jitter(speed), jitter(speed), jitter(speed)), 1.2f, Matter.of(element).life + RANDOM.nextInt(10));
        }
    }

    private static void pillar(ClientLevel level, Element element, Vec3 base, float radius) {
        ring(level, element, base, radius * 4, true);
        SpellEffects.PARTICLES.add(level, Shape.BEAM, base.x, base.y - 1, base.z, 0, 24, 0, 0, radius * 1.6f, 0, ARGB.opaque(element.color), 18);
        for (int i = scaled((int) Math.min(500, 120 * radius)); i > 0; i--) {
            float angle = RANDOM.nextFloat() * Mth.TWO_PI;
            double distance = radius * Math.sqrt(RANDOM.nextDouble());
            speck(level, element, base.add(Mth.sin(angle) * distance, RANDOM.nextDouble() * 18, Mth.cos(angle) * distance),
                    new Vec3(Mth.sin(angle) * 0.03, 0.3 + 0.5 * RANDOM.nextDouble(), Mth.cos(angle) * 0.03), 2 + radius * 0.3f, 12 + RANDOM.nextInt(14));
        }
    }

    /** 앞쪽으로 뿜는다. width가 0.6이면 40도다. */
    private static void cone(ClientLevel level, Element element, Vec3 from, Vec3 reach, double width) {
        double range = reach.length();
        Vec3 ahead = reach.normalize();
        if (element == Element.LIGHTNING) {
            for (int i = 0; i < 10; i++) arc(level, from.add(ahead).subtract(0, 0.4, 0), from.add(sway(ahead, width).scale(range * (0.6 + 0.4 * RANDOM.nextDouble()))), 0.2f, 9, element.color);
        }
        for (int i = scaled((int) Math.min(400, 60 + range * 18)); i > 0; i--) {
            int life = 8 + RANDOM.nextInt(6);
            Vec3 velocity = sway(ahead, width).scale(range * (0.5 + 0.5 * RANDOM.nextDouble()) / life);
            speck(level, element, from.add(ahead.scale(0.9)).subtract(0, 0.3, 0), velocity, 1.3f, life);
        }
    }

    private static void ray(ClientLevel level, Element element, Vec3 from, Vec3 to) {
        Vec3 ahead = to.subtract(from).normalize();
        // 1인칭에서도 줄기가 보이도록 눈보다 조금 아래의 앞에서 나간다.
        Vec3 start = from.add(ahead.scale(0.9)).subtract(0, 0.25, 0);
        if (element == Element.LIGHTNING) {
            arc(level, start, to, 0.16f, 9, element.color);
            arc(level, start, to, 0.08f, 7, 0xFFFFFF);
            arc(level, start, to, 0.07f, 11, element.color);
        } else {
            Vec3 step = to.subtract(start);
            SpellEffects.PARTICLES.add(level, Shape.BEAM, start.x, start.y, start.z, step.x, step.y, step.z, 0, 0.3f, 0, ARGB.opaque(element.color), 10);
        }
        double length = to.distanceTo(start);
        for (int i = scaled((int) Math.min(200, length * 5)); i > 0; i--) {
            speck(level, element, start.add(ahead.scale(length * RANDOM.nextDouble())), new Vec3(jitter(0.06), jitter(0.06), jitter(0.06)), 1, 6 + RANDOM.nextInt(8));
        }
        ring(level, element, to, 2, true);
    }

    /** 부푸는 구체. 주변의 기운이 빨려든다. */
    private static void grow(ClientLevel level, Element element, Vec3 top, Vec3 center, int ticks) {
        float radius = (float) (top.y - center.y);
        SpellEffects.PARTICLES.add(level, Shape.SPHERE, center.x, center.y, center.z, 0, 0, 0, 0, 0, radius * 2, ARGB.opaque(element.color), Math.max(2, ticks));
        for (int i = scaled(40 + ticks * 2); i > 0; i--) {
            Vec3 direction = new Vec3(RANDOM.nextGaussian(), RANDOM.nextGaussian(), RANDOM.nextGaussian()).normalize();
            int life = 8 + RANDOM.nextInt(Math.max(1, ticks - 8));
            double far = radius + 1 + 2 * RANDOM.nextDouble();
            speck(level, element, center.add(direction.scale(far)), direction.scale(-far / life), 1.2f, life);
        }
    }

    private static void blink(ClientLevel level, Element element, Vec3 from, Vec3 to) {
        for (int i = scaled(40); i > 0; i--) {
            speck(level, element, to.add(jitter(0.4), jitter(0.9), jitter(0.4)), new Vec3(0, 0.04 + 0.08 * RANDOM.nextDouble(), 0), 1, 8 + RANDOM.nextInt(10));
        }
        Vec3 step = to.subtract(from);
        double length = step.length();
        if (length < 0.5 || length > 48) return;
        // 지나간 자리에 잔상이 남는다.
        if (element == Element.LIGHTNING) for (int i = 0; i < 3; i++) arc(level, around(from, 0.4), around(to, 0.4), 0.16f, 8 + i * 3, element.color);
        SpellEffects.PARTICLES.add(level, Cell.STREAK, from.x, from.y, from.z, step.x, step.y, step.z, 0, 0.7f, ARGB.opaque(element.color), true, 10);
    }

    /** 신호를 기다리는 힘. 두 자리가 다르면 손에 쥔 창이다. */
    private static void held(ClientLevel level, Element element, Vec3 from, Vec3 to) {
        Vec3 shaft = to.subtract(from);
        if (shaft.lengthSqr() < 0.01) {
            for (int i = scaled(5); i > 0; i--) speck(level, element, to.add(jitter(0.2), jitter(0.1), jitter(0.2)), new Vec3(0, 0.03, 0), 1, 8 + RANDOM.nextInt(6));
            return;
        }
        SpellEffects.PARTICLES.add(level, Shape.LANCE, from.x, from.y, from.z, shaft.x, shaft.y, shaft.z, 0, 0.24f, 0.24f, ARGB.opaque(element.color), 5);
        arc(level, from, to, 0.08f, 4, element.color);
    }

    /** 피어오르며 흩어지는 수증기. 셀수록 짙고 오래 남는다. */
    private static void steam(ClientLevel level, Vec3 at, float power) {
        float strength = Math.min(3, 0.8f + Mth.sqrt(power) * 0.4f);
        for (int i = scaled((int) (25 * strength)); i > 0; i--) {
            SpellEffects.PARTICLES.add(level, Cell.PIXEL, at.x + jitter(0.4 * strength), at.y + jitter(0.4 * strength), at.z + jitter(0.4 * strength),
                    jitter(0.03), 0.02 + 0.04 * RANDOM.nextDouble(), jitter(0.03), -0.0005f, 0.35f + 0.35f * RANDOM.nextFloat(), shade(0xF2F6F8), false, 20 + RANDOM.nextInt(25));
        }
    }

    /** 쥔 무기가 지나간 자국. 창은 곧게, 나머지는 앞을 가로질러 남는다. */
    private static void slash(ClientLevel level, Element element, Vec3 from, Vec3 to, float reach, EffectPayload effect) {
        Vec3 ahead = to.subtract(from).normalize();
        Vec3 side = new Vec3(-ahead.z, 0, ahead.x).normalize();
        int color = ARGB.opaque(element.color);
        boolean thrusts = effect.length() > effect.width() && effect.point() >= 0.5f;
        int pieces = thrusts ? 1 : 10;
        Vec3 last = null;
        for (int i = 0; i <= pieces; i++) {
            double angle = (0.5 - (double) i / pieces) * Math.PI * 2 / 3;
            Vec3 at = thrusts ? from.lerp(to, i == 0 ? Math.min(1, 1.2 / reach) : 1) : from.add(ahead.scale(Math.cos(angle) * reach * 0.8)).add(side.scale(Math.sin(angle) * reach * 0.8));
            at = at.subtract(0, 0.3, 0);
            if (last != null) {
                Vec3 step = at.subtract(last);
                SpellEffects.PARTICLES.add(level, Cell.STREAK, last.x, last.y, last.z, step.x, step.y, step.z, 0, thrusts ? 0.2f : 0.35f, color, true, 7);
                for (int n = scaled(thrusts ? 12 : 2); n > 0; n--) speck(level, element, last.add(step.scale(RANDOM.nextDouble())), new Vec3(jitter(0.04), jitter(0.04), jitter(0.04)), 0.8f, 6 + RANDOM.nextInt(6));
            }
            last = at;
        }
    }

    /** 불 위로 솟는 뜨거운 바람 */
    static void updraft(ClientLevel level, double x, double y, double z, float radius, float height) {
        for (int i = scaled(2 + (int) radius); i > 0; i--) {
            float angle = RANDOM.nextFloat() * Mth.TWO_PI;
            double distance = radius * Math.sqrt(RANDOM.nextDouble());
            Vec3 at = new Vec3(x + Mth.sin(angle) * distance, y + RANDOM.nextDouble() * height * 0.7, z + Mth.cos(angle) * distance);
            SpellEffects.PARTICLES.add(level, Cell.STREAK, at.x, at.y, at.z, 0, 0.8, 0, 0, 0.08f, ARGB.opaque(0xFFD9A8), true, 10);
            if (RANDOM.nextInt(3) == 0) speck(level, Element.FIRE, at, new Vec3(0, 0.25, 0), 0.5f, 14);
        }
    }

    /** 쥔 무기에서 흘러나오는 알갱이 */
    static void smolder(ClientLevel level, Element element, Vec3 center, Vec3 shaft) {
        if (RANDOM.nextInt(3) == 0) speck(level, element, center.add(shaft.scale(RANDOM.nextDouble() - 0.5)), new Vec3(jitter(0.01), 0.01, jitter(0.01)), 0.6f, Matter.of(element).life);
    }

    private static void sand(ClientLevel level, Vec3 at, float radius, int count) {
        for (int i = scaled(count); i > 0; i--) {
            float angle = RANDOM.nextFloat() * Mth.TWO_PI;
            double distance = radius * Math.sqrt(RANDOM.nextDouble());
            pixel(level, at.add(Mth.sin(angle) * distance, jitter(0.9), Mth.cos(angle) * distance), SAND, 0.08f + 0.1f * RANDOM.nextFloat(), 14 + RANDOM.nextInt(16),
                    Mth.cos(angle) * 0.08, 0.02 * RANDOM.nextDouble(), -Mth.sin(angle) * 0.08);
        }
    }

    // ---- 몸에 남은 상태 ----

    /** 상태에 걸린 몸에서 피어오르는 입자. chance는 백분율이고 100이 넘으면 더 많이 나온다. */
    static void aura(ClientLevel level, Element element, AABB body, int chance) {
        for (int i = scaled(RANDOM.nextInt(100) < chance ? 1 + chance / 100 : 0); i > 0; i--) {
            speck(level, element, inside(body), new Vec3(jitter(0.02), 0.01, jitter(0.02)), 1, Matter.of(element).life);
        }
    }

    /** 몸을 타고 흐르는 전기 */
    static void sparks(ClientLevel level, AABB body, float chance) {
        if (RANDOM.nextFloat() < chance) arc(level, inside(body), inside(body), 0.07f, 4, Element.LIGHTNING.color);
    }

    private static Vec3 inside(AABB box) {
        return new Vec3(Mth.lerp(RANDOM.nextDouble(), box.minX, box.maxX), Mth.lerp(RANDOM.nextDouble(), box.minY, box.maxY), Mth.lerp(RANDOM.nextDouble(), box.minZ, box.maxZ));
    }

    /** 마법진의 고리에서 떠오르는 빛 알갱이 */
    static void motes(ClientLevel level, Vec3 center, int rgb) {
        for (int i = scaled(2); i > 0; i--) {
            float angle = RANDOM.nextFloat() * Mth.TWO_PI;
            double distance = MagicCircle.RADIUS * (0.7 + 0.3 * RANDOM.nextDouble());
            SpellEffects.PARTICLES.add(level, Cell.PIXEL, center.x + Mth.sin(angle) * distance, center.y + 0.05, center.z + Mth.cos(angle) * distance,
                    0, 0.02 + 0.03 * RANDOM.nextDouble(), 0, 0, 0.07f, shade(rgb), true, 14 + RANDOM.nextInt(12));
        }
    }

    /** 늙어 죽는 몸에서 떨어지는 재 */
    static void ash(ClientLevel level, AABB body) {
        for (int i = scaled(12); i > 0; i--) {
            int gray = 0x60 + RANDOM.nextInt(0x70);
            Vec3 at = inside(body);
            SpellEffects.PARTICLES.add(level, Cell.PIXEL, at.x, at.y, at.z, jitter(0.04), RANDOM.nextDouble() * 0.03, jitter(0.04), 0.004f,
                    0.1f, ARGB.color(255, gray, gray, gray - 8), false, 20 + RANDOM.nextInt(20));
        }
    }

    // ---- 도구 ----

    /** 계열의 재질로 된 알갱이 하나 */
    private static void speck(ClientLevel level, Element element, Vec3 at, Vec3 velocity, float scale, int ticks) {
        Matter matter = Matter.of(element);
        int color = shade(ARGB.srgbLerp(RANDOM.nextFloat() * 0.7f, ARGB.opaque(element.color), ARGB.opaque(matter.tone)));
        SpellEffects.PARTICLES.add(level, matter.cell, at.x, at.y, at.z, velocity.x, velocity.y, velocity.z, matter.gravity, matter.size * scale, color, matter.glow, ticks);
    }

    private static void pixel(ClientLevel level, Vec3 at, int rgb, float size, int ticks, double dx, double dy, double dz) {
        SpellEffects.PARTICLES.add(level, Cell.PIXEL, at.x, at.y, at.z, dx, dy, dz, 0.001f, size, shade(rgb), false, ticks);
    }

    /** 이리저리 꺾이는 전기 줄기 */
    private static void arc(ClientLevel level, Vec3 from, Vec3 to, float width, int ticks, int rgb) {
        double length = from.distanceTo(to);
        int pieces = Math.clamp((int) (length * 1.6), 2, 40);
        double widest = Math.min(0.45, length * 0.12);
        Vec3 last = from;
        for (int i = 1; i <= pieces; i++) {
            // 시작에서는 곧게 나간다. 시전자의 눈앞에서 크게 꺾이면 화면을 덮는다.
            double bend = widest * Math.min(1, i / Math.min(5, pieces / 2.0));
            Vec3 next = i == pieces ? to : from.lerp(to, (double) i / pieces).add(jitter(bend), jitter(bend), jitter(bend));
            Vec3 step = next.subtract(last);
            SpellEffects.PARTICLES.add(level, Cell.STREAK, last.x, last.y, last.z, step.x, step.y, step.z, 0, width, ARGB.opaque(rgb), true, ticks);
            last = next;
        }
    }

    private static Vec3 around(Vec3 at, double size) {
        return at.add(jitter(size), jitter(size), jitter(size));
    }

    /** 방향을 무작위로 조금 튼다. */
    private static Vec3 sway(Vec3 direction, double size) {
        return direction.add(jitter(size), jitter(size), jitter(size)).normalize();
    }

    private static Vec3 camera() {
        return Minecraft.getInstance().gameRenderer.mainCamera().position();
    }

    private static boolean nearCamera(Vec3 at) {
        return at.distanceToSqr(camera()) < CLEAR_VIEW * CLEAR_VIEW;
    }

    /** 게임의 입자 설정에 맞춘 개수 */
    private static int scaled(int count) {
        return switch (Minecraft.getInstance().options.particles().get()) {
            case ALL -> count;
            case DECREASED -> Mth.ceil(count / 2f);
            case MINIMAL -> Mth.ceil(count / 6f);
        };
    }

    private static double jitter(double size) {
        return (RANDOM.nextDouble() * 2 - 1) * size;
    }

    private static int shade(int rgb) {
        return ARGB.scaleRGB(ARGB.opaque(rgb), 0.7f + 0.3f * RANDOM.nextFloat());
    }
}
