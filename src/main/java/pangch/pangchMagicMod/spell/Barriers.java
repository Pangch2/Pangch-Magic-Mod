package pangch.pangchMagicMod.spell;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Arrays;

/** 마법으로 세운 막 컴포넌트. 배열 인덱스가 엔티티 ID이고, ticks가 0이면 빈 자리다. */
final class Barriers {

    int[] ticks = new int[16];
    /** 막의 종류. MIRROR와 ORB는 몸을 감싸는 구, SHIELD와 TOWER는 몸 앞을 따라다니는 판, WALL은 제자리에 선 판이다. */
    byte[] op = new byte[16];
    ServerPlayer[] owner = new ServerPlayer[16];
    ServerLevel[] level = new ServerLevel[16];
    /** 막의 중심 */
    double[] x = new double[16];
    double[] y = new double[16];
    double[] z = new double[16];
    /** 판이 바라보는 수평 방향. 이쪽에서 오는 것만 막는다. */
    double[] nx = new double[16];
    double[] nz = new double[16];
    /** 구의 반지름이거나 판의 폭의 반 */
    double[] half = new double[16];
    /** 판의 높이 */
    double[] height = new double[16];
    /** 막을 수 있는 남은 피해와 처음의 피해. 다 쓰면 깨진다. */
    double[] durability = new double[16];
    double[] fullDurability = new double[16];

    int add(ServerPlayer player, byte kind, int duration, double size, double plateHeight, double strength) {
        int id = 0;
        while (id < ticks.length && ticks[id] > 0) id++;
        if (id == ticks.length) grow(id * 2);
        ticks[id] = duration;
        op[id] = kind;
        owner[id] = player;
        level[id] = player.level();
        half[id] = size;
        height[id] = plateHeight;
        durability[id] = strength;
        fullDurability[id] = strength;
        return id;
    }

    void release(int id) {
        ticks[id] = 0;
        owner[id] = null;
        level[id] = null;
    }

    private void grow(int size) {
        ticks = Arrays.copyOf(ticks, size);
        op = Arrays.copyOf(op, size);
        owner = Arrays.copyOf(owner, size);
        level = Arrays.copyOf(level, size);
        x = Arrays.copyOf(x, size);
        y = Arrays.copyOf(y, size);
        z = Arrays.copyOf(z, size);
        nx = Arrays.copyOf(nx, size);
        nz = Arrays.copyOf(nz, size);
        half = Arrays.copyOf(half, size);
        height = Arrays.copyOf(height, size);
        durability = Arrays.copyOf(durability, size);
        fullDurability = Arrays.copyOf(fullDurability, size);
    }
}
