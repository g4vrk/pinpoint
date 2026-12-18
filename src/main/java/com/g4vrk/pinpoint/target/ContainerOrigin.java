package com.g4vrk.pinpoint.target;

/**
 * Origin of the current vanilla container layout, including recipe-book offsets.
 */
public interface ContainerOrigin {

    /**
     * Returns the left edge in GUI units.
     */
    int pinpointLeft();

    /**
     * Returns the top edge in GUI units.
     */
    int pinpointTop();

}
