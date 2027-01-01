package task19;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public class Check19 {
    private static void check(boolean ok, String why) {
        if (!ok) throw new AssertionError(why);
    }

    private static Thread start(FutureTask<?> task) {
        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
        return thread;
    }

    private static void await(CountDownLatch latch, String why) throws InterruptedException {
        check(latch.await(3, TimeUnit.SECONDS), why);
    }

    private static void limits() throws Exception {
        var allReading = new CountDownLatch(4);
        var twoInside = new CountDownLatch(2);
        var active = new AtomicInteger();
        var peak = new AtomicInteger();
        var reads = new AtomicInteger();
        var restored = new AtomicInteger();
        Set<Thread> workers = ConcurrentHashMap.newKeySet();
        List<Reel> reels = new ArrayList<>();
        for (int i = 0; i < 32; i++) {
            String id = "film-" + i;
            reels.add(new Reel(id, () -> {
                workers.add(Thread.currentThread());
                reads.incrementAndGet();
                allReading.countDown();
                await(allReading, "Лицензии не должны ограничивать чтение");
                return id;
            }, raw -> {
                int count = active.incrementAndGet();
                try {
                    peak.accumulateAndGet(count, Math::max);
                    twoInside.countDown();
                    await(twoInside, "Две реставрации должны идти одновременно");
                    restored.incrementAndGet();
                    return raw + "!";
                } finally {
                    active.decrementAndGet();
                }
            }));
        }
        var result = RestorationStudio.process(reels, 4, 2);
        check(result.size() == reels.size() && reads.get() == reels.size()
                && restored.get() == reels.size(), "Число вызовов");
        check(peak.get() == 2 && active.get() == 0, "Нарушение числа лицензий");
        check(workers.size() == 4, "Размер пула");
        for (Thread worker : workers) {
            worker.join(1000);
            check(!worker.isAlive(), "После возврата остался поток пула");
        }
        for (int i = 0; i < reels.size(); i++) {
            String id = reels.get(i).id();
            check(result.get(i).equals(new Report(id, Status.READY, id + "!")),
                    "Порядок отчётов или передача исходника");
        }
        try {
            result.clear();
            throw new AssertionError("Список отчётов должен быть неизменяемым");
        } catch (UnsupportedOperationException expected) {
            // Отчёты защищены от внешних изменений.
        }
    }

    private static void errors() throws Exception {
        for (int[] args : List.of(new int[]{0, 1}, new int[]{1, -3})) {
            try {
                RestorationStudio.process(List.of(), args[0], args[1]);
                throw new AssertionError("Недопустимый размер пула или число лицензий");
            } catch (IllegalArgumentException expected) {
                // Проверяем даже для пустого ввода.
            }
        }
        check(RestorationStudio.process(List.of(), 1, 2).isEmpty(), "Пустая заявка");
        var secondRestored = new CountDownLatch(1);
        var first = new Reel("first", () -> {
            await(secondRestored, "Второе задание должно суметь обогнать первое");
            return "A";
        }, raw -> raw);
        var second = new Reel("second", () -> "B", raw -> {
            secondRestored.countDown();
            return raw;
        });
        check(RestorationStudio.process(List.of(first, second), 2, 1).equals(List.of(
                new Report("first", Status.READY, "A"),
                new Report("second", Status.READY, "B"))),
                "Порядок завершения не должен влиять на опись");
        List<Reel> reels = List.of(
                new Reel("A", () -> "abc", String::toUpperCase),
                new Reel("B", () -> { throw new IOException(); },
                        raw -> { throw new AssertionError("Вызов после сбоя чтения"); }),
                new Reel("A", () -> "x", raw -> { throw new IOException(); }),
                new Reel("C", () -> null, raw -> raw),
                new Reel("D", () -> "y", raw -> null),
                new Reel("E", () -> "ok", raw -> raw));
        var result = RestorationStudio.process(reels, 1, 1);
        check(result.equals(List.of(
                new Report("A", Status.READY, "ABC"),
                new Report("B", Status.READ_ERROR, ""),
                new Report("A", Status.RESTORE_ERROR, ""),
                new Report("C", Status.READ_ERROR, ""),
                new Report("D", Status.RESTORE_ERROR, ""),
                new Report("E", Status.READY, "ok"))), "Ошибки или утечка разрешения");
        try {
            RestorationStudio.process(List.of(new Reel("X", () -> {
                throw new InterruptedException();
            }, raw -> raw)), 1, 1);
            throw new AssertionError("Прерывание работника нельзя превращать в ошибку чтения");
        } catch (ExecutionException expected) {
            check(expected.getCause() instanceof InterruptedException, "Причина потеряна");
        }
    }

    private static void cancel() throws Exception {
        var entered = new CountDownLatch(1);
        var exited = new AtomicBoolean();
        var gate = new CountDownLatch(1);
        var reel = new Reel("slow", () -> "raw", raw -> {
            entered.countDown();
            try {
                gate.await();
                return raw;
            } finally {
                exited.set(true);
            }
        });
        var call = new FutureTask<Void>(() -> {
            try {
                RestorationStudio.process(List.of(reel, reel, reel), 2, 1);
                throw new AssertionError("Вызов должен завершиться прерыванием");
            } catch (InterruptedException expected) {
                check(exited.get(), "Вызов вернулся до завершения реставрации");
            }
            return null;
        });
        Thread caller = start(call);
        try {
            await(entered, "Не началась реставрация");
            caller.interrupt();
            call.get(3, TimeUnit.SECONDS);
        } finally {
            gate.countDown();
        }
    }

    public static void main(String[] args) throws Exception {
        var suite = new FutureTask<Void>(() -> {
            errors();
            limits();
            cancel();
            return null;
        });
        Thread t = start(suite);
        try {
            suite.get(12, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            t.interrupt();
            throw new AssertionError("Зависание. Проверьте возврат разрешений семафора", e);
        } catch (ExecutionException e) {
            throw new AssertionError("Ошибка проверки", e.getCause());
        }
        System.out.println("OK 19");
    }
}
