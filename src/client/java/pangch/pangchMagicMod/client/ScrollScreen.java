package pangch.pangchMagicMod.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.FittingMultiLineTextWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import pangch.pangchMagicMod.craft.ScrollItem;
import pangch.pangchMagicMod.craft.SpellBookItem;
import pangch.pangchMagicMod.craft.SpellTableMenu;
import pangch.pangchMagicMod.spell.CraftMethod;
import pangch.pangchMagicMod.spell.Growth;
import pangch.pangchMagicMod.spell.Rune;

import java.util.List;
import java.util.function.Supplier;

/** 제작대에 펼친 스크롤. 담긴 마법의 룬을 보여 주고, 경지가 높으면 노드와 코드로도 보여 준다. */
final class ScrollScreen extends AbstractContainerScreen<SpellTableMenu> {

    private final ItemStack scroll;
    /** 계열색은 종이 위에서 읽기 어려워 글자만 쓴다. */
    private final Component name;
    private final List<Rune> runes;
    private final OpenBook pages = new OpenBook();

    ScrollScreen(SpellTableMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, OpenBook.WIDTH, OpenBook.HEIGHT);
        scroll = SpellTableMenu.laid(inventory.player);
        name = Component.literal(scroll.getHoverName().getString());
        runes = ScrollItem.runes(scroll);
        pages.start(OpenBook.Turn.OPEN);
    }

    @Override
    protected void init() {
        super.init();
        pages.center(width, height);
        Component text = Component.empty().append(name).append("\n\n").append(SpellBookItem.describe(runes));
        addRenderableWidget(paper(pages.x + OpenBook.RIGHT - 4, pages.y + OpenBook.TOP - 4, OpenBook.COLUMN + 8, OpenBook.FOOT - OpenBook.TOP, text, font));
        addView(OpenBook.LEFT, CraftMethod.NODE, () -> new NodeScreen(this, name, ScrollItem.nodes(scroll)));
        addView(OpenBook.RIGHT, CraftMethod.TEXT, () -> new ScrollCodeScreen(this, name, ScrollItem.code(scroll)));
    }

    /** 아직 읽을 수 없는 방식의 단추에는 필요한 경지가 적힌다. */
    private void addView(int column, CraftMethod method, Supplier<Screen> view) {
        boolean readable = Growth.canRead(minecraft.player, method);
        Component label = readable ? Component.translatable("gui.pangch-magic-mod.view_method", method.displayName())
                : Component.translatable("gui.pangch-magic-mod.view_locked", method.displayName(), Growth.neededPrecision(method));
        addRenderableWidget(MagicButton.foot(pages, column, label, button -> minecraft.gui.setScreen(view.get()))).active = readable;
    }

    /** 종이에 쓴 글. 넘치면 굴려서 읽는다. */
    static FittingMultiLineTextWidget paper(int x, int y, int width, int height, Component text, Font font) {
        return new FittingMultiLineTextWidget(x, y, width, height, text.copy().withStyle(style -> style.withColor(OpenBook.INK).withoutShadow()), font) {
            @Override
            protected void extractBackground(GuiGraphicsExtractor graphics) {
            }
        };
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        pages.drawPages(graphics);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        pages.begin(graphics);
        MagicCircle.draw(graphics, runes, leftPos + OpenBook.LEFT + OpenBook.COLUMN / 2f, topPos + 94, 56, minecraft.level.getGameTime() + graphics.partialTicks(), runes.size(), 0);
        super.extractRenderState(graphics);
        pages.end(graphics);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics) {
        OpenBook.drawTitle(graphics, font, title, OpenBook.LEFT + OpenBook.COLUMN / 2);
    }
}
