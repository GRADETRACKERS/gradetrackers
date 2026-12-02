package gradetrack.service;

import gradetrack.logic.Validator.InvalidInputException;
import gradetrack.model.GradeBook.NotFoundException;
import gradetrack.logic.GradeCalculator;
import gradetrack.logic.GradeScale;
import gradetrack.logic.Validator;
import gradetrack.model.Category;
import gradetrack.model.CategoryGroup;
import gradetrack.model.Course;
import gradetrack.model.GradeBook;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The application layer. The web server only turns HTTP into calls on this class; every rule
 * lives here or in the model/logic packages. Every method returns plain Maps and Lists, ready to be written as JSON.
 * Each change returns the updated list of courses (the same data the console menus used to print).
 */
public class GradeService {
    private GradeBook book;

    public GradeService(GradeBook book) { this.book = book; }

    /** Builds a Map from key, value, key, value, ... (the order is kept). */
    public static Map<String, Object> map(Object... pairs) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) { m.put((String) pairs[i], pairs[i + 1]); }
        return m;
    }

    // ------------------------------------------------------------------ reading (menu 2: Display Courses)

    public Map<String, Object> state() {
        List<Object> list = new ArrayList<>();
        for (Course c : book.getCourses()) { list.add(courseMap(c)); }
        List<Object> choices = new ArrayList<>();
        for (double g : GradeScale.targetChoices()) { choices.add(map("gpa", g, "percent", GradeScale.targetPercentForGPA(g))); }
        return map("courses", list, "targetChoices", choices, "categoryTypes", new ArrayList<Object>(Category.TYPES), "gpa", gpa());
    }

    /**
     * The GPA section. A course counts once 100% of it is entered (nothing is left to earn); the GPA is the
     * average of those courses' college grades. Courses still in progress are listed but not counted.
     */
    private Map<String, Object> gpa() {
        List<Object> rows = new ArrayList<>();
        double sum = 0;
        int counted = 0;
        for (Course c : book.getCourses()) {
            List<CategoryGroup> cats = c.getGroups();
            double totalPct = GradeCalculator.calculateTotalPercent(cats);
            boolean done = !cats.isEmpty() && GradeCalculator.remaining(totalPct) <= 0;
            Double initial = GradeCalculator.initialGrade(cats);
            Double fin = initial == null ? null : GradeScale.finalGrade(initial);
            double grade = fin == null ? 5.00 : GradeScale.convertToCollegeGrade(fin);
            if (done) { sum += grade; counted++; }
            rows.add(map("id", c.getId(), "name", c.getName(), "initial", initial, "finalGrade", fin, "totalPercent", totalPct,
                    "collegeGrade", done ? grade : null, "complete", done));
        }
        return map("average", counted == 0 ? null : sum / counted, "counted", counted, "rows", rows);
    }

    // ------------------------------------------------------------------ changing

    /** Menu 1: Add Course. */
    public Map<String, Object> addCourse(String name) throws InvalidInputException, IOException {
        Course c = new Course(name);
        book.addCourse(c);                       // throws DuplicateEntryException
        return saved(c.getId());
    }

    /** Menu 3: Delete Course. */
    public Map<String, Object> deleteCourse(String courseId) throws NotFoundException, IOException {
        book.removeCourse(book.findById(courseId));
        return saved(null);
    }

    /** Menu 4 - Edit Course Name. */
    public Map<String, Object> renameCourse(String courseId, String newName) throws NotFoundException, InvalidInputException, IOException {
        book.renameCourse(book.findById(courseId), newName);
        return saved(null);
    }

    /**
     * Menu 4 - Add a New Category (an entry such as Quiz 1). The percent is the weight of the WHOLE category the entry
     * belongs to (all the Quizzes); leave it blank to keep the weight the category already has.
     */
    public Map<String, Object> addCategory(String courseId, String name, String type, String specification, Object score, Object perfect, Object percent)
            throws NotFoundException, InvalidInputException, IOException {
        Course c = book.findById(courseId);
        c.addCategory(new Category(name, type, specification, num(score), num(perfect)), weight(percent));
        return saved(null);
    }

    /** Menu 4 - Edit a Category (score and perfect score; the name and type too when given; the percent is the weight of its whole category). */
    public Map<String, Object> editCategory(String courseId, String categoryId, String name, String type, String specification, Object score, Object perfect, Object percent)
            throws NotFoundException, InvalidInputException, IOException {
        Course c = book.findById(courseId);
        c.updateCategory(c.findCategory(categoryId), name, type, specification, num(score), num(perfect), weight(percent));
        return saved(null);
    }

    /** Menu 4 - Delete a Category. */
    public Map<String, Object> deleteCategory(String courseId, String categoryId) throws NotFoundException, IOException {
        Course c = book.findById(courseId);
        c.removeCategory(c.findCategory(categoryId));
        return saved(null);
    }

    /** Menu 5: Target Grade. A blank target removes it. */
    public Map<String, Object> setTarget(String courseId, Object target) throws NotFoundException, InvalidInputException, IOException {
        Course c = book.findById(courseId);
        String text = Validator.asText(target);
        if (text.trim().isEmpty()) { c.setTargetGpa(-1); }
        else {
            double gpa = Validator.numberOrNaN(text);
            if (Double.isNaN(gpa)) { throw new InvalidInputException("Choose a target grade."); }
            c.setTargetGpa(gpa);
        }
        return saved(null);
    }

    // ------------------------------------------------------------------ helpers

    private static double num(Object value) { return Validator.numberOrNaN(Validator.asText(value)); }

    /** A weight from the website: blank gives NaN (keep the weight the category has); text that is not a number gives -1 (rejected by Course). */
    private static double weight(Object value) {
        String text = Validator.asText(value).trim();
        if (text.isEmpty()) { return Double.NaN; }
        double v = Validator.numberOrNaN(text);
        return Double.isNaN(v) ? -1 : v;
    }

    /** Saves after a change, then gives the updated courses back (and the id of a new course). */
    private Map<String, Object> saved(String created) throws IOException {
        book.save();
        Map<String, Object> out = state();
        if (created != null) { out.put("created", created); }
        return out;
    }

    private Map<String, Object> courseMap(Course c) {
        List<CategoryGroup> groups = c.getGroups();
        double raw = GradeCalculator.calculateRawTotal(groups);
        double totalPct = GradeCalculator.calculateTotalPercent(groups);
        List<Object> catList = new ArrayList<>();      // every entry; "percent" is the weight of its whole category
        for (Category k : c.getCategories()) {
            Double w = c.getWeight(k.groupKey());
            catList.add(map("id", k.getId(), "name", k.getName(), "type", k.getType(), "specification", k.getSpecification(), "typeLabel", k.getTypeLabel(), "group", k.groupKey(),
                    "score", k.getScore(), "perfect", k.getPerfect(), "percent", w == null ? 0 : w, "grade", k.grade()));
        }
        List<Object> groupList = new ArrayList<>();    // the categories: totals first, then the weight
        for (CategoryGroup g : groups) {
            groupList.add(map("key", g.getKey(), "label", g.getLabel(), "count", g.getEntries().size(), "score", g.totalScore(), "perfect", g.totalPerfect(),
                    "grade", g.grade(), "percent", g.getWeight(), "contribution", g.contribution()));
        }
        Object target = null;
        if (c.hasTarget()) {
            GradeCalculator.TargetStatus s = GradeCalculator.targetStatus(c);
            boolean done = s.kind == GradeCalculator.Kind.ACHIEVED || s.kind == GradeCalculator.Kind.NOT_REACHED;
            target = map("gpa", c.getTargetGpa(), "percent", GradeScale.targetPercentForGPA(c.getTargetGpa()),
                    "kind", s.kind.name(), "needed", done ? null : s.needed,
                    "neededScore", done ? null : s.neededScore, "finalGrade", done ? s.finalGrade : null, "finalGpa", done ? s.finalGpa : null);
        }
        Double initial = GradeCalculator.initialGrade(groups);
        Double fin = initial == null ? null : GradeScale.finalGrade(initial);
        return map("id", c.getId(), "name", c.getName(), "categories", catList, "groups", groupList,
                "rawTotal", raw, "totalPercent", totalPct, "remaining", GradeCalculator.remaining(totalPct),
                "initial", initial, "finalGrade", fin,
                "collegeGrade", fin == null ? null : GradeScale.convertToCollegeGrade(fin), "target", target);
    }
}
