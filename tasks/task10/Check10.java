package task10;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

public final class Check10 {
    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new AssertionError(message);
        }
    }

    private static void readOnly(List<?> list) {
        try {
            list.clear();
            throw new AssertionError("Список доступен для записи");
        } catch (UnsupportedOperationException expected) {
            // Доступен только для чтения.
        }
    }

    public static void main(String[] args) {
        var catalog = Map.of("AB-1", 100, "X", 50, "BIG", 2_000_000_000);
        List<String> rows = List.of("ab-1|121|4", " AB-1 | 120 | 0 ", "ab-1|90|2", "Y|12|2",
                "X|25|", "X|25|1", "X|80|3", "X|1", "BIG|2147483647|6");
        List<Object> sent = new ArrayList<>();
        var batch = PriceImporter.importPrices(rows, catalog, sent::add);
        var offers = List.of(new Offer("AB-1", 120, 0), new Offer("X", 25, 1),
                new Offer("BIG", Integer.MAX_VALUE, 6));
        check(batch.accepted().equals(offers) && sent.equals(offers), "Порядок, нормализация и граница цены");
        check(batch.problems().equals(List.of(
                new Problem(1, "price", "REVIEW"),
                new Problem(3, "unique", "DUPLICATE"),
                new Problem(4, "catalog", "UNKNOWN"),
                new Problem(5, "parse", "STOCK"),
                new Problem(7, "price", "REVIEW"),
                new Problem(8, "split", "COLUMNS"))), "Диагностика и порядок правил");
        readOnly(batch.accepted());
        readOnly(batch.problems());
        check(PriceImporter.importPrices(rows, catalog, x -> {}).equals(batch), "Изоляция двух импортов");
        check(PriceImporter.importPrices(List.of(), catalog, x -> {}).accepted().isEmpty(), "Пустая партия");

        var bad = PriceImporter.importPrices(List.of("|0|", "X|0|4", "X|1|-2", "X|2147483648|0",
                "X|2|0|", "Я|5|0", "X|+4|1", "X|3|2147483648"), catalog, x -> {
                    throw new AssertionError("Выгружены некорректные данные");
                });
        check(bad.problems().stream().map(Problem::code).toList().equals(
                List.of("SKU", "PRICE", "STOCK", "PRICE", "COLUMNS", "SKU", "PRICE", "STOCK")),
                "Проверка формата и диапазонов");

        var codes = new AtomicInteger();
        var lastStep = new AtomicInteger();
        Function<CharSequence, Integer> length = CharSequence::length;
        var base = Pipeline.<String>start().map("length", length);
        Pipeline<String, Number> branch = base
                .require("min", n -> n >= 2, () -> "SHORT-" + codes.incrementAndGet())
                .map("double", n -> {
                    lastStep.incrementAndGet();
                    return n * 2;
                });
        var result = branch.run(List.of("a", "bbb", "cd"), n -> {});
        check(result.accepted().equals(List.of(6, 4)) && result.problems().equals(
                List.of(new Problem(1, "min", "SHORT-1"))), "Разные типы и ленивый код ошибки");
        check(codes.get() == 1 && lastStep.get() == 2, "Остановка на первой ошибке");
        check(base.run(List.of("a"), n -> {}).accepted().equals(List.of(1)), "Изменена базовая цепочка");
        List<Integer> mutable = new ArrayList<>(List.of(1));
        var snapshot = new Batch<>(mutable, List.of());
        mutable.clear();
        check(snapshot.accepted().equals(List.of(1)), "Защитная копия");

        var invalid = base.map("broken", n -> { throw new IllegalArgumentException(); })
                .run(List.of("a"), x -> {});
        check(invalid.problems().equals(List.of(new Problem(1, "broken", "INVALID"))),
                "Исключение без текста");
        var failure = new IllegalArgumentException("Сбой записи");
        try {
            PriceImporter.importPrices(rows, catalog, offer -> { throw failure; });
            throw new AssertionError("Пропущен сбой получателя");
        } catch (IllegalArgumentException ex) {
            check(ex == failure, "Подмена сбоя получателя");
        }
        try {
            base.require("fault", n -> { throw failure; }, () -> "NO")
                    .map("later", n -> n + 1).run(List.of("a"), x -> {});
            throw new AssertionError("Ошибка предиката превращена в ошибку данных");
        } catch (IllegalArgumentException ex) {
            check(ex == failure, "Ошибка предиката потеряна");
        }
        try {
            base.require("fault", n -> false, () -> { throw failure; })
                    .map("later", n -> n + 1).run(List.of("a"), x -> {});
            throw new AssertionError("Ошибка поставщика кода превращена в отказ строки");
        } catch (IllegalArgumentException ex) {
            check(ex == failure, "Ошибка поставщика кода потеряна");
        }
        System.out.println("OK 10");
    }
}
