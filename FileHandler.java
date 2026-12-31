import java.io.*;
import java.nio.file.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.function.Predicate;

/** Reads and writes records to text files. */
public class FileHandler {
    // Problems found by the last load(); used by both user interfaces.
    private static final List<String> warnings = new ArrayList<>();
    private static boolean damaged = false;      // a bad or duplicate line was found
    private static boolean loadFailed = false;   // the file could not be read at all
    private static boolean backupDone = false;
    // The user interface sets this to ask the user a yes/no question before risky saves.
    private static Predicate<String> confirmer = message -> true;

    public static void setConfirmer(Predicate<String> c) { confirmer = c; }
    public static List<String> getWarnings() { return new ArrayList<>(warnings); }

    public static List<Person> load(String path) throws IOException {
        warnings.clear();
        damaged = false; loadFailed = false; backupDone = false;
        List<Person> list = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        try (BufferedReader br = new BufferedReader(new FileReader(path))) {
            String line;
            int lineNo = 0;
            while ((line = br.readLine()) != null) {
                lineNo++;
                if (line.isBlank()) continue;
                try {
                    Person p = parse(line);
                    if (!seen.add(p.getId().toUpperCase()))
                        throw new IllegalArgumentException("duplicate ID " + p.getId());
                    list.add(p);
                } catch (RuntimeException e) {
                    System.out.println("Skipping bad line " + lineNo + ": " + e.getMessage());
                    warnings.add("Line " + lineNo + ": " + e.getMessage());
                    damaged = true;
                }
            }
        } catch (IOException e) {
            loadFailed = true;      // remember, so we never overwrite a file we could not read
            throw e;
        }
        return list;
    }

    // Line format: type,id,name,email,course,gpa,researchTopic,points,status
    private static Person parse(String line) {
        String[] f = line.split(",");
        if (f.length < 7) throw new IllegalArgumentException("expected at least 7 fields but found " + f.length);
        double gpa = Double.parseDouble(f[5].trim());
        int points = f.length >= 9 ? Integer.parseInt(f[7].trim()) : 0;
        String status = f.length >= 9 ? f[8].trim() : Student.ACTIVE;
        if (f[0].equals("PG"))
            return new PostgraduateStudent(f[1], f[2], f[3], f[4], gpa, f[6], points, status);
        return new Student(f[1], f[2], f[3], f[4], gpa, points, status);
    }

    public static void save(String path, Collection<Person> people) throws IOException {
        if (loadFailed) {           // the file was missing or unreadable at start-up: ask first
            if (!confirmer.test(path + " could not be loaded, so saving will create a new file that"
                    + " contains only the records now in memory. Save anyway?"))
                throw new IOException("Not saved, because " + path + " could not be loaded."
                        + " Restore the file and restart the program.");
            loadFailed = false;
        }
        if (damaged && !backupDone) backup(path);   // keep the original damaged lines
        try (PrintWriter pw = new PrintWriter(new FileWriter(path))) {
            for (Person p : people) pw.println(p.toFileString());
        }
    }

    /** Copies the original file before the first save, so skipped lines are never lost. */
    private static void backup(String path) throws IOException {
        File f = new File(path);
        if (f.exists()) {
            String name = path + ".bak-" + new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date());
            Files.copy(f.toPath(), Paths.get(name), StandardCopyOption.REPLACE_EXISTING);
            System.out.println("Backup of the original file saved as " + name);
        }
        backupDone = true;
    }

    public static void saveQueryResults(String path, String title, List<Person> results) throws IOException {
        try (PrintWriter pw = new PrintWriter(new FileWriter(path, true))) {
            pw.println("=== " + title + " (" + results.size() + " result(s)) ===");
            for (Person p : results) pw.println(p.describe());
            pw.println();
        }
    }

    /** Appends the transactions of one evaluation run to the transaction log file. */
    public static void appendTransactions(String path, List<String> lines) throws IOException {
        try (PrintWriter pw = new PrintWriter(new FileWriter(path, true))) {
            for (String l : lines) pw.println(l);
        }
    }
}
