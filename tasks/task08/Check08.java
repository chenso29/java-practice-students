package task08;

import java.util.Optional;

public final class Check08 {
    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new AssertionError(message);
        }
    }

    private static void expectInvalid(Runnable action) {
        try {
            action.run();
            throw new AssertionError("Ожидалось IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // Вход отклонён.
        }
    }

    private static void printed(PrintQueue queue, int capacity, String id, int count, int left) {
        var actual = queue.printBatch(capacity);
        var expected = new PrintRun(id, count, left);
        check(actual.equals(Optional.of(expected)), "Ждали " + expected + ", получили " + actual);
    }

    public static void main(String[] args) {
        var queue = new PrintQueue();
        check(queue.peek().isEmpty() && queue.printBatch(2).isEmpty(), "Пустая очередь");
        var a = new Request("A", 2, 5);
        var b = new Request("B", 3, 2);
        var upgraded = new Request("A", 3, 5);
        check(queue.submit(a) && queue.submit(b), "Регистрация");
        check(queue.peek().equals(Optional.of(b)), "Более высокий приоритет");
        check(queue.submit(upgraded) && !queue.submit(upgraded), "Изменение и дубликат");
        check(queue.size() == 2 && queue.peek().equals(Optional.of(upgraded)), "Сохранён старый ход");
        expectInvalid(() -> queue.printBatch(0));
        check(queue.peek().equals(Optional.of(upgraded)), "Ошибка не расходует ход");
        printed(queue, 2, "A", 2, 3);
        printed(queue, 5, "B", 2, 0);
        printed(queue, 3, "A", 3, 0);
        check(queue.peek().isEmpty() && queue.size() == 0, "Устаревшая версия вернулась");

        queue.submit(new Request("A", 5, 1));
        queue.submit(b);
        queue.submit(a);
        check(queue.peek().equals(Optional.of(b)), "Понижение приоритета");
        check(queue.cancel("B") && !queue.cancel("B"), "Повторная отмена");
        queue.submit(new Request("B", 2, 9));
        printed(queue, 10, "A", 5, 0);
        printed(queue, 10, "B", 9, 0);

        queue.submit(a);
        queue.submit(new Request("C", 2, 1));
        queue.cancel("A");
        queue.submit(a);
        printed(queue, 2, "C", 1, 0);
        printed(queue, 1, "A", 1, 4);
        queue.submit(new Request("A", 2, 7));
        printed(queue, 9, "A", 7, 0);
        check(queue.printBatch(1).isEmpty(), "Прежний остаток не суммируется");

        queue.submit(b);
        for (int i = 1; i <= 5000; i++) {
            queue.submit(new Request("X", 5, i));
        }
        check(queue.size() == 2, "Тысячи изменений одной заявки");
        printed(queue, 6000, "X", 5000, 0);
        printed(queue, 6000, "B", 2, 0);
        check(queue.printBatch(1).isEmpty(), "Дубликаты после обновлений");
        expectInvalid(() -> new Request(" ", 2, 1));
        expectInvalid(() -> new Request("A", 6, 1));
        expectInvalid(() -> new Request("A", 1, 0));
        System.out.println("OK 08");
    }
}
