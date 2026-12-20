package pangch.pangchMagicMod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockAndLightGetter;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** 입자. 칸마다 움직임이 조금 다르고, 도형이 있으면 칸 대신 입체로 그린다. 살아 있는 입자는 모든 배열의 앞쪽 count개에 모여 있다. */
final class SpellParticles {

    static final int MAX = 4096;

    int count;
    /** 도형이 도는 시계. 투사체는 틱마다 새 입자로 바뀌므로 나이로는 이어서 돌릴 수 없다. */
    private int clock;
    private final double[] x = new double[MAX];
    private final double[] y = new double[MAX];
    private final double[] z = new double[MAX];
    /** 틱당 이동 거리 */
    private final float[] vx = new float[MAX];
    private final float[] vy = new float[MAX];
    private final float[] vz = new float[MAX];
    private final float[] gravity = new float[MAX];
    private final Cell[] cell = new Cell[MAX];
    private final Shape[] shape = new Shape[MAX];
    private final float[] size = new float[MAX];
    /** 도형이 사라질 때의 크기 */
    private final float[] endSize = new float[MAX];
    /** 도형의 폭, 두께, 길이가 size의 몇 배인지 */
    private final float[] wide = new float[MAX];
    private final float[] high = new float[MAX];
    private final float[] deep = new float[MAX];
    private final int[] color = new int[MAX];
    private final int[] light = new int[MAX];
    private final boolean[] glowing = new boolean[MAX];
    private final int[] age = new int[MAX];
    private final int[] life = new int[MAX];

    private final BlockPos.MutableBlockPos lightPos = new BlockPos.MutableBlockPos();

    /** 자리가 없으면 만들지 않는다. */
    void add(BlockAndLightGetter level, Cell newCell, double px, double py, double pz, double dx, double dy, double dz,
             float fall, float newSize, int argb, boolean glow, int ticks) {
        if (count == MAX) return;
        int i = count++;
        cell[i] = newCell;
        shape[i] = null;
        x[i] = px;
        y[i] = py;
        z[i] = pz;
        vx[i] = (float) dx;
        vy[i] = (float) dy;
        vz[i] = (float) dz;
        gravity[i] = fall;
        size[i] = newSize;
        color[i] = argb;
        glowing[i] = glow;
        age[i] = 0;
        life[i] = ticks;
        updateLight(level, i);
    }

    /** 스스로 빛나는 입체 도형. 자리가 없으면 만들지 않는다. */
    void add(BlockAndLightGetter level, Shape newShape, double px, double py, double pz, double dx, double dy, double dz,
             float fall, float from, float to, int argb, int ticks) {
        if (count == MAX) return;
        add(level, Cell.PIXEL, px, py, pz, dx, dy, dz, fall, from, argb, true, ticks);
        stretch(newShape, newShape.width, newShape.height, newShape.length);
        endSize[count - 1] = to;
    }

    /** 유저가 길이, 폭, 두께(블록)를 정한 도형. 자리가 없으면 만들지 않는다. */
    void addFormed(BlockAndLightGetter level, Vec3 at, Vec3 step, float length, float width, float thickness, boolean held, int argb, int ticks) {
        if (count == MAX) return;
        add(level, Cell.PIXEL, at.x, at.y, at.z, step.x, step.y, step.z, 0, 1, argb, true, ticks);
        stretch(held ? Shape.WEAPON : Shape.FORMED, width, thickness, length);
        endSize[count - 1] = 1;
    }

    private void stretch(Shape newShape, float width, float height, float length) {
        shape[count - 1] = newShape;
        wide[count - 1] = width;
        high[count - 1] = height;
        deep[count - 1] = length;
    }

    void tick(BlockAndLightGetter level) {
        clock = (clock + 1) % Shape.CYCLE;
        for (int i = count - 1; i >= 0; i--) {
            if (++age[i] >= life[i]) {
                move(--count, i);
                continue;
            }
            // 궤적과 발자국은 움직이지 않는다. 속도는 지나온 길과 발끝의 방향을 뜻한다.
            if (cell[i] == Cell.STREAK || cell[i] == Cell.FOOT || shape[i] != null && shape[i].still) continue;
            vy[i] -= gravity[i];
            x[i] += vx[i];
            y[i] += vy[i];
            z[i] += vz[i];
            updateLight(level, i);
        }
    }

    private void updateLight(BlockAndLightGetter level, int i) {
        light[i] = glowing[i] ? LightCoordsUtil.FULL_BRIGHT : LightCoordsUtil.getLightCoords(level, lightPos.set(x[i], y[i], z[i]));
    }

    private void move(int from, int to) {
        cell[to] = cell[from];
        shape[to] = shape[from];
        x[to] = x[from];
        y[to] = y[from];
        z[to] = z[from];
        vx[to] = vx[from];
        vy[to] = vy[from];
        vz[to] = vz[from];
        gravity[to] = gravity[from];
        size[to] = size[from];
        endSize[to] = endSize[from];
        wide[to] = wide[from];
        high[to] = high[from];
        deep[to] = deep[from];
        color[to] = color[from];
        light[to] = light[from];
        glowing[to] = glowing[from];
        age[to] = age[from];
        life[to] = life[from];
    }

    /** glow면 반투명한 빛과 고리, 도형의 껍질만, 아니면 나머지만 그린다. */
    void render(PoseStack.Pose pose, VertexConsumer out, CameraRenderState camera, float partialTick, boolean glow) {
        Vector3f right = new Vector3f(1, 0, 0).rotate(camera.orientation);
        Vector3f up = new Vector3f(0, 1, 0).rotate(camera.orientation);
        Vector3f side = new Vector3f();
        for (int i = 0; i < count; i++) {
            boolean light = cell[i] == Cell.SPARK || cell[i] == Cell.SHOCK || cell[i] == Cell.FOOT;
            if (shape[i] == null && light != glow) continue;
            float px = (float) (x[i] - camera.pos.x);
            float py = (float) (y[i] - camera.pos.y);
            float pz = (float) (z[i] - camera.pos.z);
            if (shape[i] != null) {
                solid(pose, out, i, px, py, pz, partialTick, right, up, glow);
                continue;
            }
            if (cell[i] == Cell.STREAK) {
                streak(pose, out, i, px, py, pz, partialTick, side);
                continue;
            }
            if (cell[i] == Cell.FOOT) {
                footprint(pose, out, i, px, py, pz);
                continue;
            }
            // 눈앞을 스치는 알갱이가 화면을 가리지 않게 한다.
            if (!light && px * px + py * py + pz * pz < 1.5f) continue;
            float behind = age[i] == 0 ? 0 : 1 - partialTick;
            float left = Math.max(0, 1 - (age[i] + partialTick) / life[i]);
            int argb = color[i];
            float half = size[i] / 2;
            if (cell[i] == Cell.SHOCK) {
                half *= 1 - left * left;
                argb = ARGB.multiplyAlpha(argb, left);
            } else {
                half *= left;
            }
            if (glow) argb = SpellEffects.drawnTwice(argb);
            SpellEffects.quad(pose, out, px - vx[i] * behind, py - vy[i] * behind, pz - vz[i] * behind,
                    right.x * half, right.y * half, right.z * half, up.x * half, up.y * half, up.z * half,
                    cell[i], argb, this.light[i]);
        }
    }

    private void solid(PoseStack.Pose pose, VertexConsumer out, int i, float px, float py, float pz, float partialTick, Vector3f right, Vector3f up, boolean glow) {
        float now = age[i] + partialTick;
        float half = Mth.lerp(Math.min(1, now / life[i]), size[i], endSize[i]) / 2;
        if (half <= 0) return;
        // 빛줄기는 첫 틱 동안 뻗어 나간다. 가만히 있는 도형은 양 끝의 가운데를, 나머지는 지난 틱과 이번 틱 사이를 자리로 삼는다.
        float reached = shape[i] == Shape.BEAM ? Math.clamp(now - 1, 0, 1) : 1;
        float along = shape[i].still ? reached / 2 : age[i] == 0 ? 0 : partialTick - 1;
        shape[i].draw(pose, out, right, up, px + vx[i] * along, py + vy[i] * along, pz + vz[i] * along,
                vx[i] * reached, vy[i] * reached, vz[i] * reached, half, wide[i], high[i], deep[i], color[i], clock + partialTick, glow);
    }

    /** 땅에 눕힌 발자국. 사라지기 전 3초 동안 흐려진다. */
    private void footprint(PoseStack.Pose pose, VertexConsumer out, int i, float px, float py, float pz) {
        float half = size[i] / 2;
        int argb = SpellEffects.drawnTwice(ARGB.multiplyAlpha(color[i], Math.min(1, (life[i] - age[i]) / 60f)));
        SpellEffects.quad(pose, out, px, py, pz, -vz[i] * half, 0, vx[i] * half, vx[i] * half, 0, vz[i] * half, cell[i], argb, light[i]);
    }

    /** 한 틱 동안 지나온 길. 먼저 지나온 끝이 먼저 가늘어져 꼬리가 된다. */
    private void streak(PoseStack.Pose pose, VertexConsumer out, int i, float px, float py, float pz, float partialTick, Vector3f side) {
        float now = age[i] + partialTick;
        // 첫 틱에는 함께 날아가는 머리를 앞지르지 않는다.
        float reached = Math.clamp(now - 1, 0, 1);
        float ex = px + vx[i] * reached;
        float ey = py + vy[i] * reached;
        float ez = pz + vz[i] * reached;
        side.set(vx[i], vy[i], vz[i]).cross(px, py, pz);
        if (side.lengthSquared() < 1e-6f) return;
        side.normalize(size[i] / 2);
        float tail = Math.max(0, 1 - now / life[i]);
        float head = Math.max(0, 1 - (now - 1) / life[i]);
        SpellEffects.band(pose, out, px, py, pz, ex, ey, ez, side, tail, Math.min(1, head), cell[i], color[i], light[i]);
    }
}
