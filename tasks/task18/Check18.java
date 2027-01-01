package task18;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

public class Check18 {
    private static void check(boolean ok, String why) {
        if (!ok) throw new AssertionError(why);
    }

    private static void invalid(Callable<?> call) throws Exception {
        try {
            call.call();
            throw new AssertionError("Ожидалось IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // Контракт неверного запроса.
        }
    }

    private static void race(int count, Job job) throws Exception {
        var pool = Executors.newFixedThreadPool(count, work -> {
            Thread t = new Thread(work);
            t.setDaemon(true);
            return t;
        });
        var ready = new CountDownLatch(count);
        var go = new CountDownLatch(1);
        var results = new ArrayList<java.util.concurrent.Future<Void>>();
        try {
            for (int i = 0; i < count; i++) {
                int id = i;
                results.add(pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    job.run(id);
                    return null;
                }));
            }
            check(ready.await(3, TimeUnit.SECONDS), "Не все участники готовы");
            go.countDown();
            for (var result : results) result.get(6, TimeUnit.SECONDS);
        } catch (TimeoutException timeout) {
            throw new AssertionError("Возможная взаимная блокировка", timeout);
        } finally {
            pool.shutdownNow();
        }
    }

    @FunctionalInterface
    private interface Job {
        void run(int id) throws Exception;
    }

    public static void main(String[] args) throws Exception {
        invalid(() -> new TankNetwork(List.of()));
        invalid(() -> new TankNetwork(List.of(new Tank(2, 3))));
        var net = new TankNetwork(List.of(new Tank(10, 8), new Tank(5, 1),
                                     new Tank(6, 3)));
        var before = net.snapshot();
        check(!net.redistribute(Map.of(0, -6, 1, 2, 2, 4)), "Переполнение третьего бака");
        check(net.snapshot().equals(before), "Частичное изменение при отказе");
        check(!net.transfer(1, 0, 2), "Нехватка в источнике");
        check(net.redistribute(Map.of(0, -6, 1, 3, 2, 3)), "Допустимый план");
        check(net.snapshot().equals(List.of(2, 4, 6)), "Результат плана");
        check(before.equals(List.of(8, 1, 3)), "Старый снимок изменился");
        try {
            before.set(0, 99);
            throw new AssertionError("Снимок допускает запись");
        } catch (UnsupportedOperationException expected) {
            // Снимок неизменяем.
        }
        invalid(() -> net.transfer(0, 0, 1));
        invalid(() -> net.transfer(0, 1, 0));
        invalid(() -> net.transfer(-1, 1, 2));
        invalid(() -> net.redistribute(Map.of(1, 0, 0, -1, 2, 1)));
        invalid(() -> net.redistribute(Map.of(0, 1, 1, -2)));
        invalid(() -> net.redistribute(Map.of(0, Integer.MAX_VALUE, 1, Integer.MAX_VALUE, 2, 2)));
        Thread.currentThread().interrupt();
        try {
            net.transfer(1, 0, 1);
            throw new AssertionError("Прерванный вызов не должен захватить первый замок");
        } catch (InterruptedException expected) {
            check(net.snapshot().equals(List.of(2, 4, 6)), "Изменение при прерывании");
        } finally {
            Thread.interrupted();
        }

        var last = new TankNetwork(List.of(new Tank(1, 1), new Tank(50, 0)));
        var winners = new AtomicInteger();
        race(16, id -> {
            if (last.transfer(0, 1, 1)) winners.incrementAndGet();
        });
        check(winners.get() == 1 && last.snapshot().equals(List.of(0, 1)), "Последний литр ушёл дважды");

        var full = new Tank(12000, 6000);
        var loop = new TankNetwork(List.of(full, full));
        race(5, id -> {
            for (int round = 0; round < 1500; round++) {
                if (id == 4) {
                    var snap = loop.snapshot();
                    check(snap.get(0) + snap.get(1) == 12000, "Несогласованный снимок");
                } else {
                    check(loop.transfer(id % 2, 1 - id % 2, 1), "Неожиданный отказ");
                }
            }
        });
        check(loop.snapshot().equals(List.of(6000, 6000)), "Потерянные обновления");

        var station = new TankNetwork(List.of(new Tank(200, 200),
                new Tank(120, 0), new Tank(400, 0)));
        var applied = new AtomicInteger();
        race(8, id -> {
            for (int i = 0; i < 50; i++) {
                if (station.redistribute(Map.of(0, -3, 1, 2, 2, 1))) applied.incrementAndGet();
            }
        });
        check(applied.get() == 60 && station.snapshot().equals(List.of(20, 120, 60)),
                "При заполнении второго бака должны остановиться и перемещения в третий");
        System.out.println("OK 18");
    }
}
