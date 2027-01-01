package task03;

import java.util.Comparator;
import java.util.Optional;

public class Check03 {
    private static void offer(Optional<Offer> result, String code, long price, int days) {
        var expected = new Offer(code, price, days);
        if (!result.equals(Optional.of(expected))) {
            throw new AssertionError("Ожидалось " + expected + ", получено " + result);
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

    private static class Partner extends Carrier {
        private final long price;

        Partner(long price) { super("P"); this.price = price; }
        @Override protected boolean accepts(Parcel parcel) { return true; }
        @Override protected long basePrice(Parcel parcel) { return price; }
        @Override protected int duration(Parcel parcel) { return 1; }
    }

    public static void main(String[] args) {
        var c = new Courier("C");
        var l = new Locker("L");
        var p = new Parcel(1_001, 12, false);
        offer(DeliverySelector.select(p, DeliverySelector.cheapest(), c, l), "L", 21_000, 2);
        offer(DeliverySelector.select(p, DeliverySelector.fastest(), l, c), "C", 25_000, 1);
        offer(DeliverySelector.select(p, DeliverySelector.fastest(), c, new Courier("A")), "A", 25_000, 1);
        offer(DeliverySelector.select(p, DeliverySelector.cheapest(), l, new Partner(21_000)), "P", 21_000, 1);
        offer(DeliverySelector.select(p, DeliverySelector.fastest(), c, new Partner(24_999)), "P", 24_999, 1);
        offer(DeliverySelector.select(p, Comparator.comparing(Offer::code).reversed(), new Partner(90_000), l),
                "P", 90_000, 1);
        offer(DeliverySelector.select(new Parcel(1_001, 12, true), DeliverySelector.cheapest(), l, c), "C", 32_000, 1);
        offer(new Partner(0).quote(new Parcel(1, 1, true)), "P", 7_000, 1);
        offer(c.quote(new Parcel(20_000, 100, false)), "C", 105_000, 2);
        offer(l.quote(new Parcel(5_000, 500, false)), "L", 42_000, 4);
        offer(l.quote(new Parcel(500, 100, false)), "L", 15_000, 2);
        offer(l.quote(new Parcel(501, 100, false)), "L", 18_000, 2);
        var unavailable = new Partner(-1) {
            @Override protected boolean accepts(Parcel parcel) { return false; }
            @Override protected long basePrice(Parcel parcel) {
                throw new AssertionError("Цена запрошена после отказа");
            }
            @Override protected int duration(Parcel parcel) {
                throw new AssertionError("Срок запрошен после отказа");
            }
        };
        offer(DeliverySelector.select(p, DeliverySelector.cheapest(), unavailable, c), "C", 25_000, 1);
        offer(DeliverySelector.select(p, (a, b) -> 0, c, l), "C", 25_000, 1);
        var urgent = OfferRule.within(25_000, 1);
        offer(DeliverySelector.selectMatching(p, DeliverySelector.cheapest(), urgent, l, c), "C", 25_000, 1);
        var onlyCourier = OfferRule.within(25_000, 2).and(o -> o.code().equals("C"));
        offer(DeliverySelector.selectMatching(p, DeliverySelector.cheapest(), onlyCourier, l, c), "C", 25_000, 1);
        int[] calls = {0};
        OfferRule counted = option -> { calls[0]++; return true; };
        offer(DeliverySelector.selectMatching(p, DeliverySelector.cheapest(), counted, c, unavailable, l),
                "L", 21_000, 2);
        if (calls[0] != 2) throw new AssertionError("Правило должно обработать только два доступных тарифа по разу");
        if (DeliverySelector.selectMatching(new Parcel(1001, 12, true), DeliverySelector.cheapest(),
                urgent, c, l).isPresent()) {
            throw new AssertionError("Бюджет проверяется с учётом обязательной упаковки");
        }
        var impossible = OfferRule.within(21_000, 1).and(o -> {
            throw new AssertionError("Второе правило вызвано после отказа");
        });
        if (DeliverySelector.selectMatching(p, DeliverySelector.cheapest(), impossible, c, l).isPresent()) {
            throw new AssertionError("Нет предложений в пределах цены и срока");
        }
        error(IllegalArgumentException.class, () -> OfferRule.within(-1, 1));
        error(IllegalArgumentException.class, () -> OfferRule.within(0, 0));
        error(IllegalArgumentException.class, () -> urgent.and(null));
        error(IllegalArgumentException.class, () -> DeliverySelector.selectMatching(p, DeliverySelector.fastest(), null, l));
        if (DeliverySelector.select(new Parcel(5_001, 101, false), DeliverySelector.cheapest(), c, l).isPresent()
                || DeliverySelector.select(p, DeliverySelector.fastest()).isPresent()) {
            throw new AssertionError("Не должно быть доступных тарифов");
        }
        error(IllegalArgumentException.class, () -> new Parcel(0, 1, false));
        error(IllegalArgumentException.class, () -> new Courier(" "));
        error(IllegalArgumentException.class, () -> DeliverySelector.select(p, DeliverySelector.cheapest(), c, new Locker("C")));
        error(IllegalStateException.class, () -> new Partner(-1).quote(p));
        error(ArithmeticException.class, () -> new Partner(Long.MAX_VALUE).quote(new Parcel(1, 1, true)));
        System.out.println("OK 03");
    }
}
