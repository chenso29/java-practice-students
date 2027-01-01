package task09;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

public final class Check09 {
    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new AssertionError(message);
        }
    }

    private static void expect(Class<? extends RuntimeException> type, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException problem) {
            if (type.isInstance(problem)) {
                return;
            }
            throw new AssertionError("Ожидалось " + type.getSimpleName(), problem);
        }
        throw new AssertionError("Пропущено " + type.getSimpleName());
    }

    public static void main(String[] args) {
        var a = new Box("A", 600, true);
        var b = new Box("B", 500, true);
        var c = new Box("C", 300, true);
        var d = new Box("D", 100, false);
        var letter = new Envelope("E", 100, "Тула");
        var source = new Cart<Box>(2000);
        List<Box> initial = new ArrayList<>(List.of(d, c, b, a));
        source.loadAll(initial);
        initial.clear();
        var before = source.items();
        expect(UnsupportedOperationException.class, before::clear);
        check(source.remaining() == 500, "Масса исходной тележки");
        var mixed = new Cart<Parcel>(1000);
        List<Envelope> mail = List.of(letter);
        mixed.loadAll(mail);
        Comparator<Parcel> heavyFirst = Comparator.comparingInt(Parcel::grams).reversed();
        List<Box> moved = TransferService.transfer(source, mixed, Box::fragile, heavyFirst);
        check(moved.equals(List.of(a, c)), "Пропуск тяжёлой посылки");
        expect(UnsupportedOperationException.class, moved::clear);
        check(mixed.items().equals(List.of(letter, a, c)) && mixed.remaining() == 0, "Догрузка");
        check(source.items().equals(List.of(d, b)) && source.remaining() == 1400, "Порядок остатка");
        check(before.size() == 4, "Изменился старый снимок");
        Predicate<Parcel> any = item -> true;
        check(TransferService.transfer(source, mixed, any, heavyFirst).isEmpty(), "Нет свободного места");
        expect(IllegalArgumentException.class, () -> TransferService.transfer(source, source, any, heavyFirst));

        var conflict = new Cart<Parcel>(2000);
        conflict.loadAll(List.of(new Envelope("D", 100, "Омск")));
        expect(IllegalArgumentException.class, () -> TransferService.transfer(source, conflict, any, heavyFirst));
        check(conflict.remaining() == 1900 && conflict.items().size() == 1, "Частичная загрузка");
        check(source.items().equals(List.of(d, b)) && source.remaining() == 1400, "Потеря при конфликте");
        expect(IllegalStateException.class, () -> TransferService.transfer(source, conflict, item -> {
            if (item.code().equals("B")) {
                throw new IllegalStateException("Нет адреса");
            }
            return true;
        }, heavyFirst));
        check(source.items().equals(List.of(d, b)) && conflict.remaining() == 1900, "Сбой отбора");
        expect(IllegalStateException.class, () -> TransferService.transfer(source, conflict, any, (x, y) -> {
            throw new IllegalStateException("Нет приоритета");
        }));
        check(source.items().equals(List.of(d, b)) && conflict.remaining() == 1900, "Сбой сравнения");
        var partial = new Cart<Box>(1500);
        partial.loadAll(List.of(a, b, c));
        var tight = new Cart<Parcel>(1000);
        tight.loadAll(List.of(new Envelope("B", 100, "Тула")));
        check(TransferService.transfer(partial, tight, any, heavyFirst).equals(List.of(a, c)),
                "Конфликт у пропущенной по массе коробки не мешает переносу");
        check(partial.items().equals(List.of(b)) && tight.remaining() == 0, "Остатки после пропуска");

        var spare = new Cart<Parcel>(1000);
        expect(IllegalArgumentException.class, () -> spare.loadAll(List.of(a, b)));
        expect(IllegalArgumentException.class, () -> spare.loadAll(List.of(c, c)));
        expect(IllegalArgumentException.class, () -> spare.loadAll(List.of(new Box("", 20, true))));
        expect(IllegalArgumentException.class, () -> spare.loadAll(List.of(new Box("Q", -2, true))));
        check(spare.items().isEmpty() && spare.remaining() == 1000, "Откат пакетной загрузки");
        List<Parcel> equalRank = TransferService.<Parcel>transfer(source, spare, any, (x, y) -> 0);
        check(equalRank.equals(List.of(d, b)), "Стабильная сортировка и расширение типа");
        check(source.items().isEmpty() && source.remaining() == 2000, "Полная разгрузка");
        var max = new Cart<Box>(Integer.MAX_VALUE);
        max.loadAll(List.of(new Box("M", Integer.MAX_VALUE, true)));
        expect(IllegalArgumentException.class, () -> max.loadAll(List.of(d)));
        expect(IllegalArgumentException.class, () -> new Cart<Parcel>(0));
        System.out.println("OK 09");
    }
}
