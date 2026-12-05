package com.comp2042.model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.awt.Point;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Verifies snake movement, growth, border wrapping, and collision behavior.
@DisplayName("Snake model")
class SnakeTest {
    private static final int WIDTH = 20;
    private static final int HEIGHT = 20;

    private Obstacle obstacle;
    private Snake snake;

    @BeforeEach
    void setUp() {
        obstacle = new Obstacle(WIDTH, HEIGHT);
        snake = new Snake(WIDTH, HEIGHT, false, obstacle);
    }

    @Test
    @DisplayName("Initial snake position and direction are correct")
    void initialSnakeUsesCenteredHeadAndSingleTail() {
        assertEquals(new Point(WIDTH / 2, HEIGHT / 2), snake.getHead());
        assertEquals(
                List.of(new Point(WIDTH / 2 + 1, HEIGHT / 2)),
                snake.getBody()
        );
        assertEquals(270, snake.getSnakeDir());
        assertFalse(snake.getDead());
    }

    @Test
    @DisplayName("The snake moves in all four directions")
    void movementSupportsAllFourDirections() {
        assertSingleMove('U', new Point(10, 9), 0);
        assertSingleMove('D', new Point(10, 11), 180);
        assertSingleMove('L', new Point(9, 10), 270);
        assertSingleMove('R', new Point(11, 10), 90);
    }

    @Test
    @DisplayName("Eating a coin grows the snake by one segment")
    void eatingCoinRetainsTheNewBodySegment() {
        Snake growingSnake = newSnake(false, obstacle);
        Coin food = fixedCoin(new Point(11, 10), growingSnake, obstacle);

        growingSnake.move('R');
        assertTrue(growingSnake.ateCoin(food));
        assertEquals(2, growingSnake.getBody().size());

        Snake movingSnake = newSnake(false, obstacle);
        Coin missedFood = fixedCoin(new Point(-1, -1), movingSnake, obstacle);
        movingSnake.move('R');
        assertFalse(movingSnake.ateCoin(missedFood));
        assertEquals(1, movingSnake.getBody().size());
    }

    @Test
    @DisplayName("Magnet collection grows the snake from range")
    void magnetCollectionRetainsTheNewBodySegment() {
        Snake growingSnake = newSnake(false, obstacle);
        PlayerInventory inventory = new PlayerInventory();
        inventory.addShopPoints(PowerUpType.MAGNET.getCost());
        assertTrue(inventory.buyMagnet());
        Coin food = fixedCoin(new Point(12, 10), growingSnake, obstacle);

        growingSnake.move('R');

        assertTrue(growingSnake.collectCoin(food, inventory));
        assertEquals(2, growingSnake.getBody().size());
    }

    @Test
    @DisplayName("Closed borders reject entry beyond the board")
    void closedBorderRejectsHeadBeyondBoard() {
        moveRepeatedly(snake, 'L', 10);
        assertEquals(new Point(0, 10), snake.getHead());
        int bodySizeBeforeDeath = snake.getBody().size();

        snake.move('L');

        assertTrue(snake.getDead());
        assertEquals(new Point(0, 10), snake.getHead());
        assertEquals(bodySizeBeforeDeath, snake.getBody().size());
    }

    @Test
    @DisplayName("No-border mode wraps all four edges")
    void noBorderModeWrapsAcrossAllFourEdges() {
        assertEdgeWrap('U', new Point(10, 19), true, false);
        assertEdgeWrap('D', new Point(10, 0), true, false);
        assertEdgeWrap('L', new Point(19, 10), true, false);
        assertEdgeWrap('R', new Point(0, 10), true, false);
    }

    @Test
    @DisplayName("Temporary border-passing mode wraps all four edges")
    void temporaryBorderModeWrapsAcrossAllFourEdges() {
        assertEdgeWrap('U', new Point(10, 19), false, true);
        assertEdgeWrap('D', new Point(10, 0), false, true);
        assertEdgeWrap('L', new Point(19, 10), false, true);
        assertEdgeWrap('R', new Point(0, 10), false, true);
    }

    @Test
    @DisplayName("Wrapping into an obstacle causes death")
    void wrapIntoObstacleCausesDeath() {
        FixedObstacle blockedObstacle = new FixedObstacle(
                WIDTH,
                HEIGHT,
                List.of(new Point(19, 10))
        );
        Snake wrappingSnake = newSnake(true, blockedObstacle);

        moveRepeatedly(wrappingSnake, 'L', 11);

        assertTrue(wrappingSnake.getDead());
        assertEquals(new Point(19, 10), wrappingSnake.getHead());
    }

    @Test
    @DisplayName("A short snake dies on self-collision")
    void shortSnakeDiesAndRollsBackBody() {
        Snake shortSnake = newSnake(false, obstacle);
        growRight(shortSnake, 3);
        int lengthBeforeDeath = shortSnake.getBody().size();
        assertEquals(4, lengthBeforeDeath);

        shortSnake.move('L');

        assertTrue(shortSnake.getDead());
        assertEquals(lengthBeforeDeath, shortSnake.getBody().size());
    }

    @Test
    @DisplayName("A long snake dies on self-collision")
    void longSnakeDiesAndRollsBackBody() {
        Snake longSnake = newSnake(false, obstacle);
        growRight(longSnake, 7);
        int lengthBeforeDeath = longSnake.getBody().size();
        assertEquals(8, lengthBeforeDeath);

        longSnake.move('L');

        assertTrue(longSnake.getDead());
        assertEquals(lengthBeforeDeath, longSnake.getBody().size());
    }

    private void assertSingleMove(char direction, Point expectedHead, int expectedDirection) {
        Obstacle boardObstacle = new Obstacle(WIDTH, HEIGHT);
        Snake movingSnake = newSnake(false, boardObstacle);

        movingSnake.move(direction);

        assertEquals(expectedHead, movingSnake.getHead());
        assertEquals(expectedDirection, movingSnake.getSnakeDir());
        assertFalse(movingSnake.getDead());
    }

    // Moves from (10, 10) past the chosen edge (10 steps down/right, 11 steps up/left) and checks wrap.
    private void assertEdgeWrap(
            char direction,
            Point expectedHead,
            boolean noBorder,
            boolean temporaryWrap
    ) {
        Obstacle boardObstacle = new Obstacle(WIDTH, HEIGHT);
        Snake wrappingSnake = newSnake(noBorder, boardObstacle);
        if (temporaryWrap) {
            wrappingSnake.ignoreBorders(true);
        }

        int moveCount = direction == 'D' || direction == 'R' ? 10 : 11;
        moveRepeatedly(wrappingSnake, direction, moveCount);

        assertEquals(expectedHead, wrappingSnake.getHead());
        assertFalse(wrappingSnake.getDead());
    }

    private static void moveRepeatedly(Snake target, char direction, int count) {
        for (int index = 0; index < count; index++) {
            target.move(direction);
        }
    }

    // Grows the snake to the right by feeding fixed coins one cell ahead.
    private void growRight(Snake target, int foodCount) {
        for (int index = 0; index < foodCount; index++) {
            Point targetHead = new Point(
                    target.getHead().x + 1,
                    target.getHead().y
            );
            Coin food = fixedCoin(targetHead, target, obstacle);

            target.move('R');

            assertTrue(target.ateCoin(food));
        }
    }

    private static Snake newSnake(boolean noBorder, Obstacle boardObstacle) {
        return new Snake(WIDTH, HEIGHT, noBorder, boardObstacle);
    }

    private static Coin fixedCoin(Point position, Snake target, Obstacle boardObstacle) {
        return new FixedCoin(WIDTH, HEIGHT, target, boardObstacle, position);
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

    // Deterministic Coin stub that always reports a fixed position.
    private static final class FixedCoin extends Coin {
        private final Point position;

        private FixedCoin(
                int width,
                int height,
                Snake target,
                Obstacle boardObstacle,
                Point position
        ) {
            super(width, height, target, boardObstacle);
            this.position = new Point(position);
        }

        @Override
        public Point getPos() {
            return new Point(position);
        }
    }
}
