package task07;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class Check07 {
    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new AssertionError(message);
        }
    }

    private static void expect(Class<? extends RuntimeException> type, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException problem) {
            if (type.isInstance(problem)) {
                return;
            }
            throw new AssertionError("Ожидалось " + type.getSimpleName(), problem);
        }
        throw new AssertionError("Пропущено " + type.getSimpleName());
    }

    private static List<String> ids(List<Vacancy> rows) {
        return rows.stream().map(row -> row.event().id()).toList();
    }

    public static void main(String[] args) {
        var reports = new ArrayList<>(List.of(
                new Report("B", 8, "S"),
                new Report("C", 9, "S"),
                new Report("A", 8, "W"),
                new Report("A", 8, "W"),
                new Report("C", 9, "N"),
                new Report("C", 9, "E"),
                new Report("A", 8, "E"),
                new Report("D", 10, "S"),
                new Report("B", 8, "N"),
                new Report("Z", 7, "W"),
                new Report("Z", 7, "S")));
        var catalogue = new VacancyCatalog(reports);
        reports.clear();
        check(List.copyOf(catalogue.platformsFor("A")).equals(List.of("E", "W")), "Порядок и повторы");
        check(catalogue.platformsFor("X").isEmpty(), "Неизвестная вакансия");
        check(ids(catalogue.window(8, 10, 2)).equals(List.of("A", "B", "C")), "Границы окна");
        check(ids(catalogue.window(7, 11, 3)).equals(List.of("C")), "Порог по разным площадкам");
        check(ids(catalogue.top(7, 11, 3)).equals(List.of("C", "Z", "A")), "Два уровня равенства");
        check(ids(catalogue.top(8, 10, 20)).equals(List.of("C", "A", "B")), "Запас мест");
        check(ids(catalogue.window(8, 9, 1)).equals(List.of("A", "B")), "После рейтинга порядок сохранён");
        check(catalogue.window(9, 9, 1).isEmpty() && catalogue.top(0, 30, 0).isEmpty(), "Пустая выдача");
        check(new VacancyCatalog(List.of()).window(0, 1, 1).isEmpty(), "Пустой каталог");
        check(new Event(2, "Z").compareTo(new Event(3, "A")) < 0
                && new Event(2, "A").compareTo(new Event(2, "B")) < 0,
                "Естественный порядок событий");
        var names = new java.util.HashSet<>(Set.of("S", "N"));
        var vacancy = new Vacancy(new Event(8, "B"), names);
        names.clear();
        check(List.copyOf(vacancy.platforms()).equals(List.of("N", "S")), "Копия площадок");
        expect(UnsupportedOperationException.class, () -> catalogue.platformsFor("B").clear());
        expect(UnsupportedOperationException.class, () -> catalogue.window(7, 9, 1).clear());
        expect(UnsupportedOperationException.class, () -> catalogue.top(7, 9, 1).get(0).platforms().clear());
        expect(IllegalArgumentException.class, () -> new VacancyCatalog(List.of(
                new Report("Z", 1, "N"), new Report("Z", 2, "S"))));
        expect(IllegalArgumentException.class, () -> catalogue.window(-1, 10, 1));
        expect(IllegalArgumentException.class, () -> catalogue.window(3, 2, 1));
        expect(IllegalArgumentException.class, () -> catalogue.window(1, 4, 0));
        expect(IllegalArgumentException.class, () -> catalogue.top(1, 4, -1));
        expect(IllegalArgumentException.class, () -> new Report(" ", 2, "X"));
        expect(IllegalArgumentException.class, () -> new Report("V", 2, ""));
        expect(IllegalArgumentException.class, () -> new Report("V", -1, "X"));
        System.out.println("OK 07");
    }
}
