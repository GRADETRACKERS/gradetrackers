package gradetrack.storage;

import gradetrack.logic.Validator.InvalidInputException;
import gradetrack.model.Category;
import gradetrack.model.CategoryGroup;
import gradetrack.model.Course;

import java.io.File;
import java.io.IOException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * FILE HANDLING: saves and loads every course in a plain text file. One line per record,
 * fields separated by "|" and URL-encoded, so names can contain any character.
 *   COURSE|name|targetGpa (-1 = no target)
 *   WEIGHT|category key|percent                         (the weight of a whole category: all the Quizzes, ...; written before the entries)
 *   ENTRY|name|type|specification|score|perfect         (one entry: Quiz 1, Midterm, ...)
 *   Older files had CATEGORY|name|type|specification|score|perfect|percent (or the shorter CATEGORY|name|score|perfect|percent, type Quiz),
 *   with a percent on every entry. They still load: the percents of the entries of one category are added up to its weight.
 */
public class FileManager {

    private static String enc(String text) throws IOException { return URLEncoder.encode(text, "UTF-8"); }

    private static String dec(String text) throws IOException { return URLDecoder.decode(text, "UTF-8"); }

    public static void save(List<Course> courses, File file) throws IOException {
        String nl = System.lineSeparator();
        StringBuilder text = new StringBuilder();
        for (Course c : courses) {
            text.append("COURSE|" + enc(c.getName()) + "|" + c.getTargetGpa() + nl);
            for (CategoryGroup g : c.getGroups()) { text.append("WEIGHT|" + enc(g.getKey()) + "|" + g.getWeight() + nl); }
            for (Category k : c.getCategories()) {
                text.append("ENTRY|" + enc(k.getName()) + "|" + enc(k.getType()) + "|" + enc(k.getSpecification()) + "|" + k.getScore() + "|" + k.getPerfect() + nl);
            }
        }
        File folder = file.getAbsoluteFile().getParentFile();
        if (folder != null) { folder.mkdirs(); }   // create the folder if needed
        Files.write(file.toPath(), text.toString().getBytes("UTF-8"));
    }

    /** Reads the courses back. A damaged line is skipped instead of crashing the program. */
    public static List<Course> load(File file) throws IOException {
        List<Course> courses = new ArrayList<>();
        Course current = null;
        for (String line : new String(Files.readAllBytes(file.toPath()), "UTF-8").split("\r?\n")) {
            String[] p = line.split("\\|", -1);
            try {
                if (p[0].equals("COURSE") && p.length >= 3) {
                    current = new Course(dec(p[1]));
                    current.setTargetGpa(Double.parseDouble(p[2]));
                    courses.add(current);
                } else if (p[0].equals("WEIGHT") && p.length >= 3 && current != null) {
                    current.setWeight(dec(p[1]), Double.parseDouble(p[2]));
                } else if (p[0].equals("ENTRY") && p.length >= 6 && current != null) {
                    current.addCategory(entry(dec(p[1]), dec(p[2]), dec(p[3]), p[4], p[5]), Double.NaN);
                } else if (p[0].equals("CATEGORY") && p.length >= 7 && current != null) {   // older file: a percent on every entry
                    addOld(current, entry(dec(p[1]), dec(p[2]), dec(p[3]), p[4], p[5]), Double.parseDouble(p[6]));
                } else if (p[0].equals("CATEGORY") && p.length == 5 && current != null) {   // older file: no type yet
                    addOld(current, new Category(dec(p[1]), "Quiz", "", Double.parseDouble(p[2]), Double.parseDouble(p[3])), Double.parseDouble(p[4]));
                }
            } catch (InvalidInputException | IllegalArgumentException e) {
                // damaged line: skip it and keep reading
            }
        }
        return courses;
    }

    /** An entry of an older file: the percents of the entries of one category are added up to the weight of the category (at most 100). */
    private static void addOld(Course course, Category entry, double percent) throws InvalidInputException {
        Double had = course.getWeight(entry.groupKey());
        course.addCategory(entry, Math.min(100, (had == null ? 0 : had) + percent));
    }

    /** Builds an entry. The old type "Examination" is no longer on the list (it is now Preliminary, Midterm and Final Exam), so it loads as Others + "Examination" and nothing is lost. */
    private static Category entry(String name, String type, String spec, String score, String perfect) throws InvalidInputException {
        boolean old = type.trim().equalsIgnoreCase("Examination");
        return new Category(name, old ? Category.OTHERS : type, old ? "Examination" : spec, Double.parseDouble(score), Double.parseDouble(perfect));
    }
}
