package com.dungeonbound.game.world;
import com.dungeonbound.game.screens.GameScreen;

/**
 * Helps the player slide into doorways, halls and bridges that are only one tile wide.
 *
 * The player's feet box is 9 pixels big and a tile is 16 pixels, so a one-tile passage leaves only a
 * 7 pixel gap to line up with. Without help it feels like the passage is blocked. When the player walks
 * into a wall and there is an opening just a few pixels to the side, slide() tells GameScreen how far to
 * glide along the wall so the player ends up in the opening.
 *
 * Pure Java (no libGDX): it only asks "can the player stand here?" through the Floor interface.
 */
public final class DoorwayAssist {
    private DoorwayAssist() { }

    /** Tells whether the player's feet can stand at a point. GameScreen answers it with its collision check. */
    public interface Floor {
        boolean canStand(float x, float y);
    }

    /** How far (pixels) off-centre an opening may be and still be found. */
    public static final float REACH = 8f;

    /**
     * The player pushed (moveX, moveY) against something and could not move.
     *
     * Walking sideways (moveY == 0)  -> the result is how far to slide in y.
     * Walking up or down (moveX == 0) -> the result is how far to slide in x.
     * 0 means there is no opening close by (or the player is moving diagonally, steering by hand).
     * The slide is never longer than one walking step, so the player glides at normal speed.
     */
    public static float slide(Floor floor, float x, float y, float moveX, float moveY) {
        boolean sideways = moveX != 0f && moveY == 0f;
        boolean vertical = moveY != 0f && moveX == 0f;
        if (!sideways && !vertical) return 0f;

        float pace = Math.max(1f, Math.abs(sideways ? moveX : moveY));
        for (int n = 1; n <= (int) REACH; n++) {          // the closest opening wins
            for (int sign = 1; sign >= -1; sign -= 2) {   // try +n, then -n
                float off = sign * n;
                boolean open = sideways
                    ? floor.canStand(x + moveX, y + off)
                    : floor.canStand(x + off, y + moveY);
                if (!open) continue;
                float shift = sign * Math.min(n, pace);
                boolean clear = sideways ? floor.canStand(x, y + shift) : floor.canStand(x + shift, y);
                return clear ? shift : 0f;
            }
        }
        return 0f;
    }
}
