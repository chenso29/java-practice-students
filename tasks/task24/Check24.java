package task24;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Random;

public class Check24 {
    private static final Instant START = Instant.parse("2026-03-01T10:00:00Z");
    private static final Instant END = START.plusSeconds(3600);
    private static final Action VIEW = Action.VIEW;
    private static final Action ADD = Action.ADD;
    private static final Action PAY = Action.PAY;

    private static Event event(String id, long seconds, String who,
                                      String source, String sku, Action action) {
        return new Event(id, START.plusSeconds(seconds), who, source, sku, action);
    }

    private static void equal(String scenario, Object expected, Object actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError(scenario + ". Ожидалось " + expected + ", получено " + actual);
        }
    }

    private static void invalid(String scenario, Runnable action) {
        try {
            action.run();
            throw new AssertionError(scenario + ". Требуется IllegalArgumentException");
        } catch (IllegalArgumentException expected) { }
    }

    private static void example() {
        var data = new ArrayList<>(List.of(
                event("a", -120, "A", "mail", "X", VIEW),
                event("b", 60, "A", "search", "X", ADD),
                event("c", 300, "A", "search", "X", PAY),
                event("d", 600, "B", "mail", "X", VIEW),
                event("e", 660, "B", "app", "Y", ADD),
                event("f", 720, "B", "app", "Y", PAY),
                event("g", 2520, "B", "search", "Z", VIEW),
                event("h", 3300, "B", "mail", "Z", ADD),
                event("i", 3660, "B", "mail", "Z", PAY),
                event("j", 3120, "C", "mail", "P", VIEW),
                event("k", 3240, "C", "mail", "P", ADD)));
        var expected = List.of(
                new Channel("search", 1, 1, 1, 10_000, Optional.of(Duration.ofMinutes(19))),
                new Channel("mail", 2, 1, 0, 0, Optional.empty()));
        equal("Визиты на границах периода", expected, FunnelAnalytics.report(data, START, END));
        data.addAll(List.copyOf(data));
        Collections.shuffle(data, new Random(2401));
        var original = List.copyOf(data);
        var actual = FunnelAnalytics.report(data, START, END);
        equal("Дубли и перестановка", expected, actual);
        equal("Входной журнал изменён", original, data);
        try {
            actual.clear();
            throw new AssertionError("Список каналов изменяем");
        } catch (UnsupportedOperationException expectedFailure) { }
    }

    private static void chronology() {
        var events = List.of(event("3", 0, "A", "ref", "book", PAY),
                event("2", 0, "A", "app", "book", ADD),
                event("1", 0, "A", "site", "book", VIEW));
        equal("Порядок по ID, нулевой срок",
                List.of(new Channel("site", 1, 1, 1, 10_000, Optional.of(Duration.ZERO))),
                FunnelAnalytics.report(events, START, END));
        equal("Оплата до просмотра",
                List.of(new Channel("ref", 1, 1, 0, 0, Optional.empty())),
                FunnelAnalytics.report(List.of(event("0", 0, "A", "ref", "book", PAY),
                        events.get(1), events.get(2)), START, END));

        var longVisit = List.of(event("1", 0, "A", "site", "book", VIEW),
                event("2", 1799, "A", "app", "book", ADD),
                event("3", 3598, "A", "ref", "hat", VIEW),
                event("4", 3605, "A", "ref", "book", PAY),
                event("5", 3610, "A", "ref", "hat", ADD),
                event("6", 3611, "A", "ref", "hat", PAY));
        equal("Длинное посещение с двумя оплатами",
                List.of(new Channel("site", 1, 1, 1, 10_000, Optional.of(Duration.ofSeconds(3605)))),
                FunnelAnalytics.report(longVisit, START, END));
        equal("Ровно полчаса тишины",
                List.of(new Channel("site", 2, 1, 0, 0, Optional.empty())),
                FunnelAnalytics.report(List.of(longVisit.get(0), longVisit.get(1),
                        event("7", 3599, "A", "site", "book", PAY)), START, END));
        equal("Правая граница исключена", List.of(),
                FunnelAnalytics.report(List.of(event("X", 3600, "Z", "mail", "P", VIEW)), START, END));
    }

    private static void traffic(List<Event> data, String source, int visits, int paid) {
        for (int i = 0; i < visits; i++) {
            String id = source + i;
            data.add(event(id + "-1", 0, id, source, "X", VIEW));
            if (i < paid) {
                data.add(event(id + "-2", 1, id, source, "X", ADD));
                data.add(event(id + "-3", 2, id, source, "X", PAY));
            }
        }
    }

    private static void ranking() {
        var data = new ArrayList<Event>();
        traffic(data, "b", 3, 1);
        traffic(data, "a", 3, 1);
        traffic(data, "z", 6, 2);
        traffic(data, "p", 32, 1);
        traffic(data, "r", 3, 2);
        var time = Optional.of(Duration.ofSeconds(2));
        equal("Округление и три ключа сортировки", List.of(
                new Channel("r", 3, 2, 2, 6667, time),
                new Channel("z", 6, 2, 2, 3333, time),
                new Channel("a", 3, 1, 1, 3333, time),
                new Channel("b", 3, 1, 1, 3333, time),
                new Channel("p", 32, 1, 1, 313, time)), FunnelAnalytics.report(data, START, END));
    }

    public static void main(String[] args) {
        example();
        chronology();
        ranking();
        equal("Нет событий", List.of(), FunnelAnalytics.report(List.of(), START, END));
        invalid("Пустой период", () -> FunnelAnalytics.report(List.of(), START, START));
        invalid("Обратный период", () -> FunnelAnalytics.report(List.of(), END, START));
        invalid("Конфликт за пределами периода", () -> FunnelAnalytics.report(List.of(
                event("1", -1, "A", "app", "X", VIEW),
                event("1", -1, "B", "app", "X", VIEW)), START, END));
        System.out.println("OK 24");
    }
}
