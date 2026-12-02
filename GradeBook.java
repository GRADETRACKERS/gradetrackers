package gradetrack.model;

import gradetrack.logic.Validator;
import gradetrack.logic.Validator.InvalidInputException;
import gradetrack.storage.FileManager;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * All the courses, kept in an ArrayList. The data lives only in this list while the program runs,
 * unless a data file is given (the --data option), which is then loaded at the start and saved after every change.
 */
public class GradeBook {

    /** Something that already exists (a course, a category) was added again. */
    public static class DuplicateEntryException extends InvalidInputException {
        private String existing;

        public DuplicateEntryException(String message, String existing) {
            super(message);
            this.existing = existing;
        }

        public String getExisting() { return existing; }
    }

    /** A course, a category or a web address that was asked for does not exist. */
    public static class NotFoundException extends Exception {
        public NotFoundException(String message) { super(message); }
    }
    private List<Course> courses = new ArrayList<>();
    private File file;   // null = keep everything in the list only

    public GradeBook(File file) { this.file = file; }

    /** Loads the data file when one is given and exists. Otherwise the book starts empty, like the console program. */
    public void load() throws IOException {
        courses.clear();
        if (file != null && file.exists()) { courses.addAll(FileManager.load(file)); }
    }

    /** Does nothing when the data lives only in the list. */
    public void save() throws IOException {
        if (file != null) { FileManager.save(courses, file); }
    }

    public List<Course> getCourses() { return new ArrayList<>(courses); }

    public void addCourse(Course c) throws DuplicateEntryException {
        checkDuplicate(c.getName(), null);
        courses.add(c);
    }

    public void renameCourse(Course c, String newName) throws InvalidInputException {
        checkDuplicate(newName == null ? "" : newName.trim(), c);
        c.setName(newName);
    }

    public void removeCourse(Course c) { courses.remove(c); }

    public Course findById(String id) throws NotFoundException {
        for (Course c : courses) {
            if (c.getId().equals(id)) { return c; }
        }
        throw new NotFoundException("That course no longer exists.");
    }

    private void checkDuplicate(String name, Course except) throws DuplicateEntryException {
        for (Course c : courses) {
            if (c != except && Validator.normalizeName(c.getName()).equals(Validator.normalizeName(name))) {
                throw new DuplicateEntryException("Duplicate not allowed! '" + name + "' already exists.", c.getName());
            }
        }
    }
}
