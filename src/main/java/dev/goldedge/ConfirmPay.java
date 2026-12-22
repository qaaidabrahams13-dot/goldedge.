package dev.goldedge;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class ConfirmPay extends Screen {
    private final String command;

    ConfirmPay(String command) {
        super(Component.literal("Confirm payment"));
        this.command = command;
    }

    @Override
    protected void init() {
        int cx = width / 2, y = height / 2 + 12;
        addRenderableWidget(new Theme.Button(cx - 104, y, 100, "Cancel", false, this::onClose));
        addRenderableWidget(new Theme.Button(cx + 4, y, 100, "Send it", true, () -> {
            onClose();
            GoldEdge.sendConfirmed(command);
        }));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor c, int mouseX, int mouseY, float delta) {
        String[] a = command.trim().split("\\s+");
        int cx = width / 2, cy = height / 2;
        c.fill(cx - 120, cy - 50, cx + 120, cy + 42, Theme.BG);
        c.fill(cx - 120, cy - 50, cx + 120, cy - 48, Theme.GOLD);
        c.centeredText(font, "Send " + Data.money(Data.amount(a[2])) + " to " + a[1] + "?", cx, cy - 28, Theme.WHITE);
        c.centeredText(font, "Check the name and amount.", cx, cy - 12, Theme.GREY);
        super.extractRenderState(c, mouseX, mouseY, delta);
    }
}
