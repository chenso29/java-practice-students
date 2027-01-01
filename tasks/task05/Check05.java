package task05;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class Check05 {
    @FunctionalInterface
    private interface Action {
        void run() throws Shortage;
    }

    private static void equal(Object expected, Object actual, String label) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(label + ". Ожидалось " + expected + ", получено " + actual);
        }
    }

    private static void shortage(Map<Part, Integer> expected, List<Part> order, Action operation) {
        try {
            operation.run();
            throw new AssertionError("Ожидался отказ из-за нехватки " + expected);
        } catch (Shortage e) {
            equal(expected, e.missing, "Недостающие количества");
            equal(order, new ArrayList<>(e.missing.keySet()), "Порядок нехватки");
            immutable(e.missing);
        }
    }

    private static void immutable(Map<Part, Integer> snapshot) {
        try {
            snapshot.clear();
            throw new AssertionError("Снимок допускает изменения");
        } catch (UnsupportedOperationException expected) {
            // Снимок защищён.
        }
    }

    private static void invalid(Action action) throws Shortage {
        try {
            action.run();
            throw new AssertionError("Ожидалось IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // Ошибка параметров.
        }
    }

    public static void main(String[] args) throws Shortage {
        var c = new Part("C", "Камера");
        var t = new Part("T", "Штатив");
        var tripod = new Part("T", "Стойка для камеры");
        var l = new Part("L", "Свет");
        equal(t, tripod, "Идентификация по коду");
        equal(t.hashCode(), tripod.hashCode(), "Контракт hashCode");
        var stock = new Kit().add(c, 2).add(t, 3).add(l, 1);
        var depot = new Depot(stock);
        var original = depot.free();
        stock.add(c, 100);
        equal(2, depot.free().get(c), "Копия начальных остатков");
        var interview = new Kit().add(c, 1).add(t, 1);
        var lighting = new Kit().add(l, 1).add(t, 1).add(tripod, 1);
        equal(Map.of(l, 1, t, 2), lighting.contents(), "Одинаковые коды в одном наборе");
        shortage(Map.of(l, 1, t, 1), List.of(l, t), () -> depot.checkout("B", lighting, lighting));
        equal(original, depot.free(), "Проверка двух копий одного набора");
        depot.checkout("A", interview, lighting);
        var debt = depot.onLoan("A");
        equal(Map.of(c, 1), depot.free(), "Остаток после выдачи");
        equal(Map.of(c, 1, t, 3, l, 1), debt, "Состав двух наборов");
        shortage(Map.of(t, 3, l, 1), List.of(t, l), () -> depot.checkout("B", interview, lighting));
        equal(Map.of(c, 1), depot.free(), "Камера осталась на складе");
        equal(Map.of(), depot.onLoan("B"), "Отказ не создаёт долг");
        depot.giveBack("A", new Kit().add(tripod, 2));
        shortage(Map.of(t, 1), List.of(t), () -> depot.giveBack("A", lighting));
        equal(Map.of(t, 2, c, 1), depot.free(), "Отклонён возврат всего комплекта");
        depot.checkout("B", interview);
        depot.checkout("B", new Kit().add(t, 1));
        equal(Map.of(c, 1, t, 2), depot.onLoan("B"), "Дополнительная выдача");
        interview.add(l, 5);
        equal(Map.of(c, 1, t, 2), depot.onLoan("B"), "Изменение комплекта после выдачи");
        depot.giveBack("A", new Kit().add(c, 1).add(t, 1).add(l, 1));
        depot.giveBack("B", new Kit().add(c, 1).add(t, 2));
        equal(original, depot.free(), "Баланс восстановлен");
        equal(Map.of(c, 1, t, 3, l, 1), debt, "Исторический снимок долга");
        immutable(original);
        immutable(debt);
        immutable(lighting.contents());
        shortage(Map.of(t, 1), List.of(t), () -> depot.giveBack("X", new Kit().add(t, 1)));
        invalid(() -> depot.checkout("X"));
        invalid(() -> depot.checkout("A", interview, new Kit()));
        invalid(() -> depot.checkout("", lighting));
        invalid(() -> stock.add(c, -1));
        try {
            depot.checkout("X", new Kit().add(c, Integer.MAX_VALUE), interview);
            throw new AssertionError("Суммарное количество не помещается в int");
        } catch (ArithmeticException expected) {
            equal(original, depot.free(), "Остатки после переполнения");
        }
        System.out.println("OK 05");
    }
}
