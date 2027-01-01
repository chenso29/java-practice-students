package task14;

import java.nio.file.*;
import java.util.*;

public class Check14 {
    private static void equal(Object expected, Object actual) {
        if (!expected.equals(actual)) throw new AssertionError(expected + " != " + actual);
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("returns-");
        try {
            var empty = ReturnAudit.importTree(dir);
            equal(new Report(Map.of(), List.of()), empty);
            Files.writeString(dir.resolve("b.ret"), """
                    2026-03-01|OMS-01|R000001|9.20
                    2026-03-01|MSK-07|R000001|9.20
                    2026-03-01|MSK-07|R000002|0.05
                    """);
            Files.writeString(Files.createDirectory(dir.resolve("a")).resolve("01.ret"), """
                    # a/01.ret
                    2026-02-29|OMS-01|R000001|9.20
                    2026-03-01|OMS-01|R000001|9.20
                    """);
            Files.writeString(dir.resolve("z.RET"), "oops");
            var r = ReturnAudit.importTree(dir);
            equal(Map.of("MSK-07", 5L, "OMS-01", 920L), r.totals());
            equal(List.of(new Issue("a/01.ret", 2, Code.DATE),
                    new Issue("b.ret", 2, Code.CONFLICT)), r.issues());
            try {
                r.totals().clear();
                throw new AssertionError("Итоги отчёта изменяемы");
            } catch (UnsupportedOperationException expected) { }
            try {
                r.issues().clear();
                throw new AssertionError("Список ошибок изменяем");
            } catch (UnsupportedOperationException expected) { }
            Path output = Files.writeString(dir.resolve("out.txt"), "a".repeat(80));
            ReturnAudit.write(r, output);
            equal("MSK-07|0.05\nOMS-01|9.20\n", Files.readString(output));
            Files.writeString(dir.resolve("c.ret"), """
                    2024-02-29|MSK-07|R000003|01.10
                    2024-02-29|MSK-07|R000003|0.00
                    2024-02-29|MSK-07|R000003|0.01
                    0000-02-29|MSK-07|R000004|1.00
                    2026-03-02|OMS-01|R000001|9.20
                    """);
            var more = ReturnAudit.importTree(dir);
            equal(6L, more.totals().get("MSK-07"));
            equal(List.of(Code.FORMAT, Code.AMOUNT, Code.DATE, Code.CONFLICT),
                    more.issues().stream().skip(2).map(Issue::code).toList());
            ReturnAudit.write(empty, output);
            equal(0L, Files.size(output));
        } finally {
            List<Path> paths;
            try (var walk = Files.walk(dir)) {
                paths = walk.sorted(Comparator.reverseOrder()).toList();
            }
            for (Path p : paths) Files.deleteIfExists(p);
        }
        System.out.println("OK 14");
    }
}
