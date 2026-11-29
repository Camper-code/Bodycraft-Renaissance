package net.campstudio.renaissance;

import java.lang.reflect.*;
import java.util.*;

/** Six equally weighted sector types; upstream operations are internal adapters only. */
public final class Sectors {
    private Sectors() {}
    public static final String[] NAMES = {
        "Trenches", "Rooms and trenches", "High-rise", "Bunker", "Metro", "Favela"
    };
    private static final int[] OPS = {0, 0, 0, 1, 2, 3};

    public static int[] plan(long seed, int count, List<Integer> available) {
        if (available.isEmpty()) throw new IllegalArgumentException("No sector templates available");
        Random random = new Random(seed);
        List<Integer> bag = new ArrayList<>();
        int[] result = new int[count];
        for (int i = 0; i < count; i++) {
            if (bag.isEmpty()) {
                bag.addAll(available);
                Collections.shuffle(bag, random);
                if (i > 0 && bag.size() > 1 && bag.get(0) == result[i - 1])
                    Collections.swap(bag, 0, bag.size() - 1);
            }
            result[i] = bag.remove(0);
        }
        return result;
    }

    private static Field field(Object run, String name) throws ReflectiveOperationException {
        Field f = run.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }
    private static Object get(Object run, String name) throws ReflectiveOperationException {
        return field(run, name).get(run);
    }
    private static int number(Object run, String name) throws ReflectiveOperationException {
        return ((Number)get(run, name)).intValue();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void initialize(Object run) {
        try {
            Map<String, ?> pieces = (Map<String, ?>)get(run, "pieces");
            List<Integer> available = new ArrayList<>();
            if (pieces.containsKey("wide/straight")) available.add(0);
            if (pieces.containsKey("room")) available.add(1);
            if (pieces.keySet().containsAll(List.of("tower/tower_ground", "tower/tower_floor", "tower/tower_roof"))) available.add(2);
            if (pieces.keySet().containsAll(List.of("descent/bunker_entry", "descent/bunker_level", "descent/bunker_bottom"))) available.add(3);
            if (pieces.containsKey("metro/segment")) available.add(4);
            if (pieces.containsKey("favela/lot") || pieces.containsKey("favela/segment")) available.add(5);
            int[] plan = plan(number(run, "runId"), number(run, "sectors"), available);
            // Explicitly opt-in isolated QA only; never changes an ordinary run.
            if (Boolean.getBoolean("renaissance.qa") && System.getProperty("renaissance.qa.type") != null) {
                int forced = Integer.parseInt(System.getProperty("renaissance.qa.type"));
                if (!available.contains(forced)) throw new IllegalStateException("Missing QA sector " + forced);
                Arrays.fill(plan, forced);
            }
            Object[] ops = (Object[])field(run, "operation").getType().getEnumConstants();
            List sectorOps = (List)get(run, "sectorOps");
            List styles = (List)get(run, "styles");
            Class<?> styleClass = Class.forName("com.artem.dryline.DeepLine$Style", true, run.getClass().getClassLoader());
            Object[] styleValues = styleClass.getEnumConstants();
            sectorOps.clear();
            styles.clear();
            for (int type : plan) {
                sectorOps.add(ops[OPS[type]]);
                styles.add(styleValues[type < 3 ? type : 0]);
            }
            field(run, "operation").set(run, sectorOps.get(0));
            field(run, "randomSectors").setBoolean(run, true);
            System.out.println("[Renaissance] sector pool=" + available + " plan=" + Arrays.toString(plan));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("BODYCRAFT 1.4.1 sector adapter mismatch", e);
        }
    }

    /** Geometry variant is independent of position; combat difficulty still progresses. */
    public static int variant(Object run) {
        try {
            return new Random(((long)number(run, "runId") << 32)
                ^ (0x9e3779b97f4a7c15L * (number(run, "sector") + 1L))).nextInt(3);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    public static int sectorCode(Object run) {
        try {
            int sector = number(run, "sector");
            if (sector >= number(run, "sectors")) return -1; // separate boss finale
            int op = ((Enum<?>)get(run, "operation")).ordinal();
            if (op != 0) return 100 + 10 * op;
            return ((Enum<?>)((List<?>)get(run, "styles")).get(sector)).ordinal();
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    /** Merge upper/machine/command modules into one shuffled bunker pool. */
    @SuppressWarnings("unchecked")
    public static List<?> allPieces(Object run, String type, Random random) {
        try {
            Map<String, List<?>> pieces = (Map<String, List<?>>)get(run, "pieces");
            List<?> result = new ArrayList<>(pieces.getOrDefault(type, List.of()));
            if (result.isEmpty()) throw new IllegalStateException("Missing templates: " + type);
            Collections.shuffle(result, random);
            return result;
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    /** Screen.removeWidget removes the operation button from input AND rendering. */
    public static void hideOperation(Object button, Object screen) {
        try {
            for (Class<?> c = screen.getClass(); c != null; c = c.getSuperclass()) {
                for (Method m : c.getDeclaredMethods()) {
                    if (m.getName().equals("removeWidget") && m.getParameterCount() == 1
                        && m.getParameterTypes()[0].isInstance(button)) {
                        m.setAccessible(true);
                        m.invoke(screen, button);
                        return;
                    }
                }
            }
            throw new NoSuchMethodException("Screen.removeWidget");
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
}
