package id.parliot.core;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** The whole /parliot command, identical on both platforms. */
public final class Commands {
    private static final List<String> ADMIN = List.of("perkenalan", "add", "remove", "stop", "edit");
    private static final List<String> SUB = List.of("perkenalan", "list", "add", "remove", "stop", "info", "edit");
    private static final List<String> FIELDS = List.of("nama", "julukan", "deskripsi", "item", "efek", "urutan");

    private final MemberStore store;
    private final Director director;
    private Runnable pending;

    public Commands(MemberStore store, Director director) {
        this.store = store;
        this.director = director;
    }

    /**
     * @param x arena centre, normally where the sender stands
     * @param reply may be called later: starting and stopping wait for the next tick
     */
    public void execute(String[] args, boolean admin, double x, double z, Consumer<String> reply) {
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (!SUB.contains(sub)) {
            reply.accept("/parliot perkenalan | list | add <nama> | remove <nama> | stop | info <nama> | edit <nama> <field> <isi>");
            return;
        }
        if (ADMIN.contains(sub) && !admin) {
            reply.accept("Kamu tidak punya izin untuk itu.");
            return;
        }
        try {
            switch (sub) {
                case "perkenalan" -> pending = () -> {
                    String error = director.start(store.all(), x, z);
                    reply.accept(error == null ? "Perkenalan PARLIOT SMP dimulai!" : error);
                };
                case "stop" -> pending = () -> reply.accept(director.stop()
                        ? "Acara dihentikan. Semua pemain dikembalikan." : "Tidak ada acara yang berjalan.");
                case "list" -> list(reply);
                case "add" -> {
                    if (args.length != 2) reply.accept("/parliot add <nama>");
                    else if (!Text.validName(args[1])) reply.accept("Nama: 1-16 huruf, angka, atau garis bawah.");
                    else reply.accept(store.add(args[1]) ? args[1] + " ditambahkan." : args[1] + " sudah terdaftar.");
                }
                case "remove" -> {
                    if (args.length != 2) reply.accept("/parliot remove <nama>");
                    else reply.accept(store.remove(args[1]) ? args[1] + " dihapus." : "Member tidak ditemukan.");
                }
                case "info" -> info(args, reply);
                default -> edit(args, reply);
            }
        } catch (IOException e) {
            reply.accept("Gagal menyimpan data: " + e.getMessage());
        }
    }

    /** Call once per server tick, outside command execution. */
    public void tick() {
        Runnable r = pending;
        pending = null;
        if (r != null) r.run();
        director.tick();
    }

    private void list(Consumer<String> reply) {
        List<Member> all = store.all();
        reply.accept("Member PARLIOT SMP (" + all.size() + "):");
        for (int i = 0; i < all.size(); i++) {
            String role = all.size() > 1 && i == 0 ? "  [Mace]"
                    : all.size() > 1 && i == all.size() - 1 ? "  [THE GOLDEN EXECUTION]" : "";
            reply.accept((i + 1) + ". " + all.get(i).name() + " - " + all.get(i).title() + role);
        }
    }

    private void info(String[] args, Consumer<String> reply) {
        int i = args.length == 2 ? store.indexOf(args[1]) : -1;
        if (i < 0) {
            reply.accept(args.length == 2 ? "Member tidak ditemukan." : "/parliot info <nama>");
            return;
        }
        Member m = store.all().get(i);
        reply.accept(m.name() + " (urutan " + (i + 1) + ")");
        reply.accept("Julukan: " + m.title());
        reply.accept("Deskripsi: " + (m.bio().isEmpty() ? "-" : m.bio()));
        reply.accept("Item: " + (m.item().isEmpty() ? "acak" : m.item()));
        reply.accept("Efek: " + (m.style().isEmpty() ? "otomatis" : m.style()));
    }

    private void edit(String[] args, Consumer<String> reply) throws IOException {
        int i = args.length >= 2 ? store.indexOf(args[1]) : -1;
        String field = args.length >= 3 ? args[2].toLowerCase(Locale.ROOT) : "";
        if (i < 0 || args.length < 4 || !FIELDS.contains(field)) {
            reply.accept(args.length >= 2 && i < 0 ? "Member tidak ditemukan."
                    : "/parliot edit <nama> <" + String.join("|", FIELDS) + "> <isi>");
            return;
        }
        Member m = store.all().get(i);
        String value = String.join(" ", List.of(args).subList(3, args.length));
        String low = value.toLowerCase(Locale.ROOT);
        switch (field) {
            case "nama" -> {
                int other = store.indexOf(value);
                if (!Text.validName(value) || other >= 0 && other != i) {
                    reply.accept("Nama tidak valid atau sudah dipakai.");
                    return;
                }
                store.replace(i, m.withName(value));
            }
            case "julukan" -> store.replace(i, m.withTitle(Text.clean(value, 48)));
            case "deskripsi" -> store.replace(i, m.withBio(Text.clean(value, 200)));
            case "item" -> {
                String item = low.equals("acak") ? "" : Text.heldItem(value);
                if (item == null) {
                    reply.accept("Item tidak dikenal, atau berupa armor (tidak diizinkan).");
                    return;
                }
                store.replace(i, m.withItem(item));
            }
            case "efek" -> {
                if (!low.equals("otomatis") && !ShowBuilder.STYLES.contains(low)) {
                    reply.accept("Efek: otomatis, " + String.join(", ", ShowBuilder.STYLES));
                    return;
                }
                store.replace(i, m.withStyle(low.equals("otomatis") ? "" : low));
            }
            default -> {
                try {
                    store.move(i, Integer.parseInt(value));
                } catch (NumberFormatException e) {
                    reply.accept("Urutan harus angka.");
                    return;
                }
            }
        }
        reply.accept("Data diperbarui.");
    }

    /** Tab completion for the word currently being typed (the last element). */
    public List<String> suggest(String[] args) {
        List<String> options = new ArrayList<>();
        if (args.length == 1) options.addAll(SUB);
        else if (args.length == 2 && List.of("remove", "info", "edit").contains(args[0].toLowerCase(Locale.ROOT))) {
            store.all().forEach(m -> options.add(m.name()));
        } else if (args.length == 3 && args[0].equalsIgnoreCase("edit")) options.addAll(FIELDS);
        else if (args.length == 4 && args[2].equalsIgnoreCase("efek")) {
            options.addAll(ShowBuilder.STYLES);
            options.add("otomatis");
        }
        String typed = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        return options.stream().filter(o -> o.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
    }
}
