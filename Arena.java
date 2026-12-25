package id.parliot.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A small castle courtyard made only of block display entities. No block in the world is ever placed
 * or broken, so removing the entities removes every trace.
 */
final class Arena {
    static final String TAG = "parliot_show";

    static List<String> build(Script s) {
        List<String> out = new ArrayList<>();
        // Cobbled floor, a bright centre and a red carpet from the keep to the gate.
        for (int x = -12; x <= 12; x += 3) {
            for (int z = -12; z <= 12; z += 3) {
                boolean edge = Math.abs(x) == 12 || Math.abs(z) == 12;
                String block = edge ? "mossy_stone_bricks" : Math.hypot(x, z) < 5 ? "smooth_stone" : "stone_bricks";
                out.add(box(s, x, -0.5, z, 3, 0.5, 3, block, 12));
            }
            out.add(box(s, 0, 0, x, 2, 0.05, 3, "red_wool", 12));
        }
        // Walls with battlements. The keep closes the north side, the gate opens the south.
        for (int i = -12; i <= 12; i += 3) {
            wall(s, out, -13.5, i, 1, 3);
            wall(s, out, 13.5, i, 1, 3);
            if (Math.abs(i) > 6) wall(s, out, i, -13.5, 3, 1);
            if (i != 0) wall(s, out, i, 13.5, 3, 1);
        }
        out.add(box(s, 0, 4, 13.5, 3, 1.2, 1.2, "chiseled_stone_bricks", 10));
        for (int x : new int[]{-14, 14}) {
            for (int z : new int[]{-14, 14}) tower(s, out, x, z, 3, 10);
        }
        // The keep.
        out.add(box(s, 0, 0, -16, 13, 11, 5, "stone_bricks", 10));
        for (int x = -6; x <= 6; x += 3) out.add(box(s, x, 11, -14, 1.2, 1, 1, "stone_bricks", 10));
        tower(s, out, -7.5, -15.5, 3.5, 14);
        tower(s, out, 7.5, -15.5, 3.5, 14);
        out.add(box(s, 0, 0, -13.45, 3.6, 4.6, 0.2, "chiseled_stone_bricks", 12));
        out.add(box(s, 0, 0, -13.35, 2.8, 4, 0.2, "dark_oak_planks", 11));
        for (int x : new int[]{-4, 0, 4}) out.add(box(s, x, 7, -13.45, 1, 1.8, 0.2, "glowstone", 15));
        // Green and yellow banners, lamp posts.
        for (int z : new int[]{-7, 0, 7}) {
            String colour = z == 0 ? "yellow_wool" : "lime_wool";
            out.add(box(s, -12.9, 1.2, z, 0.15, 3.2, 1.6, colour, 14));
            out.add(box(s, 12.9, 1.2, z, 0.15, 3.2, 1.6, colour, 14));
        }
        for (int x : new int[]{-11, 11}) {
            for (int z : new int[]{-11, 11}) {
                out.add(box(s, x, 0, z, 0.3, 2.5, 0.3, "dark_oak_log", 10));
                out.add(box(s, x, 2.5, z, 0.7, 0.7, 0.7, "shroomlight", 15));
            }
        }
        return out;
    }

    private static void wall(Script s, List<String> out, double x, double z, double w, double d) {
        out.add(box(s, x, 0, z, w, 5, d, "stone_bricks", 10));
        out.add(box(s, x, 5, z, Math.min(w, 1.3), 0.9, Math.min(d, 1.3), "cobblestone", 10));
    }

    private static void tower(Script s, List<String> out, double x, double z, double size, double height) {
        out.add(box(s, x, 0, z, size, height, size, "cobblestone", 10));
        out.add(box(s, x, height, z, size + 0.8, 0.8, size + 0.8, "dark_oak_planks", 11));
        out.add(box(s, x, height + 0.8, z, size - 0.4, 1, size - 0.4, "bricks", 11));
        out.add(box(s, x, height + 1.8, z, size - 1.6, 1, size - 1.6, "bricks", 11));
        out.add(box(s, x, height + 2.8, z, 0.5, 0.7, 0.5, "shroomlight", 15));
    }

    /** One block display centred on x/z, resting on y. */
    static String box(Script s, double x, double y, double z, double w, double h, double d,
                      String block, int light) {
        return String.format(Locale.ROOT,
                "summon block_display %s {Tags:[\"%s\"],view_range:8f,"
                        + "brightness:{sky:%d,block:%d},block_state:{id:\"minecraft:%s\"},transformation:{%s}}",
                s.at(x, y, z), TAG, light, light, block, transform(-w / 2, 0, -d / 2, w, h, d));
    }

    static String transform(double tx, double ty, double tz, double sx, double sy, double sz) {
        return String.format(Locale.ROOT,
                "translation:[%.3ff,%.3ff,%.3ff],scale:[%.3ff,%.3ff,%.3ff],"
                        + "left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f]",
                tx, ty, tz, sx, sy, sz);
    }
}
