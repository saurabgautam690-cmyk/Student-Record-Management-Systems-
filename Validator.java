import java.util.regex.Pattern;

/**
 * Input rules shared by the text menu and the GUI. Each method returns the cleaned value,
 * or throws IllegalArgumentException with a message that says what is wrong and how to fix it.
 */
public class Validator {
    private static final Pattern ID = Pattern.compile("^S\\d{3}$");
    private static final Pattern NAME = Pattern.compile("^\\p{L}+([ '\\-]\\p{L}+)*$");
    private static final Pattern EMAIL = Pattern.compile("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$");

    /** Trims and upper-cases an ID, so s101 and S101 are treated as the same ID. */
    public static String normaliseId(String s) { return s == null ? "" : s.trim().toUpperCase(); }

    public static String id(String s) {
        String id = normaliseId(s);
        if (id.isEmpty())
            throw new IllegalArgumentException("ID cannot be empty. Enter S followed by 3 digits, for example S101.");
        if (!ID.matcher(id).matches())
            throw new IllegalArgumentException("ID must be the letter S followed by 3 digits, for example S101.");
        return id;
    }

    public static String name(String s) {
        String n = s == null ? "" : s.trim();
        if (n.isEmpty()) throw new IllegalArgumentException("Name cannot be empty.");
        if (!NAME.matcher(n).matches())
            throw new IllegalArgumentException("Name must use letters, spaces, - or ' only (for example Mary-Anne O'Brien).");
        return n;
    }

    public static String email(String s) {
        String e = s == null ? "" : s.trim();               // extra spaces are removed before checking
        if (!EMAIL.matcher(e).matches())
            throw new IllegalArgumentException("Invalid email format: " + e + ". Use the form name@domain.com.");
        return e;
    }

    public static String course(String s) {
        String c = s == null ? "" : s.trim();
        if (c.isEmpty()) throw new IllegalArgumentException("Course cannot be empty.");
        if (c.contains(",")) throw new IllegalArgumentException("Course must not contain commas. Remove the comma and try again.");
        return c;
    }

    public static String topic(String s) {
        String t = s == null ? "" : s.trim();
        if (t.isEmpty()) throw new IllegalArgumentException("Research topic cannot be empty for a PG student.");
        if (t.contains(",")) throw new IllegalArgumentException("Research topic must not contain commas. Remove the comma and try again.");
        return t;
    }

    public static double gpa(String s) {
        String text = s == null ? "" : s.trim();
        double g;
        try { g = Double.parseDouble(text); }
        catch (NumberFormatException e) {
            throw new IllegalArgumentException("GPA must be a number between 0.0 and 4.0, for example 3.5.");
        }
        if (Double.isNaN(g) || Double.isInfinite(g))
            throw new IllegalArgumentException("GPA must be a number between 0.0 and 4.0, for example 3.5.");
        if (g < 0.0 || g > 4.0) throw new IllegalArgumentException("GPA must be between 0.0 and 4.0.");
        return g;
    }

    public static String type(String s) {
        String t = s == null ? "" : s.trim().toUpperCase();
        if (!t.equals("UG") && !t.equals("PG")) throw new IllegalArgumentException("Type must be UG or PG.");
        return t;
    }

    /** Undo must not restore a record if its ID has been used again since the delete. */
    public static void checkUndo(StudentManager m) {
        Person p = m.peekDeleted();
        if (p != null && !m.searchById(p.getId()).isEmpty())
            throw new IllegalArgumentException("Cannot undo: ID " + p.getId()
                    + " is already used by another record. Change or delete that record first.");
    }
}
