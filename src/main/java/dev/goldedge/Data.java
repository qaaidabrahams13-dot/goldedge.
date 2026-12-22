package dev.goldedge;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Saved settings, payment history and the maths on top of them. */
public class Data {
    public static class Payment {
        public String player;
        public double amount;
        public boolean incoming;
        public long time;
    }

    public static class Totals {
        public String player;
        public double in, out;
        public double net() { return in - out; }
    }

    public boolean tracking = true;
    public boolean hud = true;
    public int hudCorner = 0;
    public double confirmAbove = 10_000_000;   // 0 = off
    public double lossLimit = 0;               // 0 = off
    public int streakAlert = 5;                // 0 = off
    public double rakebackPercent = 5;
    public long sessionStart = System.currentTimeMillis();
    public List<Payment> payments = new ArrayList<>();

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("goldedge.json");

    // Anchored to the start of the line so player chat ("Bob: Al paid you $1B") is ignored.
    private static final Pattern IN = Pattern.compile("^(\\.?\\w{2,16}) paid you \\$ ?([\\d,.]+) ?([KMBT]?)\\.?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern OUT = Pattern.compile("^You paid (\\.?\\w{2,16}) \\$ ?([\\d,.]+) ?([KMBT]?)\\.?$", Pattern.CASE_INSENSITIVE);

    public static Data load() {
        if (!Files.exists(FILE)) return new Data();
        try {
            Data d = GSON.fromJson(Files.readString(FILE), Data.class);
            return d != null ? d : new Data();
        } catch (Exception e) {
            try { Files.copy(FILE, FILE.resolveSibling("goldedge.broken-" + System.currentTimeMillis() + ".json")); }
            catch (IOException ignored) {}
            return new Data();
        }
    }

    public void save() {
        try { Files.writeString(FILE, GSON.toJson(this)); }
        catch (IOException e) { System.err.println("[GoldEdge] Could not save: " + e); }
    }

    public Payment parse(String line) {
        Matcher m = IN.matcher(line.trim());
        boolean incoming = m.matches();
        if (!incoming) {
            m = OUT.matcher(line.trim());
            if (!m.matches()) return null;
        }
        double amount = amount(m.group(2) + m.group(3));
        if (amount <= 0) return null;
        Payment p = new Payment();
        p.player = m.group(1);
        p.amount = amount;
        p.incoming = incoming;
        p.time = System.currentTimeMillis();
        return p;
    }

    /** "1.5m" -> 1500000. Returns -1 if it is not a number. */
    public static double amount(String text) {
        String s = text.trim().toUpperCase(Locale.ROOT).replace(",", "").replace("$", "");
        if (s.isEmpty()) return -1;
        double mult = switch (s.charAt(s.length() - 1)) {
            case 'K' -> 1e3;
            case 'M' -> 1e6;
            case 'B' -> 1e9;
            case 'T' -> 1e12;
            default -> 1;
        };
        if (mult > 1) s = s.substring(0, s.length() - 1);
        try {
            double v = Double.parseDouble(s) * mult;
            return Double.isFinite(v) ? v : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public static String money(double v) {
        String sign = v < 0 ? "-" : "";
        double a = Math.abs(v);
        String[] units = {"", "K", "M", "B", "T"};
        int i = 0;
        while (a >= 1000 && i < units.length - 1) { a /= 1000; i++; }
        String n = String.format(Locale.ROOT, "%.2f", a).replaceAll("\\.?0+$", "");
        return sign + "$" + n + units[i];
    }

    public List<Payment> session() {
        return payments.stream().filter(p -> p.time >= sessionStart).toList();
    }

    public double net() {
        return session().stream().mapToDouble(p -> p.incoming ? p.amount : -p.amount).sum();
    }

    /** Payments sent in a row with nothing received in between. */
    public int streak() {
        List<Payment> s = session();
        int n = 0;
        for (int i = s.size() - 1; i >= 0 && !s.get(i).incoming; i--) n++;
        return n;
    }

    public List<Totals> players() {
        Map<String, Totals> map = new HashMap<>();
        for (Payment p : session()) {
            Totals t = map.computeIfAbsent(p.player, k -> new Totals());
            t.player = p.player;
            if (p.incoming) t.in += p.amount; else t.out += p.amount;
        }
        return map.values().stream().sorted(Comparator.comparingDouble((Totals t) -> t.in + t.out).reversed()).toList();
    }

    public Path exportCsv() throws IOException {
        Path out = FILE.resolveSibling("goldedge-export.csv");
        StringBuilder sb = new StringBuilder("time,direction,player,amount\n");
        for (Payment p : payments) {
            sb.append(java.time.Instant.ofEpochMilli(p.time)).append(',')
              .append(p.incoming ? "received" : "sent").append(',')
              .append(p.player).append(',')
              .append(String.format(Locale.ROOT, "%.2f", p.amount)).append('\n');
        }
        Files.writeString(out, sb.toString());
        return out;
    }
}
