package com.comp2042.model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.awt.Point;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Verifies coin placement, power-up coin effects, and CoinFactory behavior.
@DisplayName("Coin and coin factory models")
class CoinAndFactoryTest {
    private static final int WIDTH = 20;
    private static final int HEIGHT = 20;

    private Game game;
    private Snake snake;
    private Obstacle obstacle;

    @BeforeEach
    void setUp() {
        game = new Game(WIDTH, HEIGHT, false, 'N');
        obstacle = new Obstacle(WIDTH, HEIGHT);
        snake = new Snake(WIDTH, HEIGHT, false, obstacle);
    }

    @Test
    @DisplayName("A normal coin avoids the snake and obstacles")
    void normalCoinAvoidsSnakeAndObstacles() {
        FixedObstacle occupiedObstacle = new FixedObstacle(
                WIDTH,
                HEIGHT,
                List.of(new Point(0, 0), new Point(19, 19))
        );
        Snake placedSnake = new Snake(WIDTH, HEIGHT, false, occupiedObstacle);

        Coin placedCoin = new Coin(WIDTH, HEIGHT, placedSnake, occupiedObstacle);
        Point position = placedCoin.getPos();

        assertTrue(position.x >= 0 && position.x < WIDTH);
        assertTrue(position.y >= 0 && position.y < HEIGHT);
        assertFalse(position.equals(placedSnake.getHead()));
        assertFalse(placedSnake.getBody().contains(position));
        assertFalse(occupiedObstacle.getObstacles().contains(position));
    }

    // Blocks every cell except (0, 0) on a 3x3 board so the coin has only one valid cell.
    @Test
    @DisplayName("A coin lands on the only free cell")
    void coinUsesOnlyFreeCellExactly() {
        Point onlyFreeCell = new Point(0, 0);
        FixedObstacle fullObstacle = new FixedObstacle(
                3,
                3,
                allCellsExcept(3, 3, onlyFreeCell)
        );
        Snake restrictedSnake = new Snake(3, 3, false, fullObstacle);

        Coin placedCoin = new Coin(3, 3, restrictedSnake, fullObstacle);

        assertEquals(onlyFreeCell, placedCoin.getPos());
    }

    // Fills all 9 cells on a 3x3 board to verify the (-1, -1) fallback coordinate.
    @Test
    @DisplayName("A coin returns an invalid position on a full board")
    void fullBoardCoinReturnsInvalidPosition() {
        FixedObstacle fullObstacle = new FixedObstacle(
                3,
                3,
                allCells(3, 3)
        );
        Snake restrictedSnake = new Snake(3, 3, false, fullObstacle);

        Coin placedCoin = new Coin(3, 3, restrictedSnake, fullObstacle);

        assertEquals(new Point(-1, -1), placedCoin.getPos());
    }

    @Test
    @DisplayName("Gold coin awards the high-value score")
    void goldCoinAwardsHighValueScore() {
        GoldCoin goldCoin = new GoldCoin(WIDTH, HEIGHT, snake, obstacle);

        goldCoin.applyEffect(game, snake, obstacle);

        assertEquals(15, goldCoin.getPoints());
        assertEquals(15, game.getScorePoints());
        assertEquals(CoinType.GOLD, goldCoin.getType());
    }

    @Test
    @DisplayName("Rainbow coin awards points and increases speed")
    void rainbowCoinAwardsPointsAndIncreasesSpeed() {
        RainbowCoin rainbowCoin = new RainbowCoin(WIDTH, HEIGHT, snake, obstacle);
        double initialSpeed = game.getSpeed();

        rainbowCoin.applyEffect(game, snake, obstacle);

        assertEquals(rainbowCoin.getPoints(), game.getScorePoints());
        assertEquals(
                initialSpeed + rainbowCoin.getSpeedBonus(),
                game.getCurrentSpeed()
        );
    }

    // Uses a 4x4 board so moving up three times crosses the top wall and wraps to y = 3.
    @Test
    @DisplayName("Blue coin enables border passing")
    void blueCoinEnablesBorderPassing() {
        Obstacle smallObstacle = new Obstacle(4, 4);
        Snake smallSnake = new Snake(4, 4, false, smallObstacle);
        BlueCoin blueCoin = new BlueCoin(4, 4, smallSnake, smallObstacle);

        blueCoin.applyEffect(game, smallSnake, smallObstacle);
        smallSnake.move('U');
        smallSnake.move('U');
        assertEquals(0, smallSnake.getHead().y);

        smallSnake.move('U');

        assertEquals(3, smallSnake.getHead().y);
        assertFalse(smallSnake.getDead());
        assertEquals(blueCoin.getPoints(), game.getScorePoints());
    }

    @Test
    @DisplayName("Silver coin adds obstacles and lowers the target")
    void silverCoinAddsObstaclesAndLowersTarget() {
        SilverCoin silverCoin = new SilverCoin(WIDTH, HEIGHT, snake, obstacle);
        int initialMaxScore = maxScoreOf(game);

        silverCoin.applyEffect(game, snake, obstacle);

        int addedObstacles = obstacle.getObstacles().size();
        assertTrue(addedObstacles > 0);
        assertEquals(silverCoin.getPoints(), game.getScorePoints());
        assertEquals(initialMaxScore - addedObstacles, maxScoreOf(game));
    }

    @Test
    @DisplayName("Coin factory creates base coins when power-ups are disabled")
    void factoryCreatesBaseCoinsWhenPowerUpsAreDisabled() {
        CoinFactory factory = new CoinFactory();

        for (int index = 0; index < 25; index++) {
            Coin createdCoin = factory.createCoin(game, snake, obstacle);
            assertEquals(CoinType.RED, createdCoin.getType());
            assertEquals(Coin.class, createdCoin.getClass());
        }
    }

    @Test
    @DisplayName("Coin factory creates power-up coins when enabled")
    void factoryCreatesPowerUpCoinsWhenEnabled() {
        Game powerUpGame = new Game(WIDTH, HEIGHT, true, 'N');
        CoinFactory factory = new CoinFactory();
        Set<CoinType> observedTypes = EnumSet.noneOf(CoinType.class);

        // Sample enough coins to observe both base and power-up coin types.
        for (int index = 0; index < 240; index++) {
            Coin createdCoin = factory.createCoin(
                    powerUpGame,
                    snake,
                    obstacle
            );
            observedTypes.add(createdCoin.getType());
        }

        assertTrue(observedTypes.size() > 1);
        assertTrue(observedTypes.contains(CoinType.RED));
    }

    // Leaves only (0, 0) free beside two active portals to confirm both Coin and CoinFactory avoid portals.
    @Test
    @DisplayName("Coins and coin factory avoid active portal cells")
    void coinsAndFactoryAvoidActivePortals() {
        Point onlyFreeCell = new Point(0, 0);
        Point portalA = new Point(0, 2);
        Point portalB = new Point(2, 2);
        List<Point> blocked = allCells(3, 3);
        blocked.remove(onlyFreeCell);
        blocked.remove(portalA);
        blocked.remove(portalB);

        FixedObstacle occupiedObstacle = new FixedObstacle(3, 3, blocked);
        Snake restrictedSnake = new Snake(3, 3, false, occupiedObstacle);
        Game smallGame = new Game(3, 3, true, 'N');
        smallGame.getPortalPair().spawnAt(portalA, portalB);

        Coin directCoin = new Coin(
                3,
                3,
                restrictedSnake,
                occupiedObstacle,
                smallGame.getPortalPair()
        );
        assertEquals(onlyFreeCell, directCoin.getPos());

        CoinFactory factory = new CoinFactory();
        for (int index = 0; index < 20; index++) {
            Coin createdCoin = factory.createCoin(
                    smallGame,
                    restrictedSnake,
                    occupiedObstacle
            );
            assertEquals(onlyFreeCell, createdCoin.getPos());
        }
    }

    @Test
    @DisplayName("Silver coin obstacles avoid active portal cells")
    void silverCoinObstaclesAvoidActivePortals() {
        Game smallGame = new Game(4, 4, true, 'N');
        Obstacle smallObstacle = new Obstacle(4, 4);
        Snake smallSnake = new Snake(4, 4, false, smallObstacle);
        Point portalA = new Point(0, 0);
        Point portalB = new Point(3, 3);
        smallGame.getPortalPair().spawnAt(portalA, portalB);

        SilverCoin silverCoin = new SilverCoin(
                4,
                4,
                smallSnake,
                smallObstacle,
                smallGame.getPortalPair()
        );
        silverCoin.applyEffect(smallGame, smallSnake, smallObstacle);

        List<Point> generated = smallObstacle.getObstacles();
        assertFalse(generated.isEmpty());
        assertFalse(generated.contains(portalA));
        assertFalse(generated.contains(portalB));
    }

    // Builds all board cells except the single excluded cell.
    private static List<Point> allCellsExcept(
            int width,
            int height,
            Point excluded
    ) {
        List<Point> cells = allCells(width, height);
        cells.remove(excluded);
        return cells;
    }

    // Builds a list containing every cell on the board.
    private static List<Point> allCells(int width, int height) {
        List<Point> cells = new ArrayList<>();
        for (int column = 0; column < width; column++) {
            for (int row = 0; row < height; row++) {
                cells.add(new Point(column, row));
            }
        }
        return cells;
    }

    // Reads the private maxScore field via reflection to verify win target changes.
    private static int maxScoreOf(Game targetGame) {
        try {
            Field maxScoreField = Game.class.getDeclaredField("maxScore");
            maxScoreField.setAccessible(true);
            return maxScoreField.getInt(targetGame);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError("Unable to read the maximum score.", exception);
        }
    }

    // Deterministic Obstacle stub that returns a fixed list of obstacle cells.
    private static final class FixedObstacle extends Obstacle {
        private final List<Point> positions;

        private FixedObstacle(int width, int height, List<Point> positions) {
            super(width, height);
            this.positions = List.copyOf(positions);
        }

        @Override
        public List<Point> getObstacles() {
            return List.copyOf(positions);
        }
    }
}
