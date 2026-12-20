package pangch.pangchMagicMod;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import pangch.pangchMagicMod.spell.CraftMethod;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** 서버가 사용하는 설정. 필드 이름이 그대로 파일의 키가 된다. */
public final class MagicConfig {

    private static final Logger LOGGER = LoggerFactory.getLogger("pangch-magic-mod");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static final double DEFAULT_REPEAT_GROWTH = 1.2;

    public double runeCost = 2.0;
    public double nodeCost = 1.5;
    public double circleCost = 1.2;
    public double textCost = 1.0;
    /** 한 번의 시전에서 같은 연산을 다시 실행할 때마다 곱하는 비용 배율 */
    public double repeatGrowth = DEFAULT_REPEAT_GROWTH;
    /** 마법이 지형을 바꾸는지(폭발, 건조, 불붙이기, 얼리기, 식물 키우기). 끄면 생물에게만 작용한다. */
    public boolean changeTerrain = true;

    /** 파일이 없으면 기본값으로 만든다. 잘못된 파일은 덮어쓰지 않고 기본값으로 실행한다. */
    public static MagicConfig load(Path path) {
        try {
            if (Files.notExists(path)) {
                MagicConfig defaults = new MagicConfig();
                Files.createDirectories(path.getParent());
                Files.writeString(path, GSON.toJson(defaults));
                return defaults;
            }
            MagicConfig config = GSON.fromJson(Files.readString(path), MagicConfig.class);
            if (config != null && config.isValid()) return config;
            LOGGER.error("{}: 소모 배율은 0보다 크고 repeatGrowth는 1 이상이어야 합니다. 기본값을 사용합니다.", path);
        } catch (IOException | JsonParseException e) {
            LOGGER.error("{}: 설정을 읽을 수 없어 기본값을 사용합니다.", path, e);
        }
        return new MagicConfig();
    }

    private boolean isValid() {
        for (CraftMethod method : CraftMethod.values()) {
            if (!(cost(method) > 0) || Double.isInfinite(cost(method))) return false;
        }
        return repeatGrowth >= 1 && !Double.isInfinite(repeatGrowth);
    }

    public double cost(CraftMethod method) {
        return switch (method) {
            case RUNE -> runeCost;
            case NODE -> nodeCost;
            case CIRCLE -> circleCost;
            case TEXT -> textCost;
        };
    }
}
