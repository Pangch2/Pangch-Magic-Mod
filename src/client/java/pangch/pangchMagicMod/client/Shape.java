package pangch.pangchMagicMod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/** 빛나는 단순한 입체 도형. 희게 달아오른 심을 반투명한 껍질이 감싸고 둘레에 후광이 번진다. 렌더 스레드에서만 쓴다. */
enum Shape {
    /** 구르는 상자 */
    CUBE(0.8f, 0.8f, 0.8f, false),
    /** 마름모꼴 수정 */
    GEM(1, 1, 1.5f, false),
    /** 길고 뾰족한 가시 */
    SPIKE(0.55f, 0.55f, 2.4f, false),
    /** 납작한 날 */
    BLADE(1.5f, 0.3f, 1.1f, false),
    /** 육각형 판을 이어 붙인 속이 빈 구 */
    SPHERE(1, 1, 1, false),
    /** 곧은 빛줄기 */
    BEAM(1, 1, 1, true),
    /** 손에 쥔 창 */
    LANCE(1, 1, 1, true),
    /** 유저가 폭, 두께, 길이를 정한 날카로운 덩어리. 날이 눕지 않도록 돌지 않는다. */
    FORMED(1, 1, 1, false),
    /** 손에 쥔 FORMED. 속도가 양 끝을 잇고 움직이지 않는다. */
    WEAPON(1, 1, 1, true);

    /** 껍질에 대한 심의 굵기 */
    private static final float CORE = 0.55f;
    /** 시간은 이 틱마다 처음으로 돌아간다. 아래의 도는 주기로 나누어떨어져야 움직임이 튀지 않는다. */
    static final int CYCLE = 3600;
    private static final int SPIN_TICKS = 24;
    private static final int TUMBLE_TICKS = 40;
    private static final int SPHERE_TICKS = 400;
    private static final int SPHERE_SIDES = 12;
    private static final int SPHERE_ROWS = 6;

    private static final Vector3f AHEAD = new Vector3f();
    private static final Vector3f SIDE = new Vector3f();
    private static final Vector3f OVER = new Vector3f();
    private static final Vector3f RIGHT = new Vector3f();
    private static final Vector3f UP = new Vector3f();

    final float width;
    final float height;
    final float length;
    /** 움직이지 않고, 속도가 한쪽 끝에서 다른 끝까지의 벡터를 뜻한다. */
    final boolean still;

    Shape(float width, float height, float length, boolean still) {
        this.width = width;
        this.height = height;
        this.length = length;
        this.still = still;
    }

    /**
     * 카메라가 원점인 좌표에 그린다. (dx, dy, dz)는 날아가는 쪽이고, 멈춰 있으면 위로 선다.
     *
     * @param half      크기의 반
     * @param wide      폭이 크기의 몇 배인지. 두께와 길이도 같다.
     * @param viewRight 화면의 오른쪽과 위쪽. 후광이 카메라를 향하게 한다.
     * @param glow      참이면 껍질과 후광을, 아니면 불투명한 심을 그린다.
     */
    void draw(PoseStack.Pose pose, VertexConsumer out, Vector3f viewRight, Vector3f viewUp, float x, float y, float z,
              float dx, float dy, float dz, float half, float wide, float high, float deep, int argb, float time, boolean glow) {
        if (this == SPHERE) {
            if (!glow) return;
            sphere(pose, out, x, y, z, half, time, argb);
            halo(pose, out, viewRight, viewUp, x, y, z, half * 1.9f, argb);
            return;
        }
        float extent = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        if (this == CUBE) {
            float angle = Mth.TWO_PI * time / TUMBLE_TICKS;
            AHEAD.set(Mth.sin(angle) * 0.8f, 0.6f, Mth.cos(angle) * 0.8f);
        } else if (extent < 1e-4f) {
            AHEAD.set(0, 1, 0);
        } else {
            AHEAD.set(dx, dy, dz).div(extent);
        }
        float reach = still ? extent / 2 : half * deep;
        if (coversCamera(x, y, z, reach, half * Math.max(wide, high))) return;

        if (Math.abs(AHEAD.y) > 0.99f) SIDE.set(1, 0, 0);
        else SIDE.set(0, 1, 0);
        SIDE.cross(AHEAD).normalize();
        AHEAD.cross(SIDE, OVER);
        // 심과 껍질이 서로 반대로 돈다.
        float spin = this == FORMED || this == WEAPON ? 0 : Mth.TWO_PI * time / SPIN_TICKS * (glow ? -1 : 1);
        float thick = glow ? half : half * CORE;
        SIDE.mul(Mth.cos(spin), RIGHT).fma(Mth.sin(spin), OVER).mul(thick * wide);
        OVER.mul(Mth.cos(spin), UP).fma(-Mth.sin(spin), SIDE).mul(thick * high);
        AHEAD.mul(glow || this == BEAM ? reach : reach * CORE);
        int color = glow ? SpellEffects.drawnTwice(ARGB.multiplyAlpha(argb, 0.85f)) : ARGB.srgbLerp(0.65f, argb, 0xFFFFFFFF);
        // 심은 스스로 빛나므로 면마다 밝기가 거의 같다.
        float depth = glow ? 0.35f : 0.12f;
        if (this == BEAM) {
            tube(pose, out, x, y, z, glow ? Cell.TUBE : Cell.PIXEL, color, depth);
        } else if (this == CUBE) {
            box(pose, out, x, y, z, RIGHT, UP, AHEAD, glow ? Cell.FACE : Cell.PIXEL, color, depth);
        } else {
            gem(pose, out, x, y, z, glow ? Cell.FACET : Cell.PIXEL, color, depth);
        }
        if (!glow) return;

        if (!still) {
            halo(pose, out, viewRight, viewUp, x, y, z, half * 3.6f * (this == FORMED ? Mth.sqrt(wide * high) : 1), argb);
            return;
        }
        // 카메라를 향한 띠. 줄기를 똑바로 들여다보면 그릴 폭이 없다. 창은 시전자의 눈앞에 있으므로 좁게 두른다.
        SIDE.set(AHEAD).cross(x, y, z);
        if (SIDE.lengthSquared() < 1e-6f) return;
        SIDE.normalize(half * (this == WEAPON ? 1.2f * Mth.sqrt(wide * high) : this == LANCE ? 1.2f : 2.2f));
        SpellEffects.band(pose, out, x - AHEAD.x, y - AHEAD.y, z - AHEAD.z, x + AHEAD.x, y + AHEAD.y, z + AHEAD.z, SIDE, 1, 1,
                Cell.SHEEN, SpellEffects.drawnTwice(ARGB.multiplyAlpha(argb, 0.7f)), LightCoordsUtil.FULL_BRIGHT);
    }

    private static void halo(PoseStack.Pose pose, VertexConsumer out, Vector3f right, Vector3f up, float x, float y, float z, float half, int argb) {
        SpellEffects.quad(pose, out, x, y, z, right.x * half, right.y * half, right.z * half, up.x * half, up.y * half, up.z * half,
                Cell.HALO, SpellEffects.drawnTwice(ARGB.multiplyAlpha(argb, 0.8f)), LightCoordsUtil.FULL_BRIGHT);
    }

    /** 카메라가 도형 안에 있거나 바로 앞을 스치면 화면을 덮으므로 그리지 않는다. */
    private boolean coversCamera(float x, float y, float z, float reach, float thick) {
        float along = Math.clamp(-AHEAD.dot(x, y, z), -reach, reach);
        float near = Mth.SQRT_OF_TWO * thick;
        float distance = Mth.lengthSquared(x + AHEAD.x * along, y + AHEAD.y * along, z + AHEAD.z * along);
        return distance < Math.max(still ? 0 : 1.5f, near * near);
    }

    /**
     * 가운데 점에서 세 면까지의 벡터로 상자를 그린다. right × up이 ahead 쪽이어야 겉면이 보인다.
     *
     * @param depth 면의 방향에 따라 어두워지는 정도
     */
    static void box(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, Vector3f right, Vector3f up, Vector3f ahead, Cell cell, int argb, float depth) {
        faces(pose, out, x, y, z, ahead, right, up, cell, argb, depth);
        faces(pose, out, x, y, z, right, up, ahead, cell, argb, depth);
        faces(pose, out, x, y, z, up, ahead, right, cell, argb, depth);
    }

    /** 마주 보는 두 면 */
    private static void faces(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, Vector3f normal, Vector3f a, Vector3f b, Cell cell, int argb, float depth) {
        float size = normal.length();
        SpellEffects.quad(pose, out, x + normal.x, y + normal.y, z + normal.z, a.x, a.y, a.z, b.x, b.y, b.z,
                cell, lit(argb, depth, normal.x / size, normal.y / size, normal.z / size), LightCoordsUtil.FULL_BRIGHT);
        SpellEffects.quad(pose, out, x - normal.x, y - normal.y, z - normal.z, b.x, b.y, b.z, a.x, a.y, a.z,
                cell, lit(argb, depth, -normal.x / size, -normal.y / size, -normal.z / size), LightCoordsUtil.FULL_BRIGHT);
    }

    /** RIGHT, UP, AHEAD를 꼭짓점으로 하는 팔면체 */
    private static void gem(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, Cell cell, int argb, float depth) {
        float r = 1 / RIGHT.lengthSquared(), u = 1 / UP.lengthSquared(), a = 1 / AHEAD.lengthSquared();
        for (int i = 0; i < 8; i++) {
            int sr = (i & 1) * 2 - 1, su = (i & 2) - 1, sa = (i & 4) / 2 - 1;
            float nx = RIGHT.x * sr * r + UP.x * su * u + AHEAD.x * sa * a;
            float ny = RIGHT.y * sr * r + UP.y * su * u + AHEAD.y * sa * a;
            float nz = RIGHT.z * sr * r + UP.z * su * u + AHEAD.z * sa * a;
            float size = Mth.sqrt(nx * nx + ny * ny + nz * nz);
            int color = lit(argb, depth, nx / size, ny / size, nz / size);
            // 밖에서 볼 때 시계 반대 방향이 되도록 밑변의 순서를 바꾼다.
            boolean flipped = sr * su * sa < 0;
            Vector3f first = flipped ? UP : RIGHT, second = flipped ? RIGHT : UP;
            int s1 = flipped ? su : sr, s2 = flipped ? sr : su;
            SpellEffects.vertex(pose, out, x + AHEAD.x * sa, y + AHEAD.y * sa, z + AHEAD.z * sa, cell.u(0), cell.v(-1), color, LightCoordsUtil.FULL_BRIGHT);
            SpellEffects.vertex(pose, out, x + first.x * s1, y + first.y * s1, z + first.z * s1, cell.u(-1), cell.v(1), color, LightCoordsUtil.FULL_BRIGHT);
            SpellEffects.vertex(pose, out, x + second.x * s2, y + second.y * s2, z + second.z * s2, cell.u(1), cell.v(1), color, LightCoordsUtil.FULL_BRIGHT);
            SpellEffects.vertex(pose, out, x + AHEAD.x * sa, y + AHEAD.y * sa, z + AHEAD.z * sa, cell.u(0), cell.v(-1), color, LightCoordsUtil.FULL_BRIGHT);
        }
    }

    /** 양 끝이 뚫린 네모난 관 */
    private static void tube(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, Cell cell, int argb, float depth) {
        for (int i = 0; i < 4; i++) {
            Vector3f normal = i % 2 == 0 ? RIGHT : UP;
            int sign = i < 2 ? 1 : -1;
            float cx = x + normal.x * sign, cy = y + normal.y * sign, cz = z + normal.z * sign;
            if (i % 2 == 0) UP.mul(-sign, SIDE);
            else RIGHT.mul(sign, SIDE);
            float size = normal.length() * sign;
            SpellEffects.band(pose, out, cx - AHEAD.x, cy - AHEAD.y, cz - AHEAD.z, cx + AHEAD.x, cy + AHEAD.y, cz + AHEAD.z, SIDE, 1, 1,
                    cell, lit(argb, depth, normal.x / size, normal.y / size, normal.z / size), LightCoordsUtil.FULL_BRIGHT);
        }
    }

    /** 육각형 판으로 된 구. 가장자리일수록 짙다. 안에서는 안쪽 면을 그린다. */
    static void sphere(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, float radius, float time, int argb) {
        boolean inside = x * x + y * y + z * z < radius * radius;
        float turn = Mth.TWO_PI * time / SPHERE_TICKS;
        for (int i = 0; i < SPHERE_SIDES; i++) {
            float west = turn + Mth.TWO_PI * i / SPHERE_SIDES, east = turn + Mth.TWO_PI * (i + 1) / SPHERE_SIDES;
            if (inside) {
                float swap = west;
                west = east;
                east = swap;
            }
            float middle = (west + east) / 2;
            for (int j = 0; j < SPHERE_ROWS; j++) {
                float bottom = Mth.PI * j / SPHERE_ROWS - Mth.HALF_PI, top = Mth.PI * (j + 1) / SPHERE_ROWS - Mth.HALF_PI;
                float ny = Mth.sin((bottom + top) / 2), flat = Mth.cos((bottom + top) / 2);
                float nx = Mth.sin(middle) * flat, nz = Mth.cos(middle) * flat;
                float px = x + nx * radius, py = y + ny * radius, pz = z + nz * radius;
                float facing = Math.abs(nx * px + ny * py + nz * pz) / Math.max(1e-4f, Mth.sqrt(px * px + py * py + pz * pz));
                int color = SpellEffects.drawnTwice(inside ? argb : ARGB.multiplyAlpha(argb, 1 - 0.6f * Math.min(1, facing)));
                corner(pose, out, x, y, z, radius, west, top, -1, -1, color);
                corner(pose, out, x, y, z, radius, west, bottom, -1, 1, color);
                corner(pose, out, x, y, z, radius, east, bottom, 1, 1, color);
                corner(pose, out, x, y, z, radius, east, top, 1, -1, color);
            }
        }
    }

    private static void corner(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, float radius, float around, float rise, float u, float v, int argb) {
        float flat = Mth.cos(rise) * radius;
        SpellEffects.vertex(pose, out, x + Mth.sin(around) * flat, y + Mth.sin(rise) * radius, z + Mth.cos(around) * flat,
                Cell.PLATE.u(u), Cell.PLATE.v(v), argb, LightCoordsUtil.FULL_BRIGHT);
    }

    /** 스스로 빛나지만 면의 방향에 따라 조금씩 달라 보여야 입체로 읽힌다. */
    private static int lit(int argb, float depth, float nx, float ny, float nz) {
        return ARGB.scaleRGB(argb, 1 - depth * (0.5f - 0.5f * (0.45f * nx + 0.8f * ny + 0.4f * nz)));
    }
}
