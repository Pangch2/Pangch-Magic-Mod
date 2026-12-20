package pangch.pangchMagicMod.spell;

import com.mojang.serialization.Codec;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import pangch.pangchMagicMod.MagicConfig;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** 이름난 마법. 스크롤 하나에 하나씩 담긴다. 이름은 저장되는 값이므로 바꾸지 않는다. 세기는 모두 임시 값이다. */
public enum Magic implements StringRepresentable {
    RUBY_DREAM(Element.FIRE, Op.FORM, 2, Op.AIM, 32, Op.SHOOT, 30, Op.AREA, 3, Op.DAMAGE, 8, Op.BURN, 4),
    SUPERNOVA(Element.FIRE, Op.SELF, 0, Op.GROW, 2, Op.AREA, 16, Op.DAMAGE, 60, Op.BURN, 10, Op.LIFT, 1, Op.BLAST, 7),
    IRON_MAIDEN(Element.FIRE, Op.FORM, 0, Op.RING, 16, Op.SHOOT, 24, Op.HIT, 0, Op.DAMAGE, 3, Op.BURN, 3),
    ENERGY_MISSILE_HOMING(Element.FIRE, Op.LENGTH, 1.2, Op.WIDTH, 0.4, Op.THICKNESS, 0.4, Op.AIM, 32, Op.HOMING, 0, Op.SHOOT, 18, Op.AREA, 1.5, Op.DAMAGE, 7, Op.BURN, 3),
    ENERGY_MISSILE_GATLING(Element.FIRE, Op.LENGTH, 0.8, Op.WIDTH, 0.3, Op.THICKNESS, 0.3, Op.VOLLEY, 20, Op.SHOOT, 50, Op.HIT, 0, Op.DAMAGE, 2, Op.BURN, 1),
    ALL_THAT_BLAZE(Element.FIRE, Op.SELF, 0, Op.BLAZE, 15),
    QUICK_BOOM(Element.FIRE, Op.LOOK, 32, Op.AREA, 3, Op.DAMAGE, 9, Op.BURN, 2),
    FIRE_BLAST(Element.FIRE, Op.AIM, 24, Op.SHOOT, 26, Op.AREA, 1.5, Op.DAMAGE, 5, Op.BURN, 3),
    FLAME_WAVE(Element.FIRE, Op.STEP, 1.5, Op.AREA, 2.5, Op.DAMAGE, 5, Op.BURN, 4, Op.WAIT, 0.1, Op.LIMIT, 10, Op.REPEAT, 0),
    HEART_OF_ISKRA(Element.FIRE, Op.LOOK, 24, Op.CHECK, 0, Op.BURN, 20, Op.HOLD, 20, Op.CHECK, 0, Op.AREA, 3, Op.DAMAGE, 14),
    FIREBALL(Element.FIRE, Op.FORM, 2, Op.SPIRIT, 0, Op.AIM, 24, Op.SHOOT, 24, Op.AREA, 1, Op.DAMAGE, 4, Op.BURN, 3, Op.WAIT, 0.5, Op.LIMIT, 6, Op.REPEAT, 0),
    INFERNO_PILLAR_GIGA(Element.FIRE, Op.STEP, 8, Op.PILLAR, 5, Op.DAMAGE, 30, Op.BURN, 8),
    INFERNO_PILLAR_FOCUS(Element.FIRE, Op.FORM, 0, Op.LOOK, 40, Op.PILLAR, 2, Op.DAMAGE, 24, Op.BURN, 8),
    MAGMA_IGNITION(Element.FIRE, Op.AIM, 20, Op.SHOOT, 60, Op.AREA, 3.5, Op.DAMAGE, 9, Op.BURN, 4),
    INNER_FIRE(Element.FIRE, Op.SELF, 0, Op.AREA, 4, Op.DAMAGE, 5, Op.BURN, 6),
    INNER_FIRE_EXHALE(Element.FIRE, Op.SELF, 0, Op.CLEANSE, 0, Op.AREA, 4, Op.DAMAGE, 5, Op.BURN, 6),
    CALL_METEOR(Element.FIRE, Op.FORM, 2, Op.LOOK, 64, Op.SCATTER, 6, Op.DROP, 40, Op.AREA, 8, Op.DAMAGE, 50, Op.BURN, 10, Op.BLAST, 6),
    RED_RAIN(Element.FIRE, Op.LENGTH, 1.2, Op.WIDTH, 0.2, Op.THICKNESS, 0.2, Op.LOOK, 40, Op.VOLLEY, 50, Op.SCATTER, 8, Op.DROP, 20, Op.AREA, 1.5, Op.DAMAGE, 3, Op.BURN, 4),
    COLD_SHOT(Element.ICE, Op.AIM, 24, Op.SHOOT, 24, Op.HIT, 0, Op.DAMAGE, 4),
    CONE_FROST(Element.ICE, Op.CONE, 8, Op.DAMAGE, 2, Op.FREEZE, 5),
    TREMOUR(Element.ICE, Op.FAN, 5, Op.SHOOT, 32, Op.HIT, 0, Op.DAMAGE, 5),
    FROST_HAND(Element.ICE, Op.LOOK, 4, Op.CHECK, 0, Op.DAMAGE, 3, Op.FREEZE, 6),
    ABSOLUTE_ZERO(Element.ICE, Op.SELF, 0, Op.DISPEL, 14, Op.AREA, 14, Op.DAMAGE, 8, Op.FREEZE, 10),
    WINTER_IS_COMING(Element.ICE, Op.LOOK, 40, Op.VOLLEY, 70, Op.SCATTER, 10, Op.DROP, 22, Op.AREA, 1.5, Op.DAMAGE, 3),
    FREEZING_CHAIN(Element.ICE, Op.LENGTH, 3, Op.WIDTH, 0.2, Op.THICKNESS, 0.2, Op.AIM, 24, Op.SHOOT, 32, Op.HIT, 0, Op.DAMAGE, 2, Op.ROOT, 6),
    HALL_OF_MIRRORS(Element.ICE, Op.MIRAGE, 200),
    ICE_BOLT(Element.ICE, Op.FORM, 0, Op.AIM, 20, Op.SHOOT, 45, Op.HIT, 0, Op.DAMAGE, 3),
    FROST_ORB(Element.ICE, Op.ORB, 15),
    FROST_TWIN(Element.ICE, Op.TWIN, 30),
    SHIZUKANA_RYOKO(Element.ICE, Op.LOOK, 24, Op.CHECK, 0, Op.HOLD, 10, Op.SEND, 64),
    GANBARE_OTOSAN(Element.LIGHTNING, Op.SELF, 0, Op.DAMAGE, 3, Op.BUFF, 2),
    DANSEI_HUNTING(Element.LIGHTNING, Op.SELF, 0, Op.STRIKE, 6, Op.DAMAGE, 8, Op.LIFT, 0.6),
    RAIDEN_HIME(Element.LIGHTNING, Op.AIM, 24, Op.SHOOT, 22, Op.HIT, 0, Op.DAMAGE, 1, Op.STUN, 6),
    LIGHTNING_LANCE(Element.LIGHTNING, Op.FORM, 0, Op.LENGTH, 4, Op.WIELD, 15, Op.AIM, 48, Op.SHOOT, 90, Op.HIT, 0, Op.DAMAGE, 16),
    REVENDA(Element.LIGHTNING, Op.FORM, 0, Op.RAY, 24, Op.DAMAGE, 6),
    COLORLESS_FLASH(Element.LIGHTNING, Op.BLINK, 24),
    SENKO_NO_DENJIN(Element.LIGHTNING, Op.SELF, 0, Op.STRIKE, 5, Op.DAMAGE, 10, Op.SELF, 0, Op.DAMAGE, 6, Op.BUFF, 5),
    SHIRO_DENSHA(Element.LIGHTNING, Op.WIDTH, 1.6, Op.THICKNESS, 1.6, Op.RAY, 40, Op.DAMAGE, 14, Op.LIFT, 0.3),
    SONG_OF_UGO(Element.LIGHTNING, Op.STEP, 1.5, Op.AREA, 3, Op.STUN, 5, Op.WAIT, 0.1, Op.LIMIT, 10, Op.REPEAT, 0),
    INAZUMA_NO_KAMI(Element.LIGHTNING, Op.SELF, 0, Op.DAMAGE, 16, Op.VOLLEY, 40, Op.SCATTER, 12, Op.STRIKE, 3, Op.DAMAGE, 20),
    ELECTRIC_BARRAGE(Element.LIGHTNING, Op.CONE, 16, Op.DAMAGE, 60, Op.STUN, 3),
    MANA_BLADE_WIND(Element.WIND, Op.FORM, 1, Op.CONE, 4, Op.DAMAGE, 6),
    SUGURI(Element.WIND, Op.FORM, 1, Op.AIM, 24, Op.SHOOT, 36, Op.AREA, 1.5, Op.DAMAGE, 7, Op.LIFT, 0.5),
    NO_WELL_IN_THE_DESERT(Element.WIND, Op.SELF, 0, Op.DRY, 6),
    WINDFURY(Element.WIND, Op.SELF, 0, Op.AREA, 16, Op.DAMAGE, 16, Op.LIFT, 1),
    FOOLISH_DESERT_FOX(Element.NATURE, Op.SELF, 0, Op.AREA, 7, Op.BLIND, 6),
    JACKS_BUBBLE_PEA(Element.NATURE, Op.LOOK, 32, Op.GROW, 3, Op.AREA, 5, Op.DAMAGE, 18),
    LIVING_ROOT(Element.NATURE, Op.LOOK, 24, Op.CHECK, 0, Op.ROOT, 8, Op.DAMAGE, 2),
    MIRROR_EFFECT_REFLECT(Element.MANA, Op.MIRROR, 8),
    MIRROR_EFFECT_WALL(Element.MANA, Op.WALL, 3),
    ONE_CASSIA_TREE(Element.MANA, Op.LOOK, 24, Op.CHECK, 0, Op.MORPH, 0),
    STILL_SNOW_WHITE(Element.MANA, Op.SHIELD, 12),
    SPACE_DISTORTION(Element.MANA, Op.SELF, 0, Op.WARP, 300),
    BRICK_HOUSE(Element.MANA, Op.LOOK, 24, Op.CHECK, 0, Op.MORPH, 1),
    WHITE_PEBBLES(Element.MANA, Op.LOOK, 48, Op.CHECK, 0, Op.TRACK, 60),
    DIAMOND_CHILD(Element.MANA, Op.SELF, 0, Op.GROW, 4, Op.WARP, 0),
    DIAMOND_CHILDREN(Element.MANA, Op.SELF, 0, Op.GROW, 2, Op.AREA, 6, Op.WARP, 24, Op.SELF, 0, Op.WARP, 24),
    SONG_OF_MANA(Element.MANA, Op.SCROLL, 0),
    MANA_SHOWER(Element.MANA, Op.LENGTH, 0.8, Op.WIDTH, 0.12, Op.THICKNESS, 0.12, Op.POINT, 1, Op.VOLLEY, 24, Op.SHOOT, 40, Op.HIT, 0, Op.DAMAGE, 3),
    MIRROR_WALL_FLASH_REFLECT(Element.MANA, Op.MIRROR, 1, Op.WAIT, 1, Op.LIMIT, 10, Op.REPEAT, 0),
    MIRROR_WALL_FLASH_BLOCK(Element.MANA, Op.FORM, 1, Op.THICKNESS, 0.3, Op.WALL, 8),
    SONG_OF_CURIE(Element.MANA, Op.PUPPET, 120),
    EYE_IN_THE_SKY(Element.MANA, Op.EYE, 96, Op.HOLD, 15),
    OMAE_GA_IKE_HAWAII(Element.MANA, Op.MIRROR, 20),
    IDZIHONG(Element.MANA, Op.SELF, 0, Op.WARP, 150),
    INTERWORLD_MANTICORE(Element.MANA, Op.SELF, 0, Op.WARP, 200),
    CRYSTAL_ROOM(Element.MANA, Op.FORM, 2, Op.MIRROR, 15),
    MANTICORE_STEP(Element.MANA, Op.RETREAT, 7),
    SPECIES_GRAVITY(Element.MANA, Op.LOOK, 32, Op.CHECK, 0, Op.KIN, 16, Op.GATHER, 1),
    VEIN_FREECH(Element.MANA, Op.LOOK, 24, Op.CHECK, 0, Op.SILENCE, 5),
    OVER_THE_RAINBOW(Element.MANA, Op.LOOK, 24, Op.CHECK, 0, Op.BANISH, 20),
    SHIELD_OF_ALL(Element.MANA, Op.THICKNESS, 0.9, Op.TOWER, 10);

    public static final Codec<Magic> CODEC = StringRepresentable.fromEnum(Magic::values);
    public static final StreamCodec<FriendlyByteBuf, Magic> STREAM_CODEC = StreamCodec.of(
            (buf, magic) -> buf.writeEnum(magic), buf -> buf.readEnum(Magic.class));

    private final Element element;
    private final Spell spell;

    Magic(Element element, double... opsAndArgs) {
        this.element = element;
        byte[] ops = new byte[opsAndArgs.length / 2 + 1];
        double[] args = new double[ops.length];
        ops[0] = Op.ELEMENT;
        args[0] = element.ordinal();
        for (int i = 1; i < ops.length; i++) {
            ops[i] = (byte) opsAndArgs[i * 2 - 2];
            args[i] = opsAndArgs[i * 2 - 1];
        }
        spell = new Spell(CraftMethod.TEXT, ops, args);
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public Component displayName() {
        return Component.translatable("magic.pangch-magic-mod." + getSerializedName()).withColor(element.color);
    }

    public Element element() {
        return element;
    }

    public Spell spell() {
        return spell;
    }

    public Component description() {
        return Component.translatable("magic.pangch-magic-mod." + getSerializedName() + ".desc");
    }

    /** 배율 1.0으로 끝까지 실행할 때 드는 마나. 갈래마다 따로 치르고, 반복할수록 비싸진다. */
    public double mana() {
        double[] scale = new double[Op.COUNT];
        Arrays.fill(scale, 1);
        double runs = Math.max(1, CastSystem.limit(spell));
        double copies = 1;
        double total = 0;
        float[] form = new float[Form.SIZE];
        Arrays.fill(form, Form.NATURAL);
        for (int run = 0; run < runs; run++) {
            for (int i = 0; i < spell.ops().length; i++) {
                byte op = spell.ops()[i];
                if (op >= Op.FORM && op <= Op.BIND) Form.set(form, 0, op, spell.args()[i]);
                total += copies * scale[op] * Op.cost(op, spell.args()[i]) * Form.scale(op, form, 0, element, 1);
                scale[op] *= MagicConfig.DEFAULT_REPEAT_GROWTH;
                if (op == Op.FAN || op == Op.RING || op == Op.VOLLEY) copies *= spell.args()[i];
            }
        }
        return total;
    }

    /** 좌표가 적혀 있어야만 쓸 수 있는 마법 */
    public boolean needsDestination() {
        return this == DIAMOND_CHILD;
    }

    /** 좌표를 적을 수 있는 마법 */
    public boolean takesDestination() {
        return this == DIAMOND_CHILD || this == DIAMOND_CHILDREN || this == INTERWORLD_MANTICORE;
    }

    /** 이 마법을 이루는 룬의 종류 */
    public List<Rune> glyphs() {
        return Rune.glyphs(spell).stream().distinct().toList();
    }
}
