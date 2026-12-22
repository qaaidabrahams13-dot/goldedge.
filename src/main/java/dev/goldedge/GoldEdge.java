package dev.goldedge;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class GoldEdge implements ClientModInitializer {
    public static Data data;
    private static String pendingCommand;
    private static boolean bypass;

    @Override
    public void onInitializeClient() {
        data = Data.load();

        KeyMapping open = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.goldedge.open", InputConstants.Type.KEYBOARD, InputConstants.KEY_G,
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath("goldedge", "main"))));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (open.consumeClick()) client.gui.setScreen(new Dashboard());
            // Opened a tick later, so closing the chat box does not close it again.
            if (pendingCommand != null) {
                client.gui.setScreen(new ConfirmPay(pendingCommand));
                pendingCommand = null;
            }
        });

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (overlay || !data.tracking || !onDonut()) return;
            Data.Payment p = data.parse(message.getString().replaceAll("§.", ""));
            if (p == null) return;
            data.payments.add(p);
            data.save();
            warn(p);
        });

        ClientSendMessageEvents.ALLOW_COMMAND.register(command -> {
            if (bypass || !onDonut()) return true;
            String[] a = command.trim().split("\\s+");
            if (a.length != 3 || !a[0].equalsIgnoreCase("pay")) return true;
            double amount = Data.amount(a[2]);
            if (amount <= 0) return true;
            if (data.lossLimit > 0 && amount - data.net() > data.lossLimit) {
                say("Blocked: that payment would pass your loss limit of " + Data.money(data.lossLimit) + ".", Theme.RED);
                return false;
            }
            if (data.confirmAbove > 0 && amount >= data.confirmAbove) {
                pendingCommand = command;
                return false;
            }
            return true;
        });

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("goldedge", "hud"), (context, tick) -> drawHud(context));
    }

    static void sendConfirmed(String command) {
        Minecraft client = Minecraft.getInstance();
        if (client.getConnection() == null) return;
        bypass = true;
        try { client.getConnection().sendCommand(command); }
        finally { bypass = false; }
    }

    private static boolean onDonut() {
        var server = Minecraft.getInstance().getCurrentServer();
        return server != null && server.ip.toLowerCase().contains("donutsmp");
    }

    static void say(String text, int color) {
        var player = Minecraft.getInstance().player;
        if (player != null) player.sendSystemMessage(Component.literal("[GoldEdge] " + text).withColor(color & 0xFFFFFF));
    }

    private static void warn(Data.Payment p) {
        if (!p.incoming && data.streakAlert > 0 && data.streak() == data.streakAlert) {
            say(data.streakAlert + " payments in a row with nothing back. Good time for a break.", Theme.GOLD);
        }
    }

    private static void drawHud(GuiGraphicsExtractor context) {
        Minecraft client = Minecraft.getInstance();
        if (!data.hud || client.gui.hud.isHidden() || !onDonut()) return;
        double net = data.net();
        int w = 112, h = 34;
        int x = data.hudCorner % 2 == 0 ? 6 : context.guiWidth() - w - 6;
        int y = data.hudCorner < 2 ? 6 : context.guiHeight() - h - 6;
        int color = net >= 0 ? Theme.GREEN : Theme.RED;
        context.fill(x, y, x + w, y + h, 0xC0101018);
        context.fill(x, y, x + 3, y + h, color);
        context.text(client.font, "SESSION", x + 9, y + 6, Theme.GOLD);
        context.text(client.font, (net > 0 ? "+" : "") + Data.money(net), x + 9, y + 19, color);
    }
}
