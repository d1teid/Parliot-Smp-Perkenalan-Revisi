package id.parliot.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/** Ordered member list, unlimited size, saved after every change. The last entry gets THE GOLDEN EXECUTION. */
public final class MemberStore {
    private final Path file;
    private final List<Member> members = new ArrayList<>();

    public MemberStore(Path dir) throws IOException {
        file = dir.resolve("members.properties");
        if (!Files.exists(file)) return;
        try {
            Properties p = Atomic.read(file);
            int count = Integer.parseInt(p.getProperty("count", "0"));
            for (int i = 0; i < count; i++) {
                String k = "member." + i + ".";
                String name = p.getProperty(k + "name", "");
                if (!Text.validName(name)) continue;
                members.add(new Member(name, p.getProperty(k + "title", ""), p.getProperty(k + "bio", ""),
                        p.getProperty(k + "item", ""), p.getProperty(k + "style", "")));
            }
        } catch (IllegalArgumentException e) {
            // Keep the damaged file for the owner instead of silently overwriting it.
            Files.copy(file, dir.resolve("members.properties.broken"), StandardCopyOption.REPLACE_EXISTING);
            members.clear();
        }
    }

    public List<Member> all() {
        return List.copyOf(members);
    }

    public int indexOf(String name) {
        for (int i = 0; i < members.size(); i++) {
            if (members.get(i).name().equalsIgnoreCase(name)) return i;
        }
        return -1;
    }

    public boolean add(String name) throws IOException {
        if (!Text.validName(name) || indexOf(name) >= 0) return false;
        members.add(Member.named(name));
        save();
        return true;
    }

    public boolean remove(String name) throws IOException {
        int i = indexOf(name);
        if (i < 0) return false;
        members.remove(i);
        save();
        return true;
    }

    public void replace(int index, Member member) throws IOException {
        members.set(index, member);
        save();
    }

    /** position is 1-based and clamped to the list. */
    public void move(int index, int position) throws IOException {
        Member m = members.remove(index);
        members.add(Math.max(0, Math.min(members.size(), position - 1)), m);
        save();
    }

    private void save() throws IOException {
        Properties p = new Properties();
        p.setProperty("count", Integer.toString(members.size()));
        for (int i = 0; i < members.size(); i++) {
            Member m = members.get(i);
            String k = "member." + i + ".";
            p.setProperty(k + "name", m.name());
            p.setProperty(k + "title", m.title());
            p.setProperty(k + "bio", m.bio());
            p.setProperty(k + "item", m.item());
            p.setProperty(k + "style", m.style());
        }
        Atomic.write(file, p);
    }
}
