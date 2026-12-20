package pangch.pangchMagicMod.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;

/** 넓은 불 위의 상승 기류. 겉날개의 움직임은 각자의 클라이언트가 정하므로 본인만 떠오르게 한다. */
final class Updrafts {

    // 임시 값
    private static final int TICKS = 8 * 20;
    private static final double LIFT = 0.14;
    private static final double MAX_RISE = 1;
    /** 가득 차면 가장 오래된 자리부터 덮어쓴다. */
    private static final int SIZE = 32;

    private static final double[] X = new double[SIZE], Y = new double[SIZE], Z = new double[SIZE];
    private static final float[] RADIUS = new float[SIZE], HEIGHT = new float[SIZE];
    private static final int[] LEFT = new int[SIZE];
    private static ClientLevel in;
    private static int next;

    static void add(ClientLevel level, Vec3 at, float radius, float height) {
        enter(level);
        X[next] = at.x;
        Y[next] = at.y;
        Z[next] = at.z;
        RADIUS[next] = radius;
        HEIGHT[next] = height;
        LEFT[next] = TICKS;
        next = (next + 1) % SIZE;
    }

    static void tick(ClientLevel level) {
        enter(level);
        LocalPlayer player = Minecraft.getInstance().player;
        boolean lifted = false;
        for (int i = 0; i < SIZE; i++) {
            if (LEFT[i] == 0) continue;
            LEFT[i]--;
            OpEffects.updraft(level, X[i], Y[i], Z[i], RADIUS[i], HEIGHT[i]);
            double dx = player.getX() - X[i], dz = player.getZ() - Z[i], above = player.getY() - Y[i];
            lifted |= dx * dx + dz * dz < RADIUS[i] * RADIUS[i] && above > -1 && above < HEIGHT[i];
        }
        if (!lifted || !player.isFallFlying()) return;
        Vec3 velocity = player.getDeltaMovement();
        player.setDeltaMovement(velocity.x, Math.max(velocity.y, Math.min(MAX_RISE, velocity.y + LIFT)), velocity.z);
    }

    /** 다른 세계로 가면 기류도 사라진다. */
    private static void enter(ClientLevel level) {
        if (in == level) return;
        in = level;
        Arrays.fill(LEFT, 0);
    }
}
