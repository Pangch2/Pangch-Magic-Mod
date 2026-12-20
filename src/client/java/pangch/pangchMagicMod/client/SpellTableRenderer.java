package pangch.pangchMagicMod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.object.book.BookModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import pangch.pangchMagicMod.PangchMagicMod;
import pangch.pangchMagicMod.craft.SpellTableBlock;
import pangch.pangchMagicMod.craft.SpellTableBlockEntity;

/** 제작대의 두 칸 사이에 펼쳐 놓인 책. 사람이 다가오면 책장이 저절로 넘어간다. */
final class SpellTableRenderer implements BlockEntityRenderer<SpellTableBlockEntity, SpellTableRenderer.State> {

    // 임시 값
    private static final int NEAR = 3;
    private static final float FLIP_TICKS = 14;
    private static final int FLIP_INTERVAL = 50;
    /** 거의 평평하게 펼친 각도 */
    private static final float OPENNESS = 1.42f;
    private static final Identifier TEXTURE = PangchMagicMod.id("textures/entity/spell_table_book.png");

    private final BookModel book;

    SpellTableRenderer(BlockEntityRendererProvider.Context context) {
        book = new BookModel(context.bakeLayer(ModelLayers.BOOK));
    }

    static final class State extends BlockEntityRenderState {
        Direction facing = Direction.NORTH;
        float flip;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(SpellTableBlockEntity table, State state, float partialTick, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(table, state, partialTick, camera, breaking);
        state.facing = table.getBlockState().getValue(SpellTableBlock.FACING);
        long now = table.getLevel().getGameTime();
        Vec3 at = Vec3.atCenterOf(table.getBlockPos());
        // 넘기던 장은 사람이 떠나도 마저 넘긴다.
        if (now - table.flippedAt >= FLIP_INTERVAL && table.getLevel().hasNearbyAlivePlayer(at.x, at.y, at.z, NEAR)) table.flippedAt = now;
        state.flip = Mth.smoothstep(Math.min(1, (now - table.flippedAt + partialTick) / FLIP_TICKS));
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        Direction other = state.facing.getCounterClockWise();
        poseStack.pushPose();
        poseStack.translate(0.5f + 0.5f * other.getStepX(), 0.765f, 0.5f + 0.5f * other.getStepZ());
        poseStack.rotateDegrees(Axis.YP, 270 - state.facing.toYRot());
        poseStack.rotateDegrees(Axis.ZP, 90);
        // 한 장은 넘어가고 한 장은 놓여 있다. 다 넘어간 장은 처음 자리의 장과 겹쳐 구별되지 않는다.
        collector.submitModel(book, new BookModel.State(OPENNESS, state.flip, 1), poseStack, TEXTURE, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();
    }
}
