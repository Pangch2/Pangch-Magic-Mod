package pangch.pangchMagicMod.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import pangch.pangchMagicMod.PangchMagicMod;
import pangch.pangchMagicMod.spell.Growth;
import pangch.pangchMagicMod.spell.Rune;

import java.util.List;
import java.util.Map;

/** 마법에 든 룬마다 읊을 구절을 직접 쓰는 화면. 쓴 구절은 제작 화면에서 마법서에 적을 때 함께 저장된다. */
final class ChantScreen extends Screen {

    private static final int TOP = 24;
    private static final int ROW = 24;

    private final Screen parent;
    /** 마법에 든 룬의 종류. 같은 룬은 같은 구절을 읊는다. */
    private final List<Rune> runes;
    private final Map<Rune, String> phrases;

    ChantScreen(Screen parent, List<Rune> spell, Map<Rune, String> phrases) {
        super(Component.translatable("gui.pangch-magic-mod.chant"));
        this.parent = parent;
        this.runes = spell.stream().distinct().toList();
        this.phrases = phrases;
    }

    @Override
    protected void init() {
        for (int i = 0; i < runes.size(); i++) {
            Rune rune = runes.get(i);
            EditBox box = new EditBox(font, x(i) + 20, y(i), columnWidth() - 24, 18, rune.displayName());
            box.setMaxLength(Rune.MAX_PHRASE_LENGTH);
            box.setValue(phrases.getOrDefault(rune, ""));
            boolean editable = Growth.canRephrase(minecraft.player, rune);
            box.setEditable(editable);
            box.setHint(editable ? rune.phrase(false).plainCopy() : Component.translatable("gui.pangch-magic-mod.unfamiliar_rune", Growth.FAMILIAR_USES));
            box.setResponder(phrase -> {
                if (phrase.isBlank()) phrases.remove(rune);
                else phrases.put(rune, phrase);
            });
            addRenderableWidget(box);
        }
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(width / 2 - 75, y(runes.size() + 1), 150, 20).build());
    }

    private int columnWidth() {
        return Math.min(210, width / 2 - 4);
    }

    private int x(int index) {
        return width / 2 + (index % 2 - 1) * columnWidth();
    }

    private static int y(int index) {
        return TOP + index / 2 * ROW;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        graphics.centeredText(font, title, width / 2, 8, 0xFFFFFFFF);
        for (int i = 0; i < runes.size(); i++) {
            graphics.blitSprite(GuiPipeline.TEXTURED, PangchMagicMod.id("rune/" + runes.get(i).getSerializedName()), x(i), y(i) + 1, 16, 16);
        }
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
