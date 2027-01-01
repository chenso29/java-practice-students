package task21;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

public class Check21 {
    private static void equal(Object expected, Object actual, String reason) {
        if (!expected.equals(actual)) {
            throw new AssertionError(reason + ". Ожидалось " + expected + ", получено " + actual);
        }
    }

    private static void fails(Class<? extends RuntimeException> kind, Runnable action) {
        try {
            action.run();
            throw new AssertionError("Ожидалось исключение " + kind.getSimpleName());
        } catch (RuntimeException failure) {
            if (!kind.isInstance(failure)) throw failure;
        }
    }

    public static void main(String[] args) {
        YearMonth feb = YearMonth.of(2028, 2);
        var plan = new Subscription(feb.atDay(20), 10_000);
        plan.setRate(feb.atDay(25), 14_500);
        plan.pause(feb.atDay(22), feb.atDay(26));
        Map<LocalDate, Long> bill = plan.daily(feb);
        equal(List.of(345L, 345L, 0L, 0L, 0L, 0L, 500L, 500L, 500L, 500L),
                List.copyOf(bill.values()), "Дневные суммы в високосном феврале");
        equal(feb.atDay(20).datesUntil(feb.atEndOfMonth().plusDays(1)).toList(),
                List.copyOf(bill.keySet()), "Даты по порядку");
        equal(2690L, plan.total(feb), "Смена тарифа во время паузы");
        equal(Map.of(), plan.daily(feb.minusMonths(1)), "До подключения");
        equal(0L, plan.total(feb.minusMonths(1)), "Ранний месяц");
        fails(UnsupportedOperationException.class, () -> bill.put(feb.atDay(22), 99L));
        plan.setRate(feb.atDay(20), 0);
        equal(2000L, plan.total(feb), "Изменение начальной цены задним числом");
        equal(345L, bill.get(feb.atDay(20)), "Снимок сохранил старую цену");
        plan.setRate(feb.atDay(27), 2900);
        plan.setRate(feb.atDay(26), 29);
        plan.setRate(feb.atDay(26), 58);
        equal(302L, plan.total(feb), "Повторная правка сохранила будущую ставку");
        var month = YearMonth.of(2026, 11);
        Subscription exact = new Subscription(month.atDay(1), 1005);
        equal(1020L, exact.total(month), "Половина округляется вверх каждый день");
        exact.setRate(month.atDay(1), 1004);
        equal(990L, exact.total(month), "Меньше половины");
        exact.pause(month.atDay(8), month.atDay(11));
        exact.pause(month.atDay(3), month.atDay(6));
        exact.pause(month.atDay(5), month.atDay(8));
        exact.pause(month.atDay(4), month.atDay(5));
        exact.pause(month.atDay(3), month.atDay(6));
        equal(22 * 33L, exact.total(month), "Пересечения, повторы и стык пауз");
        equal(33L, exact.daily(month).get(month.atDay(11)), "Исключённая правая граница");
        var next = month.plusMonths(1);
        exact.pause(month.atDay(27), next.atDay(3));
        equal(18 * 33L, exact.total(month), "Пауза пересекает границу месяца");
        equal(29 * 32L, exact.total(next), "Изменилось число дней в месяце");
        var start = month.atDay(1);
        var before = exact.daily(month);
        fails(IllegalArgumentException.class, () -> new Subscription(start, -1));
        fails(IllegalArgumentException.class, () -> new Subscription(null, 30));
        fails(IllegalArgumentException.class, () -> exact.pause(start, start));
        fails(IllegalArgumentException.class, () -> exact.pause(start.plusDays(2), start));
        fails(IllegalArgumentException.class, () -> exact.pause(start.minusDays(1), start.plusDays(3)));
        fails(IllegalArgumentException.class, () -> exact.setRate(start.minusDays(1), 0));
        fails(IllegalArgumentException.class, () -> exact.setRate(start, -1));
        fails(IllegalArgumentException.class, () -> exact.daily(null));
        equal(before, exact.daily(month), "Отказ изменил договор");
        var lastDay = new Subscription(month.atEndOfMonth(), 3000);
        equal(Map.of(month.atEndOfMonth(), 100L), lastDay.daily(month), "Один день подписки");
        var high = new Subscription(start, Long.MAX_VALUE);
        equal(307_445_734_561_825_860L, high.daily(month).get(start), "Точная арифметика");
        equal(Long.MAX_VALUE - 7, high.total(month), "Максимальная месячная цена");
        equal(Long.MAX_VALUE - 7, high.total(next), "Максимум за 31 день");
        equal(Long.MAX_VALUE - 7, high.total(YearMonth.of(2027, 2)), "Максимум за 28 дней");
        equal(Long.MAX_VALUE - 11, high.total(feb), "Максимум за 29 дней");
        var longTerm = new Subscription(LocalDate.of(1900, 1, 1), 3100);
        longTerm.pause(LocalDate.of(1910, 1, 1), LocalDate.of(2300, 1, 31));
        equal(100L, longTerm.total(YearMonth.of(2300, 1)), "Длительная пауза");
        System.out.println("OK 21");
    }
}
