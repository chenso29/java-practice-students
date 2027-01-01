import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import javax.tools.*;
import javax.lang.model.element.*;
import javax.lang.model.type.*;
import javax.lang.model.util.Types;
import com.sun.source.tree.*;
import com.sun.source.util.*;

/** Запуск из корня комплекта. Примеры команд есть в README.md. */
public class Verify {
    private static final int COUNT = 30;

    private static String number(String text) {
        if (!text.matches("0?[1-9]|[12][0-9]|30")) {
            throw new IllegalArgumentException("Нужен номер задачи от 01 до " + COUNT);
        }
        return String.format(Locale.ROOT, "%02d", Integer.parseInt(text));
    }

    private static List<Path> sources(String n) throws IOException {
        Path folder = Path.of("tasks", "task" + n);
        if (!Files.isDirectory(folder)) throw new IOException("Нет папки " + folder);
        try (var files = Files.walk(folder)) {
            return files.filter(Files::isRegularFile)
                    .filter(path -> path.toString().endsWith(".java"))
                    .sorted().toList();
        }
    }


    /** Факты о коде решения после проверки типов компилятором. */
    private static final class Usage extends TreePathScanner<Void, Void> {
        private final Trees trees;
        private final Types types;
        private final Set<String> used = new HashSet<>();
        private final String number;
        private boolean ok = true;

        Usage(JavacTask compiler, String number) {
            this.number = number;
            trees = Trees.instance(compiler);
            types = compiler.getTypes();
        }

        private void need(String pattern, String message) {
            for (String part : pattern.split(" ")) {
                if (Arrays.stream(part.split("\\|")).noneMatch(used::contains)) {
                    System.err.println("Задача " + number + ". Проверь требование — " + message);
                    ok = false;
                    return;
                }
            }
        }

        boolean matches() {
            switch (number) {
                case "01" -> {
                    need("private:task01.Cart java.util.LinkedHashMap", "Храни позиции внутри Cart в закрытом поле. Используй LinkedHashMap для порядка позиций и поиска по артикулу.");
                    need("java.lang.Math#addExact java.lang.Math#multiplyExact", "Проверяй переполнение количества и стоимости через Math.addExact и Math.multiplyExact.");
                }
                case "02" -> {
                    need("java.time.LocalDateTime java.util.Map java.util.Set", "Проверяй границы встреч средствами LocalDateTime. Для активных броней используй Map, для уникальных номеров — Set.");
                    need("java.util.Comparator", "Задай порядок в расписании через Comparator.");
                }
                case "03" -> {
                    need("abstract:task03.Carrier parent:task03.Courier:task03.Carrier parent:task03.Locker:task03.Carrier", "Вынеси общий расчёт в абстрактный Carrier. Courier и Locker должны наследовать его и переопределять правила доставки.");
                    need("interface:task03.OfferRule default:task03.OfferRule lambda|reference", "Собери OfferRule как функциональный интерфейс с default-методом. Создавай правила лямбдами или ссылками на методы.");
                    need("java.util.Optional#filter java.util.Comparator", "Применяй правило к доступным предложениям через Optional.filter. Для выбора лучшего предложения используй Comparator.");
                }
                case "04" -> {
                    need("enum:task04.Status enum:task04.Fault parent:task04.Refusal:java.lang.Exception", "Опиши состояние и причину отказа отдельными enum. Бизнес-отказ передавай через собственное проверяемое исключение Refusal.");
                    need("java.time.LocalDateTime java.time.LocalDate", "Используй LocalDateTime для срока брони и LocalDate для перехода к рабочему дню.");
                }
                case "05" -> {
                    need("decl:task05.Part#equals decl:task05.Part#hashCode java.util.Map", "Реализуй в Part согласованные equals и hashCode. Используй деталь как ключ Map.");
                    need("java.util.Map#merge parent:task05.Shortage:java.lang.Exception", "Суммируй повторяющиеся позиции через Map.merge. Для отказа в выдаче создай проверяемое исключение Shortage.");
                }
                case "06" -> {
                    need("java.util.ListIterator#remove", "Для удаления коротких фрагментов используй ListIterator.remove.");
                    need("java.util.Deque", "Управляй историей правок через Deque.");
                }
                case "07" -> {
                    need("parent:task07.Event:java.lang.Comparable java.util.Comparator", "Задай естественный порядок событий через Comparable, а отдельный порядок рейтинга через Comparator.");
                    need("java.util.TreeSet", "Для уникальных площадок с упорядоченным обходом используй TreeSet.");
                }
                case "08" -> {
                    need("java.util.PriorityQueue java.util.Comparator", "Выбирай следующее задание с помощью PriorityQueue и Comparator.");
                    need("java.util.Optional#map", "При просмотре очереди преобразуй возможный первый элемент в результат через Optional.map.");
                }
                case "09" -> {
                    need("generic-class generic-method extends super", "Используй обобщённый класс и обобщённый метод. Вырази направление передачи данных границами ? extends и ? super.");
                    need("java.util.function.Predicate#test|java.util.stream.Stream#filter|java.util.Collection#removeIf|java.util.stream.Collectors#partitioningBy java.util.List#sort|java.util.stream.Stream#sorted|java.util.Comparator#compare|java.util.Collections#sort|java.util.Arrays#sort", "Отбирай отправления через Predicate и передавай Comparator в сортировку или сравнивай им элементы.");
                }
                case "10" -> {
                    need("generic-class generic-method lambda|reference", "Реализуй обобщённый конвейер и метод, меняющий тип результата. Свяжи этапы лямбдами или ссылками на методы.");
                    need("java.util.function.Function#apply java.util.function.Predicate#test", "Применяй Function для преобразования и Predicate для проверки строки.");
                    need("java.util.function.Supplier#get java.util.function.Consumer#accept", "Вычисляй код отказа отложенно через Supplier, передавай успешный результат в Consumer.");
                }
                case "11" -> {
                    need("java.util.stream.Stream#flatMap java.util.stream.Collectors#groupingBy java.util.stream.Stream#sorted", "Через Stream.flatMap разверни чеки в позиции, сгруппируй данные с помощью Collectors.groupingBy и упорядочи рейтинг через Stream.sorted.");
                    need("java.util.Optional#map", "Используй Optional.map, чтобы получить название жанра из возможной строки-лидера.");
                }
                case "12" -> {
                    need("generic-method super extends", "Сделай обобщённый индекс для произвольных данных. Задай границы ? super и ? extends для функций.");
                    need("java.util.stream.Collectors#groupingBy java.util.stream.Stream#reduce java.util.stream.Collectors#partitioningBy", "Применяй Collectors.groupingBy для группировки, Stream.reduce для суммы весов и Collectors.partitioningBy для разделения кандидатов.");
                }
                case "13" -> {
                    need("generic-method java.util.function.ToLongFunction#applyAsLong|java.util.stream.Stream#mapToLong java.util.stream.Stream#reduce", "Используй обобщённый метод с ToLongFunction для получения изменения запаса. Объединяй части журнала через Stream.reduce с ассоциативной операцией.");
                    need("java.util.Optional#empty|java.util.Optional#ofNullable|java.util.Optional#filter", "Передавай номер худшего шага через Optional. Явно представь отсутствие дефицита пустым результатом.");
                }
                case "14" -> {
                    need("java.nio.file.Files#walkFileTree resources", "Обходи каталог через Files.walkFileTree. Для закрытия ресурсов используй try-with-resources.");
                    need("java.util.regex.Pattern#compile java.util.regex.Matcher#matches java.util.Optional#ifPresent|java.util.Optional#ifPresentOrElse", "Проверяй формат всей строки с помощью Pattern и Matcher.matches. Передавай возможную ошибку через Optional и обрабатывай её в ifPresent или ifPresentOrElse.");
                    need("java.util.stream.Collectors#groupingBy", "Собери итоги филиалов через Collectors.groupingBy.");
                }
                case "15" -> {
                    need("java.io.DataOutputStream java.io.BufferedOutputStream java.io.RandomAccessFile#seek|java.nio.channels.FileChannel java.nio.ByteBuffer resources", "Записывай тарифы через буферизованный DataOutputStream. Для произвольного доступа используй RandomAccessFile.seek или FileChannel, для декодирования записи — ByteBuffer. Закрывай файлы через try-with-resources.");
                    need("java.util.Optional#map", "Рассчитай стоимость поездки по найденному тарифу с помощью Optional.map.");
                }
                case "16" -> {
                    need("annotation:task16.Rule java.lang.Class#getMethods|java.lang.Class#getDeclaredMethods java.lang.reflect.Method#invoke", "Создай аннотацию Rule. Находи методы рефлексией через Class.getMethods или getDeclaredMethods и запускай их через Method.invoke.");
                    need("java.util.Optional#map java.util.stream.Stream#flatMap java.util.Optional#stream", "Преобразуй результат правила через Optional.map. Объедини нарушения через Stream.flatMap и Optional.stream.");
                }
                case "17" -> {
                    need("generic-class synchronized java.lang.Object#wait java.lang.Object#notifyAll", "Напиши обобщённый буфер с монитором synchronized. Ожидай изменения состояния через wait и буди ожидающих через notifyAll.");
                    need("java.lang.Thread#start java.lang.Thread#join java.util.Optional#isEmpty|java.util.Optional#isPresent", "Запусти писателя через Thread.start и дождись его через join. Используй Optional и проверку isEmpty или isPresent для конца данных.");
                }
                case "18" -> {
                    need("java.util.concurrent.locks.ReentrantLock java.util.concurrent.locks.Lock#lockInterruptibly", "Используй отдельный ReentrantLock для каждого бака и прерываемый захват lockInterruptibly.");
                    need("java.util.concurrent.locks.Lock#unlock finally", "Вызывай unlock в finally для каждого захваченного замка, включая частичный захват.");
                }
                case "19" -> {
                    need("java.util.concurrent.ExecutorService java.util.concurrent.Callable#call java.util.concurrent.Future#get interface:task19.Restorer task19.Restorer#restore", "Организуй работу через ExecutorService, Callable и Future.get. Передай реставрацию функциональному интерфейсу Restorer.");
                    need("java.util.concurrent.Semaphore#acquire java.util.concurrent.Semaphore#release finally", "Ограничь одновременную реставрацию через Semaphore.acquire. Освобождай лицензию через release в finally.");
                }
                case "20" -> {
                    need("generic-method java.util.function.Function#apply java.util.concurrent.ExecutorService java.util.concurrent.ConcurrentHashMap java.util.Map#merge|java.util.Map#compute", "Используй обобщённый метод, Function и ExecutorService для параллельной обработки. Обновляй версии атомарно через ConcurrentHashMap и merge или compute.");
                    need("java.util.Optional#stream java.util.stream.Stream#flatMap java.util.stream.Collectors#groupingBy", "Разворачивай результат выбора версии через Optional.stream и Stream.flatMap. Сгруппируй выплаты через Collectors.groupingBy.");
                }
                case "21" -> {
                    need("java.util.NavigableMap#floorEntry|java.util.NavigableMap#floorKey", "Для поиска действующего тарифа используй NavigableMap и floorEntry либо floorKey.");
                    need("java.time.YearMonth#lengthOfMonth java.time.LocalDate", "Вычисляй число дней с помощью YearMonth.lengthOfMonth и работай с датами через LocalDate.");
                }
                case "22" -> {
                    need("java.util.Comparator java.util.stream.Stream#sorted java.util.stream.Stream#min|java.util.stream.Stream#max", "Сформируй порядок обработки через Comparator и Stream.sorted. Выбери лучшего доступного исполнителя через Stream.min или max.");
                    need("java.util.Optional#ifPresent|java.util.Optional#ifPresentOrElse java.util.Optional#map", "Назначай исполнителя через Optional.ifPresent или ifPresentOrElse. Преобразуй результат поиска в его идентификатор через Optional.map.");
                }
                case "23" -> {
                    need("generic-method super extends java.util.Map#merge java.util.function.BiPredicate#test", "Применяй обобщённый метод с границами типов ? super и ? extends. Объединяй значения через BinaryOperator в Map.merge и сравнивай их через BiPredicate.");
                    need("java.util.Optional#empty|java.util.Optional#ofNullable java.util.stream.Stream#distinct", "Представляй отсутствующую сторону через пустой Optional. Убирай точные повторы проводок через Stream.distinct.");
                }
                case "24" -> {
                    need("java.util.stream.Collectors#groupingBy java.util.stream.Stream#flatMap", "Формируй группы через Collectors.groupingBy и разворачивай последовательности через Stream.flatMap.");
                    need("java.time.Duration#between java.util.Optional#stream", "Длительность визита до покупки считай через Duration.between. Для отбора известных длительностей используй Optional.stream.");
                }
                case "25" -> {
                    need("abstract:task25.Tariff parent:task25.Volume:task25.Tariff parent:task25.Packs:task25.Tariff generic-method java.util.stream.Collectors#groupingBy", "Создай абстрактный Tariff и две его реализации. Для входных данных используй обобщённый метод и Collectors.groupingBy.");
                    need("java.util.Optional#flatMap java.util.Optional#ifPresentOrElse", "Свяжи поиск тарифа и расчёт через Optional.flatMap. Разбери оба исхода через ifPresentOrElse.");
                }
                case "26" -> {
                    need("java.nio.file.Files resources java.util.stream.Collectors#groupingBy", "Читай и записывай отчёты через Files с try-with-resources. Применяй Collectors.groupingBy при подсчёте голосов или формировании сводки.");
                    need("java.util.Optional#map java.util.Optional#orElse|java.util.Optional#orElseGet", "Для расчёта или вывода расхождений используй Optional.map и orElse либо orElseGet. Сохраняй различие между неизвестным количеством и нулём.");
                }
                case "27" -> {
                    need("generic-class java.util.concurrent.ConcurrentHashMap java.util.Map#computeIfAbsent|java.util.Map#compute|java.util.Map#putIfAbsent", "Сделай обобщённый кеш на ConcurrentHashMap. Координируй работу по ключу через computeIfAbsent, compute или putIfAbsent.");
                    need("java.util.function.LongSupplier#getAsLong java.util.function.Function#apply java.util.Optional#empty|java.util.Optional#ofNullable|java.util.Optional#filter", "Подключи время через LongSupplier и загрузку через Function. Возвращай из peek пустой Optional, если актуальной цены нет.");
                }
                case "28" -> {
                    need("synchronized|java.util.concurrent.locks.Lock#lock|java.util.concurrent.locks.Lock#lockInterruptibly", "Согласуй операции бронирования с помощью synchronized или явной блокировки Lock.");
                    need("java.util.function.LongSupplier#getAsLong enum:task28.Status java.util.Set", "Бери время из LongSupplier. Для статусов используй enum, для уникальных мест — Set.");
                }
                case "29" -> {
                    need("java.util.concurrent.CompletionService#take java.util.concurrent.Future#cancel", "Обрабатывай ответы в порядке готовности через CompletionService.take. Прерывай лишние запросы через Future.cancel.");
                    need("java.util.Optional#empty|java.util.Optional#ofNullable parent:task29.NoResponseException:java.lang.Exception java.lang.Throwable#addSuppressed", "Различай отсутствие предложения через Optional и полный сбой через проверяемое исключение NoResponseException. Присоединяй причины методом addSuppressed.");
                }
                case "30" -> {
                    need("generic-method extends super java.util.function.Function#apply", "Используй обобщённый метод, ? extends, ? super и Function для разбора разных типов входных строк.");
                    need("java.util.concurrent.ExecutorService java.util.concurrent.Future#get", "Распредели договоры между работниками через ExecutorService и получи их результаты через Future.get.");
                    need("java.util.stream.Stream#flatMap java.util.stream.Stream#mapToLong java.util.stream.LongStream#sum", "Разверни незакрытые счета через Stream.flatMap и суммируй денежные итоги через mapToLong и sum.");
                }
                default -> throw new IllegalArgumentException(number);
            }
            return ok;
        }

        // Вызов у конкретной реализации учитывается и для её интерфейсов.
        private void record(TypeMirror type, String suffix) {
            if (type == null || type.getKind() != TypeKind.DECLARED) return;
            var element = (TypeElement) types.asElement(type);
            String owner = element.getQualifiedName().toString();
            if (!used.add(owner + suffix)) return;
            used.add(owner);
            for (TypeMirror parent : types.directSupertypes(type)) record(parent, suffix);
        }

        private void call() {
            if (trees.getElement(getCurrentPath()) instanceof ExecutableElement method) {
                record(method.getEnclosingElement().asType(), "#" + method.getSimpleName());
            }
        }

        @Override public Void visitMethodInvocation(MethodInvocationTree tree, Void v) {
            call();
            return super.visitMethodInvocation(tree, v);
        }

        @Override public Void visitNewClass(NewClassTree tree, Void v) {
            call();
            return super.visitNewClass(tree, v);
        }

        @Override public Void visitLambdaExpression(LambdaExpressionTree tree, Void v) {
            used.add("lambda");
            record(trees.getTypeMirror(getCurrentPath()), "#lambda");
            return super.visitLambdaExpression(tree, v);
        }

        @Override public Void visitMemberReference(MemberReferenceTree tree, Void v) {
            call();
            used.add("reference");
            record(trees.getTypeMirror(getCurrentPath()), "#reference");
            return super.visitMemberReference(tree, v);
        }

        @Override public Void visitClass(ClassTree tree, Void v) {
            var type = (TypeElement) trees.getElement(getCurrentPath());
            String owner = type.getQualifiedName().toString();
            if (!tree.getTypeParameters().isEmpty()) used.add("generic-class");
            if (type.getModifiers().contains(Modifier.ABSTRACT)) used.add("abstract:" + owner);
            switch (tree.getKind()) {
                case ENUM -> used.add("enum:" + owner);
                case ANNOTATION_TYPE -> used.add("annotation:" + owner);
                case INTERFACE -> used.add("interface:" + owner);
                default -> { }
            }
            for (var parent : types.directSupertypes(type.asType())) {
                used.add("parent:" + owner + ":" + types.erasure(parent));
            }
            return super.visitClass(tree, v);
        }

        @Override public Void visitMethod(MethodTree tree, Void v) {
            var element = trees.getElement(getCurrentPath());
            String owner = element.getEnclosingElement().toString();
            used.add("decl:" + owner + "#" + tree.getName());
            if (!tree.getTypeParameters().isEmpty()) used.add("generic-method");
            if (element.getModifiers().contains(Modifier.SYNCHRONIZED)) used.add("synchronized");
            if (element.getModifiers().contains(Modifier.DEFAULT)) used.add("default:" + owner);
            return super.visitMethod(tree, v);
        }

        @Override public Void visitVariable(VariableTree tree, Void v) {
            var e = trees.getElement(getCurrentPath());
            if (e != null && e.getKind().isField() && e.getModifiers().contains(Modifier.PRIVATE)) {
                used.add("private:" + e.getEnclosingElement());
            }
            return super.visitVariable(tree, v);
        }

        @Override public Void visitWildcard(WildcardTree tree, Void v) {
            if (tree.getKind() == Tree.Kind.EXTENDS_WILDCARD) used.add("extends");
            if (tree.getKind() == Tree.Kind.SUPER_WILDCARD) used.add("super");
            return super.visitWildcard(tree, v);
        }

        @Override public Void visitSynchronized(SynchronizedTree tree, Void v) {
            used.add("synchronized");
            return super.visitSynchronized(tree, v);
        }

        @Override public Void visitTry(TryTree tree, Void v) {
            if (!tree.getResources().isEmpty()) used.add("resources");
            if (tree.getFinallyBlock() != null) used.add("finally");
            return super.visitTry(tree, v);
        }
    }

    private static boolean errors(DiagnosticCollector<JavaFileObject> log) {
        boolean any = false;
        for (var entry : log.getDiagnostics()) {
            if (entry.getKind() == Diagnostic.Kind.ERROR) {
                System.err.println(entry);
                any = true;
            }
        }
        return any;
    }

    private static boolean compile(String n, List<Path> sources, Path output) throws IOException {
        var compiler = ToolProvider.getSystemJavaCompiler();
        var log = new DiagnosticCollector<JavaFileObject>();
        try (var files = compiler.getStandardFileManager(log, null, java.nio.charset.StandardCharsets.UTF_8)) {
            var options = List.of("--release", "17", "-encoding", "UTF-8", "-d", output.toString(),
                    "-proc:none", "-classpath", output.toString());
            var task = (JavacTask) compiler.getTask(null, files, log, options, null,
                    files.getJavaFileObjectsFromPaths(sources));
            var units = task.parse();
            task.analyze();
            if (errors(log)) return false;
            Usage usage = new Usage(task, n);
            for (var unit : units) {
                String filename = Path.of(unit.getSourceFile().toUri()).getFileName().toString();
                if (!testFile(n, filename)) usage.scan(unit, null);
            }
            if (!usage.matches()) return false;
            task.generate();
            return !errors(log);
        }
    }

    private static boolean testFile(String n, String file) {
        return file.equals("Check" + n + ".java") || file.equals("Extra" + n + ".java");
    }

    private static boolean execute(Path output, String name) throws InterruptedException, IOException {
        String exe = System.getProperty("os.name").startsWith("Windows") ? "java.exe" : "java";
        String java = Path.of(System.getProperty("java.home"), "bin", exe).toString();
        Process test = new ProcessBuilder(java, "-Dfile.encoding=UTF-8", "-ea", "-cp",
                output.toString(), name).inheritIO().start();
        try {
            if (test.waitFor(45, TimeUnit.SECONDS)) return test.exitValue() == 0;
            System.err.println(name + " не завершился за 45 секунд");
            return false;
        } finally {
            if (test.isAlive()) test.destroyForcibly().waitFor();
        }
    }

    private static boolean started(String n, List<Path> paths) {
        return paths.stream().anyMatch(path -> !testFile(n, path.getFileName().toString()));
    }

    private static boolean run(String n, List<Path> sources) throws IOException, InterruptedException {
        var testFile = Path.of("tasks", "task" + n, "Check" + n + ".java");
        if (!sources.contains(testFile)) {
            System.err.println("Нет проверочного файла " + testFile);
            return false;
        }
        if (!started(n, sources)) {
            System.err.println("Задача " + n + ". В " + testFile.getParent() + " пока только тесты. "
                    + "Создай свои .java файлы с объявлением package task" + n + ";");
            return false;
        }
        Path output = Files.createTempDirectory("java-practice-" + n + "-");
        try {
            if (!compile(n, sources, output)) return false;
            if (!execute(output, "task" + n + ".Check" + n)) return false;
            if (sources.contains(testFile.resolveSibling("Extra" + n + ".java"))) {
                if (!execute(output, "task" + n + ".Extra" + n)) return false;
                System.out.println("OK Extra" + n);
            }
            return true;
        } finally {
            List<Path> paths;
            try (var tree = Files.walk(output)) {
                paths = tree.sorted(Comparator.reverseOrder()).toList();
            }
            for (var path : paths) Files.deleteIfExists(path);
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 0 || !Files.isDirectory(Path.of("tasks"))) {
            System.err.println("В папке с Verify.java и tasks выполни java Verify.java 03, java Verify.java ready или java Verify.java all");
            System.exit(2);
        }
        if (ToolProvider.getSystemJavaCompiler() == null) {
            System.err.println("Установи JDK версии 17 или новее");
            System.exit(2);
        }
        Set<String> selected = new LinkedHashSet<>();
        boolean ready = args.length == 1 && args[0].equalsIgnoreCase("ready");
        if (ready || args.length == 1 && args[0].equalsIgnoreCase("all")) {
            for (int i = 1; i <= COUNT; i++) {
                String n = number(Integer.toString(i));
                if (!ready || started(n, sources(n))) selected.add(n);
            }
        } else {
            for (String arg : args) selected.add(number(arg));
        }
        if (selected.isEmpty()) {
            System.out.println("Пока нет решений. Выбери задачу в index.html и создай свои классы в её папке.");
            return;
        }
        List<String> failed = new ArrayList<>();
        for (String n : selected) {
            if (!run(n, sources(n))) failed.add(n);
        }
        if (!failed.isEmpty()) {
            System.err.println("Проверь задачи " + failed);
            System.exit(1);
        }
        System.out.println("Все выбранные задачи прошли проверку (" + selected.size() + ")");
    }
}
