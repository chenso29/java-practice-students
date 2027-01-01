package task01;

import java.util.List;
import java.util.Objects;

public class Check01 {
    private static void equal(Object expected, Object actual, String label) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(label + ". Ожидалось " + expected + ", получено " + actual);
        }
    }

    private static void error(Class<? extends RuntimeException> type, Runnable operation) {
        try {
            operation.run();
            throw new AssertionError("Нет ожидаемой ошибки " + type.getSimpleName());
        } catch (RuntimeException e) {
            if (!type.isInstance(e)) {
                throw new AssertionError("Ожидалась ошибка " + type.getSimpleName(), e);
            }
        }
    }

    public static void main(String[] args) {
        Cart cart = new Cart();
        error(IllegalStateException.class, () -> cart.checkout(true));
        Product a = new Product("A", 40_005, true);
        Product b = new Product("B", 50_000, false);
        cart.add(a, 2);
        cart.add(b, 1);
        cart.add(new Product("A", 40_005, true), 1);
        Line lineA = new Line(a, 3, 120_015, 12_002, 108_013);
        Line lineB = new Line(b, 1, 50_000, 0, 50_000);
        Receipt receipt = cart.checkout(true);
        equal(new Receipt(List.of(lineA, lineB), 12_002, 10_000, 9_900, 157_913),
                receipt, "Скидки и доставка");
        equal(158_013L, cart.checkout(false).payable(), "Порог без купона");
        error(UnsupportedOperationException.class, () -> receipt.lines().clear());
        error(IllegalArgumentException.class, () -> cart.add(new Product("A", 17, true), 1));
        error(IllegalArgumentException.class, () -> cart.add(new Product("A", 40_005, false), 1));
        error(IllegalArgumentException.class, () -> cart.remove("A", 4));
        equal(receipt, cart.checkout(true), "Ошибка не меняет корзину");
        cart.remove("A", 1);
        equal(0L, cart.checkout(true).couponSavings(), "В сумму для купона входят только акционные товары");
        equal(3, receipt.lines().get(0).quantity(), "Старый чек сохраняется");
        cart.remove("A", 2);
        cart.add(a, 1);
        equal(lineB, cart.checkout(true).lines().get(0), "Удаление и повторное добавление");

        Cart edge = new Cart();
        edge.add(new Product("P", 100_000, true), 1);
        edge.add(new Product("Q", 60_000, false), 1);
        equal(150_000L, edge.checkout(true).payable(), "Точное попадание на оба порога");
        Cart low = new Cart();
        low.add(new Product("X", 101, true), 3);
        low.add(new Product("Y", 500, false), 3);
        equal(30L, low.checkout(false).bulkSavings(), "Округление вниз и запрет скидки");
        error(IllegalArgumentException.class, () -> new Product("  ", 1, true));
        error(IllegalArgumentException.class, () -> new Product("X", 0, false));
        error(IllegalArgumentException.class, () -> cart.add(b, 0));
        error(IllegalArgumentException.class, () -> cart.remove("missing", 1));
        Cart large = new Cart();
        large.add(new Product("L", Long.MAX_VALUE, false), 2);
        error(ArithmeticException.class, () -> large.checkout(false));
        large.remove("L", 1);
        large.add(new Product("M", 1, false), 1);
        error(ArithmeticException.class, () -> large.checkout(false));
        large.remove("M", 1);
        equal(Long.MAX_VALUE, large.checkout(false).payable(), "Переполнение суммы сохранило товары");
        Cart many = new Cart();
        Product unit = new Product("U", 1, false);
        many.add(unit, Integer.MAX_VALUE);
        error(ArithmeticException.class, () -> many.add(unit, 1));
        equal((long) Integer.MAX_VALUE, many.checkout(false).payable(), "Отказ сохранил количество");
        System.out.println("OK 01");
    }
}
