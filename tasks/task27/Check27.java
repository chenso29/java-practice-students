package task27;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;

public class Check27 {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static void failWith(Class<? extends RuntimeException> type, Runnable operation) {
        try {
            operation.run();
            throw new AssertionError("Нет ожидаемой ошибки " + type);
        } catch (RuntimeException error) {
            if (!type.isInstance(error)) throw error;
        }
    }

    private static void await(CountDownLatch latch, String why) {
        try {
            check(latch.await(5, TimeUnit.SECONDS), why);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Ожидание прервано", error);
        }
    }

    private static void prices() {
        var time = new AtomicLong(100);
        var calls = new AtomicInteger();
        Function<Object, Integer> loader = key -> {
            int n = calls.incrementAndGet();
            if (n == 1) time.set(104);
            return 430 + n * 20;
        };
        var cache = new PriceCache<String, Number>(10, time::get, loader);
        cache.invalidate("X");
        check(cache.peek("X").isEmpty() && calls.get() == 0, "Промах не должен обращаться к поставщику");
        check(cache.get("X").equals(450), "Первая цена");
        time.set(113);
        check(cache.get(new String("X")).equals(450) && calls.get() == 1, "Отсчёт от завершения");
        time.set(114);
        check(cache.peek("X").isEmpty(), "Истёкшая цена");
        check(cache.get("X").equals(470) && calls.get() == 2, "Обновление на границе");
        time.set(115);
        cache.invalidate("X");
        check(cache.peek("X").isEmpty() && cache.get("X").equals(490), "Ручной сброс");
        failWith(NullPointerException.class, () -> cache.get(null));
        failWith(NullPointerException.class, () -> cache.peek(null));
        failWith(NullPointerException.class, () -> cache.invalidate(null));
        failWith(IllegalArgumentException.class, () -> new PriceCache<>(0, time::get, loader));
        failWith(IllegalArgumentException.class, () -> new PriceCache<>(-1, time::get, loader));
        failWith(NullPointerException.class, () -> new PriceCache<String, Integer>(1, time::get, null));
        failWith(NullPointerException.class, () -> new PriceCache<>(1, null, loader));
        time.set(Long.MAX_VALUE - 3);
        var other = new PriceCache<Integer, String>(20, time::get, Object::toString);
        check(other.get(2).equals("2"), "Другие типы");
        time.set(Long.MAX_VALUE);
        check(other.peek(2).equals(Optional.of("2")), "Переполнение срока");
    }

    private static void failure() {
        var calls = new AtomicInteger();
        var time = new AtomicLong();
        var problem = new IllegalStateException("Нет связи");
        var cache = new PriceCache<String, Integer>(5, time::get, key -> switch (calls.incrementAndGet()) {
            case 1 -> 100;
            case 2 -> throw problem;
            case 3 -> null;
            default -> 200;
        });
        cache.get("A");
        time.set(5);
        try {
            cache.get("A");
            throw new AssertionError("Устаревший ответ при сбое");
        } catch (IllegalStateException expected) {
            check(expected == problem, "Сохрани исходное исключение");
        }
        check(cache.peek("A").isEmpty(), "Сбой продлил срок цены");
        failWith(NullPointerException.class, () -> cache.get("A"));
        check(cache.get("A") == 200 && calls.get() == 4, "Повтор после сбоя");
    }

    private static void concurrent(ExecutorService pool) throws Exception {
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var ready = new CountDownLatch(6);
        var calls = new AtomicInteger();
        var cache = new PriceCache<String, Integer>(5, () -> 1, key -> {
            if (key.equals("BB")) return 5;
            calls.incrementAndGet();
            entered.countDown();
            await(release, "Не отпущена загрузка");
            return 7;
        });

        List<Future<Integer>> buyers = new ArrayList<>();
        try {
            for (int i = 0; i < 6; i++) buyers.add(pool.submit(() -> {
                ready.countDown();
                await(ready, "Не собрались покупатели");
                return cache.get(new String("Aa"));
            }));
            await(entered, "Загрузка не началась");
            check(pool.submit(() -> cache.peek("Aa")).get(3, TimeUnit.SECONDS).isEmpty(),
                    "peek не должен ждать загрузки");
            check(pool.submit(() -> cache.get("BB")).get(3, TimeUnit.SECONDS) == 5,
                    "Равные хеш-коды двух разных товаров");
        } finally {
            release.countDown();
        }
        for (var buyer : buyers) check(buyer.get(3, TimeUnit.SECONDS) == 7, "Цена покупателя");
        check(calls.get() == 1, "Повторное обращение к поставщику");
        check(cache.peek("BB").equals(Optional.of(5)), "Значение другого ключа");
    }

    private static void reset(ExecutorService pool) throws Exception {
        var started = new CountDownLatch(1);
        var allow = new CountDownLatch(1);
        var resetting = new CountDownLatch(1);
        var cache = new PriceCache<String, Integer>(10, () -> 1, key -> {
            started.countDown();
            await(allow, "Поставщик ждёт разрешения");
            return 7;
        });
        var buyer = pool.submit(() -> cache.get("X"));
        await(started, "Поставщик не получил запрос");
        var reset = pool.submit(() -> {
            resetting.countDown();
            cache.invalidate("X");
        });
        try {
            await(resetting, "Не начался сброс");
        } finally {
            allow.countDown();
        }
        check(buyer.get(3, TimeUnit.SECONDS) == 7, "Ответ покупателю");
        reset.get(3, TimeUnit.SECONDS);
        check(cache.peek("X").isEmpty(), "Сброшенная цена вернулась");
    }

    public static void main(String[] args) throws Exception {
        prices();
        failure();
        var pool = Executors.newFixedThreadPool(8);
        try {
            concurrent(pool);
            reset(pool);
        } finally {
            pool.shutdownNow();
            check(pool.awaitTermination(6, TimeUnit.SECONDS), "Зависание проверки");
        }
        System.out.println("OK 27");
    }
}
