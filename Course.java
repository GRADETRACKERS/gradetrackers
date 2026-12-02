package gradetrack.model;

import gradetrack.model.GradeBook.DuplicateEntryException;
import gradetrack.logic.Validator.InvalidInputException;
import gradetrack.model.GradeBook.NotFoundException;
import gradetrack.logic.GradeScale;
import gradetrack.logic.Validator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A course: its name, its entries (Quiz 1, Midterm, ...), the weight of each category and an optional target grade
 * (-1 means no target yet). The weight belongs to the CATEGORY (all the Quizzes together), not to one entry.
 */
public class Course {
    private static int nextId = 1;   // STATIC member

    private String id;
    private String name;
    private double targetGpa = -1;
    private List<Category> categories = new ArrayList<>();
    private Map<String, Double> weights = new LinkedHashMap<>();   // category key (Quiz, Test, ...) -> weight in percent

    public Course(String name) throws InvalidInputException {
        this.id = "c" + nextId++;
        setName(name);
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public double getTargetGpa() { return targetGpa; }
    public boolean hasTarget() { return targetGpa != -1; }
    public List<Category> getCategories() { return new ArrayList<>(categories); }   // a copy, so the real list is safe

    public void setName(String name) throws InvalidInputException {
        if (name == null || name.trim().isEmpty()) { throw new InvalidInputException("Enter a course name."); }
        this.name = name.trim();
    }

    /** Pass -1 to remove the target. Only grades of the scale are accepted. */
    public void setTargetGpa(double gpa) throws InvalidInputException {
        if (gpa != -1 && GradeScale.targetPercentForGPA(gpa) == -1) {
            throw new InvalidInputException("Choose a grade of the scale: 1.00, 1.25, 1.50, 1.75, 2.00, 2.25, 2.50, 2.75 or 3.00.");
        }
        this.targetGpa = gpa;
    }

    public Category findCategory(String categoryId) throws NotFoundException {
        for (Category c : categories) {
            if (c.getId().equals(categoryId)) { return c; }
        }
        throw new NotFoundException("That category no longer exists.");
    }

    /** The categories with their entries, in the order the first entry of each was added. Each has one weight. */
    public List<CategoryGroup> getGroups() {
        Map<String, CategoryGroup> groups = new LinkedHashMap<>();
        for (Category c : categories) {
            CategoryGroup g = groups.get(c.groupKey());
            if (g == null) {
                Double w = weights.get(c.groupKey());
                g = new CategoryGroup(c.groupKey(), c.getTypeLabel(), w == null ? 0 : w);
                groups.put(c.groupKey(), g);
            }
            g.add(c);
        }
        return new ArrayList<>(groups.values());
    }

    /** The weight of a category (by its key), or null when it has none yet. */
    public Double getWeight(String key) { return weights.get(key); }

    /**
     * Adds an entry. The percent is the weight of the WHOLE category the entry belongs to; pass NaN to keep the
     * weight the category already has. A new category must be given a weight. Nothing changes when something is wrong.
     * A name cannot be used twice in one course (capitals and spaces do not matter: "lab 1" = "LAB1").
     */
    public void addCategory(Category c, double percent) throws InvalidInputException {
        checkDuplicate(c.getName(), null);
        double w = weightToUse(c.groupKey(), percent);
        categories.add(c);
        weights.put(c.groupKey(), w);
    }

    /**
     * Changes an entry (name and type only when given), and the weight of the category it ends up in (NaN keeps it).
     * Everything is checked first, so a bad value changes nothing.
     */
    public void updateCategory(Category c, String name, String type, String specification, double score, double perfect, double percent)
            throws InvalidInputException {
        boolean newType = type != null && !type.trim().isEmpty();
        String[] checked = newType ? Category.checkType(type, specification) : null;
        boolean newName = name != null && !name.trim().isEmpty();
        if (newName) { checkDuplicate(name.trim(), c); }
        Category.checkNumbers(score, perfect);
        String oldKey = c.groupKey();
        double w = weightToUse(newType ? Category.keyFor(checked) : oldKey, percent);
        if (newName) { c.setName(name); }
        if (newType) { c.setType(type, specification); }
        c.setNumbers(score, perfect);
        weights.put(c.groupKey(), w);
        dropUnusedWeights();
    }

    /** Sets the weight of a category directly (used when a saved file is loaded). */
    public void setWeight(String key, double percent) throws InvalidInputException {
        weights.put(Validator.normalizeName(key), weightToUse(Validator.normalizeName(key), percent));
    }

    public void removeCategory(Category c) {
        categories.remove(c);
        dropUnusedWeights();
    }

    /** The weight to store: the one given (checked), or the existing weight of the category when none is given (NaN). */
    private double weightToUse(String key, double percent) throws InvalidInputException {
        if (Double.isNaN(percent)) {
            Double w = weights.get(key);
            if (w == null) { throw new InvalidInputException("Enter the weight (%) of this category. Its entries are totaled first, then the weight is applied to the total."); }
            return w;
        }
        if (percent <= 0 || percent > 100) { throw new InvalidInputException("Percent must be more than 0 and at most 100."); }
        return percent;
    }

    /** A category with no entries left has no weight any more. */
    private void dropUnusedWeights() {
        List<String> used = new ArrayList<>();
        for (Category c : categories) { used.add(c.groupKey()); }
        weights.keySet().retainAll(used);
    }

    public void renameCategory(Category c, String newName) throws InvalidInputException {
        checkDuplicate(newName.trim(), c);
        c.setName(newName);
    }

    private void checkDuplicate(String newName, Category except) throws DuplicateEntryException {
        for (Category c : categories) {
            if (c != except && Validator.normalizeName(c.getName()).equals(Validator.normalizeName(newName))) {
                throw new DuplicateEntryException("Duplicate not allowed! '" + newName + "' is already added.", c.getName());
            }
        }
    }
}
