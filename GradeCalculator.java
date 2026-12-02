package gradetrack.logic;

import gradetrack.model.CategoryGroup;
import gradetrack.model.Course;

import java.util.List;

/**
 * The calculations of the original console program: raw total, total percent and the target status.
 * They work on CATEGORIES (all the Quizzes together): the entries of a category are totaled first, then its weight is applied.
 */
public class GradeCalculator {

    /** What showTargetStatus() used to print, now as a result the website can show. */
    public enum Kind { ACHIEVED, NOT_REACHED, SECURED, IMPOSSIBLE, NEEDED }

    public static class TargetStatus {
        public Kind kind;
        public double needed;      // average needed on the remaining work (NEEDED / IMPOSSIBLE)
        public double neededScore; // needed, as a percent of the perfect score
        public double finalGrade;  // only when everything is done (ACHIEVED / NOT_REACHED)
        public double finalGpa;    // the college grade of that final grade
    }

    /** Sum of grade x weight / 100 over all categories, where grade = ((total score / total perfect) x 62.5) + 37.5. */
    public static double calculateRawTotal(List<CategoryGroup> cats) {
        double total = 0;
        for (CategoryGroup c : cats) { total = total + c.contribution(); }
        return total;
    }

    /** A needed category grade turned back into a score percent: (grade - 37.5) / 62.5 x 100. */
    public static double scorePercentFor(double grade) {
        return (grade - 37.5) / 62.5 * 100;
    }

    /** Sum of the weights of all categories (how much of the course is entered). */
    public static double calculateTotalPercent(List<CategoryGroup> cats) {
        double total = 0;
        for (CategoryGroup c : cats) { total += c.getWeight(); }
        return total;
    }

    /** Percent still to come. Tiny floating point leftovers (33.3 + 33.3 + 33.4) count as 0. */
    public static double remaining(double totalPercent) {
        double r = 100 - totalPercent;
        return Math.abs(r) < 1e-9 ? 0 : r;
    }

    /**
     * The initial grade of a course so far: the total of the category grades by weight, scaled to the weight that is
     * entered (when 100% is entered it is simply the total). Null when nothing is entered.
     */
    public static Double initialGrade(List<CategoryGroup> cats) {
        double entered = calculateTotalPercent(cats);
        return entered <= 0 ? null : calculateRawTotal(cats) / entered * 100;
    }

    /** Null when the course has no target yet. */
    public static TargetStatus targetStatus(Course course) {
        if (!course.hasTarget()) { return null; }
        double raw = calculateRawTotal(course.getGroups());
        double remaining = remaining(calculateTotalPercent(course.getGroups()));
        double targetGpa = course.getTargetGpa();
        double targetPercent = GradeScale.targetPercentForGPA(targetGpa);   // the FINAL grade that earns the target
        TargetStatus s = new TargetStatus();
        if (remaining <= 0) {
            s.finalGrade = GradeScale.finalGrade(initialGrade(course.getGroups()));
            s.finalGpa = GradeScale.convertToCollegeGrade(s.finalGrade);
            s.kind = s.finalGpa <= targetGpa + 0.001 ? Kind.ACHIEVED : Kind.NOT_REACHED;
            return s;
        }
        // The target is a final grade, so first turn it back into the initial grade it needs.
        double neededInitial = GradeScale.initialFor(targetPercent);
        s.needed = (neededInitial - raw) / remaining * 100;     // average category grade needed on the remaining work
        s.neededScore = scorePercentFor(s.needed);              // the same thing as a percent of the perfect score
        s.kind = s.needed <= 37.5 ? Kind.SECURED : s.needed > 100 ? Kind.IMPOSSIBLE : Kind.NEEDED;
        return s;
    }
}
