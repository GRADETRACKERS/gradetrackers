package gradetrack.model;

import java.util.ArrayList;
import java.util.List;

/**
 * A category of a course (all the Quizzes, all the Laboratory work, ...): its entries and ONE weight.
 * The entries are totaled first (all scores and all perfect scores added), the category grade is worked out
 * from that total, and only then is the weight of the category applied.
 *   category grade = ((total score / total perfect score) x 62.5) + 37.5
 *   gives          = category grade x weight / 100
 */
public class CategoryGroup {
    private String key;      // the type label in small letters, used to match entries
    private String label;    // the type label as it is shown
    private double weight;
    private List<Category> entries = new ArrayList<>();

    public CategoryGroup(String key, String label, double weight) {
        this.key = key;
        this.label = label;
        this.weight = weight;
    }

    public void add(Category c) { entries.add(c); }

    public String getKey() { return key; }
    public String getLabel() { return label; }
    public double getWeight() { return weight; }
    public List<Category> getEntries() { return new ArrayList<>(entries); }

    public double totalScore() {
        double t = 0;
        for (Category c : entries) { t += c.getScore(); }
        return t;
    }

    public double totalPerfect() {
        double t = 0;
        for (Category c : entries) { t += c.getPerfect(); }
        return t;
    }

    /** The grade of the whole category, from the totals: ((total score / total perfect) x 62.5) + 37.5. */
    public double grade() { return ((totalScore() / totalPerfect()) * 62.5) + 37.5; }

    /** grade x weight / 100: how many percent points this category gives to the course total. */
    public double contribution() { return grade() * weight / 100; }
}
