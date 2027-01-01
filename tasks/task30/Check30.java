package task30;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

public class Check30 {
    private record Row(String contract, Event event) {}

    private static Row bill(String contract, String id, long amount) {
        return new Row(contract, new Event(id, Kind.INVOICE, amount, ""));
    }

    private static Row pay(String contract, String id, long amount) {
        return new Row(contract, new Event(id, Kind.PAYMENT, amount, ""));
    }

    private static Row reverse(String contract, String id, String target) {
        return new Row(contract, new Event(id, Kind.REVERSE, 0, target));
    }

    private static void equal(Object expected, Object actual) {
        if (!expected.equals(actual)) throw new AssertionError("Ожидалось " + expected + ", получено " + actual);
    }

    private static void immutable(List<?> data) {
        try {
            data.clear();
            throw new AssertionError("Список изменяем");
        } catch (UnsupportedOperationException expected) { }
    }

    private static void check(boolean ok, String why) {
        if (!ok) throw new AssertionError(why);
    }

    private static Report run(List<Row> rows, int workers) throws Exception {
        return PaymentProcessor.close(rows, Row::contract, Row::event, workers);
    }

    private static void money() throws Exception {
        List<Row> data = List.of(pay("B", "P1", 500), bill("A", "I1", 400), pay("A", "P1", 600),
                bill("B", "I1", 300), bill("A", "I2", 500), pay("A", "P2", 450),
                reverse("A", "R1", "P1"), pay("A", "P1", 600), reverse("A", "R2", "P1"));
        var a = new Account("A", 900, 450, 0, List.of(new Open("I2", 450)), List.of("R2"));
        var b = new Account("B", 300, 500, 200, List.of(), List.of());
        var expected = new Report(List.of(a, b), 450, 200);
        var actual = run(data, 4);
        equal(expected, actual);
        equal(expected, run(data, 1));
        equal(expected, run(List.of(data.get(1), data.get(2), data.get(4), data.get(5),
                data.get(6), data.get(7), data.get(8), data.get(0), data.get(3)), 2));
        immutable(actual.accounts());
        immutable(actual.accounts().get(0).open());
        immutable(actual.accounts().get(0).rejected());
        var early = reverse("X", "R1", "P");
        var left = run(List.of(early, pay("X", "P", 25), early, bill("X", "Y", 70),
                bill("X", "B", 40), reverse("X", "R2", "B"), reverse("X", "R3", "Z")), 2);
        equal(List.of(new Open("Y", 45), new Open("B", 40)), left.accounts().get(0).open());
        equal(List.of("R1", "R2", "R3"), left.accounts().get(0).rejected());
        equal(85L, left.debt());
        var large = run(List.of(pay("A", "P", 4_000_000_000L), bill("B", "P", 5_000_000_000L)), 4);
        equal(4_000_000_000L, large.credit());
        equal(5_000_000_000L, large.debt());
        var voidOnly = run(List.of(reverse("X", "R", "P"), reverse("X", "R", "P"),
                pay("Y", "P", 17), reverse("Y", "R", "P")), 1);
        equal(List.of(new Account("X", 0, 0, 0, List.of(), List.of("R")),
                new Account("Y", 0, 0, 0, List.of(), List.of())), voidOnly.accounts());
        equal(0L, voidOnly.debt());
        equal(0L, voidOnly.credit());
        equal(new Report(List.of(), 0, 0), run(List.of(), 1));
        try {
            PaymentProcessor.close(List.of("X"),
                    row -> { throw new AssertionError("contractOf до проверки лимита"); },
                    row -> { throw new AssertionError("decode до проверки лимита"); }, 0);
            throw new AssertionError("Нет проверки числа работников");
        } catch (IllegalArgumentException expectedError) { }
        try {
            run(List.of(), -1);
            throw new AssertionError("Пустая выписка с неверным лимитом");
        } catch (IllegalArgumentException expectedError) { }
    }

    private static void failures() throws Exception {
        try {
            run(List.of(bill("X", "1", 7), bill("X", "1", 8)), 1);
            throw new AssertionError("Конфликт пропущен");
        } catch (ExecutionException expected) {
            check(expected.getCause() instanceof IllegalArgumentException, "Неверная причина конфликта");
        }
        var a = new IllegalStateException("A");
        var z = new IllegalStateException("Z");
        var calls = new AtomicInteger();
        try {
            PaymentProcessor.close(List.of("Z", "A", "A"), Function.identity(), key -> {
                calls.incrementAndGet();
                if (key.equals("Z")) throw z;
                throw a;
            }, 1);
            throw new AssertionError("Нельзя вернуть частичный отчёт");
        } catch (ExecutionException expected) {
            check(expected.getCause() == a, "Первое исключение по договору");
            equal(2, calls.get());
        }
    }

    private static void workers() throws Exception {
        List<String> input = List.of("B1", "A1", "B2", "A2", "A2", "C1");
        Thread caller = Thread.currentThread();
        var keys = new ArrayList<String>();
        Function<Object, String> contract = raw -> {
            check(caller == Thread.currentThread(), "Номер договора вычисляется в вызывающем потоке");
            keys.add(raw.toString());
            return raw.toString().substring(0, 1);
        };
        var firstTwo = new CountDownLatch(2);
        var count = new AtomicInteger();
        var sequences = new ConcurrentHashMap<String, List<String>>();
        Set<Thread> used = ConcurrentHashMap.newKeySet();
        Function<CharSequence, Event> decode = raw -> {
            used.add(Thread.currentThread());
            count.incrementAndGet();
            String key = raw.subSequence(0, 1).toString();
            check(keys.equals(input), "Сначала нужно разобрать все номера договоров");
            sequences.computeIfAbsent(key, k -> new java.util.concurrent.CopyOnWriteArrayList<>())
                    .add(raw.toString());
            firstTwo.countDown();
            try {
                check(firstTwo.await(4, TimeUnit.SECONDS), "Договоры обрабатываются последовательно");
            } catch (InterruptedException e) {
                throw new AssertionError(e);
            }
            return new Event(raw.toString(), Kind.PAYMENT, 1, "");
        };
        var report = PaymentProcessor.<CharSequence>close(input, contract, decode, 2);
        equal(input, keys);
        equal(input.size(), count.get());
        equal(5L, report.credit());
        equal(List.of("A1", "A2", "A2"), sequences.get("A"));
        equal(List.of("B1", "B2"), sequences.get("B"));
        check(!used.contains(caller) && used.size() == 2, "Нужны два работника");
        for (Thread worker : used) {
            worker.join(1000);
            check(!worker.isAlive(), "Работник не остановлен");
        }
    }

    private static void cancellation() throws Exception {
        var started = new CountDownLatch(2);
        var gate = new CountDownLatch(1);
        var ended = new AtomicInteger();
        var call = new FutureTask<Void>(() -> {
            try {
                PaymentProcessor.close(List.of("A", "B"), Function.identity(), key -> {
                    started.countDown();
                    try {
                        check(gate.await(5, TimeUnit.SECONDS), "Не обработано прерывание");
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new IllegalStateException(e);
                    } finally {
                        ended.incrementAndGet();
                    }
                    return pay(key, "P", 1).event();
                }, 2);
                throw new AssertionError("Прерывание диспетчера потеряно");
            } catch (InterruptedException expected) {
                equal(2, ended.get());
            }
            return null;
        });
        var caller = new Thread(call);
        caller.setDaemon(true);
        caller.start();
        try {
            check(started.await(4, TimeUnit.SECONDS), "Два договора не запущены");
            caller.interrupt();
            call.get(3, TimeUnit.SECONDS);
        } finally {
            gate.countDown();
        }
    }

    public static void main(String[] args) throws Exception {
        money();
        failures();
        workers();
        cancellation();
        System.out.println("OK 30");
    }
}
