package pangch.pangchMagicMod.spell;

import net.minecraft.world.entity.LivingEntity;

import java.util.Arrays;

/** 마법이 닿은 생물에 쌓인 온도, 물기, 전기. 곧 원래대로 돌아가므로 저장하지 않는다. */
final class Conditions {

    /** 앞에서부터 count개만 쓴다. */
    int count;
    LivingEntity[] body = new LivingEntity[32];
    /** 뜨거우면 양수, 차가우면 음수 */
    float[] heat = new float[32];
    float[] wet = new float[32];
    float[] charge = new float[32];

    /** 이 생물의 번호. 없으면 -1이다. */
    // shortcut: 처음부터 훑어 찾는다, 한꺼번에 수백 마리가 마법에 맞으면 번호를 생물에 붙여 둔다
    int find(LivingEntity entity) {
        for (int id = 0; id < count; id++) if (body[id] == entity) return id;
        return -1;
    }

    /** 이 생물의 번호. 없으면 만든다. */
    int of(LivingEntity entity) {
        int id = find(entity);
        if (id >= 0) return id;
        if (count == body.length) {
            int size = count * 2;
            body = Arrays.copyOf(body, size);
            heat = Arrays.copyOf(heat, size);
            wet = Arrays.copyOf(wet, size);
            charge = Arrays.copyOf(charge, size);
        }
        body[count] = entity;
        heat[count] = 0;
        wet[count] = entity.isInWaterOrRain() ? ReactionSystem.LIMIT : 0;
        charge[count] = 0;
        return count++;
    }

    /** 마지막 것을 옮겨 채우므로 뒤에서부터 훑으며 지워야 한다. */
    void remove(int id) {
        count--;
        body[id] = body[count];
        heat[id] = heat[count];
        wet[id] = wet[count];
        charge[id] = charge[count];
        body[count] = null;
    }
}
