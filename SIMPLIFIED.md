# What was simplified in the Java backend (second round)

Same packages, same class names, same public methods, same API answers, same data file.
Only the code inside the classes became shorter and simpler. The backend went from 1977 to 1388 lines
(not counting SelfTest, which was not changed).

| Before | Now |
|---|---|
| `{ ... }` on 3 lines for every short `if` | Short `if (...) { return x; }` on one line |
| Getters and setters spread over many lines | One-line getters; setters keep their validation |
| Overloaded constructors in Quiz, Test, Examination, Laboratory | One constructor each (overloading is still shown in `Course`: 2 constructors and 2 `addAssessment` methods) |
| Unused methods and constants (`toString`, `optionalNumber`, `ITEMS_AS_ADDED`) | Removed |
| `Stats` and `TargetResult` with long constructors | Plain classes with public fields, filled by `GradeCalculator` |
| Every JSON answer built with many `put` lines | One small helper `map("key", value, ...)` in `GradeService` |
| FileManager: `BufferedWriter`, `BufferedReader`, `try / finally` | `Files.write` and `Files.readAllBytes` (same file format) |
| Validator: two small helpers with extra checks | `requireNumber`, `asText`, `numberOrNaN` only |
| ApiServer: separate `routeCourses` method, helper `is(...)` | One `route` method with simple `if` lines; `send` closes the answer |
| Main: `GraphicsEnvironment` check before opening the browser | `try / catch` around `Desktop.browse` |

Still in the code (needed by the project sheet): classes and objects, constructors, `this`, access modifiers,
encapsulation, inheritance, polymorphism, abstraction (`Assessment`), method overloading, static members,
ArrayList / LinkedHashMap / HashMap, search, bubble sort, try-catch-finally-throw-throws, own exceptions, file handling.

How it was checked: SelfTest passes 45/45; 153 API requests (valid, invalid, file and path tests) gave identical
answers from the previous backend and this one; the data file written was byte-for-byte identical; loading a
damaged data file gave identical results.

---

# Third round (backend only, website files untouched)

Same packages, class names, public methods, API answers and data file. The backend went from 1435 to 1306 lines
(1021 to 885 lines of real code, not counting comments, blank lines and imports; `SelfTest` was not changed).

| Before | Now |
|---|---|
| Two copies of the bubble sort (`Course`, `GradeBook`) | One `TextUtil.bubbleSort(list, mustSwap)`; each class only says when two items must swap |
| `if / else` blocks that only pick a value | One-line `? :` (`GradeScale`, `GradeCalculator`, `TextUtil`, `GradeService`) |
| `Validator.requireNumber` repeated the parsing of `numberOrNaN` | `requireNumber` calls `numberOrNaN` |
| `book.save(); return state(null, null);` in 5 methods | One private `saved()` in `GradeService` |
| `ApiServer` built its own `error(...)` maps | Uses the public `GradeService.map(...)` helper |
| `Json` writer with a `StringBuilder` passed around, separate object/array readers | Recursive `stringify` with `StringJoiner`; one `readContainer` for objects and arrays |
| `Course` set the 4 default weights on 4 lines | A loop over `BUILT_IN` and `DEFAULT_WEIGHT` |
| `FileManager` repeated `URLEncoder.encode(x, "UTF-8")` | Two small helpers `enc` and `dec` |

One small fix: a damaged data file line with a broken `%` code (for example `%zz`) is now skipped like the other
damaged lines. Before, it stopped the program at start.

How it was checked: SelfTest passes 53/53; 109 API requests (valid, invalid, broken JSON, file and path tests) gave
identical answers from the previous backend and this one; the data file written was byte-for-byte identical; loading
a damaged data file gave identical results; `GradeTrack.jar` was rebuilt and starts.
