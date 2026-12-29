import com.perday.app.Core;
import com.perday.app.Sync;
import java.nio.file.*;
import java.util.*;

public class CoreTest {
    static void check(boolean ok, String name) {
        if (!ok) throw new AssertionError(name);
        System.out.println("PASS " + name);
    }

    public static void main(String[] args) throws Exception {
        Map<String, Integer> map = new HashMap<>();
        Core.Memory m = new Core.Memory() {
            public int get(String k, int d) { return map.getOrDefault(k, d); }
            public void put(String k, int v) { map.put(k, v); }
        };
        check(Core.cursor(m, "vocab", 0, 100) == 0, "starts at the first item");
        check(Core.cursor(m, "vocab", 0, 100) == 0, "same day does not change");
        Core.move(m, "vocab", 0, 100, 1);
        check(Core.cursor(m, "vocab", 0, 100) == 1, "Next is saved");
        check(Core.badge(m, "vocab", 0, 100).equals("2/5"), "counter shows 2/5");
        check(Core.cursor(m, "grammar", 0, 100) == 0, "categories are independent");
        check(Core.cursor(m, "vocab", 1, 100) == 0, "levels are independent");
        check(Core.cursor(m, "vocab", 0, 101) == 5, "new day gives the next five");
        for (int i = 0; i < 7; i++) Core.move(m, "vocab", 0, 101, 1);
        check(Core.cursor(m, "vocab", 0, 102) == 12, "extra progress is kept");

        List<Core.Item> many = new ArrayList<>();
        for (int i = 0; i < 40; i++) many.add(new Core.Item("x" + i + "~vocab~0~t~k~m~s~a~e"));
        check(Core.accessible(many, "vocab", true).size() == 25, "guest limit is 25");
        check(Core.accessible(many, "vocab", false).size() == 40, "registered sees all");

        many.add(new Core.Item("u-1~vocab~0~mine~k~m~s~a~e"));
        check(Core.accessible(many, "vocab", true).size() == 26, "guest keeps own items");
        check(Core.clean("a~b\nc").equals("a-b c"), "unsafe characters are removed");

        String phone = "K\tsaved.v1\t10\t1\nK\tvocab0.far\t20\t3\nH\tv1\tLearned\t5\n";
        String cloud = "K\tsaved.v1\t30\t0\nK\tvocab0.far\t10\t9\nH\tv1\tReviewed\t6\nH\tv1\tLearned\t5\n";
        String both = Sync.merge(phone, cloud);
        check(both.contains("saved.v1\t30\t0"), "newest bookmark change wins");
        check(both.contains("vocab0.far\t10\t9"), "position never goes backwards");
        check(both.split("\n").length == 4, "no duplicate records");
        check(Sync.merge(both, both).equals(both), "syncing twice changes nothing");

        Set<String> ids = new HashSet<>();
        List<Core.Item> real = new ArrayList<>();
        for (String line : Files.readAllLines(Paths.get(args[0]))) {
            Core.Item item = new Core.Item(line);
            check(ids.add(item.id), "unique valid item " + item.id);
            real.add(item);
        }
        for (int level = 0; level < 3; level++) {
            check(Core.pool(real, "vocab", level, true).size() >= 5, "enough words at level " + level);
        }
    }
}
