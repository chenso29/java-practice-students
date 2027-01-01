package task29;

import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public class Check29 {
    private static void check(boolean ok, String why) {
        if (!ok) throw new AssertionError(why);
    }

    private static void await(CountDownLatch latch, String why) throws InterruptedException {
        check(latch.await(5, TimeUnit.SECONDS), why);
    }

    private static void offers() throws Exception {
        for (int[] limits : List.of(new int[]{0, 1, 1}, new int[]{1, -1, 0}, new int[]{1, 1, -1})) {
            try {
                Dispatch.request(List.of(), limits[0], limits[1], limits[2]);
                throw new AssertionError("Нет проверки лимитов");
            } catch (IllegalArgumentException expected) { }
        }
        check(Dispatch.request(List.of(), 1, 0, 0).isEmpty(), "Нет партнёров");

        class Fleet implements Callable<Offer> {
            public Offer call() { return new Offer("Z", 0, 0); }
        }
        List<Fleet> free = List.of(new Fleet());
        check(Dispatch.request(free, 2, 0, 0).equals(Optional.of(new Offer("Z", 0, 0))),
                "Нулевой тариф и конкретный тип поставщика");

        List<Callable<Offer>> tooMuch = List.of(
                () -> { throw new IOException(); }, () -> null,
                () -> new Offer("A", 26, 10), () -> new Offer("B", 25, 101));
        check(Dispatch.request(tooMuch, 3, 25, 100).isEmpty(), "Не путай превышение лимитов со сбоем");
    }

    private static void allFailed() throws Exception {
        var bCalled = new CountDownLatch(1);
        var a = new IOException("A");
        var b = new InterruptedException("B");
        List<Callable<Offer>> calls = List.of(
                () -> { await(bCalled, "B не запущена"); throw a; },
                () -> { bCalled.countDown(); throw b; },
                () -> null, () -> new Offer(null, 2, 3), () -> new Offer(" ", 2, 3),
                () -> new Offer("Y", -1, 0), () -> new Offer("Z", 0, -1));
        try {
            Dispatch.request(calls, 2, 30, 500);
            throw new AssertionError("Отсутствует общая ошибка");
        } catch (NoResponseException expected) {
            Throwable[] reasons = expected.getSuppressed();
            check(reasons.length == calls.size(), "Число причин");
            check(reasons[0] == a && reasons[1] == b, "Порядок или подмена исключений");
            for (int i = 2; i < reasons.length; i++) {
                check(reasons[i] instanceof IllegalArgumentException, "Некорректный ответ " + i);
            }
        }
    }

    private static void parallelLimit() throws Exception {
        var active = new AtomicInteger();
        var peak = new AtomicInteger();
        var count = new AtomicInteger();
        var firstTwo = new CountDownLatch(2);
        Callable<Offer> same = () -> {
            count.incrementAndGet();
            int running = active.incrementAndGet();
            try {
                peak.accumulateAndGet(running, Math::max);
                firstTwo.countDown();
                await(firstTwo, "Нет параллельной работы");
                return new Offer("X", 50, 5);
            } finally {
                active.decrementAndGet();
            }
        };
        check(Dispatch.request(Collections.nCopies(16, same), 2, 10, 5).isEmpty(), "Неверная подача");
        check(count.get() == 16 && peak.get() == 2 && active.get() == 0, "Лимит или повторы");
    }

    private static void winner() throws Exception {
        var started = new CountDownLatch(1);
        var interrupted = new AtomicBoolean();
        var finished = new AtomicBoolean();
        var gate = new CountDownLatch(1);
        var valid = new Offer("D", 25, 180_000);
        List<Callable<Offer>> calls = List.of(
                () -> {
                    started.countDown();
                    try {
                        await(gate, "Диспетчер ждёт службу A вместо готового ответа D");
                        return null;
                    } catch (InterruptedException e) {
                        interrupted.set(true);
                        throw e;
                    } finally {
                        finished.set(true);
                    }
                },
                () -> new Offer("B", 5, 185_000),
                () -> { throw new IOException(); },
                () -> { await(started, "Служба A не запущена"); return valid; });
        try {
            check(Dispatch.request(calls, 3, 25, 180_000).equals(Optional.of(valid)), "Ответ на границе");
            check(interrupted.get() && finished.get(), "А не отменена или не завершена");
        } finally {
            gate.countDown();
        }
    }

    private static void cancel() throws Exception {
        var both = new CountDownLatch(2);
        var gate = new CountDownLatch(1);
        var exited = new AtomicInteger();
        Callable<Offer> slow = () -> {
            both.countDown();
            try {
                await(gate, "Партнёр не прерван");
                return null;
            } finally {
                exited.incrementAndGet();
            }
        };
        var task = new FutureTask<Void>(() -> {
            try {
                Dispatch.request(List.of(slow, slow), 2, 2, 100);
                throw new AssertionError("Диспетчер потерял прерывание");
            } catch (InterruptedException expected) {
                check(exited.get() == 2, "Остались работающие партнёры");
            }
            return null;
        });
        var caller = new Thread(task);
        caller.setDaemon(true);
        caller.start();
        try {
            await(both, "Не запустились обе службы");
            caller.interrupt();
            task.get(3, TimeUnit.SECONDS);
        } finally {
            gate.countDown();
        }
    }

    public static void main(String[] args) throws Exception {
        offers();
        allFailed();
        parallelLimit();
        winner();
        cancel();
        System.out.println("OK 29");
    }
}
