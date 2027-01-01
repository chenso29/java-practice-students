package task26;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;

public class Check26 {
    private final Path ledger;
    private final Path journal;
    private final Path audit;

    private Check26(Path directory) {
        ledger = directory.resolve("остатки.txt");
        journal = directory.resolve("пересчёты.txt");
        audit = directory.resolve("отчёт.txt");
    }

    private static void equal(String what, Object expected, Object actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError(what + ". Ожидалось " + expected + ", получено " + actual);
        }
    }

    private List<Store> check(String stock, String records, String output) throws IOException {
        Files.writeString(ledger, stock, StandardCharsets.UTF_8);
        Files.writeString(journal, records, StandardCharsets.UTF_8);
        var results = StockAudit.reconcile(ledger, journal, audit);
        equal("Содержимое акта", output, Files.readString(audit, StandardCharsets.UTF_8));
        equal("Файл остатков изменился", stock, Files.readString(ledger));
        equal("Файл журнала изменился", records, Files.readString(journal));
        return results;
    }

    private void invalid(String stock, String records, String expected) throws IOException {
        Files.writeString(ledger, stock);
        Files.writeString(journal, records);
        Files.writeString(audit, "предыдущий акт");
        try {
            StockAudit.reconcile(ledger, journal, audit);
            throw new AssertionError("Ожидалась ошибка в " + expected);
        } catch (IllegalArgumentException error) {
            if (error.getMessage() == null || !error.getMessage().contains(expected)) {
                throw new AssertionError("Не указан источник ошибки " + expected, error);
            }
        }
        equal("Затёрт прежний акт", "предыдущий акт", Files.readString(audit));
    }

    private void example() throws IOException {
        var result = check("""
                S2|TEA|3
                S1|MILK|8
                S1|RICE|6
                """, """
                S1|MILK|A|9
                S1|MILK|B|5
                S1|MILK|A|5
                S1|RICE|A|6
                S1|RICE|B|6
                S1|RICE|B|VOID
                S1|TEA|A|4
                S1|TEA|B|4
                S1|TEA|C|5
                """, """
                S1|MILK|8|2|5|-3|SHORTAGE
                S1|RICE|6|1|?|?|REVIEW
                S1|TEA|0|3|4|4|SURPLUS
                S2|TEA|3|0|?|?|UNCOUNTED
                """);
        equal("Раздельные итоги магазинов", List.of(new Store("S1", 2, 1, 3, 4),
                new Store("S2", 0, 1, 0, 0)), result);
        try {
            result.clear();
            throw new AssertionError("Сводку можно изменять");
        } catch (UnsupportedOperationException expected) { }
    }

    private void decisions() throws IOException {
        String rows = "A|X|W|9\nA|X|N|9\nA|X|P|10\nA|X|D|12\n";
        check("A|X|12", rows, "A|X|12|4|?|?|REVIEW\n");
        check("A|X|12", rows + "A|X|D|VOID\n", "A|X|12|3|9|-3|SHORTAGE\n");
        check("A|X|12", rows + "A|X|D|VOID\nA|X|W|10", "A|X|12|3|10|-2|SHORTAGE\n");
        check("A|X|0", "A|X|A|0\n".repeat(12), "A|X|0|1|?|?|REVIEW\n");
        check("A|X|0", "A|X|A|1\nA|X|A|2\nA|X|A|VOID\n", "A|X|0|0|?|?|UNCOUNTED\n");
        check("", "A|X|A|1\nA|X|A|VOID\nA|X|A|VOID\n", "");
        check("# смена\n\nA|X|0\r\n", "A|X|A|0\nA|X|B|0\n", "A|X|0|2|0|0|MATCH\n");
        equal("Полный ноль подтверждён", List.of(new Store("A", 1, 0, 12, 0)),
                check("A|X|12", "A|X|A|0\nA|X|B|0", "A|X|12|2|0|-12|SHORTAGE\n"));
        equal("Пустая инвентаризация", List.of(), check("", "", ""));
        String stock = "", journalRows = "", expected = "";
        for (String sku : List.of("X", "Y", "Z")) {
            stock += "A|" + sku + "|999999999\n";
            journalRows += "A|" + sku + "|A|0\nA|" + sku + "|B|0\n";
            expected += "A|" + sku + "|999999999|2|0|-999999999|SHORTAGE\n";
        }
        equal("Недостача шире int", List.of(new Store("A", 3, 0, 2_999_999_997L, 0)),
                check(stock, journalRows, expected));
    }

    private void failures() throws IOException {
        invalid("\n# документ\nA|X|1\nA|X|1", "ошибка", "ledger:4");
        invalid("A|X|VOID", "", "ledger:1");
        invalid("A|X|00", "", "ledger:1");
        invalid("", "# тест\nA|X|W|1\n\nA|X|W|", "journal:4");
        invalid("", "A|X|w|1", "journal:1");
        invalid("", "A|X|W|+1", "journal:1");
        invalid("", "A|X|W|1000000000", "journal:1");
        invalid("", "A|X|W|5|", "journal:1");
        Files.delete(ledger);
        try {
            StockAudit.reconcile(ledger, journal, audit);
            throw new AssertionError("Нужна IOException при отсутствии файла");
        } catch (IOException expected) { }
    }

    public static void main(String[] args) throws IOException {
        Path directory = Files.createTempDirectory("counts-");
        try {
            var tests = new Check26(directory);
            tests.example();
            tests.decisions();
            tests.failures();
        } finally {
            List<Path> paths;
            try (var tree = Files.walk(directory)) {
                paths = tree.sorted(Comparator.reverseOrder()).toList();
            }
            for (Path path : paths) Files.deleteIfExists(path);
        }
        System.out.println("OK 26");
    }
}
