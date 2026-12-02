# GradeTrack - website with a Java backend (OOP101 Final Project)

GradeTrack tracks scores per course, finds the grade needed on the remaining work, and converts the total to the college grade (1.00 to 3.00, or 5.00).

- **Website** (`index.html`, `sw.js`, `manifest.webmanifest`, `icons/`): the screens the user sees.
- **Java backend** (`backend/`): validates inputs, calculates the totals and the college grade, checks the target, saves data
  to a file (optional), and serves the website. Built with classes, collections, exceptions and
  file handling. Only the JDK is needed; there are no libraries and no internet is needed.

Documentation for the project sheet: `DOCUMENTATION.md` (title, overview, objectives, scope and limitations, flowchart).

---

## Run it with the Java backend (for the OOP101 demo)

You need a **JDK 8 or newer** (`javac -version` must work).

1. Open a terminal in the `backend` folder.
2. Start it:
   - Windows: double-click `run.bat`
   - Mac / Linux: `./run.sh`  (once: `chmod +x run.sh`)
   - or with the jar: `java -jar GradeTrack.jar`
3. The browser opens at **http://localhost:8080**. The badge at the top right says **"Java backend · data kept in an array"**.
   If it does not open, type that address yourself.

Options: `run.bat --port 9090`, `--no-browser`, and `--data my-file.txt` (optional).
Your data is kept in an array (an `ArrayList`) while the program runs, so every start begins with an empty list, like the console program.
Only when you add `--data my-file.txt` is the data also saved to that file and loaded again next time.
Stop the program with `Ctrl+C`.

Run the automatic checks: `backend/run-tests.sh` (or `run-tests.bat`). Expected last line: `49 passed, 0 failed`.

## Publish only the website (GitHub Pages)

The old way still works: upload every file to a GitHub repository and turn on Pages (Settings, Pages, branch `main`, folder `/ (root)`).
GitHub cannot run Java, so there the website uses its built-in fallback (JavaScript and an array in the page), with the same grade logic written in JavaScript.
When you change the site, edit `VERSION` in `sw.js` so visitors get the update.

## What the backend does (your console program, now behind the website)

The Java logic is the one from your console program. Each console menu is now an API call:

| Console menu | Website | API call |
|---|---|---|
| 1. Add Course | Courses, "+ New course", then "Add a category" | `POST /api/courses`, `POST /api/courses/{id}/categories` |
| 2. Display Courses | Overview and Courses | `GET /api/state` |
| 3. Delete Course | Courses, "Delete course" | `DELETE /api/courses/{id}` |
| 4. Edit Course | Rename, Edit / delete / add a category | `PUT /api/courses/{id}`, `PUT` or `DELETE /api/courses/{id}/categories/{cid}` |
| 5. Target Grade | Target grade page | `PUT /api/courses/{id}/target` |
| (new) GPA | GPA page | included in `GET /api/state` |

- **Category total first, then the weight.** Entries of the same type (Quiz 1, Quiz 2, ...) form ONE category (`CategoryGroup`).
  Their scores and perfect scores are added together first: category grade = ((total score / total perfect score) x 62.5) + 37.5.
  The weight belongs to the whole category (for example Quiz = 30%) and is applied once to that grade. Initial grade = total of
  (category grade x category weight / 100). The weight is typed once per category; later entries of the same type reuse it.
  Final grade = (initial grade x 0.625) + 37.5. The college grade comes from the final grade with `convertToCollegeGrade`
  (99 = 1.00, 96 = 1.25, 93 = 1.50, 90 = 1.75, 87 = 2.00, 84 = 2.25, 81 = 2.50, 78 = 2.75, 75 = 3.00, below 75 = 5.00).
- Course names and category names cannot be duplicated (capitals do not matter).
- **Category type:** every category has a name (Quiz 1, Midterm, ...) and a separate type chosen from the list **Quiz, Test, Preliminary Exam, Midterm Exam, Final Exam**.
  Each type is its own category with its own weight (for example Midterm Exam 15%, Final Exam 25%). Old data saved with the type
  Examination still loads, as Others + "Examination".
  If the type is not on the list the user chooses **Others** and must **specify** what type it is. Writing a listed type as the
  specification (for example Others + "quiz") raises `DuplicateEntryException`, because that type already exists.
- The target status is the one from `showTargetStatus`: achieved / not reached when 100% is entered, otherwise the average
  category grade needed on the remaining weight (the target final grade is first turned back into an initial grade), "already secured", or "IMPOSSIBLE" when more than 100% would be needed.
- GPA = average of the college grades of the completed courses (weights add up to 100%). Courses still in progress are listed but not counted.
- Like the console program, the list starts empty and lives in an `ArrayList`.
- Small additions that the website needs: scores must be 0 or more, perfect score above 0, weight between 0 and 100, and a
  weight total such as 33.3 + 33.3 + 33.4 counts as exactly 100.

## How the pieces talk

The website calls `/api/...` on the Java server (JSON). Every change returns the updated courses, and the website redraws.
The list of API calls is at the top of `backend/src/gradetrack/server/ApiServer.java`.

```
backend/src/gradetrack/
  Main.java, SelfTest.java
  model/      Category, CategoryGroup, Course, GradeBook (also holds DuplicateEntryException and NotFoundException)
  logic/      GradeScale, GradeCalculator, Validator (also holds InvalidInputException)
  service/    GradeService
  server/     ApiServer, Json
  storage/    FileManager
```

## Submission reminders (from the project sheet)

- Due **December 4, 2026 (Friday)**, black sliding folder, 8.5" x 13", Times New Roman 12 pt, double spacing.
- Be ready to explain every part of the code. The user interface section of the sheet names Console and Java Swing;
  ask your instructor to approve a website with a Java backend.
