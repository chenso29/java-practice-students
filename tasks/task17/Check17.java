package task17;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.IntStream;

public class Check17 {
    private static void check(boolean ok, String why) {
        if (!ok) throw new AssertionError(why);
    }

    private static void expect(Class<? extends Exception> type, Callable<?> call) {
        try {
            call.call();
        } catch (Exception e) {
            if (type.isInstance(e)) return;
            throw new AssertionError("Ожидалось " + type, e);
        }
        throw new AssertionError("Не возникло " + type);
    }

    private static Thread start(FutureTask<?> work) {
        Thread thread = new Thread(work);
        thread.setDaemon(true);
        thread.start();
        return thread;
    }

    // Дожидаемся реального ожидания на мониторе. Таймаут ограничивает ошибочную реализацию.
    private static void waiting(Thread t) {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
        while (t.isAlive() && t.getState() != Thread.State.WAITING && System.nanoTime() < end) {
            Thread.yield();
        }
        check(t.getState() == Thread.State.WAITING, "Поток должен ждать сигнала");
    }

    private static void competingReaders() throws Exception {
        var channel = new Buffer<Integer>(3);
        var readers = new ArrayList<FutureTask<List<Integer>>>();
        var writers = new ArrayList<FutureTask<Void>>();
        for (int i = 0; i < 3; i++) {
            FutureTask<List<Integer>> reader = new FutureTask<>(() -> {
                var result = new ArrayList<Integer>();
                while (true) {
                    var item = channel.take();
                    if (item.isEmpty()) return result;
                    result.add(item.get());
                }
            });
            readers.add(reader);
            start(reader);
        }
        for (int i = 0; i < 2; i++) {
            int offset = i * 300;
            FutureTask<Void> writer = new FutureTask<>(() -> {
                for (int j = 0; j < 300; j++) channel.put(offset + j);
                return null;
            });
            writers.add(writer);
            start(writer);
        }
        for (var writer : writers) writer.get(3, TimeUnit.SECONDS);
        channel.close();
        var all = new ArrayList<Integer>();
        for (var reader : readers) all.addAll(reader.get(3, TimeUnit.SECONDS));
        all.sort(Integer::compare);
        check(all.equals(IntStream.range(0, 600).boxed().toList()),
                "Один из читателей получил дубль или потерял элемент");
    }

    private static void run() throws Exception {
        expect(IllegalArgumentException.class, () -> new Buffer<>(0));
        Buffer<String> q = new Buffer<>(2);
        expect(NullPointerException.class, () -> { q.put(null); return null; });
        q.put("A");
        q.put("B");
        FutureTask<Void> sender = new FutureTask<>(() -> {
            expect(IllegalStateException.class, () -> { q.put("C"); return null; });
            return null;
        });
        waiting(start(sender));
        q.close();
        q.close();
        sender.get(2, TimeUnit.SECONDS);
        check(q.take().equals(Optional.of("A")) && q.take().equals(Optional.of("B")),
                "Закрытие должно сохранить очередь и порядок");
        check(q.take().isEmpty() && q.take().isEmpty(), "Поток данных уже завершён");
        expect(IllegalStateException.class, () -> { q.put("D"); return null; });

        var empty = new Buffer<Integer>(1);
        var one = new FutureTask<>(empty::take);
        var two = new FutureTask<>(empty::take);
        waiting(start(one));
        waiting(start(two));
        empty.close();
        check(one.get(2, TimeUnit.SECONDS).isEmpty() && two.get(2, TimeUnit.SECONDS).isEmpty(),
                "Оба читателя должны узнать о закрытии");

        var live = new Buffer<Integer>(1);
        FutureTask<Void> reader = new FutureTask<>(() -> {
            expect(InterruptedException.class, live::take);
            return null;
        });
        Thread r = start(reader);
        waiting(r);
        r.interrupt();
        reader.get(2, TimeUnit.SECONDS);
        live.put(1);
        FutureTask<Void> writer = new FutureTask<>(() -> {
            expect(InterruptedException.class, () -> { live.put(2); return null; });
            return null;
        });
        Thread w = start(writer);
        waiting(w);
        w.interrupt();
        writer.get(2, TimeUnit.SECONDS);
        live.close();
        check(live.take().equals(Optional.of(1)) && live.take().isEmpty(), "Прерывание изменило данные");

        competingReaders();
        var bursts = LatencyMonitor.observe(List.of(3, 5, 9, 1, 5, 6), 1, 5);
        check(bursts.equals(List.of(new Burst(1, 3, 9), new Burst(4, 6, 6))),
                "Пример с последней незаконченной серией");
        expect(UnsupportedOperationException.class, () -> { bursts.clear(); return null; });
        check(LatencyMonitor.observe(List.of(), 3, 0).isEmpty(), "Пустая запись");
        check(LatencyMonitor.observe(List.of(-3, -2, -4), 2, -3).equals(List.of(new Burst(0, 2, -2))),
                "Пик отрицательной серии");
        var data = IntStream.range(0, 2000).boxed().toList();
        check(LatencyMonitor.observe(data, 1, 10).equals(List.of(new Burst(10, 2000, 1999))),
                "Длинная запись не должна терять отсчёты");
        Thread.currentThread().interrupt();
        try {
            expect(InterruptedException.class, () -> LatencyMonitor.observe(data, 1, 10));
        } finally {
            Thread.interrupted();
        }
    }

    public static void main(String[] args) throws Exception {
        var suite = new FutureTask<Void>(() -> { run(); return null; });
        Thread t = start(suite);
        try {
            suite.get(10, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            t.interrupt();
            throw new AssertionError("Зависание. Проверьте ожидания и закрытие", e);
        } catch (ExecutionException e) {
            throw new AssertionError("Ошибка проверки", e.getCause());
        }
        System.out.println("OK 17");
    }
}
