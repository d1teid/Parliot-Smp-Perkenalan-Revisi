package id.parliot.core;

/** item "" = random every show; style "" = automatic, unique by position in the list. */
public record Member(String name, String title, String bio, String item, String style) {
    static Member named(String name) {
        return new Member(name, "Warga Kerajaan", "", "", "");
    }

    Member withName(String v) { return new Member(v, title, bio, item, style); }
    Member withTitle(String v) { return new Member(name, v, bio, item, style); }
    Member withBio(String v) { return new Member(name, title, v, item, style); }
    Member withItem(String v) { return new Member(name, title, bio, v, style); }
    Member withStyle(String v) { return new Member(name, title, bio, item, v); }
}
