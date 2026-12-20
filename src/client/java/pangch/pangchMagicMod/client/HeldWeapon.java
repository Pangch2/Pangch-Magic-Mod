package pangch.pangchMagicMod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import pangch.pangchMagicMod.craft.CastPayload;
import pangch.pangchMagicMod.spell.Weapon;

/** 마법으로 만들어 손에 쥔 무기. 공격 키를 가로채고, 손에 그린다. */
final class HeldWeapon {

    static void init() {
        ClientPreAttackCallback.EVENT.register((client, player, clicks) -> {
            if (player.getAttached(Weapon.HELD) == null) return false;
            if (clicks > 0) ClientPlayNetworking.send(CastPayload.STRIKE);
            return true;
        });
    }

    static void tick(ClientLevel level) {
        for (AbstractClientPlayer player : level.players()) {
            Weapon weapon = player.getAttached(Weapon.HELD);
            if (weapon == null) continue;
            Vec3 shaft = shaft(player, weapon, 1);
            OpEffects.smolder(level, weapon.element(), center(player, weapon, shaft, 1), shaft);
        }
    }

    static void submit(LevelSubmitContext context, AbstractClientPlayer player, float partialTick) {
        Weapon weapon = player.getAttached(Weapon.HELD);
        if (weapon == null) return;
        Vec3 shaft = shaft(player, weapon, partialTick);
        Vec3 at = center(player, weapon, shaft, partialTick).subtract(context.levelState().cameraRenderState.pos);
        Vector3f right = new Vector3f(1, 0, 0).rotate(context.levelState().cameraRenderState.orientation);
        Vector3f up = new Vector3f(0, 1, 0).rotate(context.levelState().cameraRenderState.orientation);
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), SpellEffects.SOLID,
                (pose, out) -> draw(pose, out, weapon, right, up, at, shaft, partialTick, false));
        SpellEffects.submitLight(context, 0, SpellEffects.LIGHT, (pose, out) -> draw(pose, out, weapon, right, up, at, shaft, partialTick, true));
    }

    private static void draw(PoseStack.Pose pose, VertexConsumer out, Weapon weapon,
                             Vector3f right, Vector3f up, Vec3 at, Vec3 shaft, float time, boolean glow) {
        int color = ARGB.opaque(weapon.element().color);
        float edge = Math.max(0.08f, thrusts(weapon) ? weapon.width() : Math.min(weapon.length(), weapon.width()));
        float thickness = Math.max(0.08f, weapon.thickness());
        if (weapon.point() < 0.25f) Shape.SPHERE.draw(pose, out, right, up, (float) at.x, (float) at.y, (float) at.z, 0, 0, 0, edge / 2, 1, 1, 1, color, time, glow);
        Shape.WEAPON.draw(pose, out, right, up, (float) at.x, (float) at.y, (float) at.z, (float) shaft.x, (float) shaft.y, (float) shaft.z,
                0.5f, edge, thickness, 1, color, time, glow);
    }

    private static boolean thrusts(Weapon weapon) {
        return weapon.length() > weapon.width() && weapon.point() >= 0.5f;
    }

    /** 무기의 한쪽 끝에서 다른 끝까지. 창은 앞을 겨누고, 칼날은 세워 들었다가 휘두르면 반대쪽으로 눕는다. */
    private static Vec3 shaft(AbstractClientPlayer player, Weapon weapon, float partialTick) {
        Vec3 look = player.getViewVector(partialTick);
        if (thrusts(weapon)) return look.scale(weapon.length());
        double swing = swing(player, partialTick);
        Vec3 side = side(player, partialTick);
        Vec3 axis = side.cross(look).scale(0.9 - 1.1 * swing).add(look.scale(0.45 + 0.8 * swing)).subtract(side.scale(swing));
        return axis.normalize().scale(Math.max(weapon.length(), weapon.width()));
    }

    private static Vec3 center(AbstractClientPlayer player, Weapon weapon, Vec3 shaft, float partialTick) {
        boolean own = Chant.isOwnView(player);
        Vec3 look = player.getViewVector(partialTick);
        Vec3 side = side(player, partialTick);
        Vec3 hand = player.getEyePosition(partialTick).add(side.scale(own ? 0.6 : 0.45));
        hand = own ? hand.add(look.scale(0.9)).subtract(side.cross(look).scale(0.45)) : hand.add(look.x * 0.4, -0.65, look.z * 0.4);
        if (!thrusts(weapon)) return hand.add(shaft.scale(0.45));
        return hand.add(look.scale((own ? 0.6 : 0.3) + 1.4 * swing(player, partialTick)));
    }

    private static Vec3 side(AbstractClientPlayer player, float partialTick) {
        Vec3 flat = Vec3.directionFromRotation(0, player.getViewYRot(partialTick));
        return new Vec3(-flat.z, 0, flat.x);
    }

    private static float swing(AbstractClientPlayer player, float partialTick) {
        return Mth.sin(player.getSwingAnimation(partialTick) * Mth.PI);
    }
}
