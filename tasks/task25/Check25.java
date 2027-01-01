package task25;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

public class Check25 {
    private static final LocalDate FROM = LocalDate.of(2026, 4, 1);
    private static final LocalDate UNTIL = FROM.plusMonths(1);

    private static Operation job(String client, int day, String service, long units) {
        return new Operation(client, FROM.withDayOfMonth(day), service, units);
    }

    private static void equal(String what, Object expected, Object actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError(what + ". Ожидалось " + expected + ", получено " + actual);
        }
    }

    private static void fails(Class<? extends RuntimeException> expected, Runnable action) {
        try {
            action.run();
            throw new AssertionError("Ожидалось исключение " + expected.getSimpleName());
        } catch (RuntimeException e) {
            if (!expected.isInstance(e)) throw new AssertionError("Получено другое исключение", e);
        }
    }

    private static void example() {
        var rates = Map.of("PACK", new Packs(FROM, UNTIL, 10, 300),
                "MARK", new Volume(FROM, UNTIL, 5, 40, 25));
        var entries = List.of(
                job("B", 12, "PHOTO", 1), job("B", 12, "MARK", 2),
                job("C", 13, "PHOTO", -2), job("C", 13, "PHOTO", 2),
                job("A", 12, "PACK", -3), job("A", 12, "PACK", 8),
                job("A", 13, "PACK", 1), job("A", 12, "PACK", 5),
                job("A", 13, "MARK", 8));
        var bills = FulfillmentBilling.invoice(entries, Function.identity(), rates);
        equal("Готовый счёт, спорный счёт, нулевой объём", List.of(
                new Bill("A", Optional.of(875L), List.of()),
                new Bill("B", Optional.empty(), List.of(new Gap(FROM.withDayOfMonth(12), "PHOTO")))),
                bills);
        fails(UnsupportedOperationException.class, bills::clear);
        fails(UnsupportedOperationException.class, () -> bills.get(1).missing().clear());
        equal("Нет накладных", List.of(), FulfillmentBilling.invoice(List.<Operation>of(), Function.identity(), rates));
    }

    private static void strategy() {
        AtomicInteger calls = new AtomicInteger();
        var oncePerDay = new Tariff(FROM, FROM.plusDays(2)) {
            @Override
            protected long cost(long units) {
                calls.incrementAndGet();
                return 100 + units;
            }
        };
        var entries = List.of(job("A", 1, "X", 3), job("A", 1, "X", 3), job("A", 2, "X", 5),
                job("B", 1, "X", 0), job("C", 4, "X", 1), job("C", 3, "Z", 5),
                job("C", 3, "B", 5), job("C", 3, "B", 1));
        var result = FulfillmentBilling.invoice(entries, Function.identity(), Map.of("X", oncePerDay));
        equal("Границы тарифов и порядок пробелов", List.of(
                new Bill("A", Optional.of(211L), List.of()),
                new Bill("C", Optional.empty(), List.of(new Gap(FROM.plusDays(2), "B"),
                        new Gap(FROM.plusDays(2), "Z"), new Gap(FROM.plusDays(3), "X")))),
                result);
        equal("Новый тариф вызван однажды за день", 2, calls.get());
        var invalid = new Tariff(FROM, UNTIL) {
            @Override protected long cost(long units) { return -1; }
        };
        fails(IllegalStateException.class, () -> invalid.quote(FROM, 4));
    }

    private static void generics() {
        AtomicInteger calls = new AtomicInteger();
        Function<Object, Operation> convert = row -> {
            calls.incrementAndGet();
            return job("A", 1, "PACK", Long.parseLong(row.toString()));
        };
        List<String> data = List.of("-2", "6", "6");
        Map<String, Packs> free = Map.of("PACK", new Packs(FROM, UNTIL, 10, 0));
        equal("Бесплатная услуга", List.of(new Bill("A", Optional.of(0L), List.of())),
                FulfillmentBilling.<CharSequence>invoice(data, convert, free));
        equal("Вызовы преобразователя", 3, calls.get());
        var problem = new IllegalStateException("Нет связи");
        try {
            FulfillmentBilling.invoice(data, row -> { throw problem; }, free);
            throw new AssertionError("Потерян сбой источника");
        } catch (IllegalStateException e) {
            if (e != problem) throw new AssertionError("Подменена причина", e);
        }
    }

    private static void boundaries() {
        var packs = new Packs(FROM, UNTIL, 10, 300);
        equal("До срока", Optional.empty(), packs.quote(FROM.minusDays(1), 5));
        equal("Полная партия", Optional.of(300L), packs.quote(FROM, 10));
        equal("Новая партия", Optional.of(600L), packs.quote(UNTIL.minusDays(1), 11));
        equal("Конец срока", Optional.empty(), packs.quote(UNTIL, 5));
        equal("Порог равен нулю", Optional.of(6L),
                new Volume(FROM, UNTIL, 0, 100, 2).quote(FROM, 3));
        equal("Большая партия", Optional.of(1L),
                new Packs(FROM, UNTIL, Long.MAX_VALUE, 1).quote(FROM, Long.MAX_VALUE));
        fails(IllegalArgumentException.class, () -> packs.quote(UNTIL, 0));
        fails(IllegalArgumentException.class, () -> new Packs(UNTIL, FROM, 1, 0));
        fails(IllegalArgumentException.class, () -> new Packs(FROM, UNTIL, 0, 1));
        fails(IllegalArgumentException.class, () -> new Volume(FROM, UNTIL, 1, -1, 0));
        fails(IllegalArgumentException.class, () -> FulfillmentBilling.invoice(
                List.of(job("B", 1, "X", -1), job("B", 2, "X", 2)), Function.identity(), Map.of()));
        fails(ArithmeticException.class, () -> packs.quote(FROM, Long.MAX_VALUE));
        var rates = Map.of("PACK", new Packs(FROM, UNTIL, 100, Long.MAX_VALUE));
        fails(ArithmeticException.class, () -> FulfillmentBilling.invoice(
                List.of(job("A", 1, "PACK", 1), job("A", 2, "PACK", 1)), Function.identity(), rates));
        equal("В спорном счёте не складываем известные суммы",
                List.of(new Bill("A", Optional.empty(), List.of(new Gap(FROM, "X")))),
                FulfillmentBilling.invoice(List.of(job("A", 1, "PACK", 1), job("A", 2, "PACK", 1),
                        job("A", 1, "X", 1)), Function.identity(), rates));
    }

    public static void main(String[] args) {
        example();
        strategy();
        generics();
        boundaries();
        System.out.println("OK 25");
    }
}
