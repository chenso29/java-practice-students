package task13;

import java.util.*;
import java.util.stream.Stream;

public class Check13 {
    record Movement(int incoming, int outgoing) {}

    private static void equal(Object expected, Object actual) {
        if (!expected.equals(actual)) throw new AssertionError(expected + " != " + actual);
    }

    public static void main(String[] args) {
        equal(new Summary(1, 0, 0, 0), Summary.single(0));
        equal(new Summary(1, 8, 0, 0), Summary.single(8));
        equal(new Summary(1, -3_000_000_000L, -3_000_000_000L, 1), Summary.single(-3_000_000_000L));
        var changes = List.of(-4, 2, -3, 5, -5, 8);
        var all = StockPlanner.summarize(changes.stream(), Number::longValue);
        equal(new Summary(6, 3, -5, 3), all);
        equal(new Plan(6, 2, Optional.of(3L)), StockPlanner.plan(all, 3));
        equal(new Plan(8, 0, Optional.empty()), StockPlanner.plan(all, 5));
        for (int i = 0; i <= changes.size(); i++) {
            var a = StockPlanner.summarize(changes.subList(0, i).stream(), Number::longValue);
            var b = StockPlanner.summarize(changes.subList(i, changes.size()).stream(), Number::longValue);
            equal(all, a.then(b));
        }
        equal(new Summary(0, 0, 0, 0), StockPlanner.summarize(Stream.<Long>empty(), Number::longValue));
        equal(new Summary(2, 0, 0, 0), StockPlanner.summarize(
                Stream.of(new Movement(5, 0), new Movement(0, 5)), m -> m.incoming() - m.outgoing()));
        var random = new Random(415);
        var many = Stream.generate(() -> random.nextInt(31) - 15).limit(10_000).toList();
        var known = new Summary(10_000, 778, -602, 1303);
        equal(known, StockPlanner.summarize(many.stream(), Number::longValue));
        equal(known, StockPlanner.summarize(many.parallelStream(), Number::longValue));
        try {
            StockPlanner.plan(all, -1);
            throw new AssertionError("Отрицательный начальный остаток");
        } catch (IllegalArgumentException expected) { }
        System.out.println("OK 13");
    }
}
