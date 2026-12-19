package pangch.pangchMagicMod.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.network.chat.Component;
import pangch.pangchMagicMod.PangchMagicMod;

/** 마법 화면의 단추. 모양은 그림 이름의 앞부분으로 고른다. */
class MagicButton extends Button {

    private final WidgetSprites sprites;

    MagicButton(int x, int y, int width, int height, String shape, Component label, OnPress action) {
        super(x, y, width, height, label, action, DEFAULT_NARRATION);
        sprites = new WidgetSprites(PangchMagicMod.id("ui/" + shape), PangchMagicMod.id("ui/" + shape + "_disabled"), PangchMagicMod.id("ui/" + shape + "_highlighted"));
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics) {
        graphics.blitSprite(GuiPipeline.TEXTURED, sprites.get(active, isHighlighted()), getX(), getY(), getWidth(), getHeight());
        extractDefaultLabel(graphics.textRendererForWidget(this, GuiGraphicsExtractor.HoveredTextEffects.NONE));
    }
}
