package gradetrack;

import gradetrack.model.GradeBook.DuplicateEntryException;
import gradetrack.logic.Validator.InvalidInputException;
import gradetrack.logic.GradeCalculator;
import gradetrack.logic.GradeScale;
import gradetrack.logic.Validator;
import gradetrack.model.Category;
import gradetrack.model.CategoryGroup;
import gradetrack.model.Course;
import gradetrack.model.GradeBook;
import gradetrack.server.ApiServer;
import gradetrack.server.Json;
import gradetrack.service.GradeService;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.util.List;
import java.util.Map;

/** Quick checks of the grade logic, validation, file saving and the web API. Run:  java -cp out gradetrack.SelfTest */
public class SelfTest {
    private static int passed = 0, failed = 0;

    private static void check(String what, boolean ok) {
        if (ok) { passed++; System.out.println("PASS  " + what); }
        else { failed++; System.out.println("FAIL  " + what); }
    }

    private static boolean near(double a, double b) { return Math.abs(a - b) < 0.005; }

    public static void main(String[] args) throws Exception {
        // ---- the scale (convertToCollegeGrade / targetPercentForGPA)
        check("final grade = initial x 0.625 + 37.5: 100 -> 100, 0 -> 37.5, 84 -> 90", near(GradeScale.finalGrade(100), 100) && near(GradeScale.finalGrade(0), 37.5) && near(GradeScale.finalGrade(84), 90) && near(GradeScale.initialFor(90), 84));
        check("99% is 1.00, 98% is 1.25", GradeScale.convertToCollegeGrade(99) == 1.00 && GradeScale.convertToCollegeGrade(98) == 1.25);
        check("75% is 3.00, 74.99% is 5.00", GradeScale.convertToCollegeGrade(75) == 3.00 && GradeScale.convertToCollegeGrade(74.99) == 5.00);
        check("93% is 1.50, 92.9% is 1.75", GradeScale.convertToCollegeGrade(93) == 1.50 && GradeScale.convertToCollegeGrade(92.9) == 1.75);
        check("grade 1.75 needs 90%, 3.00 needs 75%, 5.00 needs 0%",
                GradeScale.targetPercentForGPA(1.75) == 90 && GradeScale.targetPercentForGPA(3.00) == 75 && GradeScale.targetPercentForGPA(5.00) == 0);
        check("a grade that is not on the scale gives -1", GradeScale.targetPercentForGPA(1.30) == -1);

        // ---- a course: entries of one category are totaled FIRST, then the weight of the category is applied
        Course c = new Course("Math");
        c.addCategory(new Category("Quizzes", "Quiz", "", 18, 20), 30);   // 93.75 x 30% = 28.125
        c.addCategory(new Category("Test", "Test", "", 40, 50), 30);      // 87.5 x 30% = 26.25
        List<Category> cats = c.getCategories();
        List<CategoryGroup> groups = c.getGroups();
        check("entry grade: 18/20 = 93.75, 40/50 = 87.5, no score = 37.5, perfect = 100", near(cats.get(0).grade(), 93.75) && near(cats.get(1).grade(), 87.5)
                && near(new Category("Z", "Quiz", "", 0, 10).grade(), 37.5) && near(new Category("Z", "Quiz", "", 10, 10).grade(), 100));
        check("total of the category grades by weight = 93.75 x 30% + 87.5 x 30% = 54.375", near(GradeCalculator.calculateRawTotal(groups), 54.375));
        check("initial grade so far = 54.375 / 60 x 100 = 90.625", near(GradeCalculator.initialGrade(groups), 90.625));
        check("total percent = 60, remaining = 40", near(GradeCalculator.calculateTotalPercent(groups), 60) && near(GradeCalculator.remaining(60), 40));

        // the case from the dashboard: Quiz 1 35/50 + Quiz 2 8/10 are ONE category (Quiz) with ONE weight (30%)
        Course q = new Course("Totals");
        q.addCategory(new Category("QUIZ 1", "Quiz", "", 35, 50), 30);
        q.addCategory(new Category("MIDTERM EXAM", "Midterm Exam", "", 56, 70), 15);
        q.addCategory(new Category("QUIZ 2", "Quiz", "", 8, 10), Double.NaN);   // blank weight: the Quiz category already has 30%
        List<CategoryGroup> qg = q.getGroups();
        check("two entries of the same type make ONE category (Quiz, Midterm Exam)", qg.size() == 2 && qg.get(0).getEntries().size() == 2 && qg.get(0).getLabel().equals("Quiz"));
        check("category total first: Quiz = (35 + 8) / (50 + 10) = 43 / 60", near(qg.get(0).totalScore(), 43) && near(qg.get(0).totalPerfect(), 60));
        check("category grade from the total: 43/60 x 62.5 + 37.5 = 82.29 (NOT the average of two separate grades)", near(qg.get(0).grade(), 82.2917));
        check("weight is applied once to the category total: 82.2917 x 30% = 24.6875", near(qg.get(0).getWeight(), 30) && near(qg.get(0).contribution(), 24.6875));
        check("weights are added once per category: 30 + 15 = 45 (not 30 + 30 + 15)", near(GradeCalculator.calculateTotalPercent(qg), 45));

        c.setTargetGpa(1.75);   // needs 90%
        GradeCalculator.TargetStatus s = GradeCalculator.targetStatus(c);
        check("target 1.75 (final 90 = initial 84): needs (84 - 54.375) / 40 x 100 = 74.0625 on the rest, a score of 58.5%", s.kind == GradeCalculator.Kind.NEEDED && near(s.needed, 74.0625) && near(s.neededScore, 58.5));
        c.setTargetGpa(1.00);   // needs 99%: (99 - 51) / 40 = 120%
        s = GradeCalculator.targetStatus(c);
        check("target 1.00 is IMPOSSIBLE (110.0625)", s.kind == GradeCalculator.Kind.IMPOSSIBLE && near(s.needed, 110.0625));
        c.setTargetGpa(2.25);   // final 84 = initial 74.4
        check("target 2.25 needs (74.4 - 54.375) / 40 x 100 = 50.0625", near(GradeCalculator.targetStatus(c).needed, 50.0625));
        c.setTargetGpa(3.00);   // final 75 = initial 60: the 54.375 already earned plus the minimum on the rest is enough
        check("target 3.00 is SECURED (needs only 14.06, below the lowest possible grade 37.5)", GradeCalculator.targetStatus(c).kind == GradeCalculator.Kind.SECURED);
        check("a needed grade of 74.0625 equals a score of 58.5%: (74.0625 - 37.5) / 62.5", near(GradeCalculator.scorePercentFor(74.0625), 58.5));
        c.setTargetGpa(5.00);   // needs 0% -> secured
        check("target 5.00 is SECURED", GradeCalculator.targetStatus(c).kind == GradeCalculator.Kind.SECURED);
        c.setTargetGpa(-1);
        check("no target gives no status", GradeCalculator.targetStatus(c) == null);

        c.addCategory(new Category("Exam", "Final Exam", "", 36, 40), 40);        // grade 93.75 x 40% = 37.5 -> initial 91.875, final 94.92
        c.setTargetGpa(1.50);                                   // final 94.92 -> 1.50
        s = GradeCalculator.targetStatus(c);
        check("100% entered: initial 91.875, final 94.92, college grade 1.50, target 1.50 ACHIEVED", s.kind == GradeCalculator.Kind.ACHIEVED && s.finalGpa == 1.50 && near(s.finalGrade, 94.921875));
        c.setTargetGpa(1.25);
        s = GradeCalculator.targetStatus(c);
        check("same course, target 1.25: NOT_REACHED", s.kind == GradeCalculator.Kind.NOT_REACHED && s.finalGpa == 1.50);

        Course third = new Course("Thirds");
        third.addCategory(new Category("A", "Quiz", "", 1, 1), 33.3);
        third.addCategory(new Category("B", "Test", "", 1, 1), 33.3);
        third.addCategory(new Category("C", "Final Exam", "", 1, 1), 33.4);
        check("33.3 + 33.3 + 33.4 counts as exactly 100% (no floating point leftover)", GradeCalculator.remaining(GradeCalculator.calculateTotalPercent(third.getGroups())) == 0);

        // ---- the GPA section
        GradeBook gb = new GradeBook(null);
        GradeService gs = new GradeService(gb);
        gs.addCourse("Done A");
        gs.addCourse("Done B");
        gs.addCourse("Going");
        gs.addCategory(gb.getCourses().get(0).getId(), "All", "Quiz", "", 10, 10, 100);   // grade 100 -> final 100 -> 1.00
        gs.addCategory(gb.getCourses().get(1).getId(), "All", "Quiz", "", 5, 10, 100);    // grade 68.75 -> final 80.47 -> 2.75
        gs.addCategory(gb.getCourses().get(2).getId(), "Half", "Quiz", "", 10, 10, 50);   // only 50% entered
        Map<?, ?> g = (Map<?, ?>) gs.state().get("gpa");
        check("GPA counts only courses with 100% entered: (1.00 + 2.75) / 2 = 1.875",
                ((Number) g.get("counted")).intValue() == 2 && near(((Number) g.get("average")).doubleValue(), 1.875)
                        && ((List<?>) g.get("rows")).size() == 3);
        check("GPA is null when no course is complete", ((Map<?, ?>) new GradeService(new GradeBook(null)).state().get("gpa")).get("average") == null);

        // ---- validation
        try { c.addCategory(new Category("quizzes", "Quiz", "", 1, 1), 1); check("duplicate category rejected", false); }
        catch (DuplicateEntryException e) { check("duplicate category rejected (ignores capitals)", true); }
        try { new Category("X", "Quiz", "", 1, 0); check("perfect score 0 rejected", false); }
        catch (InvalidInputException e) { check("perfect score 0 rejected", true); }
        try { new Category("X", "Quiz", "", -1, 10); check("negative score rejected", false); }
        catch (InvalidInputException e) { check("negative score rejected", true); }
        try { c.addCategory(new Category("W", "Quiz", "", 1, 10), 0); check("weight 0 rejected", false); }
        catch (InvalidInputException e) { check("weight 0 rejected", true); }
        Course nw = new Course("NoWeight");
        try { nw.addCategory(new Category("W", "Quiz", "", 1, 10), Double.NaN); check("a new category without a weight rejected", false); }
        catch (InvalidInputException e) { check("a new category without a weight rejected (nothing was added)", nw.getCategories().isEmpty()); }
        try { new Category("  ", "Quiz", "", 1, 10); check("blank category name rejected", false); }
        catch (InvalidInputException e) { check("blank category name rejected", true); }
        try { c.setTargetGpa(1.3); check("target not on the scale rejected", false); }
        catch (InvalidInputException e) { check("target not on the scale rejected", true); }

        GradeBook book = new GradeBook(null);
        book.addCourse(new Course("Physics"));
        try { book.addCourse(new Course("PHYSICS")); check("duplicate course rejected", false); }
        catch (DuplicateEntryException e) { check("duplicate course rejected (ignores capitals)", true); }

        // ---- duplicates are found with normalizeName: spaces and capitals do not matter, the name is shown as typed
        check("normalizeName: 'lab 1', 'lab1' and '  LAB   1 ' all become 'lab1'", Validator.normalizeName("lab 1").equals("lab1") && Validator.normalizeName("lab1").equals("lab1") && Validator.normalizeName("  LAB   1 ").equals("lab1"));
        Course dn = new Course("Dup");
        dn.addCategory(new Category("LAB 1", "Others", "Laboratory", 80, 100), 10);
        for (String again : new String[] { "LAB1", "lab 1", "  lab   1 " }) {
            try { dn.addCategory(new Category(again, "Others", "Laboratory", 85, 100), Double.NaN); check("category '" + again + "' rejected", false); }
            catch (DuplicateEntryException e) { check("category '" + again.trim() + "' is a duplicate of 'LAB 1'", dn.getCategories().size() == 1); }
        }
        check("the category keeps the name as typed (not normalized)", dn.getCategories().get(0).getName().equals("LAB 1"));
        GradeBook nb = new GradeBook(null);
        nb.addCourse(new Course("Data  Structures"));
        try { nb.addCourse(new Course("datastructures")); check("course 'datastructures' rejected", false); }
        catch (DuplicateEntryException e) { check("course 'datastructures' is a duplicate of 'Data  Structures'", nb.getCourses().size() == 1 && nb.getCourses().get(0).getName().equals("Data  Structures")); }

        Course ex = new Course("Exams");
        ex.addCategory(new Category("Prelim", "Preliminary Exam", "", 40, 50), 15);
        ex.addCategory(new Category("Midterm", "Midterm Exam", "", 56, 70), 20);
        ex.addCategory(new Category("Finals", "Final Exam", "", 90, 100), 25);
        check("Preliminary, Midterm and Final Exam are three separate categories with their own weights (15, 20, 25)",
                ex.getGroups().size() == 3 && near(GradeCalculator.calculateTotalPercent(ex.getGroups()), 60) && ex.getGroups().get(1).getLabel().equals("Midterm Exam"));
        check("the type list has the three exams and no plain Examination", Category.TYPES.contains("Preliminary Exam") && Category.TYPES.contains("Midterm Exam") && Category.TYPES.contains("Final Exam") && !Category.TYPES.contains("Examination"));
        try { new Category("A", "Others", "midterm  exam", 1, 1); check("Others + 'midterm  exam' rejected", false); }
        catch (DuplicateEntryException e) { check("Others + 'midterm  exam' is a duplicate of Midterm Exam", e.getExisting().equals("Midterm Exam")); }

        // ---- file saving
        // ---- category types: Quiz / Test / Preliminary Exam / Midterm Exam / Final Exam, or Others with a specification
        Course t = new Course("Types");
        t.addCategory(new Category("Quiz 1", "Test", "", 1, 1), 10);
        t.addCategory(new Category("Quiz 2", "Test", "", 1, 1), Double.NaN);
        check("name and type are separate: two entries can share a type, and then share ONE weight of 10 (not 20)",
                t.getCategories().size() == 2 && t.getCategories().get(0).getTypeLabel().equals("Test") && t.getGroups().size() == 1 && near(GradeCalculator.calculateTotalPercent(t.getGroups()), 10));
        t.addCategory(new Category("Quiz 3", "Test", "", 1, 1), 25);
        check("giving a weight for an entry of an existing category changes the weight of the whole category", near(t.getGroups().get(0).getWeight(), 25));
        t.removeCategory(t.getCategories().get(0)); t.removeCategory(t.getCategories().get(0)); t.removeCategory(t.getCategories().get(0));
        check("when its last entry is deleted the category and its weight are gone", t.getGroups().isEmpty() && t.getWeight("test") == null);
        t.addCategory(new Category("Quiz 1", "Test", "", 1, 1), 10);
        try { t.addCategory(new Category("Quiz 1", "Final Exam", "", 1, 1), 10); check("duplicate category name still rejected", false); }
        catch (DuplicateEntryException e) { check("duplicate category name still rejected", true); }
        try { new Category("A", "Others", "", 1, 1); check("Others without specification rejected", false); }
        catch (InvalidInputException e) { check("Others without specification rejected", !(e instanceof DuplicateEntryException)); }
        try { new Category("A", "Others", "quiz", 1, 1); check("duplicate category type rejected", false); }
        catch (DuplicateEntryException e) { check("duplicate category type rejected (Others + 'quiz' repeats Quiz)", e.getExisting().equals("Quiz")); }
        try { new Category("A", "Lab", "", 1, 1); check("type not on the list rejected", false); }
        catch (InvalidInputException e) { check("type not on the list rejected (must use Others + specification)", true); }
        Category o = new Category("Journal", "Others", "Reflection", 1, 1);
        check("Others shows its specification as the type", o.getType().equals("Others") && o.getTypeLabel().equals("Reflection"));
        Course lab = new Course("Labs");
        lab.addCategory(new Category("Lab 1", "Others", "Laboratory", 90, 100), 55);
        lab.addCategory(new Category("Lab 2", "Others", "LABORATORY", 40, 50), Double.NaN);
        check("Others entries with the same specification (any capitals) are one category: 130 / 150", lab.getGroups().size() == 1 && near(lab.getGroups().get(0).totalScore(), 130) && near(lab.getGroups().get(0).totalPerfect(), 150));
        File tmp = File.createTempFile("gradetrack", ".txt");
        tmp.delete();
        GradeBook saved = new GradeBook(tmp);
        saved.load();
        GradeService fileService = new GradeService(saved);
        fileService.addCourse("Chem | 101");
        String id = saved.getCourses().get(0).getId();
        fileService.addCategory(id, "Lab", "Quiz", "", 9, 10, 40);
        fileService.addCategory(id, "Journal", "Others", "Reflection", 5, 10, 10);
        fileService.setTarget(id, 2.25);
        GradeBook again = new GradeBook(tmp);
        again.load();
        Course back = again.getCourses().get(0);
        check("saved file loads the course, category and target back",
                again.getCourses().size() == 1 && back.getName().equals("Chem | 101") && back.getCategories().size() == 2 && back.getCategories().get(1).getTypeLabel().equals("Reflection") && back.getCategories().get(0).getType().equals("Quiz")
                        && back.getCategories().get(0).getPerfect() == 10 && back.getTargetGpa() == 2.25);
        check("the weight of each category is saved and loaded back (Quiz 40, Reflection 10)", near(back.getGroups().get(0).getWeight(), 40) && near(back.getGroups().get(1).getWeight(), 10));
        tmp.delete();

        // an older file: a percent on every entry. The percents of one category are added up to its weight (15 + 15 = 30)
        File old = File.createTempFile("gradetrack-old", ".txt");
        java.nio.file.Files.write(old.toPath(), ("COURSE|Old|-1.0\nCATEGORY|QUIZ+1|Quiz||35.0|50.0|15.0\nCATEGORY|MIDTERM|Examination||56.0|70.0|15.0\nCATEGORY|QUIZ+2|Quiz||35.0|50.0|15.0\nCATEGORY|LAB+1|Others|Laboratory|90.0|100.0|55.0\n").getBytes("UTF-8"));
        GradeBook oldBook = new GradeBook(old);
        oldBook.load();
        List<CategoryGroup> og = oldBook.getCourses().get(0).getGroups();
        check("an older data file (type Examination) still loads: Quiz 1 + Quiz 2 become one Quiz category of 30%, total 100%",
                og.size() == 3 && near(og.get(0).getWeight(), 30) && og.get(0).getEntries().size() == 2 && near(GradeCalculator.calculateTotalPercent(og), 100) && near(GradeCalculator.initialGrade(og), 89.0625));
        old.delete();

        // ---- the web API
        GradeBook webBook = new GradeBook(null);
        File web = new File(".").isDirectory() && new File("../index.html").isFile() ? new File("..") : new File(".");
        ApiServer server = new ApiServer(0, new GradeService(webBook), web);
        server.start();
        String base = "http://localhost:" + server.getPort();
        try {
            check("GET /api/health", call("GET", base + "/api/health", null).containsKey("ok"));
            Map<String, Object> r = call("POST", base + "/api/courses", "{\"name\":\"Biology\"}");
            String cid = (String) r.get("created");
            check("POST /api/courses creates a course", cid != null && ((List<?>) r.get("courses")).size() == 1);
            r = call("POST", base + "/api/courses", "{\"name\":\"biology\"}");
            check("duplicate course gives 409 and a message", String.valueOf(r.get("error")).contains("Duplicate not allowed"));
            r = call("POST", base + "/api/courses/" + cid + "/categories", "{\"name\":\"Quizzes\",\"type\":\"Quiz\",\"score\":\"18\",\"perfect\":\"20\",\"percent\":\"30\"}");
            check("POST category", r.get("courses") != null);
            r = call("POST", base + "/api/courses/" + cid + "/categories", "{\"name\":\"Quiz B\",\"type\":\"Quiz\",\"score\":\"2\",\"perfect\":\"10\",\"percent\":\"\"}");
            Map<?, ?> twoQuizzes = (Map<?, ?>) ((List<?>) r.get("courses")).get(0);
            List<?> gl = (List<?>) twoQuizzes.get("groups");
            check("API: a second Quiz with a blank weight joins the same category (one group, 20 / 30, weight 30, total weight 30)",
                    gl.size() == 1 && near(((Number) ((Map<?, ?>) gl.get(0)).get("score")).doubleValue(), 20) && near(((Number) ((Map<?, ?>) gl.get(0)).get("perfect")).doubleValue(), 30)
                            && near(((Number) twoQuizzes.get("totalPercent")).doubleValue(), 30));
            r = call("DELETE", base + "/api/courses/" + cid + "/categories/" + ((Map<?, ?>) ((List<?>) twoQuizzes.get("categories")).get(1)).get("id"), null);
            check("API: deleting the second Quiz leaves the first one", ((List<?>) ((Map<?, ?>) ((List<?>) r.get("courses")).get(0)).get("categories")).size() == 1);
            r = call("POST", base + "/api/courses/" + cid + "/categories", "{\"name\":\"Bad\",\"type\":\"Quiz\",\"score\":\"1\",\"perfect\":\"0\",\"percent\":\"30\"}");
            check("perfect score 0 gives an error message", String.valueOf(r.get("error")).contains("Perfect score"));
            r = call("PUT", base + "/api/courses/" + cid + "/target", "{\"target\":\"1.75\"}");
            Map<?, ?> course = (Map<?, ?>) ((List<?>) r.get("courses")).get(0);
            Map<?, ?> target = (Map<?, ?>) course.get("target");
            check("PUT target 1.75: raw 28.125, needs (84 - 28.125) / 70 x 100 = 79.82", "NEEDED".equals(target.get("kind")) && near(((Number) target.get("needed")).doubleValue(), 79.821429));
            String catId = (String) ((Map<?, ?>) ((List<?>) course.get("categories")).get(0)).get("id");
            r = call("PUT", base + "/api/courses/" + cid + "/categories/" + catId, "{\"score\":\"20\",\"perfect\":\"20\",\"percent\":\"30\"}");
            course = (Map<?, ?>) ((List<?>) r.get("courses")).get(0);
            check("PUT category updates the raw total (30)", near(((Number) course.get("rawTotal")).doubleValue(), 30));
            r = call("PUT", base + "/api/courses/" + cid, "{\"name\":\"Bio II\"}");
            check("PUT course renames it", "Bio II".equals(((Map<?, ?>) ((List<?>) r.get("courses")).get(0)).get("name")));
            r = call("DELETE", base + "/api/courses/" + cid + "/categories/" + catId, null);
            check("DELETE category", ((List<?>) ((Map<?, ?>) ((List<?>) r.get("courses")).get(0)).get("categories")).isEmpty());
            r = call("DELETE", base + "/api/courses/" + cid, null);
            check("DELETE course", ((List<?>) r.get("courses")).isEmpty());
            r = call("GET", base + "/api/courses/zzz/nothing", null);
            check("unknown address gives an error", r.get("error") != null);
            check("website is served", fetchText(base + "/").contains("GradeTrack"));
            check("source code is never served", fetchText(base + "/backend/src/gradetrack/Main.java").equals("Not found"));
        } finally {
            server.stop();
        }

        System.out.println();
        System.out.println(passed + " passed, " + failed + " failed");
        if (failed > 0) { System.exit(1); }
    }

    private static Map<String, Object> call(String method, String url, String body) throws Exception {
        HttpURLConnection con = (HttpURLConnection) new URI(url).toURL().openConnection();
        con.setRequestMethod(method);
        if (body != null) {
            con.setDoOutput(true);
            con.setRequestProperty("Content-Type", "application/json");
            OutputStream out = con.getOutputStream();
            out.write(body.getBytes("UTF-8"));
            out.close();
        }
        int status = con.getResponseCode();
        InputStream in = status >= 400 ? con.getErrorStream() : con.getInputStream();
        return Json.parseObject(read(in));
    }

    private static String fetchText(String url) throws Exception {
        HttpURLConnection con = (HttpURLConnection) new URI(url).toURL().openConnection();
        int status = con.getResponseCode();
        return read(status >= 400 ? con.getErrorStream() : con.getInputStream());
    }

    private static String read(InputStream in) throws Exception {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        byte[] chunk = new byte[4096];
        int n;
        while ((n = in.read(chunk)) > 0) { buf.write(chunk, 0, n); }
        return buf.toString("UTF-8");
    }
}
