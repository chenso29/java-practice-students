package task20;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

public class Check20 {
    private static void check(boolean ok, String why) {
        if (!ok) throw new AssertionError(why);
    }

    private static Delivery done(String company, String id, int ver, String who, int fee) {
        return new Delivery(company, id, ver, who, Status.DELIVERED, fee);
    }

    private static Delivery cancel(String company, String id, int ver, String who) {
        return new Delivery(company, id, ver, who, Status.CANCELLED, 0);
    }

    private static void sample() throws Exception {
        List<Delivery> events = List.of(
                done("A", "1", 1, "Leo", 100), done("A", "1", 2, "Ira", 120),
                done("A", "1", 2, "Ira", 120), done("A", "2", 1, "Ira", 80),
                done("A", "3", 1, "Leo", 70), cancel("A", "3", 2, "Leo"),
                done("A", "4", 1, "Ira", 90), done("A", "4", 1, "Leo", 90),
                done("B", "1", 1, "Ira", 300));
        var result = CourierPayroll.settle(events, Function.identity(), 3, 2, 50);
        check(result.equals(new Report(List.of(
                new Payout("A", "Ira", 2, 200, 50, 250),
                new Payout("B", "Ira", 1, 300, 0, 300)),
                List.of(new OrderKey("A", "4")))), "Пример из условия");
        try {
            result.payouts().clear();
            throw new AssertionError("Список выплат допускает изменение");
        } catch (UnsupportedOperationException expected) {
            // Снимок защищён от записи.
        }
        try {
            result.conflicts().clear();
            throw new AssertionError("Список конфликтов допускает изменение");
        } catch (UnsupportedOperationException expected) {
            // Снимок защищён от записи.
        }
    }

    private static void collision() throws Exception {
        var feed = new ArrayList<Delivery>();
        for (int i = 0; i < 80; i++) {
            feed.add(done("Z", "01", 1, "X", i));
            feed.add(done("Z", "01", 2, "Y", 500));
            feed.add(done("Z", "02", 5, "X", 0));
            feed.add(cancel("Z", "02", 5, "X"));
            feed.add(done("A", "30", 8, "Q", 100));
            feed.add(done("A", "30", 8, "Q", 101));
            feed.add(done("A", "20", 3, "J", 10));
            feed.add(done("A", "20", 3, "K", 10));
        }
        feed.add(done("Z", "02", 5, "X", 0));
        feed.add(done("Z", "03", 1, "B", 500));
        feed.add(done("Z", "04", 1, "M", Integer.MAX_VALUE));
        feed.add(done("Z", "05", 1, "M", Integer.MAX_VALUE));
        var expected = new Report(List.of(
                new Payout("Z", "M", 2, 4294967294L, 70, 4294967364L),
                new Payout("Z", "B", 1, 500, 0, 500),
                new Payout("Z", "Y", 1, 500, 0, 500)),
                List.of(new OrderKey("A", "20"), new OrderKey("A", "30"),
                        new OrderKey("Z", "02")));
        for (int i = 0; i < 12; i++) {
            Collections.shuffle(feed, new Random(i));
            var actual = CourierPayroll.settle(feed, Function.identity(), 1 + i % 6, 2, 70);
            check(actual.equals(expected), "Результат зависит от порядка обработки, прогон " + i);
        }
    }

    private static void parallel() throws Exception {
        var ready = new CountDownLatch(3);
        Set<Thread> seen = ConcurrentHashMap.newKeySet();
        var calls = new AtomicInteger();
        Function<Object, Delivery> decode = raw -> {
            seen.add(Thread.currentThread());
            calls.incrementAndGet();
            ready.countDown();
            try {
                check(ready.await(3, TimeUnit.SECONDS), "Декодирование должно идти параллельно");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AssertionError(e);
            }
            return done("A", raw.toString(), 1, "C", 0);
        };
        List<String> rows = List.of("a", "b", "c", "a", "d");
        var report = CourierPayroll.<CharSequence>settle(rows, decode, 3, 3, 200);
        check(calls.get() == rows.size() && seen.size() == 3, "Число вызовов или размер пула");
        check(report.payouts().equals(List.of(new Payout("A", "C", 4, 0, 200, 200))),
                "Повтор или бесплатная доставка учтены неправильно");
        for (Thread t : seen) {
            t.join(1000);
            check(!t.isAlive(), "Работник не завершился");
        }
    }

    private static void errors() throws Exception {
        List<Delivery> noInput = List.of();
        check(CourierPayroll.settle(noInput, Function.identity(), 1, 1, 0)
                .equals(new Report(List.of(), List.of())), "Пустая ведомость");
        for (int[] args : List.of(new int[]{0, 1, 0}, new int[]{1, 0, 0}, new int[]{1, 1, -1})) {
            try {
                CourierPayroll.settle(noInput, Function.identity(), args[0], args[1], args[2]);
                throw new AssertionError("Параметры ведомости");
            } catch (IllegalArgumentException expected) {
                // Проверяем лимиты до обработки записей.
            }
        }
        try {
            CourierPayroll.settle(List.of("bad1", "bad2"), raw -> {
                throw new IllegalArgumentException(raw);
            }, 2, 1, 0);
            throw new AssertionError("Частичные выплаты при ошибке преобразования");
        } catch (ExecutionException expected) {
            check("bad1".equals(expected.getCause().getMessage()), "Первая ошибка по входному порядку");
        }
        try {
            CourierPayroll.settle(List.of("broken"), raw -> null, 1, 1, 0);
            throw new AssertionError("Пустой результат декодирования");
        } catch (ExecutionException expected) {
            check(expected.getCause() instanceof NullPointerException, "Неверная причина для null");
        }
    }

    private static void cancellation() throws Exception {
        var entered = new CountDownLatch(2);
        var finished = new CountDownLatch(2);
        var gate = new CountDownLatch(1);
        var call = new FutureTask<Void>(() -> {
            try {
                CourierPayroll.settle(List.of("a", "b"), id -> {
                    entered.countDown();
                    try {
                        gate.await();
                        return done("A", id, 1, "X", 100);
                    } catch (InterruptedException stopped) {
                        Thread.currentThread().interrupt();
                        throw new IllegalStateException(stopped);
                    } finally {
                        finished.countDown();
                    }
                }, 2, 1, 0);
                throw new AssertionError("Отмена должна прервать формирование ведомости");
            } catch (InterruptedException expected) {
                check(finished.getCount() == 0, "Работники должны выйти до возврата из settle");
            }
            return null;
        });
        Thread caller = new Thread(call);
        caller.setDaemon(true);
        caller.start();
        try {
            check(entered.await(3, TimeUnit.SECONDS), "Не запустилось декодирование");
            caller.interrupt();
            call.get(3, TimeUnit.SECONDS);
        } finally {
            gate.countDown();
        }
    }

    public static void main(String[] args) throws Exception {
        var suite = new FutureTask<Void>(() -> {
            sample();
            collision();
            parallel();
            errors();
            cancellation();
            return null;
        });
        Thread thread = new Thread(suite);
        thread.setDaemon(true);
        thread.start();
        try {
            suite.get(12, TimeUnit.SECONDS);
        } catch (TimeoutException timeout) {
            thread.interrupt();
            throw new AssertionError("Проверьте завершение пула и отсутствие блокировок", timeout);
        } catch (ExecutionException e) {
            throw new AssertionError("Ошибка проверки", e.getCause());
        }
        for (Runnable invalid : List.<Runnable>of(
                () -> done(" ", "1", 1, "A", 100), () -> done("X", "", 1, "A", 100),
                () -> done("X", "1", 0, "A", 100), () -> done("X", "1", 1, " ", 100),
                () -> done("X", "1", 1, "A", -1),
                () -> new Delivery("X", "1", 1, "A", Status.CANCELLED, 100))) {
            try {
                invalid.run();
                throw new AssertionError("Принята некорректная запись о доставке");
            } catch (IllegalArgumentException expected) { }
        }
        System.out.println("OK 20");
    }
}
