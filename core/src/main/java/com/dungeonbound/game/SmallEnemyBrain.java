package com.dungeonbound.game;

import java.util.Random;

/**
 * The "mind" of one roaming small creature. It only decides WHERE the creature wants to go in this
 * frame (moveX / moveY, in pixels). GameScreen does the wall collision and moves the creature.
 * There is no libGDX in this class, so every movement pattern can be tested on its own.
 *
 * What it does while the player is far away (Idle):
 *   PATROL_H  walks back and forth sideways
 *   PATROL_V  walks back and forth up and down
 *   WANDER    drifts in a random direction, sometimes stops, then picks a new direction
 *   CIRCLE    walks around a circle
 *
 * What it does after it has noticed the player (Chase):
 *   DIRECT    walks straight at the player
 *   WEAVE     zig-zags left and right while it closes in
 *   SPIRAL    curls around the player while it closes in
 *   DASH      creeps closer, freezes for a moment (a warning), then lunges
 *
 * Coordinates are the same as in GameScreen: x to the right, y going DOWN.
 */
public class SmallEnemyBrain {
    public enum Idle { PATROL_H, PATROL_V, WANDER, CIRCLE }

    public enum Chase { DIRECT, WEAVE, SPIRAL, DASH }

    private static final float IDLE_PACE = 0.5f;      // idle walking is half as fast as chasing
    private static final float DASH_START = 75f;      // DASH: this close to the player it stops creeping and winds up
    private static final float DASH_WINDUP = 0.45f;   // DASH: seconds standing still before the lunge (the warning)
    private static final float DASH_TIME = 0.34f;     // DASH: seconds the lunge lasts
    private static final float DASH_REST = 0.70f;     // DASH: seconds to catch its breath after a lunge
    private static final float DASH_SPEED = 3.6f;     // DASH: lunge speed, times the normal chase speed

    /** Where it wants to go in this frame (pixels). Set by idle() and chase(). */
    public float moveX, moveY;

    private final Idle idle;
    private final Chase chase;
    private final float homeX, homeY;   // the spot it guards
    private final float range;          // patrol distance / circle radius / how far it may wander (pixels)
    private final Random rng;

    private float lastX, lastY;         // where it was when it last asked for a move

    // PATROL
    private float dir;                  // +1 or -1 along the patrol line
    // WANDER
    private float wanderTimer;
    private float wanderX, wanderY;
    // CIRCLE
    private float angle;
    private float orient;               // +1 or -1: which way round the circle
    // CHASE
    private float clock;                // seconds spent chasing (drives the weave)
    private final float side;           // +1 or -1: which way it curls (SPIRAL)
    private int dashPhase;              // 0 creep, 1 wind-up, 2 lunge, 3 rest
    private float dashTimer;
    private float dashX, dashY;         // direction of the lunge

    public SmallEnemyBrain(Idle idle, Chase chase, float homeX, float homeY, float range, long seed) {
        this.idle = idle;
        this.chase = chase;
        this.homeX = homeX;
        this.homeY = homeY;
        this.range = Math.max(4f, range);
        this.rng = new Random(seed);
        this.dir = rng.nextBoolean() ? 1f : -1f;
        this.orient = rng.nextBoolean() ? 1f : -1f;
        this.side = rng.nextBoolean() ? 1f : -1f;
        this.angle = rng.nextFloat() * (float) (Math.PI * 2.0);
        this.lastX = homeX;
        this.lastY = homeY;
    }

    public Idle getIdle() {
        return idle;
    }

    public Chase getChase() {
        return chase;
    }

    // ------------------------------------------------------------------ idle

    /**
     * One frame of idle behaviour.
     * x / y = where the creature is now; speed = its chase speed in pixels per second.
     */
    public void idle(float dt, float x, float y, float speed) {
        lastX = x;
        lastY = y;
        moveX = 0f;
        moveY = 0f;
        float v = speed * IDLE_PACE;          // pixels per second while idle
        switch (idle) {
            case PATROL_H:
                if (x > homeX + range) dir = -1f;
                else if (x < homeX - range) dir = 1f;
                moveX = dir * v * dt;
                break;
            case PATROL_V:
                if (y > homeY + range) dir = -1f;
                else if (y < homeY - range) dir = 1f;
                moveY = dir * v * dt;
                break;
            case WANDER:
                wander(dt, x, y, v);
                break;
            default:
                circle(dt, x, y, v);
                break;
        }
    }

    private void wander(float dt, float x, float y, float v) {
        wanderTimer -= dt;
        float fromHome = (float) Math.hypot(x - homeX, y - homeY);
        if (wanderTimer <= 0f) {
            wanderTimer = 1.2f + rng.nextFloat() * 1.8f;
            if (fromHome > range) {                       // too far from home: walk back
                wanderX = (homeX - x) / fromHome;
                wanderY = (homeY - y) / fromHome;
            } else if (rng.nextInt(4) == 0) {             // sometimes it just stands and looks around
                wanderX = 0f;
                wanderY = 0f;
            } else {
                double a = rng.nextDouble() * Math.PI * 2.0;
                wanderX = (float) Math.cos(a);
                wanderY = (float) Math.sin(a);
            }
        }
        if (fromHome > range * 1.25f) {                    // strayed too far before the timer ran out
            wanderX = (homeX - x) / fromHome;
            wanderY = (homeY - y) / fromHome;
        }
        moveX = wanderX * v * dt;
        moveY = wanderY * v * dt;
    }

    private void circle(float dt, float x, float y, float v) {
        angle += orient * (v / range) * dt;
        float tx = homeX + (float) Math.cos(angle) * range;
        float ty = homeY + (float) Math.sin(angle) * range;
        float dx = tx - x;
        float dy = ty - y;
        float d = (float) Math.hypot(dx, dy);
        if (d > range * 0.5f + 40f) {                      // it fell behind (it was blocked): carry on from where it is
            angle = (float) Math.atan2(y - homeY, x - homeX);
            tx = homeX + (float) Math.cos(angle) * range;
            ty = homeY + (float) Math.sin(angle) * range;
            dx = tx - x;
            dy = ty - y;
            d = (float) Math.hypot(dx, dy);
        }
        float maxStep = v * dt * 1.6f;                     // it may catch up a little faster than the target moves
        if (d > maxStep) {
            dx *= maxStep / d;
            dy *= maxStep / d;
        }
        moveX = dx;
        moveY = dy;
    }

    // ------------------------------------------------------------------ chase

    /**
     * One frame of chasing.
     * x / y = the creature, px / py = the player, dist = distance between them,
     * speed = chase speed in pixels per second.
     */
    public void chase(float dt, float x, float y, float px, float py, float dist, float speed) {
        lastX = x;
        lastY = y;
        moveX = 0f;
        moveY = 0f;
        clock += dt;
        if (dist < 0.001f) return;
        float ux = (px - x) / dist;      // towards the player
        float uy = (py - y) / dist;
        float vx = -uy;                  // sideways (at a right angle)
        float vy = ux;
        float step = speed * dt;
        switch (chase) {
            case WEAVE: {
                float sway = (float) Math.sin(clock * 7f) * 0.9f;
                go(ux + vx * sway, uy + vy * sway, step);
                break;
            }
            case SPIRAL:
                if (dist > 90f) {
                    go(ux * 0.75f + vx * side * 0.65f, uy * 0.75f + vy * side * 0.65f, step);
                } else {
                    go(ux, uy, step);    // the last stretch is straight
                }
                break;
            case DASH:
                dash(dt, ux, uy, dist, step);
                break;
            default:
                go(ux, uy, step);
                break;
        }
    }

    private void dash(float dt, float ux, float uy, float dist, float step) {
        switch (dashPhase) {
            case 0:                                   // creep closer
                go(ux, uy, step * 0.8f);
                if (dist < DASH_START) {
                    dashPhase = 1;
                    dashTimer = DASH_WINDUP;
                }
                break;
            case 1:                                   // freeze: the warning
                dashTimer -= dt;
                if (dashTimer <= 0f) {
                    dashPhase = 2;
                    dashTimer = DASH_TIME;
                    dashX = ux;                       // the lunge goes where the player WAS: you can dodge it
                    dashY = uy;
                }
                break;
            case 2:                                   // lunge in a straight line
                go(dashX, dashY, step * DASH_SPEED);
                dashTimer -= dt;
                if (dashTimer <= 0f) {
                    dashPhase = 3;
                    dashTimer = DASH_REST;
                }
                break;
            default:                                  // catch its breath
                dashTimer -= dt;
                if (dashTimer <= 0f) dashPhase = 0;
                break;
        }
    }

    /** Moves in direction (dx, dy) (made length 1 first) by "step" pixels. */
    private void go(float dx, float dy, float step) {
        float len = (float) Math.hypot(dx, dy);
        if (len < 0.0001f) return;
        moveX = dx / len * step;
        moveY = dy / len * step;
    }

    /** True while a DASH creature stands still before its lunge. GameScreen shows a "!" then. */
    public boolean isWindingUp() {
        return chase == Chase.DASH && dashPhase == 1;
    }

    // ------------------------------------------------------------------ events from GameScreen

    /** Call when the move it asked for could not be made at all (a wall is in the way). */
    public void blocked() {
        if (dashPhase == 2) {                         // the lunge hit a wall
            dashPhase = 3;
            dashTimer = DASH_REST;
        }
        switch (idle) {
            case PATROL_H:
            case PATROL_V:
                dir = -dir;                           // turn around
                break;
            case WANDER:
                wanderTimer = 0f;                     // pick a new direction next frame
                break;
            default:
                orient = -orient;                     // walk round the circle the other way
                angle = (float) Math.atan2(lastY - homeY, lastX - homeX);
                break;
        }
    }

    /** Call when it loses the player and goes back to idle. */
    public void calm() {
        dashPhase = 0;
        dashTimer = 0f;
    }
}
