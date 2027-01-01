package task22;

import java.time.Instant;
import java.util.*;

public class Check22 {
    private static final Instant NOW = Instant.parse("2026-03-04T12:00:00Z");
    private static final Set<String> PAY = Set.of("pay");

    private static void equal(Object expected, Object actual, String why) {
        if (!expected.equals(actual)) throw new AssertionError(why + ". Ожидалось " + expected + ", получено " + actual);
    }

    private static void fails(Class<? extends RuntimeException> kind, Runnable action) {
        try {
            action.run();
            throw new AssertionError("Ожидалось " + kind.getSimpleName());
        } catch (RuntimeException problem) {
            if (!kind.isInstance(problem)) throw problem;
        }
    }

    private static void example() {
        var desk = new HelpDesk();
        var skills = new HashSet<>(Set.of("pay", "ru"));
        desk.register("Анна", skills, 2);
        desk.register("Борис", PAY, 1);
        desk.open("P4", PAY, 5, NOW.plusSeconds(7200));
        desk.open("P3", skills, 1, NOW);
        desk.open("P2", PAY, 2, NOW.minusSeconds(120));
        desk.open("P1", Set.of("refund"), 4, NOW.minusSeconds(1800));
        skills.clear();
        List<String> initial = desk.waiting(NOW);
        equal(List.of("P1", "P2", "P4", "P3"), desk.waiting(NOW.minusNanos(1)), "До срока");
        Map<String, String> assigned = desk.dispatch(NOW);
        equal(List.of("P1", "P2", "P3", "P4"), initial, "Ровно в срок и снимок очереди");
        equal(List.of("P2", "P3", "P4"), List.copyOf(assigned.keySet()), "Порядок назначения");
        equal(Map.of("P2", "Борис", "P3", "Анна", "P4", "Анна"), assigned, "Выбор исполнителей");
        equal(Map.of(), desk.dispatch(NOW), "Повтор не выдаёт старые назначения");
        equal(List.of("P1"), desk.waiting(NOW), "Нет навыка");
        equal(Optional.empty(), desk.owner("P1"), "Ожидает");
        desk.close("P1");
        desk.online("Борис", false);
        equal(Optional.of("Борис"), desk.owner("P2"), "Сохранили назначение");
        desk.close("P2");
        equal(Optional.empty(), desk.owner("P2"), "Закрыта");
        desk.open("P5", PAY, 5, NOW);
        equal(Map.of(), desk.dispatch(NOW), "Единственное свободное место вне сети");
        desk.online("Борис", true);
        equal(Map.of("P5", "Борис"), desk.dispatch(NOW), "Возврат в сеть");
        equal(3, assigned.size(), "Снимок назначений");
        fails(UnsupportedOperationException.class, initial::clear);
        fails(UnsupportedOperationException.class, assigned::clear);
        fails(IllegalArgumentException.class, () -> desk.open("P1", PAY, 4, NOW));
        fails(IllegalArgumentException.class, () -> desk.close("P2"));
    }

    private static void orderAndLoad() {
        var desk = new HelpDesk();
        for (String id : List.of("B", "A")) {
            desk.open(id, PAY, 3, NOW);
            desk.open(id + "1", PAY, 4, NOW.plusSeconds(4));
        }
        desk.open("C", PAY, 5, NOW);
        desk.open("D", PAY, 1, NOW.minusSeconds(4));
        desk.open("E", PAY, 2, NOW.plusSeconds(1));
        desk.open("F", PAY, 4, NOW.plusSeconds(2));
        equal(List.of("D", "C", "A", "B", "F", "A1", "B1", "E"), desk.waiting(NOW), "Все ключи порядка");
        desk.register("B", PAY, 4);
        desk.register("A", PAY, 2);
        var assigned = desk.dispatch(NOW);
        equal(List.of("A", "B", "B", "A", "B", "B"), List.copyOf(assigned.values()),
                "Доля нагрузки, равенство долей и пересчёт после назначения");
        equal(List.of("B1", "E"), desk.waiting(NOW), "Общий лимит мест");
        desk.close("A");
        equal(Map.of("B1", "B"), desk.dispatch(NOW), "Свободное место вернулось владельцу");
    }

    private static void largeLimits() {
        var desk = new HelpDesk();
        desk.register("A", PAY, Integer.MAX_VALUE - 1);
        desk.register("Z", PAY, Integer.MAX_VALUE);
        for (String id : List.of("1", "2", "3", "4", "5")) desk.open(id, PAY, 3, NOW);
        equal(List.of("A", "Z", "Z", "A", "Z"), List.copyOf(desk.dispatch(NOW).values()),
                "Сравнение долей без переполнения");
    }

    private static void invalidInput() {
        var desk = new HelpDesk();
        fails(IllegalArgumentException.class, () -> desk.register(" ", PAY, 1));
        fails(IllegalArgumentException.class, () -> desk.register("A", PAY, 0));
        fails(IllegalArgumentException.class, () -> desk.register("A", Set.of(), 1));
        fails(IllegalArgumentException.class, () -> desk.online("A", false));
        fails(IllegalArgumentException.class, () -> desk.open("A", Set.of("  "), 1, NOW));
        fails(IllegalArgumentException.class, () -> desk.open("A", PAY, 6, NOW));
        fails(IllegalArgumentException.class, () -> desk.open("A", PAY, 0, NOW));
        fails(IllegalArgumentException.class, () -> desk.open("A", PAY, 3, null));
        desk.register("A", PAY, 1);
        var request = new HashSet<>(Set.of("pay", "ru"));
        desk.open("A", request, 3, NOW);
        request.remove("ru");
        fails(IllegalArgumentException.class, () -> desk.register("A", request, 2));
        fails(IllegalArgumentException.class, () -> desk.open("A", PAY, 3, NOW));
        fails(IllegalArgumentException.class, () -> desk.dispatch(null));
        equal(Map.of(), desk.dispatch(NOW), "Нужны все исходные навыки");
        equal(Optional.empty(), desk.owner("N"), "Неизвестный код");
        desk.register("B", Set.of("pay", "ru"), 1);
        equal(Map.of("A", "B"), desk.dispatch(NOW), "Позже появился подходящий сотрудник");
    }

    public static void main(String[] args) {
        example();
        orderAndLoad();
        largeLimits();
        invalidInput();
        System.out.println("OK 22");
    }
}
