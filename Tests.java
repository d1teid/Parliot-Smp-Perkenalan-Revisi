import id.parliot.core.*;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.*;
import java.util.*;

/** Plain-Java tests of the shared core against a fake server. Run with tests/run.sh. */
public class Tests {
    static int checks, failed;

    static void check(boolean ok, String what) {
        checks++;
        if (!ok) {
            failed++;
            System.out.println("FAIL: " + what);
        }
    }

    static final Pos HOME = new Pos("minecraft:the_nether", 12.5, 70, -8.5, 33, 4);

    static final class Fake implements Platform {
        final Path dir;
        final Map<UUID, PlayerState> players = new LinkedHashMap<>();
        final List<String> commands = new ArrayList<>();
        final List<String> calls = new ArrayList<>();
        boolean failTeleportHome;

        Fake(Path dir) { this.dir = dir; }

        UUID join(String name, String mode, boolean alive, boolean danger) {
            UUID id = UUID.nameUUIDFromBytes(name.getBytes());
            players.put(id, new PlayerState(id, name, HOME, mode, alive, danger));
            return id;
        }

        public void run(String c) { commands.add(c); }
        public List<PlayerState> onlinePlayers() { return List.copyOf(players.values()); }

        public boolean teleport(UUID id, Pos pos) {
            PlayerState p = players.get(id);
            if (p == null || failTeleportHome && pos.equals(HOME)) return false;
            calls.add("tp " + p.name() + " " + pos.dimension());
            players.put(id, new PlayerState(id, p.name(), pos, p.gameMode(), p.alive(), p.inDanger()));
            return true;
        }

        public boolean setGameMode(UUID id, String mode) {
            PlayerState p = players.get(id);
            if (p == null) return false;
            calls.add("gm " + p.name() + " " + mode);
            players.put(id, new PlayerState(id, p.name(), p.pos(), mode, p.alive(), p.inDanger()));
            return true;
        }

        public void detachCamera(UUID id) { calls.add("detach"); }
        public Path dataDir() { return dir.resolve("data"); }
        public Path snapshotDir() { return dir.resolve("pending"); }
        public void log(String m) { calls.add("log " + m); }
    }

    static Path tmp() throws IOException { return Files.createTempDirectory("parliot"); }

    static List<Member> members(int n) throws IOException {
        MemberStore s = new MemberStore(tmp());
        for (int i = 0; i < n; i++) s.add("Member" + i);
        return s.all();
    }

    static void restored(Fake f, UUID id, String mode, String what) {
        PlayerState p = f.players.get(id);
        check(p.gameMode().equals(mode) && p.pos().equals(HOME), what + ": player back in " + mode + " at home");
    }

    static void ticks(Commands c, int n) { for (int i = 0; i < n; i++) c.tick(); }

    public static void main(String[] args) throws IOException {
        storage();
        safety();
        script();
        commands();
        if (args.length > 0) dump(Path.of(args[0]));
        System.out.println(checks + " checks, " + failed + " failed");
        System.exit(failed == 0 ? 0 : 1);
    }

    static void storage() throws IOException {
        Path dir = tmp();
        MemberStore s = new MemberStore(dir);
        for (int i = 0; i < 1000; i++) check(s.add("p" + i), "add " + i);
        check(!s.add("P5"), "duplicate rejected ignoring case");
        check(!s.add("a b") && !s.add("x\"}") && !s.add("seventeen_chars__"), "unsafe names rejected");
        check(s.remove("p0") && !s.remove("p0"), "remove");
        s.move(s.indexOf("p999"), 1);
        MemberStore again = new MemberStore(dir);
        check(again.all().equals(s.all()) && again.all().size() == 999, "1000 members survive a reload");
        check(again.all().get(0).name().equals("p999"), "order is saved");
        Files.writeString(dir.resolve("members.properties"), "count=abc");
        check(new MemberStore(dir).all().isEmpty() && Files.exists(dir.resolve("members.properties.broken")),
                "damaged file is kept as .broken");
    }

    static void safety() throws IOException {
        // Full show from start to the end.
        Fake f = new Fake(tmp());
        UUID steve = f.join("Steve", "survival", true, false);
        UUID ghost = f.join("Ghost", "spectator", false, false);
        Director d = new Director(f);
        MemberStore store = new MemberStore(f.dataDir());
        store.add("Aaa");
        store.add("Bbb");
        store.add("Ccc");
        Commands c = new Commands(store, d);
        List<String> replies = new ArrayList<>();
        c.execute(new String[]{"perkenalan"}, true, 0, 0, replies::add);
        check(!d.running(), "start waits for the tick");
        c.tick();
        check(d.running() && f.players.get(steve).gameMode().equals("spectator"), "viewer becomes spectator");
        check(Files.exists(f.snapshotDir().resolve(steve + ".properties")), "snapshot on disk");
        check(!f.calls.toString().contains("Ghost"), "dead Hardcore player is never touched");
        ticks(c, 20000);
        check(!d.running(), "show ends by itself");
        restored(f, steve, "survival", "normal end");
        check(!Files.exists(f.snapshotDir().resolve(steve + ".properties")), "snapshot removed");
        check(f.commands.contains("tag Steve remove parliot_viewer"), "viewer tag removed");
        check(f.commands.contains("stopsound Steve record"), "music stopped");
        check(f.players.get(ghost).pos().equals(HOME), "ghost not moved");
        int tpHome = f.calls.lastIndexOf("tp Steve " + HOME.dimension());
        check(tpHome >= 0 && f.calls.lastIndexOf("gm Steve survival") > tpHome, "teleport BEFORE survival");

        // Stop in the middle.
        c.execute(new String[]{"perkenalan"}, true, 0, 0, replies::add);
        ticks(c, 200);
        c.execute(new String[]{"stop"}, true, 0, 0, replies::add);
        c.tick();
        check(!d.running(), "stopped");
        restored(f, steve, "survival", "/parliot stop");
        check(f.commands.get(f.commands.size() - 1).startsWith("tag Steve remove"), "cleanup runs");
        check(!d.stop(), "stop twice is harmless");

        // Creative stays creative; danger refuses to start.
        f.join("Steve", "creative", true, false);
        check(d.start(store.all(), 0, 0) == null, "start creative");
        d.stop();
        restored(f, steve, "creative", "creative");
        f.join("Steve", "survival", true, true);
        check(d.start(store.all(), 0, 0) != null && !d.running(), "refuses while falling/burning");
        restored(f, steve, "survival", "refused start");

        // Teleport home fails: must NOT become survival in the sky.
        f.join("Steve", "survival", true, false);
        d.start(store.all(), 0, 0);
        f.failTeleportHome = true;
        d.stop();
        check(f.players.get(steve).gameMode().equals("spectator"), "stays spectator when teleport fails");
        check(Files.exists(f.snapshotDir().resolve(steve + ".properties")), "snapshot kept");
        f.failTeleportHome = false;
        for (int i = 0; i < 700; i++) d.tick();
        restored(f, steve, "survival", "retry later");

        // Quit during the show, then rejoin.
        d.start(store.all(), 0, 0);
        d.playerQuit(steve);
        restored(f, steve, "survival", "quit");
        check(!d.running(), "show stops when last viewer leaves");
        f.players.clear();
        for (int i = 0; i < 40; i++) d.tick();
        f.join("Steve", "survival", true, false);
        for (int i = 0; i < 60; i++) d.tick();
        check(!Files.exists(f.snapshotDir().resolve(steve + ".properties")), "snapshot cleared after rejoin");

        // Crash mid-show: a fresh Director over the same files restores.
        d.start(store.all(), 0, 0);
        Director after = new Director(f);
        for (int i = 0; i < 60; i++) after.tick();
        restored(f, steve, "survival", "crash recovery");

        // World closing.
        Director closing = new Director(f);
        closing.start(store.all(), 0, 0);
        closing.shutdown();
        restored(f, steve, "survival", "shutdown");
        check(d.start(members(1), 0, 0) != null, "needs two members");
    }

    static void script() throws IOException {
        for (int n : new int[]{2, 3, 10, 150, 500}) {
            Script s = new ShowBuilder(members(n), new Random(1)).build(0, 250, 0);
            List<String> all = new ArrayList<>();
            double maxStep = 0;
            int maxAt = 0;
            Shot prev = s.shot(0);
            for (int t = 0; t < s.length(); t++) {
                all.addAll(s.eventsAt(t));
                Shot shot = s.shot(t);
                double step = Math.sqrt(Math.pow(shot.ex() - prev.ex(), 2) + Math.pow(shot.ey() - prev.ey(), 2)
                        + Math.pow(shot.ez() - prev.ez(), 2));
                if (step > maxStep) { maxStep = step; maxAt = t; }
                prev = shot;
            }
            check(maxStep < 3.0, n + " members: camera never jumps (max " + maxStep + " at tick " + maxAt + ")");
            check(all.stream().noneMatch(x -> x.matches("(damage|setblock|fill|clone|effect|gamerule|time|weather) .*")
                    || x.startsWith("summon lightning") || x.startsWith("summon tnt")), "world is never modified");
            check(all.stream().filter(x -> x.startsWith("summon mannequin")).count() == n, "one actor per member");
            List<String> armor = all.stream().filter(x -> x.contains(" armor.")).toList();
            check(armor.size() == 1 && armor.get(0).contains("parliot_a" + (n - 1) + ",")
                    && armor.get(0).endsWith("golden_helmet"), "only the last member gets armor, a gold helmet");
            check(all.stream().anyMatch(x -> x.contains("parliot_a0,") && x.endsWith("minecraft:mace")), "mace");
            check(all.stream().anyMatch(x -> x.contains("parliot_a" + (n - 1) + ",") && x.endsWith("iron_sword")), "sword");
            check(all.stream().anyMatch(x -> x.contains("mainhand stab")), "stab animation");
            check(all.stream().anyMatch(x -> x.contains("gold_block")), "gold block");
            check(all.stream().anyMatch(x -> x.startsWith("summon firework_rocket")), "fireworks");
            Shot end = s.shot(s.length() - 1);
            check(Math.hypot(end.ex(), end.ez()) > 28 && end.ey() > 20, "ending pulls back");
            check(all.stream().filter(x -> x.startsWith("summon block_display")).allMatch(x -> x.contains("block_state:{id:")),
                    "26.3 block state format");
            check(all.stream().anyMatch(x -> x.startsWith("playsound minecraft:music_disc.")), "music plays");
            check(insideWalls(s, all) == 0, n + " members: camera never enters a building");
            System.out.println(n + " members: " + s.length() / 20 + " s, " + all.size() + " commands, max camera step "
                    + String.format("%.2f", maxStep));
        }
    }

    /** Number of ticks after the opening at which the camera sits inside a block of the courtyard. */
    static int insideWalls(Script s, List<String> all) {
        var p = java.util.regex.Pattern.compile("summon block_display (\\S+) (\\S+) (\\S+) .*translation:\\[([-0-9.]+)f,"
                + "([-0-9.]+)f,([-0-9.]+)f\\],scale:\\[([-0-9.]+)f,([-0-9.]+)f,([-0-9.]+)f\\]");
        List<double[]> boxes = new ArrayList<>();
        for (String line : all) {
            var m = p.matcher(line);
            if (!m.find() || line.contains("parliot_gold")) continue;
            double[] v = new double[9];
            for (int i = 0; i < 9; i++) v[i] = Double.parseDouble(m.group(i + 1));
            double x = v[0] + v[3], y = v[1] + v[4] - 250, z = v[2] + v[5];
            boxes.add(new double[]{x, y, z, x + v[6], y + v[7], z + v[8]});
        }
        int bad = 0;
        for (int t = 0; t < s.length(); t++) {
            Shot c = s.shot(t);
            for (double[] b : boxes) {
                if (c.ex() > b[0] && c.ex() < b[3] && c.ey() > b[1] && c.ey() < b[4] && c.ez() > b[2] && c.ez() < b[5]) {
                    bad++;
                    break;
                }
            }
        }
        return bad;
    }

    static void commands() throws IOException {
        Fake f = new Fake(tmp());
        MemberStore store = new MemberStore(f.dataDir());
        Commands c = new Commands(store, new Director(f));
        List<String> out = new ArrayList<>();
        java.util.function.BiConsumer<String, Boolean> run = (line, admin) -> {
            out.clear();
            c.execute(line.split(" "), admin, 0, 0, out::add);
        };
        run.accept("add Alex", false);
        check(store.all().isEmpty(), "non-admin cannot add");
        run.accept("add Alex", true);
        run.accept("add Budi", true);
        run.accept("edit Alex julukan Raja \"Arena\" \\o/", true);
        check(store.all().get(0).title().startsWith("Raja \"Arena\""), "edit title with quotes");
        run.accept("edit Alex item diamond_helmet", true);
        check(store.all().get(0).item().isEmpty(), "armor item rejected");
        run.accept("edit Alex item minecraft:trident", true);
        check(store.all().get(0).item().equals("trident"), "item set");
        run.accept("edit Alex efek pusaran", true);
        run.accept("edit Alex deskripsi Penjaga gerbang", true);
        run.accept("edit Alex urutan 2", true);
        run.accept("edit Alex nama Alexa", true);
        check(store.indexOf("Alexa") == 1, "rename and move");
        run.accept("info Alexa", false);
        check(out.size() == 5, "info for everyone");
        run.accept("list", false);
        check(out.size() == 3 && out.get(2).contains("GOLDEN"), "list marks last member");
        run.accept("remove Budi", true);
        check(store.all().size() == 1, "remove");
        check(c.suggest(new String[]{"p"}).equals(List.of("perkenalan")), "tab completion");
    }

    /** Every distinct command a show can send, for tests/check_commands.py. */
    static void dump(Path file) throws IOException {
        Set<String> all = new LinkedHashSet<>();
        for (int seed = 0; seed < 20; seed++) {
            Script s = new ShowBuilder(members(20), new Random(seed)).build(0, 250, 0);
            for (int t = 0; t < s.length(); t++) all.addAll(s.eventsAt(t));
        }
        Fake f = new Fake(tmp());
        f.join("Steve", "survival", true, false);
        Director d = new Director(f);
        d.start(members(3), 0, 0);
        for (int i = 0; i < 100; i++) d.tick();
        d.stop();
        all.addAll(f.commands);
        try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(file))) {
            all.forEach(w::println);
        }
    }
}
