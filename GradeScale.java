package gradetrack.logic;

/** The grading scale. The two tables and the two methods come from the original console program. */
public class GradeScale {
    private static final double[] LIMITS = {99, 96, 93, 90, 87, 84, 81, 78, 75};
    private static final double[] GPA = {1.00, 1.25, 1.50, 1.75, 2.00, 2.25, 2.50, 2.75, 3.00};
    private static final double[] GPA_LIST = {1.00, 1.25, 1.50, 1.75, 2.00, 2.25, 2.50, 2.75, 3.00, 5.00};
    private static final double[] PERCENT_LIST = {99, 96, 93, 90, 87, 84, 81, 78, 75, 0};

    /** Final grade (percent) -> college grade (1.00 is the best, 5.00 is failed). */
    public static double convertToCollegeGrade(double percent) {
        for (int i = 0; i < LIMITS.length; i++) {
            if (percent >= LIMITS[i]) { return GPA[i]; }
        }
        return 5.00;
    }

    /** College grade -> the percent that is needed for it. -1 when it is not a grade of the scale. */
    public static double targetPercentForGPA(double targetGpa) {
        for (int i = 0; i < GPA_LIST.length; i++) {
            if (Math.abs(targetGpa - GPA_LIST[i]) < 0.001) { return PERCENT_LIST[i]; }
        }
        return -1;
    }

    /** Final grade = (initial grade x 0.625) + 37.5. */
    public static double finalGrade(double initial) { return (initial * 0.625) + 37.5; }

    /** The initial grade that gives a final grade: (final - 37.5) / 0.625. */
    public static double initialFor(double finalGrade) { return (finalGrade - 37.5) / 0.625; }

    /** The grades a student can choose as a target (1.00 to 3.00). */
    public static double[] targetChoices() {
        double[] out = new double[GPA.length];
        System.arraycopy(GPA, 0, out, 0, GPA.length);
        return out;
    }
}
