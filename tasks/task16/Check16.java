package task16;

import java.util.*;

public class Check16 {
    public static class More extends CatalogRules { }
    public static class Wrong {
        @Rule(code = "N", order = 1)
        public Optional<Integer> test(String s) { return Optional.of(1); }
    }
    public static class Static {
        @Rule(code = "S", order = 1)
        public static Optional<String> test(String s) { return Optional.empty(); }
    }
    public static class Blank {
        @Rule(code = "  ", order = 0)
        public Optional<String> test(String s) { return Optional.empty(); }
    }
    public static class StringsOnly {
        @Rule(code = "TEXT", order = 1)
        public Optional<String> test(List<String> labels) {
            return labels.stream().filter(String::isBlank).findFirst();
        }
    }
    public static class Generic {
        @Rule(code = "GEN", order = 1)
        public <N extends Number> Optional<String> test(N n) { return Optional.empty(); }
    }
    public interface Plugin<T> {
        Optional<String> test(T value);
    }
    public static class Bridge implements Plugin<String> {
        @Override
        @Rule(code = "REQUIRED", order = 1)
        public Optional<String> test(String value) {
            return value.isBlank() ? Optional.of("Нет значения") : Optional.empty();
        }
    }
    public static class Names {
        int calls;
        @Rule(code = "LEN", order = 1)
        public Optional<String> length(String s) {
            calls++;
            return s.length() > 5 ? Optional.of("Длинное имя") : Optional.empty();
        }
        public void ignore() { throw new AssertionError("Нет аннотации"); }
    }
    public static class Broken {
        final RuntimeException problem = new RuntimeException("Сбой");
        @Rule(code = "BROKEN", order = 1)
        public Optional<String> test(String s) {
            if (s.isEmpty()) return null;
            throw problem;
        }
    }

    private static void equal(Object expected, Object actual) {
        if (!expected.equals(actual)) throw new AssertionError(expected + " != " + actual);
    }

    private static void invalid(Runnable attempt) {
        try {
            attempt.run();
            throw new AssertionError("Конфигурация принята");
        } catch (IllegalArgumentException expected) { }
    }

    public static void main(String[] args) {
        var validator = new Validator<>(Product.class, new DeliveryRules(), new More());
        var issues = validator.check(new Product(" ", 0, 0, Delivery.COURIER));
        equal(List.of(new Violation("TITLE", "Укажите название"),
                new Violation("PRICE", "Проверьте цену"),
                new Violation("WEIGHT", "Укажите вес")), issues);
        equal(List.of(), validator.check(new Product("Кресло", 90000, 0, Delivery.PICKUP)));
        try {
            issues.clear();
            throw new AssertionError("Список можно изменить");
        } catch (UnsupportedOperationException expected) { }
        invalid(() -> new Validator<>(String.class, new Wrong()));
        invalid(() -> new Validator<>(String.class, new Static()));
        invalid(() -> new Validator<>(String.class, new Blank()));
        invalid(() -> new Validator<>(String.class, new More()));
        invalid(() -> new Validator<>(List.class, new StringsOnly()));
        invalid(() -> new Validator<>(Number.class, new Generic()));
        equal(List.of(new Violation("REQUIRED", "Нет значения")),
                new Validator<>(String.class, new Bridge()).check(" "));
        var names = new Names();
        invalid(() -> new Validator<>(String.class, names, names));
        equal(0, names.calls);
        var text = new Validator<>(String.class, names);
        equal(List.of(), text.check("Ира"));
        equal(List.of(new Violation("LEN", "Длинное имя")), text.check("Александр"));
        equal(2, names.calls);
        var broken = new Broken();
        for (String value : List.of("x", "")) {
            try {
                new Validator<>(String.class, broken).check(value);
                throw new AssertionError("Пропущена поломка правила");
            } catch (IllegalStateException e) {
                if (!e.getMessage().contains("BROKEN")) throw new AssertionError("Потерян код");
                if (!value.isEmpty()) equal(broken.problem, e.getCause());
            }
        }
        equal(List.of(), new Validator<>(Integer.class).check(7));
        System.out.println("OK 16");
    }
}
