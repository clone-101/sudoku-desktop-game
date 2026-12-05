package sudoku.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import sudoku.model.models.SudokuBoard;
import sudoku.model.solver.BacktrackingSudokuSolver;

public class DifficultyEnumTest {

    @Test
    void testEasyDifficultyClearsThirtyFields() throws Exception {
        SudokuBoard sudokuBoard = new SudokuBoard(new BacktrackingSudokuSolver());
        sudokuBoard.solveGame();

        DifficultyEnum.EASY.clearSudokuFieldsFromSudokuBoardBasedOnDifficulty(sudokuBoard);

        int emptyFields = 0;
        for (int x = 0; x < SudokuBoard.BOARD_SIZE; x++) {
            for (int y = 0; y < SudokuBoard.BOARD_SIZE; y++) {
                if (sudokuBoard.getField(x, y).getValue() == 0) {
                    emptyFields++;

                }
            }
        }

        assertEquals(30, emptyFields);
    }
}
