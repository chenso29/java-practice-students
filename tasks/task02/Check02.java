package task02;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class Check02 {
    private static final LocalDate DATE = LocalDate.of(2026, 11, 6);

    private static LocalDateTime at(int hour) {
        return DATE.atStartOfDay().plusHours(hour);
    }

    private static void expect(boolean ok, String label) {
        if (!ok) {
            throw new AssertionError(label);
        }
    }

    private static void invalid(Runnable operation) {
        try {
            operation.run();
            throw new AssertionError("Ожидалось IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // Ошибка параметров.
        }
    }

    private static void conflict(String id, Runnable operation) {
        try {
            operation.run();
            throw new AssertionError("Не обнаружено пересечение с " + id);
        } catch (Conflict e) {
            expect(id.equals(e.existingId), "Неверная конфликтующая бронь " + e.existingId);
        }
    }

    public static void main(String[] args) {
        Office office = new Office("A", "B");
        Booking first = new Booking("R1", "A", at(9), at(10));
        Booking next = new Booking("R2", "A", at(10), at(12));
        Booking other = new Booking("R3", "B", at(9), at(11));
        office.book(next);
        office.book(first);
        office.book(other);
        List<Booking> snapshot = office.agenda("A", DATE);
        expect(snapshot.equals(List.of(first, next)), "Хронология смежных встреч");
        conflict("R1", () -> office.book(new Booking("R4", "A", at(8), at(13))));
        conflict("R3", () -> office.move("R1", "B", at(10), at(11)));
        expect(office.agenda("A", DATE).equals(snapshot), "Отказ сохранил старую бронь");
        office.move("R1", "A", at(8), at(10));
        expect(office.agenda("A", DATE).get(0).start().equals(at(8)), "Пересечение с собой");
        expect(office.cancel("R3") && !office.cancel("R3") && !office.cancel("missing"), "Повтор отмены");
        office.move("R1", "B", at(10), at(11));
        office.book(new Booking("R4", "A", at(9), at(10)));
        expect(office.agenda("B", DATE).equals(List.of(new Booking("R1", "B", at(10), at(11)))),
                "Успешный перенос");
        expect(snapshot.equals(List.of(first, next)), "Снимок расписания");
        try {
            snapshot.clear();
            throw new AssertionError("Расписание допускает изменения");
        } catch (UnsupportedOperationException expected) {
            // Изменение запрещено.
        }
        invalid(() -> office.book(other));
        invalid(() -> office.book(next));
        invalid(() -> office.move("R3", "A", at(12), at(13)));
        invalid(() -> office.move("R1", "C", at(12), at(13)));
        invalid(() -> new Booking("bad", "A", at(12), at(12)));
        invalid(() -> new Office("A", "A"));
        invalid(() -> office.agenda("C", DATE));
        Booking night = new Booking("N", "A", at(23), at(25));
        office.book(night);
        office.book(new Booking("M", "B", at(23), at(24)));
        expect(office.agenda("A", DATE.plusDays(1)).equals(List.of(night)), "Ночная встреча");
        expect(office.agenda("B", DATE.plusDays(1)).isEmpty(), "Освобождение в полночь");
        System.out.println("OK 02");
    }
}
