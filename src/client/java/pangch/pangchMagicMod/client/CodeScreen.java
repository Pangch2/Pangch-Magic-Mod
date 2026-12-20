package pangch.pangchMagicMod.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractScrollArea;
import net.minecraft.client.gui.components.AbstractTextAreaWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.MultilineTextField;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import pangch.pangchMagicMod.craft.SaveCodePayload;
import pangch.pangchMagicMod.craft.SpellBookItem;
import pangch.pangchMagicMod.mixin.client.MultiLineEditBoxAccessor;
import pangch.pangchMagicMod.spell.Code;
import pangch.pangchMagicMod.spell.Growth;
import pangch.pangchMagicMod.spell.Memo;
import pangch.pangchMagicMod.spell.Node;
import pangch.pangchMagicMod.spell.Rune;

import java.util.List;

/** 코드로 마법을 써서 슬롯에 기억하는 화면. 쓰는 동안 틀린 줄을 바로 알려 준다. */
final class CodeScreen extends Screen {

    /** 오른쪽 함수 목록의 폭 */
    private static final int REFERENCE = 124;
    private static final int TOP = 26;
    private static final int BAR = 36;
    private static final int ROW = 10;
    private static final int FADED = 0xFF9A8666;

    private final int slot;
    /** 화면 크기가 바뀌어도 쓰던 것을 잃지 않게 따로 둔다. */
    private String name;
    private String source;
    private MultiLineEditBox code;
    private MagicButton remember;
    private @Nullable Component problem;

    /** 이미 기억한 코드를 고친다. 없으면 든 마법서의 같은 슬롯에 적힌 마법을 코드로 옮겨 시작한다. */
    CodeScreen(Player player, int slot) {
        super(Component.translatable("gui.pangch-magic-mod.code", slot + 1));
        this.slot = slot;
        Memo memo = Memo.of(player, slot);
        name = memo.isEmpty() ? Component.translatable("gui.pangch-magic-mod.code_name", slot + 1).getString() : memo.name();
        source = memo.isEmpty() ? written(SpellBookItem.held(player), slot) : memo.source();
    }

    private static String written(ItemStack book, int slot) {
        List<Node> nodes = SpellBookItem.nodes(book, slot);
        List<Rune> runes = SpellBookItem.runes(book, slot);
        if (nodes.isEmpty() && runes.isEmpty()) return "";
        return Node.toCode(nodes.isEmpty() ? Node.fromRunes(runes) : nodes, true);
    }

    @Override
    protected void init() {
        remember = new MagicButton(width - 10 - Piece.BUTTON.width, height - 25, Piece.BUTTON, Piece.BUTTON_HIGHLIGHTED, Piece.BUTTON_DISABLED, false,
                Component.empty(), this::action, button -> {
            ClientPlayNetworking.send(new SaveCodePayload(slot, new Memo(name.strip(), source.isBlank() ? "" : source)));
            SlotScreen.selected = slot;
            onClose();
        });

        Component label = Component.translatable("gui.pangch-magic-mod.code_name_label");
        EditBox title = new EditBox(font, 18 + font.width(label), 13, 130, 10, label);
        title.setBordered(false);
        title.setTextShadow(false);
        title.setTextColor(OpenBook.INK);
        title.setMaxLength(Memo.MAX_NAME_LENGTH);
        title.setValue(name);
        title.setResponder(text -> {
            name = text;
            check(source);
        });

        code = MultiLineEditBox.builder().setX(10).setY(TOP).setTextColor(OpenBook.INK).setTextShadow(false).setCursorColor(OpenBook.INK)
                .setShowBackground(false).setShowDecorations(false).setPlaceholder(Component.literal("target = look(20)\nif target:\n    damage(target, 4)"))
                .build(font, width - REFERENCE - 24, height - TOP - BAR - 6, Component.translatable("gui.pangch-magic-mod.code", slot + 1));
        code.setCharacterLimit(Code.MAX_LENGTH);
        code.setValueListener(this::check);
        code.setValue(source);

        addRenderableWidget(title);
        addRenderableWidget(code);
        addRenderableWidget(new Reference(width - REFERENCE, 8, REFERENCE - 16, height - BAR - 14));
        addRenderableWidget(remember);
        setInitialFocus(code);
    }

    private Component action() {
        return Component.translatable("gui.pangch-magic-mod." + (source.isBlank() ? "forget_code" : "memorize_code"));
    }

    private void check(String text) {
        source = text;
        problem = null;
        if (!source.isBlank()) {
            try {
                Memo.compile(minecraft.player, source);
            } catch (Code.CodeException e) {
                problem = e.reason();
            }
            if (name.isBlank()) problem = Component.translatable("gui.pangch-magic-mod.need_code_name");
        }
        remember.active = problem == null;
        remember.setMessage(action());
    }

    private MultilineTextField field() {
        return ((MultiLineEditBoxAccessor) code).pangchMagicMod$textField();
    }

    /** 탭은 들여쓰기이고, 줄을 바꾸면 들여쓰기가 이어진다. Shift+Tab으로는 다른 칸으로 나간다. */
    @Override
    public boolean keyPressed(KeyEvent event) {
        if (getFocused() == code) {
            if (event.key() == InputConstants.KEY_TAB && !event.hasShiftDown()) {
                field().insertText("    ");
                return true;
            }
            if (event.key() == InputConstants.KEY_RETURN) {
                String before = field().value().substring(0, field().cursor());
                String line = before.substring(before.lastIndexOf('\n') + 1);
                String indent = " ".repeat(line.length() - line.stripLeading().length());
                field().insertText("\n" + indent + (line.stripTrailing().endsWith(":") ? "    " : ""));
                return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        Desk.sheet(graphics, 2, 2, width - REFERENCE - 6, height - BAR - 2);
        Desk.sheet(graphics, width - REFERENCE - 6, 2, REFERENCE + 4, height - BAR - 2);
        Desk.sheet(graphics, 2, height - BAR, width - 4, BAR - 2);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        graphics.text(font, Component.translatable("gui.pangch-magic-mod.code_name_label"), 14, 13, OpenBook.INK, false);
        Piece.LINE.draw(graphics, 12, 23, width - REFERENCE - 28, false, 0xFFFFFFFF);
        int line = 1 + (int) field().value().substring(0, field().cursor()).chars().filter(c -> c == '\n').count();
        Component place = Component.translatable("gui.pangch-magic-mod.code_line", line);
        graphics.text(font, place, width - REFERENCE - 16 - font.width(place), 13, FADED, false);
        Component state = problem != null ? problem : Component.translatable("gui.pangch-magic-mod." + (source.isBlank() ? "code_help" : "code_ready"));
        graphics.textWithWordWrap(font, state, 14, height - BAR + 9, width - Piece.BUTTON.width - 34, problem == null ? OpenBook.INK : 0xFFB02020, false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** 쓸 수 있는 함수의 목록. 누르면 이름이 코드에 들어간다. */
    private final class Reference extends AbstractTextAreaWidget {

        Reference(int x, int y, int width, int height) {
            super(x, y, width, height, Component.translatable("gui.pangch-magic-mod.functions"), AbstractScrollArea.defaultSettings(ROW * 2), false, false);
        }

        private int row(double mouseX, double mouseY) {
            int row = (int) Math.floor((mouseY - getInnerTop() + scrollAmount()) / ROW);
            boolean over = mouseX >= getX() && mouseX < getRight() && mouseY >= getY() && mouseY < getBottom();
            return over && row >= 0 && row < Code.FUNCTIONS.size() ? row : -1;
        }

        private static boolean isKnown(Player player, Code.Function function) {
            return function.rune() == null || Growth.knows(player, function.rune());
        }

        @Override
        protected int getInnerHeight() {
            return Code.FUNCTIONS.size() * ROW;
        }

        @Override
        public void onClick(MouseButtonEvent event, boolean doubleClick) {
            int row = row(event.x(), event.y());
            if (row != -1) field().insertText(Code.FUNCTIONS.get(row).name() + "(");
        }

        /** 누른 뒤에도 계속 코드를 쓸 수 있게 한다. */
        @Override
        public boolean shouldTakeFocusAfterInteraction() {
            return false;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics) {
            int hovered = row(graphics.mouseX(), graphics.mouseY());
            for (int i = 0; i < Code.FUNCTIONS.size(); i++) {
                int top = getInnerTop() + i * ROW;
                if (!withinContentAreaTopBottom(top, top + ROW)) continue;
                Code.Function function = Code.FUNCTIONS.get(i);
                if (i == hovered) graphics.fill(getX() + 1, top - 1, getRight() - 2, top + ROW - 1, 0x50B98227);
                graphics.text(font, function.usage(), getInnerLeft(), top, isKnown(minecraft.player, function) ? OpenBook.INK : FADED, false);
            }
            if (hovered == -1) return;
            Code.Function function = Code.FUNCTIONS.get(hovered);
            Component text = isKnown(minecraft.player, function) ? function.description()
                    : function.rune().lockedName();
            graphics.setTooltipForNextFrame(font.split(text, 180), graphics.mouseX(), graphics.mouseY());
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
