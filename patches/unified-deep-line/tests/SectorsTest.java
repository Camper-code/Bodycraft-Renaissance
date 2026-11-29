import net.campstudio.renaissance.Sectors;
import com.artem.dryline.DeepOperation;
import java.util.*;

public final class SectorsTest {
    static int checks;
    static void check(boolean value, String message) {
        checks++;
        if (!value) throw new AssertionError(message);
    }
    static class Run {
        private final int runId;
        private int sectors = 5, sector;
        private DeepOperation operation;
        private boolean randomSectors;
        private final Map<String, List<String>> pieces = new HashMap<>();
        private final List<Object> styles = new ArrayList<>(), sectorOps = new ArrayList<>();
        Run(int id) {
            runId = id;
            for (String key : List.of("wide/straight", "room", "tower/tower_ground", "tower/tower_floor", "tower/tower_roof", "descent/bunker_entry", "descent/bunker_level", "descent/bunker_bottom", "metro/segment", "favela/lot"))
                pieces.put(key, List.of("upper", "machine", "command"));
        }
    }
    public static void main(String[] args) {
        List<Integer> all = List.of(0, 1, 2, 3, 4, 5);
        int[] counts = new int[6];
        for (int seed = 0; seed < 10000; seed++) {
            int[] plan = Sectors.plan(seed, 19, all);
            for (int offset = 0; offset < 18; offset += 6) {
                Set<Integer> cycle = new HashSet<>();
                for (int i = offset; i < offset + 6; i++) { cycle.add(plan[i]); counts[plan[i]]++; }
                check(cycle.size() == 6, "Missing/duplicated type in shuffled cycle");
            }
            for (int i = 1; i < plan.length; i++) check(plan[i] != plan[i-1], "Immediate repeat");
            check(Arrays.equals(plan, Sectors.plan(seed, 19, all)), "Not seed reproducible");
        }
        check(Arrays.stream(counts).distinct().count() == 1, "Unequal type frequency");
        check(Arrays.equals(Sectors.plan(1, 3, List.of(4)), new int[]{4,4,4}), "Single-template fallback");
        Run run = new Run(1234);
        Sectors.initialize(run);
        check(run.randomSectors && run.sectorOps.size() == 5 && run.styles.size() == 5, "Run adapter incomplete");
        for (int i = 0; i < 5; i++) {
            run.sector = i;
            run.operation = (DeepOperation)run.sectorOps.get(i);
            int code = Sectors.sectorCode(run);
            check(Set.of(0,1,2,110,120,130).contains(code), "Old stage code leaked");
            int variant = Sectors.variant(run);
            check(variant >= 0 && variant < 3 && variant == Sectors.variant(run), "Variant unstable/out of range");
        }
        run.sector = 5;
        check(Sectors.sectorCode(run) == -1, "Boss finale broken");
        check(Sectors.allPieces(run, "descent/bunker_level", new Random(1)).size() == 3, "Bunker theme pool lost");
        Set<Integer> variants = new HashSet<>();
        for (int seed = 0; seed < 100; seed++) variants.add(Sectors.variant(new Run(seed)));
        check(variants.size() == 3, "Geometry pinned to one variant");
        System.out.println("PASS " + checks + " checks; equal frequency=" + Arrays.toString(counts));
    }
}
