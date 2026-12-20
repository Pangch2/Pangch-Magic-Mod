package pangch.pangchMagicMod.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** 스크롤에 담긴 마법을 코드로 보여 주는 종이. 고칠 수는 없다. */
final class ScrollCodeScreen extends Screen {

    private static final int BAR = 32;

    private final Screen parent;
    private final String code;

    ScrollCodeScreen(Screen parent, Component name, String code) {
        super(name);
        this.parent = parent;
        this.code = code;
    }

    @Override
    protected void init() {
        Component text = Component.empty().append(title).append("\n\n" + code);
        addRenderableWidget(ScrollScreen.paper(10, 8, width - 26, height - BAR - 8, text, font));
        addRenderableWidget(new MagicButton(width - 10 - Piece.BUTTON.width, height - 27, Piece.BUTTON, Piece.BUTTON_HIGHLIGHTED, Piece.BUTTON_DISABLED, false,
                CommonComponents.GUI_DONE, () -> CommonComponents.GUI_DONE, button -> onClose()));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        Desk.sheet(graphics, 2, 2, width - 4, height - 4);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    /** 제작 화면과 같은 배경을 쓴다. */
    @Override
    public boolean isInGameUi() {
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
