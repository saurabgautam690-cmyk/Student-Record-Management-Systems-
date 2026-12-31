import java.io.IOException;
import java.util.*;

/** Text-based user interface (menu driven). */
public class Main {
    static final String DATA_FILE = "students.txt";
    static final String QUERY_FILE = "query_results.txt";
    static final String TRANSACTION_FILE = "transactions.txt";
    static final boolean ECHO = Boolean.getBoolean("echo"); // prints typed input (used for report screenshots)
    static StudentManager manager = new StudentManager();
    static Scanner in = new Scanner(System.in);

    /** Reads one line of input from the admin. */
    static String read() {
        String s = in.nextLine();
        if (ECHO) System.out.println(s);
        return s;
    }

    public static void main(String[] args) {
        if (args.length > 0 && args[0].equals("gui")) { StudentGUI.launch(manager, DATA_FILE, TRANSACTION_FILE); return; }
        // before saving after a failed load, ask the admin (see FileHandler.save)
        FileHandler.setConfirmer(msg -> { System.out.print(msg + " (Y/N): "); return read().trim().equalsIgnoreCase("Y"); });
        try {
            manager.replaceAll(FileHandler.load(DATA_FILE));
            System.out.println("Data loaded from " + DATA_FILE);
            if (!FileHandler.getWarnings().isEmpty())
                System.out.println("Warning: " + FileHandler.getWarnings().size()
                        + " line(s) were skipped (see above). A backup copy of the original file will be made before the next save.");
        } catch (IOException e) {
            System.out.println("Could not read " + DATA_FILE + " (" + e.getMessage() + "). Starting empty.");
        }
        boolean running = true;
        while (running) {
            printMenu();
            String c = read().trim();
            try {
                switch (c) {
                    case "1" -> addStudent();
                    case "2" -> show(manager.getAll());
                    case "3" -> updateStudent();
                    case "4" -> deleteStudent();
                    case "5" -> queryMenu();
                    case "6" -> undo();
                    case "7" -> { FileHandler.save(DATA_FILE, manager.getAll()); System.out.println("Saved."); }
                    case "8" -> giveFeedback();
                    case "9" -> runEvaluation();
                    case "0" -> { FileHandler.save(DATA_FILE, manager.getAll()); System.out.println("Saved. Goodbye!"); running = false; }
                    default -> System.out.println("Invalid option. Please enter a number from the menu.");
                }
            } catch (DuplicateRecordException | RecordNotFoundException | IllegalArgumentException e) {
                System.out.println("Error: " + e.getMessage());
            } catch (IOException e) {
                System.out.println("File error: " + e.getMessage());
            }
        }
    }

    static void printMenu() {
        System.out.println("\n===== STUDENT RECORD SYSTEM =====");
        System.out.println("1. Add student    2. View all    3. Update    4. Delete");
        System.out.println("5. Search/Query   6. Undo delete 7. Save");
        System.out.println("8. Give feedback  9. Run periodic evaluation  0. Save & Exit");
        System.out.print("Choose option: ");
    }

    static void addStudent() throws DuplicateRecordException, IOException {
        System.out.print("Type (UG/PG): "); String t = Validator.type(read());
        System.out.print("ID: "); String idIn = read();
        System.out.print("Name: "); String nameIn = read();
        System.out.print("Email: "); String emailIn = read();
        System.out.print("Course: "); String courseIn = read();
        System.out.print("GPA (0-4): "); String gpaIn = read();
        String topicIn = null;
        if (t.equals("PG")) { System.out.print("Research topic: "); topicIn = read(); }
        // check every field before anything is stored (see Validator)
        String id = Validator.id(idIn);
        String name = Validator.name(nameIn);
        String email = Validator.email(emailIn);
        String course = Validator.course(courseIn);
        double gpa = Validator.gpa(gpaIn);
        if (t.equals("PG")) manager.add(new PostgraduateStudent(id, name, email, course, gpa, Validator.topic(topicIn)));
        else manager.add(new Student(id, name, email, course, gpa));
        FileHandler.save(DATA_FILE, manager.getAll());   // auto-save after every successful change
        System.out.println("Student added.");
    }

    static void updateStudent() throws RecordNotFoundException, IOException {
        System.out.print("ID to update: "); String id = Validator.normaliseId(read());
        Person p = manager.get(id);                 // the ID itself can never be changed
        System.out.print("New name (blank = keep): "); String n = read();
        System.out.print("New email (blank = keep): "); String e = read();
        System.out.print("New course (blank = keep): "); String c = read();
        System.out.print("New GPA (blank = keep): "); String g = read();
        String t = "";
        if (p instanceof PostgraduateStudent) { System.out.print("New research topic (blank = keep): "); t = read(); }
        if (n.isBlank() && e.isBlank() && c.isBlank() && g.isBlank() && t.isBlank()) {
            System.out.println("No changes entered.");
            return;
        }
        // check every new value first, so one wrong value leaves the record unchanged
        String newName = n.isBlank() ? null : Validator.name(n);
        String newEmail = e.isBlank() ? null : Validator.email(e);
        String newCourse = c.isBlank() ? null : Validator.course(c);
        Double gpa = g.isBlank() ? null : Validator.gpa(g);
        String newTopic = t.isBlank() ? null : Validator.topic(t);
        manager.update(id, newName, newEmail, newCourse, gpa);
        if (newTopic != null && p instanceof PostgraduateStudent pg) pg.setResearchTopic(newTopic);
        FileHandler.save(DATA_FILE, manager.getAll());   // auto-save
        System.out.println("Record updated.");
    }

    static void deleteStudent() throws RecordNotFoundException, IOException {
        System.out.print("ID to delete: ");
        manager.delete(Validator.normaliseId(read()));
        FileHandler.save(DATA_FILE, manager.getAll());   // auto-save
        System.out.println("Record deleted (use option 6 to undo).");
    }

    static void undo() throws IOException {
        Validator.checkUndo(manager);              // refuse if the ID has been used again
        Person p = manager.undoDelete();
        if (p != null) FileHandler.save(DATA_FILE, manager.getAll());   // auto-save
        System.out.println(p == null ? "Nothing to undo." : "Restored: " + p.getName());
    }

    /** Option 8: adds a positive or negative feedback event to the queue. */
    static void giveFeedback() throws RecordNotFoundException {
        System.out.print("Student ID: "); String id = Validator.normaliseId(read());
        manager.get(id);
        System.out.print("Feedback type (P = positive, N = negative): ");
        String t = read().trim().toUpperCase();
        if (!t.equals("P") && !t.equals("N")) throw new IllegalArgumentException("Type must be P or N.");
        System.out.print("Points: ");
        int pts;
        try { pts = Integer.parseInt(read().trim()); }
        catch (NumberFormatException e) { throw new IllegalArgumentException("Points must be a whole number."); }
        System.out.print("Note: "); String note = read();
        int pending = manager.addFeedback(id, t.equals("P"), pts, note);
        System.out.println("Feedback queued (" + pending + " pending). Use option 9 to apply it.");
    }

    /** Option 9: runs the periodic evaluation, then saves records and transactions. */
    static void runEvaluation() throws IOException {
        int pending = manager.getPendingCount();
        List<String> log = manager.runEvaluation();
        System.out.println("Periodic evaluation complete. Events processed: " + pending);
        if (log.isEmpty()) System.out.println("No events or status changes.");
        log.forEach(System.out::println);
        FileHandler.save(DATA_FILE, manager.getAll());
        FileHandler.appendTransactions(TRANSACTION_FILE, log);
        System.out.println("Records saved to " + DATA_FILE + "; transactions saved to " + TRANSACTION_FILE);
    }

    static void queryMenu() throws IOException {
        System.out.println("a) By name  b) By course  c) By minimum GPA  d) Ranked by GPA  e) By ID  f) By status");
        System.out.print("Choose: ");
        String c = read().trim().toLowerCase();
        List<Person> r; String title;
        switch (c) {
            case "a" -> { System.out.print("Name contains: "); String s = read(); r = manager.searchByName(s); title = "Name contains '" + s + "'"; }
            case "b" -> { System.out.print("Course: "); String s = read(); r = manager.searchByCourse(s); title = "Course = " + s; }
            case "c" -> {
                System.out.print("Minimum GPA: ");
                double m;
                try { m = Double.parseDouble(read()); }
                catch (NumberFormatException e) { throw new IllegalArgumentException("GPA must be a number."); }
                r = manager.searchByMinGpa(m); title = "GPA >= " + m;
            }
            case "d" -> { r = manager.sortedByGpa(); title = "All students ranked by GPA"; }
            case "e" -> { System.out.print("ID: "); String s = Validator.normaliseId(read()); r = manager.searchById(s); title = "ID = " + s; }
            case "f" -> { System.out.print("Status (ACTIVE/REWARDED/WARNING/PROBATION): "); String s = read().trim(); r = manager.searchByStatus(s); title = "Status = " + s.toUpperCase(); }
            default -> { System.out.println("Invalid query option."); return; }
        }
        show(r);
        FileHandler.saveQueryResults(QUERY_FILE, title, r);
        System.out.println("Results saved to " + QUERY_FILE);
    }

    static void show(List<Person> list) {
        if (list.isEmpty()) { System.out.println("No records found."); return; }
        list.forEach(System.out::println);
        System.out.println("Total: " + list.size());
    }
}
