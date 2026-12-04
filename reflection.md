
# 0. My fork



# 1. Getting the system running
## Environment

**Java Version:** 25 \
**IDE:** Intellij \
**OS:** Mac OS Taho 26.6.2

## Steps Taken to Run

1. Install Maven on your machine

This allows you to actually try to build the application (which uses maven as it's build tool)

2. Update depreciated package

Update the `maven-pmd-plugin` plugin (`pom.xml` line 145) to version `3.23.0` and remove the dependencies.

3. Fix verion issue

Add the following below line 90 in `JdbcDao/pom.xml`:

```
<version>3.19.9</version>
```

This adds the missing version for the `jooq-codegen-maven` plugin. 

4. Running the game

Now that the build is working, to run the game follow the instructions in the `README.md`:

```
mvn javafx:run -pl View
```

## How Issue Was Diagnosed

1. maven-pmd-plugin

My IDE annotations showed that the `net.sourceforge.pmd` dependencies were depreciated. Through some [research](https://pmd.github.io/2024/06/28/PMD-7.3.0/) I found that I should update the pmd plugin to version `3.23.0` and simply remove the dependencies.


2. Run `mvn clean package`

This is the build command for maven and it's output can help diagnose issues when the build fails.

Importantly it outputted:

```
[WARNING] Some problems were encountered while building the effective model for sudoku.jdbcdao:JdbcDaoProject:jar:2.0-SNAPSHOT
[WARNING] 'build.plugins.plugin.version' for org.jooq:jooq-codegen-maven is missing. @ line 88, column 21
```

3. Fix verion issue

Instead of googling the version issue, while looking at the files I noticed that the main `pom.xml` does have a version listed for `jooq` so I just used the same version for `jdbcDaoProject/pom.xml` and the build succeeded.


## Overall Approach

The approach I took was to start with the feedback provided by `maven` (the build tool), google the depreciated packages/dependency issues when necessary, fix them and repeat the process until the project built.

When looking at Maven, the approach was simply to try the build, then use the error from the build along with the errors in the IDE to fix any dependency issues.

# 2. Understanding the System

## what problem does it solve?

It solves a few problems, depending on the perspective:

- Running out of problems: Given these sudokus are generated, you will never run out of problems the way you would with a book. 
- Cost: Unlike a sudoku book or other apps, this is free (and open source)
- Accessibility: allows those who may be able to use some kind of accessibility device on a computer (but not a pen/pencil) to play sudoku on their device where they may not be able to in a book or on a phone.

## what are it's major features?

- Menu Screen (interface)
- Saving/loading games to/from database
- Saving/loading games to/from local machine
- Generating games (of different difficulty)

## how does a user interact with it?

The user interacts with the game by running it on their desktop. They can start a new game, load one from the database, or load one they have saved somewhere in their file system. Once they are done playing they can choose to save their games to their machine or to the database for future use.

## Modified label

![label modification]()

# 3. Architecture Reflection

## Architectural style

The project is a Maven build with MVC. The README reffers to it as "MVC", and that seems to be true from what I can see. The modules have a one way flow:

View (JavaFX: controllers + FXML) - depends on Model, Dao, JdbcDao

JdbcDao (SQLite via jOOQ) - depends on Model, Dao

Dao (Dao<T> interface, file DAO, factory) - depends on Model

Model (board, fields, solver, validation) - depends on nothing project-internal

Inside `View`, the FXML files (`MainMenu.fxml`, `SudokuGame.fxml`) are the views, `MainMenuController` and `GameController` are the controllers, and `SudokuBoard` from `Model` is the model.

The code also uses a few design patterns: DAO, a static Factory (`SudokuBoardDaoFactory`), Strategy (`SaveSudokuBoardStrategy` - file/DB), and Observer(`SudokuField` fires `PropertyChangeEvent`s that `SudokuBoard` listens to).

## How responsibilities are divided

| Module | Responsibility |
|-------------------------------------|-----------------------------------------------------------------------------------------------------|
| `Model` - `sudoku.model.models` | Board structure (`SudokuBoard`, `SudokuRow/Column/Box`, `SudokuField`) and validation |
| `Model` - `sudoku.model.solver` | Filling the board (`SudokuSolver` interface, `BacktrackingSudokuSolver`) |
| `Model` - `sudoku.model.exceptions` | Localized domain exceptions |
| `Dao` | Persistence contract (`Dao<T>`), file serialization (`FileSudokuBoardDao`), DAO factory |
| `JdbcDao` | SQLite persistence (`JdbcSudokuBoardDao`), schema setup, jOOQ-generated table classes |
| `View` | App bootstrap (`App`), screen controllers, save strategies, language/difficulty enums, i18n bundles |

## Separation between UI and logic

The separation is mostly there, with some issues.

- `Model` has no JavaFX dependency at all (see `Model/pom.xml`). Solving validation and detecting wins (`SudokuBoard.checkEndGame()`) live there and are unit-tested without a UI (`SudokuBoardTest`).
- `GameController` only binds text fields to `SudokuField`s and calls `sudokuBoard.checkEndGame()` (`GameController.java:137`). It doesn't reimplement the rules.
- Layout lives in FXML and translated strings in resource bundles instead of in java code.

### Issues

- **Persistence details in controllers:** `MainMenuController` builds the DB path itself (`Paths.get("..", "JdbcDao", "sudoku.db")`, lines 182 and 257) and then instantiates the DAO.
- **Input validation in the UI:** `GameController.createTextField()` enforces the 1–9 range with a regex and `TextFormatter`. The model doesn't guard it.

## Where coupling is high

**Example: View → JdbcDao, through a hard-coded DB path and an `instanceof` check.**

`MainMenuController` (lines 182–188) and `SaveSudokuBoardToDatabaseStrategy` (lines 31–40) each contain the same block:

```java
String jdbcDaoProjectPath = Paths.get("..", "JdbcDao", "sudoku.db").toString();
...
if (!(sudokuBoardDao instanceof JdbcSudokuBoardDao)) { throw new Error(...); }
```

- The UI knows the location of another module's database file. Running the app from a different folder breaks DB load/save.
- The `instanceof JdbcSudokuBoardDao` check defeats the point of the `Dao<SudokuBoard>` interface, because View must compile against the concrete JDBC class.

## Cohesion

### Strong

the `Model` module For example, `SudokuBoard`, `SudokuRow/Column/Box` and `UniqueChecker` each have a single responsibility: representing a Sudoku grid. `SudokuSolver` is a well scoped single-method interface. `JdbcSudokuBoardDao` is also good, because it only maps boards to and from two tables.

### Weak

`MainMenuController` - It handles all of these at once:

- difficulty selection
- screen navigation (repeated three times)
- file-chooser I/O
- DB path resolution and DAO creation
- listing saved games
- language switching, including a skin-hacking workaround for `ChoiceBox`
- rendering author credits

## How the architecture affects maintenance

### Makes it easier
- **Strategy and DAO patterns provide easy extension points:** For example, adding a new save target means you can just write one new `SaveSudokuBoardStrategy` subclass, without touching `GameController`.
- **Swappable solver:** `SudokuBoard` takes a `SudokuSolver` in its constructor.

*basically just examples of following SOLID principles*

### Makes it harder

- **Duplicated logic in View**: The DB-path code appears in 3 places and the "load FXML → set controller → `App.setScene`" sequence in 4. Changing either (for example, moving the DB) means you would have to every copy.
- **"exception handling"**: `Dao<T>` declares `throws Exception` on every method. Callers catch everything: `catch (Exception e) { e.printStackTrace(); }` throughout View. Might as well have no exception handling.

# 4. Testing and Build State

# 5. Maintenance Opportunity

I am selecting **design flaw** for this portion.

The issue I have found with this application has to do with user experience. Once a game is started there is no way to return to the main menu. You are still able to save your game, but if you want to start a new one, you have to close the window and re-open the entire application.

## Affected Classes

The fix only touches the `View` module. The `Model`, `Dao` and `JdbcDao` modules don't need to change.

1. `SudokuGame.fxml`

A "Main Menu" button needs to be added next to the two save buttons.

2. `GameController.java`

This needs a handler for the new button that loads `MainMenu.fxml` and swaps the scene.

3. `MainMenuController.java`

A new instance of this gets created each time you go back to the menu. Its `initialize()` already reloads the saved game names from the database, so that list stays up to date.

4. `App.java`

The main menu loading code curently only exists in `start()`, so it needs to be reachable from other places.

5. Language `.properties` files

Files for both english and polish need a translation for the new button's label.

Current flow vs. the flow after the fix:

```
current: App.start() -> MainMenuController -> GameController -> (dead end)
after: App.start() -> MainMenuController <-> GameController
```

## Architectural Risks

- **Losing progress:** Going back to the menu throws away the current board. Without a "save first?" prompt, it would be easy to lose your game by accident.
- **More duplicated code:** The "load FXML, set controller, `App.setScene()`" steps are copied in 4 places. The quickest fix adds a 5th copy, which makes future changes to navigation harder.
- **Controllers coupled in both directions:** `MainMenuController` already creates `GameController` directly. If `GameController` also creates `MainMenuController`, each controller depends on the other.

## Where I would introduce a Seam

I would introduce the seam in `App`, since every screen change already goes through `App.setScene()`. I would do it in this order:

1. Move the main menu loading code from `App.start()` into something like `App.showMainMenu()`, and have `start()` call it. Nothing about how the app works changes, so this shouuld be safe.
2. Have `GameController`'s new button call `App.showMainMenu()`. This avoids `GameController` needing to know about `MainMenuController` at all.
3. Later on, we could do the same thing for the game screen (`App.showGame(...)`), which would remove the duplicated FXML loading in `MainMenuController`.

# 6. Maintainability assessment

## Active Maintenance

This system does not look to be actively maintaned. The repository was archived on Github on April 7th of this year, there are no open issues, and the last commit was over 2 years ago.

## Tech Debt

The technical debt is visible on this project. There are instances of SATD:

![todo present in DifficultyEnum.java]() 

As well as traditional technical debt:

- project dependencies are depreciated

![depreciated dependencies]()

- Magic numbers all over the place

![magic numbers]()

- dead code

![dead code]()

## SOLID Principles

### SRP - violated
 `MainMenuController` handles difficulty selection, screen switching, file loading, database access, language switching and displaying the authors, all in one class.
### OCP - respected
 The save strategies (`SaveSudokuBoardStrategy`) let you add a new way to save a game without changing `GameController`.

### DIP - bit of both

`SudokuBoard` depends on the `SudokuSolver` interface rather than a specific solver, which respects it, but, `MainMenuController` and `SaveSudokuBoardToDatabaseStrategy` check `instanceof JdbcSudokuBoardDao`, which means they depend on the concrete class even though a `Dao` interface exists.

## Extending the System Long-term

Extending the `Model` would be easy, since it's cohesive and separated from the UI. Extending the `View` would be much harder. It has no tests, duplicated code (the DB path is copied in 3 places), and no way to navigate between screens aside from the static `App.setScene()`. This is why a small feature like returning to the main menu (section 5) touches several classes.

## Recommendation

I recommend incremental improvements over a major refactor. The app is small and the layered module structure is good, the problems are mostly local to the `View` module. The safest approach would be to add a seams (like the one mentionned earlier in section 5) and fix one issue at a time. This would help get rid of technical debt gradually without introducing extra risk.
