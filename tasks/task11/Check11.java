package task11;

import java.util.List;
import java.util.Optional;

public class Check11 {
    private static void check(boolean ok, String why) {
        if (!ok) throw new AssertionError(why);
    }

    private static void invalid(Runnable run) {
        try {
            run.run();
            throw new AssertionError("Ожидался IllegalArgumentException");
        } catch (IllegalArgumentException expected) { }
    }

    public static void main(String[] args) {
        var sale = new Receipt("S1", Kind.SALE, List.of(
                new Line("jazz", 2, 300), new Line("jazz", 1, 100),
                new Line("funk", 1, 400)));
        var refund = new Receipt("R1", Kind.RETURN, List.of(
                new Line("jazz", 1, 300), new Line("rock", 1, 50)));
        var a = List.of(sale, sale);
        var b = List.of(refund, sale);
        var result = SalesAnalytics.report(a, b, 1, 1);
        check(result.equals(new Report(List.of(new Row("jazz", 400, 2)),
                750, Optional.of("funk"))), "Пример с двумя кассами");
        check(SalesAnalytics.report(b, a, 1, 1).equals(result), "Перестановка касс");
        check(SalesAnalytics.report(a, b, 0, 5).page().equals(List.of(new Row("funk", 400, 1),
                new Row("jazz", 400, 2), new Row("rock", -50, 1))), "Порядок");
        check(SalesAnalytics.report(a, b, 99, 2).total() == 750, "Итог по всем жанрам");
        check(SalesAnalytics.report(List.of(), List.of(), 0, 1).leader().isEmpty(), "Нет лидера");
        check(SalesAnalytics.report(List.of(refund), List.of(), 0, 0).equals(
                new Report(List.of(), -350, Optional.of("rock"))),
                "Даже при отрицательных итогах и нулевом размере страницы есть лидер");
        var reordered = new Receipt("R1", Kind.RETURN,
                List.of(refund.lines().get(1), refund.lines().get(0)));
        invalid(() -> SalesAnalytics.report(b, List.of(reordered), 0, 0));
        var line = new Line("jazz", 70_000, 70_000);
        var big = new Receipt("S1", Kind.SALE, List.of(line, line));
        check(SalesAnalytics.report(List.of(big), List.of(), 0, 0).total() == 9_800_000_000L, "Тип произведения");
        invalid(() -> SalesAnalytics.report(a, List.of(big), 0, 0));
        invalid(() -> SalesAnalytics.report(a, b, -1, 1));
        invalid(() -> SalesAnalytics.report(a, b, 2, -1));
        try {
            result.page().clear();
            throw new AssertionError("Рейтинг изменяем");
        } catch (UnsupportedOperationException expected) { }
        System.out.println("OK 11");
    }
}
