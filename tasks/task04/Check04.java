package task04;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Objects;

public class Check04 {
    @FunctionalInterface
    private interface Action {
        void run() throws Refusal;
    }

    private static void rejected(Fault fault, Action action) {
        try {
            action.run();
            throw new AssertionError("Ожидался отказ " + fault);
        } catch (Refusal e) {
            eq(fault, e.fault);
        }
    }

    private static void eq(Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError("Ожидалось " + expected + ", получено " + actual);
        }
    }

    public static void main(String[] args) throws Refusal {
        var schedule = new Schedule(LocalTime.of(9, 0), LocalTime.of(18, 0));
        var box = new Locker(schedule);
        var fri = LocalDateTime.of(2026, 11, 6, 9, 0);
        var mon = fri.plusDays(3);
        eq(Status.FREE, box.statusAt(fri));
        rejected(Fault.CLOSED, () -> box.reserve("A", fri.minusNanos(1)));
        rejected(Fault.EMPTY, () -> box.pickup("A", fri));
        eq(fri.plusMinutes(30), box.reserve("A", fri));
        eq(Status.HELD, box.statusAt(fri.plusMinutes(30).minusNanos(1)));
        eq(Status.FREE, box.statusAt(mon));
        rejected(Fault.STRANGER, () -> box.deposit("B", fri));
        rejected(Fault.BUSY, () -> box.reserve("B", fri));
        rejected(Fault.NO_HOLD, () -> box.deposit("A", fri.plusMinutes(30)));
        eq(fri.plusHours(9), box.reserve("B", fri.plusHours(8).plusMinutes(50)));
        rejected(Fault.PAST, () -> box.deposit("B", fri.minusDays(1)));
        eq(mon.plusHours(9), box.deposit("B", fri.plusHours(8).plusMinutes(55)));
        rejected(Fault.CLOSED, () -> box.pickup("B", fri.plusDays(1)));
        eq(Status.STORED, box.statusAt(mon.plusHours(9).minusNanos(1)));
        eq(Status.OVERDUE, box.statusAt(mon.plusHours(9)));
        rejected(Fault.CLOSED, () -> box.pickup("B", mon.plusHours(9)));
        var tue = mon.plusDays(1);
        rejected(Fault.BUSY, () -> box.reserve("C", tue));
        rejected(Fault.STRANGER, () -> box.pickup("A", tue));
        eq(true, box.pickup("B", tue));
        eq(Status.FREE, box.statusAt(tue));
        box.reserve("C", tue);
        eq(tue.plusDays(1).plusHours(9), box.deposit("C", tue));
        eq(false, box.pickup("C", tue.plusMinutes(5)));
        rejected(Fault.PAST, () -> box.statusAt(tue));
        try {
            new Schedule(LocalTime.NOON, LocalTime.NOON);
            throw new AssertionError("Нулевой рабочий день");
        } catch (IllegalArgumentException expected) {
            // Время закрытия должно быть позже открытия.
        }
        System.out.println("OK 04");
    }
}
