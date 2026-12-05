package com.comp2042.model;

import java.awt.Point;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Manages paired portal spawning, head teleportation, and full-body traversal progress.
 * Remains independent of JavaFX rendering.
 */
public class PortalPair {
    /** Minimum score points required before portals can spawn. */
    public static final int SCORE_THRESHOLD = 100;
    /** Cooldown delay in seconds between a completed warp and the next portal spawn. */
    public static final double SPAWN_INTERVAL_SECONDS = 10.0;
    /** Flat bonus points awarded when the snake completes a portal traversal. */
    public static final int COMPLETION_BONUS = 10;
    /** Preferred minimum Manhattan distance in grid cells between paired portals. */
    public static final int MIN_PORTAL_DISTANCE = 3;

    private final Random random = new Random();

    private Point portalA;
    private Point portalB;
    private boolean active;
    // True after the head warps while the body segments are still exiting the portal.
    private boolean traversing;
    private int remainingSegments;
    // Starts at 0 so the first pair can spawn as soon as the score threshold is met.
    private double cooldownSeconds = 0.0;

    /**
     * Creates an inactive portal pair with zero initial spawn cooldown.
     */
    public PortalPair() {
    }

    /**
     * Advances the portal spawn cooldown and spawns a pair on free cells when eligible.
     * Prefers open cells clear of walls and corners separated by at least {@link #MIN_PORTAL_DISTANCE}.
     *
     * @param currentScorePoints player's current score points
     * @param deltaSeconds elapsed gameplay time in seconds
     * @param width board width in grid cells
     * @param height board height in grid cells
     * @param snake active snake occupying board cells
     * @param coin active coin occupying a board cell
     * @param obstacle obstacle manager occupying board cells
     * @return {@code true} if a new portal pair was spawned
     */
    public boolean updateSpawnTimer(
            int currentScorePoints,
            double deltaSeconds,
            int width,
            int height,
            Snake snake,
            Coin coin,
            Obstacle obstacle
    ) {
        if (currentScorePoints < SCORE_THRESHOLD || active) {
            return false;
        }

        if (deltaSeconds > 0.0) {
            cooldownSeconds = Math.max(
                    0.0,
                    cooldownSeconds - deltaSeconds
            );
        }

        if (cooldownSeconds > 0.0) {
            return false;
        }

        if (snake == null || coin == null || obstacle == null) {
            return false;
        }

        Set<Point> obstacleSet = new HashSet<>(obstacle.getObstacles());
        List<Point> freeCells = collectFreeCells(
                width,
                height,
                snake,
                coin,
                obstacleSet
        );
        // Need at least two open cells to place a paired entry and exit.
        if (freeCells.size() < 2) {
            return false;
        }

        selectPortalCells(freeCells, width, height, obstacleSet);
        active = true;
        traversing = false;
        remainingSegments = 0;
        return true;
    }

    /**
     * Places the portal pair at explicit coordinates, typically for deterministic testing.
     *
     * @param a grid position of portal A
     * @param b grid position of portal B
     * @throws IllegalArgumentException if either coordinate is {@code null} or both are equal
     */
    public void spawnAt(Point a, Point b) {
        if (a == null || b == null || a.equals(b)) {
            throw new IllegalArgumentException(
                    "Portal coordinates must be distinct and non-null."
            );
        }

        portalA = new Point(a);
        portalB = new Point(b);
        active = true;
        traversing = false;
        remainingSegments = 0;
    }

    /**
     * Processes portal entry or ongoing tail traversal after the snake moves one cell.
     * Awards {@link #COMPLETION_BONUS} and clears the pair once the tail finishes exiting.
     *
     * @param game active game model receiving completion rewards
     * @param snake active snake that just moved
     * @param obstacle obstacle manager checked at the teleport destination
     * @param snakeGrew {@code true} if the snake grew on the current tick
     * @return {@code true} if the snake completed portal traversal on this tick
     */
    public boolean onSnakeMoved(
            Game game,
            Snake snake,
            Obstacle obstacle,
            boolean snakeGrew
    ) {
        if (!active || snake == null || game == null || snake.getDead()) {
            return false;
        }

        // Wait for all body segments to finish exiting before closing the portal pair.
        if (traversing) {
            if (!snakeGrew) {
                remainingSegments--;
            }

            if (remainingSegments <= 0) {
                completeTraversal(game);
                return true;
            }
            return false;
        }

        // Check whether the snake head stepped onto either portal endpoint.
        Point destination;
        Point head = snake.getHead();
        if (head.equals(portalA)) {
            destination = portalB;
        } else if (head.equals(portalB)) {
            destination = portalA;
        } else {
            return false;
        }

        snake.teleportHeadTo(
                destination,
                obstacle,
                game.getInventory()
        );
        // Do not start traversal if the snake died or a shield rolled the head back.
        if (snake.getDead() || !destination.equals(snake.getHead())) {
            return false;
        }

        // A single-cell snake with no body completes traversal immediately.
        if (snake.getBody().isEmpty()) {
            completeTraversal(game);
            return true;
        }

        traversing = true;
        remainingSegments = snake.getBody().size();
        return false;
    }

    /**
     * Clears active portals, traversal progress, and spawn cooldown for a fresh run.
     */
    public void reset() {
        portalA = null;
        portalB = null;
        active = false;
        traversing = false;
        remainingSegments = 0;
        cooldownSeconds = 0.0;
    }

    /**
     * Clears active portals and traversal progress while restoring the full spawn cooldown.
     * Used after revival so a new portal pair does not respawn immediately on the next tick.
     */
    public void resetWithCooldown() {
        reset();
        cooldownSeconds = SPAWN_INTERVAL_SECONDS;
    }

    /**
     * Reports whether a portal pair is currently active on the board.
     *
     * @return {@code true} if portals are active
     */
    public boolean isActive() {
        return active;
    }

    /**
     * Reports whether the snake is currently traversing the active portal pair.
     *
     * @return {@code true} while body segments are still passing through
     */
    public boolean isTraversing() {
        return traversing;
    }

    /**
     * Returns a defensive copy of portal A's coordinates.
     *
     * @return portal A position, or {@code null} when inactive
     */
    public Point getPortalA() {
        return portalA == null ? null : new Point(portalA);
    }

    /**
     * Returns a defensive copy of portal B's coordinates.
     *
     * @return portal B position, or {@code null} when inactive
     */
    public Point getPortalB() {
        return portalB == null ? null : new Point(portalB);
    }

    /**
     * Returns the number of body segments left to exit the portal.
     *
     * @return remaining body segments during traversal
     */
    public int getRemainingSegments() {
        return remainingSegments;
    }

    /**
     * Returns the remaining spawn cooldown before the next portal pair can appear.
     *
     * @return remaining cooldown in seconds
     */
    public double getCooldownSeconds() {
        return cooldownSeconds;
    }

    // Scans the board for cells clear of the snake, coin, and obstacles.
    private List<Point> collectFreeCells(
            int width,
            int height,
            Snake snake,
            Coin coin,
            Set<Point> obstacleSet
    ) {
        List<Point> freeCells = new ArrayList<>();
        Point head = snake.getHead();
        Set<Point> body = new HashSet<>(snake.getBody());
        Point coinPosition = coin.getPos();

        for (int column = 0; column < width; column++) {
            for (int row = 0; row < height; row++) {
                Point candidate = new Point(column, row);
                if (candidate.equals(head)
                        || body.contains(candidate)
                        || candidate.equals(coinPosition)
                        || obstacleSet.contains(candidate)) {
                    continue;
                }
                freeCells.add(candidate);
            }
        }
        return freeCells;
    }

    // Chooses portal locations in priority order: open interior cells separated by MIN_PORTAL_DISTANCE first,
    // relaxing exit count and separation requirements as the board gets crowded.
    private void selectPortalCells(
            List<Point> freeCells,
            int width,
            int height,
            Set<Point> obstacleSet
    ) {
        // Priority 1: cells with all 4 exits open and sufficient separation.
        List<Point> fourExitCells = filterByMinOpenNeighbors(
                freeCells,
                width,
                height,
                obstacleSet,
                4
        );
        if (trySelectDistantPair(fourExitCells)) {
            return;
        }

        // Priority 2: cells with at least 3 exits open and sufficient separation.
        List<Point> threeExitCells = filterByMinOpenNeighbors(
                freeCells,
                width,
                height,
                obstacleSet,
                3
        );
        if (trySelectDistantPair(threeExitCells)) {
            return;
        }

        // Priority 3: any free cells with sufficient separation.
        if (trySelectDistantPair(freeCells)) {
            return;
        }

        // Fallback: relax separation while still preferring more open cells.
        if (fourExitCells.size() >= 2) {
            selectAnyPair(fourExitCells);
            return;
        }
        if (threeExitCells.size() >= 2) {
            selectAnyPair(threeExitCells);
            return;
        }
        selectAnyPair(freeCells);
    }

    private List<Point> filterByMinOpenNeighbors(
            List<Point> cells,
            int width,
            int height,
            Set<Point> obstacleSet,
            int minOpenNeighbors
    ) {
        List<Point> filtered = new ArrayList<>();
        for (Point cell : cells) {
            if (countOpenNeighbors(cell, width, height, obstacleSet)
                    >= minOpenNeighbors) {
                filtered.add(cell);
            }
        }
        return filtered;
    }

    // Counts how many of the 4 orthogonal neighbors are in bounds and free of obstacles.
    private int countOpenNeighbors(
            Point cell,
            int width,
            int height,
            Set<Point> obstacleSet
    ) {
        int open = 0;
        int[][] directions = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] dir : directions) {
            int nx = cell.x + dir[0];
            int ny = cell.y + dir[1];
            if (nx >= 0 && nx < width
                    && ny >= 0 && ny < height
                    && !obstacleSet.contains(new Point(nx, ny))) {
                open++;
            }
        }
        return open;
    }

    // Randomly picks a pair of candidates separated by at least MIN_PORTAL_DISTANCE.
    private boolean trySelectDistantPair(List<Point> candidates) {
        if (candidates.size() < 2) {
            return false;
        }

        List<Point[]> distantPairs = new ArrayList<>();
        for (int firstIndex = 0;
                firstIndex < candidates.size();
                firstIndex++) {
            for (int secondIndex = firstIndex + 1;
                    secondIndex < candidates.size();
                    secondIndex++) {
                Point first = candidates.get(firstIndex);
                Point second = candidates.get(secondIndex);
                if (manhattanDistance(first, second)
                        >= MIN_PORTAL_DISTANCE) {
                    distantPairs.add(new Point[] {first, second});
                }
            }
        }

        if (distantPairs.isEmpty()) {
            return false;
        }

        Point[] selected = distantPairs.get(
                random.nextInt(distantPairs.size())
        );
        setPortals(selected[0], selected[1]);
        return true;
    }

    // Picks two distinct random cells without retrying on index collision.
    private void selectAnyPair(List<Point> candidates) {
        int firstIndex = random.nextInt(candidates.size());
        int secondIndex = random.nextInt(candidates.size() - 1);
        if (secondIndex >= firstIndex) {
            secondIndex++;
        }
        setPortals(
                candidates.get(firstIndex),
                candidates.get(secondIndex)
        );
    }

    private void setPortals(Point a, Point b) {
        portalA = new Point(a);
        portalB = new Point(b);
    }

    private int manhattanDistance(Point first, Point second) {
        return Math.abs(first.x - second.x)
                + Math.abs(first.y - second.y);
    }

    // Deactivates the portal pair, starts the spawn cooldown, and awards the flat bonus.
    private void completeTraversal(Game game) {
        active = false;
        traversing = false;
        portalA = null;
        portalB = null;
        remainingSegments = 0;
        cooldownSeconds = SPAWN_INTERVAL_SECONDS;
        game.addBonusPoints(COMPLETION_BONUS);
    }
}
