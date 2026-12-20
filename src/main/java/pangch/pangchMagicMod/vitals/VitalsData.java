package pangch.pangchMagicMod.vitals;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** 플레이어 데이터에 저장되는 형태 */
record VitalsData(double maxMana, double mana, double manaRegen, double maxLife, double life, int weakTicks, int focusTicks, double lifeRegen) {

    static final Codec<VitalsData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.DOUBLE.fieldOf("max_mana").forGetter(VitalsData::maxMana),
            Codec.DOUBLE.fieldOf("mana").forGetter(VitalsData::mana),
            Codec.DOUBLE.fieldOf("mana_regen").forGetter(VitalsData::manaRegen),
            Codec.DOUBLE.fieldOf("max_life").forGetter(VitalsData::maxLife),
            Codec.DOUBLE.fieldOf("life").forGetter(VitalsData::life),
            Codec.INT.fieldOf("weak_ticks").forGetter(VitalsData::weakTicks),
            // 명상이 생기기 전에 저장된 데이터에는 없다.
            Codec.INT.optionalFieldOf("focus_ticks", 0).forGetter(VitalsData::focusTicks),
            Codec.DOUBLE.optionalFieldOf("life_regen", 0.0).forGetter(VitalsData::lifeRegen)
    ).apply(instance, VitalsData::new));

    static VitalsData roll(RandomSource random) {
        double mana = rollMax(random);
        double life = rollMax(random);
        // 임시 범위: 룬 비용이 정해지면 플레이하며 조정한다.
        return new VitalsData(mana, mana, Mth.randomBetween(random, 0.1f, 5), life, life, 0, 0, 0);
    }

    /** 1~1,000,000. 지수에 난수를 넣으므로 1~10과 100,000~1,000,000이 나올 확률이 같다. */
    private static double rollMax(RandomSource random) {
        return Math.pow(VitalsSystem.MAX, random.nextDouble());
    }
}
