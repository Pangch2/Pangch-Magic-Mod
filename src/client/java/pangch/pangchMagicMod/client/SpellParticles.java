package pangch.pangchMagicMod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.BlockAndLightGetter;
import org.joml.Vector3f;

/** 입자. 칸마다 움직임이 조금 다르다. 살아 있는 입자는 모든 배열의 앞쪽 count개에 모여 있다. */
final class SpellParticles {

    static final int MAX = 4096;

    int count;
    private final double[] x = new double[MAX];
    private final double[] y = new double[MAX];
    private final double[] z = new double[MAX];
    /** 틱당 이동 거리 */
    private final float[] vx = new float[MAX];
    private final float[] vy = new float[MAX];
    private final float[] vz = new float[MAX];
    private final float[] gravity = new float[MAX];
    private final Cell[] cell = new Cell[MAX];
    private final float[] size = new float[MAX];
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

    void tick(BlockAndLightGetter level) {
        for (int i = count - 1; i >= 0; i--) {
            if (++age[i] >= life[i]) {
                move(--count, i);
                continue;
            }
            // 궤적은 움직이지 않는다. 속도는 지나온 길을 뜻한다.
            if (cell[i] == Cell.STREAK) continue;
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
        x[to] = x[from];
        y[to] = y[from];
        z[to] = z[from];
        vx[to] = vx[from];
        vy[to] = vy[from];
        vz[to] = vz[from];
        gravity[to] = gravity[from];
        size[to] = size[from];
        color[to] = color[from];
        light[to] = light[from];
        glowing[to] = glowing[from];
        age[to] = age[from];
        life[to] = life[from];
    }

    /** glow면 반투명한 빛과 고리만, 아니면 나머지만 그린다. */
    void render(PoseStack.Pose pose, VertexConsumer out, CameraRenderState camera, float partialTick, boolean glow) {
        Vector3f right = new Vector3f(1, 0, 0).rotate(camera.orientation);
        Vector3f up = new Vector3f(0, 1, 0).rotate(camera.orientation);
        Vector3f side = new Vector3f();
        for (int i = 0; i < count; i++) {
            if ((cell[i] == Cell.SPARK || cell[i] == Cell.SHOCK) != glow) continue;
            float px = (float) (x[i] - camera.pos.x);
            float py = (float) (y[i] - camera.pos.y);
            float pz = (float) (z[i] - camera.pos.z);
            if (cell[i] == Cell.STREAK) {
                streak(pose, out, i, px, py, pz, partialTick, side);
                continue;
            }
            float behind = age[i] == 0 ? 0 : 1 - partialTick;
            float left = Math.max(0, 1 - (age[i] + partialTick) / life[i]);
            int argb = color[i];
            float half = size[i] / 2;
            if (cell[i] == Cell.SHOCK) {
                half *= 1 - left * left;
                argb = ARGB.multiplyAlpha(argb, left);
            } else if (cell[i] != Cell.ORB) {
                half *= left;
            }
            if (glow) argb = SpellEffects.drawnTwice(argb);
            SpellEffects.quad(pose, out, px - vx[i] * behind, py - vy[i] * behind, pz - vz[i] * behind,
                    right.x * half, right.y * half, right.z * half, up.x * half, up.y * half, up.z * half,
                    cell[i], argb, light[i]);
        }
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
