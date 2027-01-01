package task23;

import java.util.*;
import java.util.function.*;

public class Check23 {
    private static void equal(Object expected, Object actual, String why) {
        if (!expected.equals(actual)) throw new AssertionError(why + ". Ожидалось " + expected + ", получено " + actual);
    }

    private static void fails(Class<? extends RuntimeException> kind, Runnable action) {
        try {
            action.run();
            throw new AssertionError("Ожидалось " + kind.getSimpleName());
        } catch (RuntimeException e) {
            if (!kind.isInstance(e)) throw e;
        }
    }

    private static void statement() {
        var invoices = new LinkedHashMap<String, Long>();
        invoices.put("A", 1000L);
        invoices.put("B", 500L);
        invoices.put("C", 300L);
        invoices.put("D", 0L);
        var lines = List.of(
                new Posting("p10", "X", 90),
                new Posting("p11", "A", 400),
                new Posting("p12", "A", 598),
                new Posting("p11", "A", 400),
                new Posting("p13", "C", 350),
                new Posting("p14", "C", -60),
                new Posting("p15", "D", 0));
        Map<String, Difference<Long>> diff = Reconciliation.audit(invoices, lines, 2);
        equal(List.of("B", "C", "X"), List.copyOf(diff.keySet()), "Пример и порядок ключей");
        equal(Optional.of(500L), diff.get("B").expected(), "Ожидаемая сумма");
        equal(Optional.empty(), diff.get("B").actual(), "Нет платежа");
        equal(new Difference<>(Optional.of(300L), Optional.of(290L)), diff.get("C"), "Корректировка");
        equal(new Difference<>(Optional.empty(), Optional.of(90L)), diff.get("X"), "Вне плана");
        equal(Optional.of(998L), Reconciliation.audit(invoices, lines, 1).get("A").actual(), "Повтор и допуск");
        invoices.clear();
        equal(3, diff.size(), "Независимый снимок");
        fails(UnsupportedOperationException.class, diff::clear);
        var refund = List.of(new Posting("1", "x", 100), new Posting("2", "x", -100));
        var zero = Reconciliation.audit(Map.of("X", 0L), refund, Long.MAX_VALUE);
        equal(List.of("X", "x"), List.copyOf(zero.keySet()), "Регистр и два разных нуля");
        equal(Optional.of(0L), zero.get("x").actual(), "Нулевой результат есть");
        equal(Optional.empty(), zero.get("X").actual(), "Факта нет");
        equal(Map.of(), Reconciliation.audit(Map.of(), List.of(), 0), "Пустая сверка");
    }

    private static void boundaries() {
        var payment = new Posting("a", "X", Long.MAX_VALUE);
        var extra = new Posting("b", "X", 1);
        var conflict = new Posting("a", "Y", Long.MAX_VALUE);
        fails(IllegalArgumentException.class, () -> Reconciliation.audit(Map.of(), List.of(payment, extra, conflict), 0));
        fails(IllegalArgumentException.class, () -> Reconciliation.audit(Map.of(), List.of(payment,
                new Posting("a", "X", 7)), 0));
        fails(IllegalArgumentException.class, () -> Reconciliation.audit(Map.of("X", -1L), List.of(), 0));
        fails(IllegalArgumentException.class, () -> Reconciliation.audit(Map.of("  ", 1L), List.of(), 0));
        fails(IllegalArgumentException.class, () -> Reconciliation.audit(Map.of(), List.of(new Posting("", "X", 9)), 0));
        fails(IllegalArgumentException.class, () -> Reconciliation.audit(Map.of(), List.of(), -1));
        fails(ArithmeticException.class, () -> Reconciliation.audit(Map.of(), List.of(payment, extra,
                new Posting("c", "X", -1)), 0));
        var min = List.of(new Posting("m", "X", Long.MIN_VALUE));
        equal(1, Reconciliation.audit(Map.of("X", 0L), min, Long.MAX_VALUE).size(), "Модуль минимального long");
        equal(1, Reconciliation.audit(Map.of("X", Long.MAX_VALUE), min, Long.MAX_VALUE).size(), "Разность вне long");
        equal(Map.of(), Reconciliation.audit(Map.of("X", 0L), List.of(payment), Long.MAX_VALUE), "Ровно допуск");
    }

    private static void generic() {
        Function<Object, String> leftKey = value -> value.toString().substring(0, 1);
        Function<CharSequence, String> leftValue = value -> value.toString().substring(1);
        Function<Number, String> rightKey = number -> number.intValue() < 5 ? "A" : "C";
        Function<Object, String> rightValue = Object::toString;
        BinaryOperator<CharSequence> combine = (a, b) -> "(" + a + "+" + b + ")";
        int[] calls = {0};
        BiPredicate<Object, Object> match = (plan, fact) -> {
            calls[0]++;
            return plan.equals("((x+y)+z)") && fact.equals("(1+2)");
        };
        Map<CharSequence, Difference<CharSequence>> diff =
                Reconciliation.<CharSequence, Number, CharSequence, CharSequence>reconcile(
                        List.of("Ax", "By", "Ay", "Az"), List.of(1, 5, 2),
                        leftKey, rightKey, leftValue, rightValue, combine, match);
        equal(1, calls[0], "Предикат только для общего ключа");
        equal(List.of("B", "C"), List.copyOf(diff.keySet()), "Порядок объединения и аргументов");
        equal(Optional.of("y"), diff.get("B").expected(), "Тип значения");
        equal(Optional.of("5"), diff.get("C").actual(), "Второй тип источника");
        fails(UnsupportedOperationException.class, diff::clear);
        int[] counts = new int[4];
        var empty = Reconciliation.reconcile(List.of("a", "a", "a"), List.of(1, 2),
                row -> { counts[0]++; return "x"; },
                row -> { counts[1]++; return "x"; },
                row -> { counts[2]++; return row.length(); },
                row -> { counts[3]++; return row; },
                Integer::sum, Integer::equals);
        equal(Map.of(), empty, "Сверка совпадающих итогов");
        equal("[3, 2, 3, 2]", Arrays.toString(counts), "Число вызовов функций извлечения");
        var problem = new IllegalStateException("Нет справочника");
        try {
            Reconciliation.reconcile(List.of("X"), List.of("X"), s -> s, s -> s, s -> s, s -> s,
                    String::concat, (a, b) -> { throw problem; });
            throw new AssertionError("Сбой скрыт");
        } catch (IllegalStateException actual) {
            if (actual != problem) throw new AssertionError("Подменена причина", actual);
        }
    }

    public static void main(String[] args) {
        statement();
        boundaries();
        generic();
        System.out.println("OK 23");
    }
}
