package pangch.pangchMagicMod.spell;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.Mannequin;

import java.util.Arrays;

/** 마나로 만든 사람 컴포넌트. 배열 인덱스가 엔티티 ID이고, body가 null이면 빈 자리다. */
final class Phantoms {

    Mannequin[] body = new Mannequin[16];
    byte[] op = new byte[16];
    ServerPlayer[] owner = new ServerPlayer[16];
    int[] ticks = new int[16];
    /** 다음에 때리거나 마법을 쓸 수 있을 때까지 남은 틱 */
    int[] cooldown = new int[16];
    /** 제자리에서 기다리라는 명령을 받았는지 */
    boolean[] staying = new boolean[16];

    int add(Mannequin mannequin, byte kind, ServerPlayer player, int duration) {
        int id = 0;
        while (id < body.length && body[id] != null) id++;
        if (id == body.length) grow(id * 2);
        body[id] = mannequin;
        op[id] = kind;
        owner[id] = player;
        ticks[id] = duration;
        cooldown[id] = 0;
        staying[id] = false;
        return id;
    }

    void release(int id) {
        body[id] = null;
        owner[id] = null;
    }

    private void grow(int size) {
        body = Arrays.copyOf(body, size);
        op = Arrays.copyOf(op, size);
        owner = Arrays.copyOf(owner, size);
        ticks = Arrays.copyOf(ticks, size);
        cooldown = Arrays.copyOf(cooldown, size);
        staying = Arrays.copyOf(staying, size);
    }
}
