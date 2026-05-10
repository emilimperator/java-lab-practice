import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Random;

public class Battleship {

    private static final int  BOARD_SIZE  = 10;
    private static final long RANDOM_SEED =
        Long.parseLong(System.getProperty("seed", "2026"));

    // board fields
    private char[][]  baseBoard = new char[BOARD_SIZE][BOARD_SIZE];
    private boolean[][] shot    = new boolean[BOARD_SIZE][BOARD_SIZE];
    private Ship[][]  shipRef   = new Ship[BOARD_SIZE][BOARD_SIZE];
    private int       score     = 0;

    // === Entry Point ===

    public static void main(String[] args) {
        BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));
        try {
            StartupConfig cfg = parseStartupLine(reader);
            Battleship game = new Battleship();
            game.initializeBoard(cfg.fileName);
            game.play(cfg.bombs, cfg.mode, reader);
        } catch (BombInputException e) {
            System.out.println("BombInputException");
        } catch (ModeInputException e) {
            System.out.println("ModeInputException");
        } catch (IOException e) {
            System.out.println("IOException");
        }
    }

    // === Startup Parsing ===

    private static StartupConfig parseStartupLine(BufferedReader reader)
            throws IOException, BombInputException, ModeInputException {

        String line = null;
        // skip empty lines
        while ((line = reader.readLine()) != null) {
            line = line.trim();
            if (!line.isEmpty()) break;
        }
        if (line == null || line.isEmpty()) throw new BombInputException();

        // split into at most 3 tokens: N, MODE, rest=FILE_NAME
        String[] parts = line.split(" ", 3);

        // parse bomb count
        int bombs;
        try {
            bombs = Integer.parseInt(parts[0]);
            if (bombs <= 0) throw new BombInputException();
        } catch (NumberFormatException e) {
            throw new BombInputException();
        }

        // parse mode
        if (parts.length < 2) throw new ModeInputException();
        Mode mode;
        String modeStr = parts[1];
        if (modeStr.equalsIgnoreCase("d")) {
            mode = Mode.DEBUG;
        } else if (modeStr.equalsIgnoreCase("r")) {
            mode = Mode.RELEASE;
        } else {
            throw new ModeInputException();
        }

        // parse filename
        if (parts.length < 3) throw new ModeInputException();
        String fileName = parts[2].trim();

        return new StartupConfig(bombs, mode, fileName);
    }

    // === Board Initialisation ===

    private void clearBoard() {
        for (int r = 0; r < BOARD_SIZE; r++) {
            for (int c = 0; c < BOARD_SIZE; c++) {
                baseBoard[r][c] = ' ';
                shot[r][c]      = false;
                shipRef[r][c]   = null;
            }
        }
        score = 0;
    }

    private void initializeBoard(String fileName) throws IOException {
        clearBoard();
        Path path = Paths.get(fileName);
        if (Files.exists(path)) {
            loadBoardFromFile(path);
        } else {
            generateRandomBoard(new Random(RANDOM_SEED));
        }
    }

    private void loadBoardFromFile(Path path) throws IOException {
        java.util.List<String> lines = Files.readAllLines(path);

        // fill baseBoard
        for (int r = 0; r < BOARD_SIZE; r++) {
            String line = (r < lines.size()) ? lines.get(r) : "";
            for (int c = 0; c < BOARD_SIZE; c++) {
                if (c < line.length() && line.charAt(c) != ' ') {
                    baseBoard[r][c] = line.charAt(c);
                } else {
                    baseBoard[r][c] = ' ';
                }
            }
        }

        
        // horizontal runs
        for (int r = 0; r < BOARD_SIZE; r++) {
            int c = 0;
            while (c < BOARD_SIZE) {
                char ch = baseBoard[r][c];
                if (ch == ' ') { c++; continue; }
                // find run length
                int start = c;
                while (c < BOARD_SIZE && baseBoard[r][c] == ch) c++;
                int len = c - start;
                Ship ship = makeShip(ch);
                for (int k = start; k < c; k++) shipRef[r][k] = ship;
            }
        }

        // vertical runs — only assign if shipRef not already set
        for (int col = 0; col < BOARD_SIZE; col++) {
            int r = 0;
            while (r < BOARD_SIZE) {
                char ch = baseBoard[r][col];
                if (ch == ' ' || shipRef[r][col] != null) { r++; continue; }
                int start = r;
                while (r < BOARD_SIZE && baseBoard[r][col] == ch) r++;
                Ship ship = makeShip(ch);
                for (int k = start; k < r; k++) shipRef[k][col] = ship;
            }
        }
    }

    private Ship makeShip(char type) {
        switch (type) {
            case 'A': return new AircraftCarrier();
            case 'B': return new BattleshipShip();
            case 'S': return new Submarine();
            case 'D': return new Destroyer();
            case 'P': return new PatrolBoat();
            default:  return new PatrolBoat();
        }
    }

    private void generateRandomBoard(Random rng) {
        Ship[] ships = {
            new AircraftCarrier(),
            new BattleshipShip(), new BattleshipShip(),
            new Submarine(),      new Submarine(),
            new Destroyer(),
            new PatrolBoat(), new PatrolBoat(), new PatrolBoat(), new PatrolBoat()
        };

        for (Ship ship : ships) {
            boolean placed = false;
            while (!placed) {
                boolean horiz = rng.nextBoolean();
                int row       = rng.nextInt(10);
                int col       = rng.nextInt(10);

                if (canPlace(row, col, ship.size, horiz)) {
                    placeShip(ship, row, col, horiz);
                    placed = true;
                }
            }
        }
    }

    private boolean canPlace(int row, int col, int size, boolean horizontal) {
        if (horizontal  && col + size > BOARD_SIZE) return false;
        if (!horizontal && row + size > BOARD_SIZE) return false;

        for (int i = -1; i <= size; i++) {
            for (int j = -1; j <= 1; j++) {
                int r = horizontal ? row + j : row + i;
                int c = horizontal ? col + i : col + j;
                if (r < 0 || r >= BOARD_SIZE || c < 0 || c >= BOARD_SIZE) continue;
                if (baseBoard[r][c] != ' ') return false;
            }
        }
        return true;
    }

    private void placeShip(Ship ship, int row, int col, boolean horizontal) {
        for (int i = 0; i < ship.size; i++) {
            int r = horizontal ? row       : row + i;
            int c = horizontal ? col + i   : col;
            baseBoard[r][c] = ship.type;
            shipRef[r][c]   = ship;
        }
    }

    // === Game Loop ===

    private void play(int bombs, Mode mode, BufferedReader reader) throws IOException {
        int used = 0;
        while (used < bombs) {
            if (mode == Mode.DEBUG) {
                printBoard();
            }

            String line = reader.readLine();
            if (line == null) break;
            String token = line.trim();

            try {
                int[] rc = parseCoordinate(token);
                shoot(rc[0], rc[1]);
                used++;
            } catch (HitException e) {
                System.out.println("Try again");
                // bomb not consumed
            }
        }

        // game over
        printBoard();
        System.out.println("Score " + score);
    }

    private int[] parseCoordinate(String token) throws HitException {
        if (token == null || token.length() < 2) throw new HitException();

        char colChar = Character.toUpperCase(token.charAt(0));
        if (colChar < 'A' || colChar > 'J') throw new HitException();

        int col = colChar - 'A';
        int row;
        try {
            row = Integer.parseInt(token.substring(1)) - 1;
        } catch (NumberFormatException e) {
            throw new HitException();
        }

        if (row < 0 || row >= BOARD_SIZE) throw new HitException();
        if (shot[row][col]) throw new HitException();

        return new int[]{row, col};
    }

    private void shoot(int row, int col) {
        shot[row][col] = true;
        char cell = baseBoard[row][col];
        if (cell == ' ') {
            System.out.println("Miss");
        } else {
            Ship ship = shipRef[row][col];
            ship.hits++;
            score += ship.size;
            System.out.println("Hit " + cell);
        }
    }

    // === Display ===

    private void printBoard() {
        // header
        StringBuilder header = new StringBuilder("  ");
        char[] cols = {'A','B','C','D','E','F','G','H','I','J'};
        for (char c : cols) header.append(c).append(" ");
        System.out.println(header.toString().stripTrailing());

        StringBuilder sep = new StringBuilder("  ");
        for (int i = 0; i < BOARD_SIZE; i++) sep.append("- ");
        System.out.println(sep.toString().stripTrailing());

        // rows
        for (int r = 0; r < BOARD_SIZE; r++) {
            StringBuilder sb = new StringBuilder();
            sb.append((r + 1)).append(" | ");
            for (int c = 0; c < BOARD_SIZE; c++) {
                if (shot[r][c]) {
                    char cell = baseBoard[r][c];
                    if (cell == ' ') {
                        sb.append("X ");
                    } else {
                        sb.append("X").append(Character.toLowerCase(cell)).append(" ");
                    }
                } else {
                    char cell = baseBoard[r][c];
                    if (cell == ' ') {
                        sb.append("  ");
                    } else {
                        sb.append(cell).append(" ");
                    }
                }
            }
            System.out.println(sb.toString().stripTrailing());
        }
    }

    // === Inner Types ===

    private enum Mode { DEBUG, RELEASE }

    private static class StartupConfig {
        final int    bombs;
        final Mode   mode;
        final String fileName;

        StartupConfig(int bombs, Mode mode, String fileName) {
            this.bombs    = bombs;
            this.mode     = mode;
            this.fileName = fileName;
        }
    }

    // === Ship Hierarchy ===

    private abstract static class Ship {
        final char type;
        final int  size;
        int        hits;

        Ship(char type, int size) {
            this.type = type;
            this.size = size;
            this.hits = 0;
        }
    }

    private static final class AircraftCarrier extends Ship {
        AircraftCarrier() { super('A', 6); }
    }

    private static final class BattleshipShip extends Ship {
        BattleshipShip() { super('B', 4); }
    }

    private static final class Submarine extends Ship {
        Submarine() { super('S', 3); }
    }

    private static final class Destroyer extends Ship {
        Destroyer() { super('D', 3); }
    }

    private static final class PatrolBoat extends Ship {
        PatrolBoat() { super('P', 2); }
    }

    // === Exceptions ===

    private static class BombInputException extends Exception {
        private static final long serialVersionUID = 1L;
    }

    private static class ModeInputException extends Exception {
        private static final long serialVersionUID = 1L;
    }

    private static class HitException extends Exception {
        private static final long serialVersionUID = 1L;
    }
}