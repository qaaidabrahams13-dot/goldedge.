package dev.goldedge;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import import java.util.List;

public class Dashboard extends Screen {
    private static final int W = 320, H = 210;
    private static int tab = 0;
    private int page = 0;
    private int left, top;
    private EditBox search;
    private String query = "";

    Dashboard() { super(Component.literal("GoldEdge")); }

    @Override
    protected void init() {
        Data d = GoldEdge.data;
        left = (width - W) / 2;
        top = (height - H) / 2;
        search = null;
        String[] tabs = {"Overview", "Players", "Settings"};
        for (int i = 0; i < tabs.length; i++) {
            int t = i;
            addRenderableWidget(new Theme.Button(left + 10 + i * 102, top + 24, 96, tabs[i], tab == i, () -> {
                tab = t;
                page = 0;
                rebuildWidgets();
            }));
        }

        if (tab == 0) {
            addRenderableWidget(new Theme.Button(left + 10, top + H - 26, 147, "New session", false, () -> {
                d.sessionStart = System.currentTimeMillis();
                d.save();
            }));
            addRenderableWidget(new Theme.Button(left + 163, top + H - 26, 147, "Export CSV", false, () -> {
                try { GoldEdge.say("Saved " + d.exportCsv(), Theme.GREEN); }
                catch (Exception e) { GoldEdge.say("Export failed: " + e.getMessage(), Theme.RED); }
                onClose();
            }));
        } else if (tab == 1) {
            search = new EditBox(font, left + 10, top + 48, 190, 16, Component.literal("Search"));
            search.setValue(query);
            search.setHint(Component.literal("Search player..."));
            search.setResponder(s -> { query = s; page = 0; });
            addRenderableWidget(search);
            addRenderableWidget(new Theme.Button(left + 206, top + 47, 50, "<", false, () -> page = Math.max(0, page - 1)));
            addRenderableWidget(new Theme.Button(left + 260, top + 47, 50, ">", false, () -> page++));
        } else {
            row(0, "Tracking: " + onOff(d.tracking), () -> d.tracking = !d.tracking);
            row(1, "HUD: " + onOff(d.hud), () -> d.hud = !d.hud);
            String[] corners = {"Top left", "Top right", "Bottom left", "Bottom right"};
            row(2, "HUD position: " + corners[d.hudCorner], () -> d.hudCorner = (d.hudCorner + 1) % 4);
            row(3, "Confirm payments from: " + amountLabel(d.confirmAbove),
                    () -> d.confirmAbove = next(d.confirmAbove, 0, 1e6, 1e7, 1e8, 1e9));
            row(4, "Session loss limit: " + amountLabel(d.lossLimit),
                    () -> d.lossLimit = next(d.lossLimit, 0, 1e6, 1e7, 1e8, 1e9));
            row(5, "Break reminder after: " + (d.streakAlert == 0 ? "Off" : d.streakAlert + " sends"),
                    () -> d.streakAlert = (int) next(d.streakAlert, 0, 3, 5, 10));
            row(6, "Rakeback: " + d.rakebackPercent + "%",
                    () -> d.rakebackPercent = next(d.rakebackPercent, 0, 1, 2.5, 5, 10));
        }
    }

    private void row(int i, String label, Runnable change) {
        addRenderableWidget(new Theme.Button(left + 10, top + 48 + i * 22, W - 20, label, false, () -> {
            change.run();
            GoldEdge.data.save();
            rebuildWidgets();
        }));
    }

    private static String onOff(boolean b) { return b ? "On" : "Off"; }
    private static String amountLabel(double v) { return v == 0 ? "Off" : Data.money(v); }

    private static double next(double current, double... options) {
        for (double o : options) if (o > current) return o;
        return options[0];
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor c, int mouseX, int mouseY, float delta) {
        c.fill(left, top, left + W, top + H, Theme.BG);
        c.fill(left, top, left + W, top + 2, Theme.GOLD);
        c.text(font, "GOLDEDGE", left + 10, top + 10, Theme.GOLD);
        super.extractRenderState(c, mouseX, mouseY, delta);
        if (tab == 0) overview(c);
        else if (tab == 1) players(c);
    }

    private void overview(GuiGraphicsExtractor c) {
        Data d = GoldEdge.data;
        List<Data.Payment> s = d.session();
        double in = s.stream().filter(p -> p.incoming).mapToDouble(p -> p.amount).sum();
        double out = s.stream().filter(p -> !p.incoming).mapToDouble(p -> p.amount).sum();
        card(c, 0, "RECEIVED", Data.money(in), Theme.GREEN);
        card(c, 1, "SENT", Data.money(out), Theme.RED);
        card(c, 2, "NET", Data.money(in - out), in >= out ? Theme.GREEN : Theme.RED);

        // Running-total graph with a zero line in the middle.
        int gx = left + 10, gy = top + 86, gw = W - 20, gh = 92;
        c.fill(gx, gy, gx + gw, gy + gh, Theme.CARD);
        int mid = gy + gh / 2;
        c.fill(gx, mid, gx + gw, mid + 1, 0xFF44445A);
        if (s.isEmpty()) {
            c.centeredText(font, "No payments yet this session", left + W / 2, mid - 14, Theme.GREY);
            return;
        }
        double[] totals = new double[s.size()];
        double run = 0, max = 1;
        for (int i = 0; i < s.size(); i++) {
            run += s.get(i).incoming ? s.get(i).amount : -s.get(i).amount;
            totals[i] = run;
            max = Math.max(max, Math.abs(run));
        }
        int bars = Math.min(gw, totals.length);
        for (int i = 0; i < bars; i++) {
            double v = totals[(int) ((i + 1L) * totals.length / bars) - 1];
            int x1 = gx + i * gw / bars, x2 = gx + (i + 1) * gw / bars;
            int y = mid - (int) (v / max * (gh / 2 - 4));
            c.fill(x1, Math.min(y, mid), Math.max(x1 + 1, x2 - 1), Math.max(y, mid) + 1, v >= 0 ? Theme.GREEN : Theme.RED);
        }
    }

    private void card(GuiGraphicsExtractor c, int i, String title, String value, int color) {
        int x = left + 10 + i * 102, y = top + 48;
        c.fill(x, y, x + 96, y + 32, Theme.CARD);
        c.text(font, title, x + 6, y + 5, Theme.GREY);
        c.text(font, value, x + 6, y + 18, color);
    }

    private void players(GuiGraphicsExtractor c) {
        Data d = GoldEdge.data;
        List<Data.Totals> list = d.players().stream()
                .filter(t -> t.player.toLowerCase().contains(query.toLowerCase())).toList();
        int perPage = 6;
        page = Math.min(page, Math.max(0, (list.size() - 1) / perPage));
        int y = top + 70;
        c.text(font, "PLAYER", left + 14, y, Theme.GREY);
        c.text(font, "GOT", left + 120, y, Theme.GREY);
        c.text(font, "SENT", left + 185, y, Theme.GREY);
        c.text(font, "RAKEBACK", left + 250, y, Theme.GREY);
        y += 12;
        for (int i = page * perPage; i < Math.min(list.size(), (page + 1) * perPage); i++) {
            Data.Totals t = list.get(i);
            c.fill(left + 10, y, left + W - 10, y + 18, Theme.CARD);
            c.text(font, t.player, left + 14, y + 5, Theme.WHITE);
            c.text(font, Data.money(t.in), left + 120, y + 5, Theme.GREEN);
            c.text(font, Data.money(t.out), left + 185, y + 5, Theme.RED);
            c.text(font, Data.money(t.in * d.rakebackPercent / 100), left + 250, y + 5, Theme.GOLD);
            y += 20;
        }
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
