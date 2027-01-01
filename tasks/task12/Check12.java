package task12;

import java.util.*;
import java.util.function.Function;

public class Check12 {
    private static void equal(Object expected, Object actual) {
        if (!expected.equals(actual)) throw new AssertionError(expected + " != " + actual);
    }

    private static void add(List<Read> rows, String who, String books) {
        for (String book : books.split(" ")) rows.add(new Read(who, book));
    }

    private static void expect(Class<? extends RuntimeException> type, Runnable op) {
        try {
            op.run();
            throw new AssertionError("Ожидалось " + type);
        } catch (RuntimeException e) {
            if (!type.isInstance(e)) throw e;
        }
    }

    public static void main(String[] args) {
        List<Read> data = new ArrayList<>();
        add(data, "Ира", "A B");
        add(data, "Лев", "A B C D D");
        add(data, "Ева", "B C E");
        add(data, "Ян", "A E F");
        add(data, "Лия", "Z F");
        var c = new Pick("C", 3, 2);
        var e = new Pick("E", 2, 2);
        equal(new Result(List.of(c), 2), Recommendations.suggest(data, "Ира", 2, 1));
        equal(List.of(c, e, new Pick("D", 2, 1), new Pick("F", 1, 1)),
                Recommendations.suggest(data, "Ира", 1, 8).books());
        var twice = new ArrayList<>(data);
        twice.addAll(data);
        Collections.reverse(twice);
        equal(new Result(List.of(c, e), 2), Recommendations.suggest(twice, "Ира", 2, 2));
        equal(new Result(List.of(), 0), Recommendations.suggest(data, "Ник", 1, 4));
        equal(new Result(List.of(), 4), Recommendations.suggest(data, "Ира", 3, 0));
        expect(IllegalArgumentException.class, () -> Recommendations.suggest(data, "Ян", 0, 1));
        expect(IllegalArgumentException.class, () -> Recommendations.suggest(data, "Ян", 2, -1));
        Function<Object, String> key = Object::toString;
        Map<CharSequence, Set<Number>> index = Recommendations.<Number, CharSequence, Number>index(
                List.of(1, 2, 1), key, Number::intValue);
        equal(Map.of("1", Set.of(1), "2", Set.of(2)), index);
        expect(UnsupportedOperationException.class, () -> index.get("2").clear());
        expect(UnsupportedOperationException.class, index::clear);
        var ties = new ArrayList<Read>();
        add(ties, "x", "A");
        add(ties, "y", "A B Z");
        equal(List.of(new Pick("B", 1, 1)), Recommendations.suggest(ties, "x", 1, 1).books());
        var threshold = new ArrayList<Read>();
        add(threshold, "x", "A B C");
        add(threshold, "y", "A B C D");
        add(threshold, "z", "A E");
        add(threshold, "w", "B E");
        equal(new Result(List.of(new Pick("E", 2, 2)), 1),
                Recommendations.suggest(threshold, "x", 2, 1));
        System.out.println("OK 12");
    }
}
