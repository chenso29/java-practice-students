package task28;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

public class Check28 {
    private static void check(boolean ok, String why) {
        if (!ok) throw new AssertionError(why);
    }

    private static void invalid(Runnable run) {
        try {
            run.run();
            throw new AssertionError("Ожидался IllegalArgumentException");
        } catch (IllegalArgumentException expected) { }
    }

    private static void lifecycle() {
        var time = new AtomicLong(10);
        var cabin = new ArrayList<>(List.of("1D", "1A", "1B", "1C"));
        var flight = new FlightBooking(cabin, 5, time::get);
        cabin.clear();
        var before = flight.available();
        check(List.copyOf(before).equals(List.of("1A", "1B", "1C", "1D")), "Схема и порядок");
        var group = new ArrayList<>(List.of("1A", "1B"));
        check(flight.reserve("A", group), "Бронь семьи");
        group.clear();
        check(before.size() == 4, "Старый снимок изменился");
        try {
            before.clear();
            throw new AssertionError("Снимок изменяем");
        } catch (UnsupportedOperationException expected) { }
        time.set(11);
        check(!flight.reserve("B", List.of("1B", "1C")), "Пересечение");
        check(flight.available().equals(Set.of("1C", "1D")), "Частичная бронь при отказе");
        check(flight.status("B") == Status.ABSENT, "Номер удержан после отказа");
        time.set(14);
        check(flight.reserve("A", List.of("1B", "1A")), "Перестановка мест");
        check(flight.status("A") == Status.HELD, "Бронь до срока");
        time.set(15);
        check(!flight.confirm("A") && !flight.cancel("A"), "Действие с просроченной бронью");
        check(flight.status("A") == Status.EXPIRED, "Статус истёкшей брони");
        check(!flight.reserve("A", List.of("1A", "1B")), "Просроченная бронь ожила");
        invalid(() -> flight.reserve("A", List.of("1A")));
        check(flight.reserve("B", List.of("1B", "1C")), "Повтор неудачной попытки");
        time.set(16);
        check(flight.confirm("B") && flight.confirm("B") && !flight.cancel("B"), "Продажа");
        time.set(20);
        check(flight.available().equals(Set.of("1A", "1D")), "Проданные места освободились");
        check(flight.reserve("B", List.of("1C", "1B")), "Повтор после подтверждения");
        check(!flight.confirm("U") && !flight.cancel("U"), "Неизвестный заказ");
    }

    private static void cancelled() {
        var time = new AtomicLong(1);
        var one = List.of("C");
        var flight = new FlightBooking(one, 10, time::get);
        check(flight.reserve("old", one) && flight.cancel("old"), "Снятие брони");
        time.set(3);
        check(flight.reserve("new", one), "Передача другому клиенту");
        check(flight.cancel("old") && !flight.confirm("old") && !flight.reserve("old", one),
                "Повторная отмена");
        time.set(11);
        check(flight.status("old") == Status.CANCELLED && flight.available().isEmpty(),
                "Старый срок снял новую бронь");
        time.set(13);
        check(flight.available().equals(Set.of("C")), "Новая бронь истекла");
        time.set(Long.MAX_VALUE - 1);
        check(flight.reserve("end", one), "Бронь у границы long");
        time.set(Long.MAX_VALUE);
        check(flight.status("end") == Status.HELD, "Переполнение срока");
    }

    private static boolean[] race(Callable<Boolean> first, Callable<Boolean> second) throws Exception {
        var pool = Executors.newFixedThreadPool(2);
        var start = new CyclicBarrier(2);
        try {
            var a = pool.submit(() -> { start.await(3, TimeUnit.SECONDS); return first.call(); });
            var b = pool.submit(() -> { start.await(3, TimeUnit.SECONDS); return second.call(); });
            return new boolean[]{a.get(5, TimeUnit.SECONDS), b.get(5, TimeUnit.SECONDS)};
        } finally {
            pool.shutdownNow();
            check(pool.awaitTermination(3, TimeUnit.SECONDS), "Зависание операции с бронью");
        }
    }

    public static void main(String[] args) throws Exception {
        lifecycle();
        cancelled();
        invalid(() -> new FlightBooking(List.of("X", "X"), 1, () -> 1));
        invalid(() -> new FlightBooking(List.of("A"), 0, () -> 1));
        invalid(() -> new FlightBooking(List.of(), 1, () -> 1));
        var flight = new FlightBooking(List.of("A", "B", "C"), 10, () -> 1);
        invalid(() -> flight.reserve(" ", List.of("A")));
        invalid(() -> flight.reserve("X", List.of("A", "D")));
        invalid(() -> flight.reserve("X", List.of("C", "C")));
        invalid(() -> flight.reserve("X", List.of()));
        var seats = race(() -> flight.reserve("X", List.of("A", "B")),
                () -> flight.reserve("Y", List.of("B", "C")));
        check(seats[0] != seats[1], "Победить должна одна семья");
        check(flight.available().equals(seats[0] ? Set.of("C") : Set.of("A")), "Остаток мест");
        String id = seats[0] ? "X" : "Y";
        var payment = race(() -> flight.confirm(id), () -> flight.cancel(id));
        check(payment[0] != payment[1], "Оплата и отмена не могут пройти вместе");
        check(flight.status(id) == (payment[0] ? Status.SOLD : Status.CANCELLED),
                "Неверное конечное состояние");
        check(flight.available().size() == (payment[0] ? 1 : 3), "Число свободных мест");
        System.out.println("OK 28");
    }
}
