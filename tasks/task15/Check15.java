package task15;

import java.nio.file.*;
import java.nio.ByteBuffer;
import java.io.IOException;
import java.time.LocalDate;
import java.util.*;

public class Check15 {
    private static void equal(Object expected, Object actual) {
        if (!expected.equals(actual)) throw new AssertionError(expected + " != " + actual);
    }

    private interface Attempt { void run() throws IOException; }

    private static void fails(Class<? extends Exception> type, Attempt operation) throws Exception {
        try {
            operation.run();
            throw new AssertionError("Ожидалось " + type);
        } catch (Exception e) {
            if (!type.isInstance(e)) throw e;
        }
    }

    public static void main(String[] args) throws Exception {
        var file = Files.createTempFile("rates-", ".bin");
        try {
            var day = LocalDate.of(2026, 3, 1);
            var first = new Rate(day, 5000, 900);
            var second = new Rate(day.plusDays(14), 3000, 950);
            var third = new Rate(day.plusMonths(1), 0, 990);
            RateArchive.save(file, List.of(third, second, first));
            equal(56L, Files.size(file));
            byte[] original = Files.readAllBytes(file);
            var bytes = ByteBuffer.wrap(original);
            equal(0x52415431, bytes.getInt());
            equal(3, bytes.getInt());
            equal(day.toEpochDay(), bytes.getLong());
            equal(Optional.empty(), RateArchive.find(file, day.minusDays(1)));
            equal(Optional.empty(), RateArchive.quote(file, day.minusDays(1), 60));
            equal(Optional.of(5900L), RateArchive.quote(file, day, 60));
            equal(Optional.of(6800L), RateArchive.quote(file, day.plusDays(13), 61));
            equal(Optional.of(4900L), RateArchive.quote(file, second.since(), 61));
            equal(Optional.of(third), RateArchive.find(file, day.plusYears(3)));
            fails(IllegalArgumentException.class, () -> RateArchive.save(file, List.of(first, first)));
            fails(IllegalArgumentException.class, () -> RateArchive.save(file, List.of(new Rate(day, -1, 0))));
            if (!Arrays.equals(original, Files.readAllBytes(file))) throw new AssertionError("Архив затёрт");
            for (int size : List.of(1, 55, 57)) {
                Files.write(file, Arrays.copyOf(original, size));
                fails(IOException.class, () -> RateArchive.find(file, day));
            }
            Files.write(file, new byte[8]);
            fails(IOException.class, () -> RateArchive.find(file, day));
            fails(IllegalArgumentException.class, () -> RateArchive.quote(file, day, 0));
            RateArchive.save(file, List.of());
            equal(Optional.empty(), RateArchive.find(file, day));
            RateArchive.save(file, List.of(new Rate(day, 0, 0)));
            equal(Optional.of(0L), RateArchive.quote(file, day, Long.MAX_VALUE));
            RateArchive.save(file, List.of(new Rate(day, 0, 1)));
            equal(Optional.of(153_722_867_280_912_931L), RateArchive.quote(file, day, Long.MAX_VALUE));
        } finally {
            Files.deleteIfExists(file);
        }
        System.out.println("OK 15");
    }
}
