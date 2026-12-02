package gradetrack.model;

import gradetrack.logic.Validator;
import gradetrack.logic.Validator.InvalidInputException;
import gradetrack.model.GradeBook.DuplicateEntryException;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * One entry of a course (Quiz 1, Midterm, ...): its type, its score and its perfect score.
 * The weight (percent) does NOT belong to one entry: entries of the same type are totaled first (see CategoryGroup)
 * and the weight of the whole category is applied to that total.
 * Grade formula:  grade = ((score / perfect score) x 62.5) + 37.5
 */
public class Category {
    private static int nextId = 1;   // STATIC member

    /** The category types on the list. Anything else is "Others", and then the user must specify what type it is. */
    public static final String OTHERS = "Others";
    public static final List<String> TYPES = Collections.unmodifiableList(Arrays.asList("Quiz", "Test", "Preliminary Exam", "Midterm Exam", "Final Exam", OTHERS));

    private String id;
    private String name;
    private String type;            // Quiz, Test, Preliminary Exam, Midterm Exam, Final Exam or Others
    private String specification;   // what type it is, only when the type is Others (otherwise "")
    private double score;
    private double perfect;

    public Category(String name, String type, String specification, double score, double perfect) throws InvalidInputException {
        this.id = "k" + nextId++;
        setName(name);
        setType(type, specification);
        setNumbers(score, perfect);
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public double getScore() { return score; }
    public double getPerfect() { return perfect; }
    public String getType() { return type; }
    public String getSpecification() { return specification; }

    /** What is shown as the type: Quiz, Test, Preliminary Exam, Midterm Exam, Final Exam, or the specification when the type is Others. */
    public String getTypeLabel() { return type.equals(OTHERS) ? specification : type; }

    public void setName(String name) throws InvalidInputException {
        if (name == null || name.trim().isEmpty()) { throw new InvalidInputException("Enter a category name."); }
        this.name = name.trim();
    }

    /** Checks the type and gives back {type, specification}, or throws. Nothing is changed here, so callers can check before they change anything. */
    public static String[] checkType(String type, String specification) throws InvalidInputException {
        String chosen = null;
        for (String t : TYPES) {
            if (type != null && Validator.normalizeName(t).equals(Validator.normalizeName(type))) { chosen = t; }
        }
        if (chosen == null) { throw new InvalidInputException("Choose a category type: Quiz, Test, Preliminary Exam, Midterm Exam, Final Exam or Others."); }
        if (!chosen.equals(OTHERS)) { return new String[] { chosen, "" }; }
        String spec = specification == null ? "" : specification.trim();
        if (spec.isEmpty()) { throw new InvalidInputException("The category type is not on the list. Specify what type of category it is."); }
        if (spec.length() > 40) { throw new InvalidInputException("The specified type is too long (40 letters at most)."); }
        if (spec.equalsIgnoreCase(OTHERS)) { throw new InvalidInputException("Specify what type it is instead of writing 'Others' again."); }
        for (String t : TYPES) {
            if (!t.equals(OTHERS) && Validator.normalizeName(t).equals(Validator.normalizeName(spec))) {
                throw new DuplicateEntryException("Duplicate not allowed! '" + t + "' is already a category type. Choose it from the list.", t);
            }
        }
        return new String[] { OTHERS, spec };
    }

    /** Sets the type. A type that is not on the list is Others and needs a specification; a specification that repeats a listed type is a duplicate. */
    public void setType(String type, String specification) throws InvalidInputException {
        String[] ok = checkType(type, specification);
        this.type = ok[0];
        this.specification = ok[1];
    }

    /** The key of the category this entry belongs to: its type label in small letters (Quiz, Test, Preliminary Exam, ... or the Others specification). */
    public String groupKey() { return Validator.normalizeName(getTypeLabel()); }

    /** The same key, worked out from a checked {type, specification} pair (see checkType). */
    public static String keyFor(String[] checkedType) { return Validator.normalizeName(checkedType[0].equals(OTHERS) ? checkedType[1] : checkedType[0]); }

    /** Throws when the numbers are not acceptable. Changes nothing, so callers can check before they change anything. */
    public static void checkNumbers(double score, double perfect) throws InvalidInputException {
        if (Double.isNaN(score) || score < 0) { throw new InvalidInputException("Score must be a number, 0 or more."); }
        if (Double.isNaN(perfect) || perfect <= 0) { throw new InvalidInputException("Perfect score must be greater than 0."); }
    }

    /** Checks both numbers first, so a bad value never leaves the entry half changed. */
    public void setNumbers(double score, double perfect) throws InvalidInputException {
        checkNumbers(score, perfect);
        this.score = score;
        this.perfect = perfect;
    }

    /** The grade of this one entry (shown for information; the course uses the grade of the whole category): ((score / perfect score) x 62.5) + 37.5. No score gives 37.5, a perfect score gives 100. */
    public double grade() { return ((score / perfect) * 62.5) + 37.5; }
}
