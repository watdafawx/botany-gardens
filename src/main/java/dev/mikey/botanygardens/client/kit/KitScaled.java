package dev.mikey.botanygardens.client.kit;

/**
 * A screen with its own GUI scale, independent of the game's. {@link KitScale} swaps the window's scale while such a
 * screen is open (and puts the game's back on the way out), using this binding.
 */
public interface KitScaled {
    KitScaleBinding scaleBinding();
}
