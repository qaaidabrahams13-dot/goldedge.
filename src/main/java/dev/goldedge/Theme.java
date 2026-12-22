package dev.goldedge;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Colours and the custom flat button. */
public final class Theme {
    static final int BG = 0xF0101018, CARD = 0xFF1B1B28, HOVER = 0xFF2A2A3D;
    static final int GOLD = 0xFFFFC857, GREEN = 0xFF4ADE80, RED = 0xFFF87171;
    static final int WHITE = 0xFFFFFFFF, GREY = 0xFF9A9AB0;

    static class Button extends AbstractWidget {
        private final Runnable action;
        private final boolean selected;

        Button(int x, int y, int w, String label, boolean selected, Runnable action) {
            super(x, y, w, 18, Component.literal(label));
            this.selected = selected;
            this.action = action;
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor c, int mouseX, int mouseY, float delta) {
            c.fill(getX(), getY(), getX() + width, getY() + height, isHovered() ? HOVER : CARD);
            if (selected) c.fill(getX(), getY() + height - 2, getX() + width, getY() + height, GOLD);
            c.centeredText(Minecraft.getInstance().font, getMessage(),
                    getX() + width / 2, getY() + 5, selected ? GOLD : WHITE);
        }

        @Override
        public void onClick(MouseButtonEvent event, boolean doubleClick) { action.run(); }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
    }
}
