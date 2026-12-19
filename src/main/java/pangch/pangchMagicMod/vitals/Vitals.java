package pangch.pangchMagicMod.vitals;

import java.util.Arrays;

/**
 * 마나와 생명력 컴포넌트. 배열 인덱스가 엔티티 ID이고, maxMana가 0이면 빈 자리다.
 * 최대치가 백만이라 float으로는 틱마다 더하는 작은 회복량이 반올림으로 사라진다.
 */
public final class Vitals {

    public double[] maxMana = new double[16];
    public double[] mana = new double[16];
    /** 초당 마나 회복량 */
    public double[] manaRegen = new double[16];
    public double[] maxLife = new double[16];
    public double[] life = new double[16];
    /** 초당 생명력 회복 비율 (최대 생명력 = 1) */
    public double[] lifeRegen = new double[16];
    /** 부활 후 최대치가 줄어 있는 남은 틱 */
    public int[] weakTicks = new int[16];

    /** 빈 자리의 ID를 준다. maxMana를 채워야 자리가 사용 중이 된다. */
    public int allocate() {
        int id = 0;
        while (id < maxMana.length && maxMana[id] > 0) id++;
        if (id == maxMana.length) {
            int size = id * 2;
            maxMana = Arrays.copyOf(maxMana, size);
            mana = Arrays.copyOf(mana, size);
            manaRegen = Arrays.copyOf(manaRegen, size);
            maxLife = Arrays.copyOf(maxLife, size);
            life = Arrays.copyOf(life, size);
            lifeRegen = Arrays.copyOf(lifeRegen, size);
            weakTicks = Arrays.copyOf(weakTicks, size);
        }
        return id;
    }

    public void release(int id) {
        maxMana[id] = 0;
        mana[id] = 0;
    }
}
