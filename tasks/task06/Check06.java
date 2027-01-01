package task06;

import java.util.ArrayList;
import java.util.List;

public final class Check06 {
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
        var a = new Clip("Дождь", 10, 16);
        var b = new Clip("Голос", 2, 7);
        var c = new Clip("Дождь", 20, 24);
        var source = new ArrayList<>(List.of(a, b, c));
        var edit = new PodcastEditor(source, 2);
        source.clear();
        List<Clip> original = edit.clips();
        check(edit.duration() == 15 && original.equals(List.of(a, b, c)), "Копия входа");
        expect(UnsupportedOperationException.class, () -> original.clear());
        check(!edit.undo() && !edit.redo(), "Пустая история");

        edit.cut(4, 12);
        var kept = List.of(new Clip("Дождь", 10, 14), new Clip("Дождь", 21, 24));
        check(edit.clips().equals(kept) && edit.duration() == 7, "Сквозной вырез");
        check(original.size() == 3, "Старый снимок изменился");
        check(edit.undo() && edit.clips().equals(original), "Возврат оригинала");
        edit.cut(15, 15);
        check(edit.removeShorterThan(4) == 0, "Ровно порог сохраняется");
        expect(IllegalArgumentException.class, () -> edit.cut(2, 16));
        expect(IllegalArgumentException.class, () -> edit.cut(3, 2));
        expect(IllegalArgumentException.class, () -> edit.cut(-1, 0));
        expect(IllegalArgumentException.class, () -> edit.removeShorterThan(0));
        expect(IndexOutOfBoundsException.class, () -> edit.insert(4, a));
        check(edit.redo() && edit.clips().equals(kept), "Пустые и неверные правки сохранили redo");

        edit.cut(1, 3);
        check(edit.clips().equals(List.of(new Clip("Дождь", 10, 11),
                new Clip("Дождь", 13, 14), kept.get(1))), "Разрез внутри фрагмента");
        check(edit.removeShorterThan(3) == 2 && edit.clips().equals(List.of(kept.get(1))),
                "Пропущены соседние короткие фрагменты");
        check(edit.undo() && edit.undo() && !edit.undo() && edit.clips().equals(kept),
                "Лимит истории либо групповое удаление");
        edit.insert(1, b);
        check(!edit.redo() && edit.clips().equals(List.of(kept.get(0), b, kept.get(1))),
                "Новая ветка после undo");
        edit.cut(0, edit.duration());
        check(edit.clips().isEmpty(), "Вырез всего монтажа");
        edit.insert(0, a);
        check(edit.duration() == 6, "Вставка в пустой монтаж");

        expect(IllegalArgumentException.class, () -> new PodcastEditor(List.of(), 0));
        var longClip = new Clip("X", 0, Integer.MAX_VALUE);
        var marathon = new PodcastEditor(List.of(longClip, longClip), 1);
        check(marathon.duration() == 2L * Integer.MAX_VALUE, "Переполнение длительности");
        marathon.cut(Integer.MAX_VALUE, marathon.duration());
        check(marathon.clips().equals(List.of(longClip)), "Граница двух больших фрагментов");
        expect(IllegalArgumentException.class, () -> new Clip("  ", 0, 1));
        expect(IllegalArgumentException.class, () -> new Clip("A", -1, 2));
        expect(IllegalArgumentException.class, () -> new Clip("A", 2, 2));
        System.out.println("OK 06");
    }
}
