package com.spentflow.tracker.data.model

/**
 * Lifecycle status of a travel [Trip].
 *
 * @property label Human-readable status label displayed in the UI.
 */
enum class TripStatus(val label: String) {
    /** Scheduled trip that has not yet started. */
    UPCOMING("Upcoming"),

    /** Ongoing or currently active trip. */
    ACTIVE("Active"),

    /** Concluded trip archived as finished. */
    COMPLETED("Completed");

    companion object {
        /**
         * Resolves a [TripStatus] from its enum constant name (case-insensitive), falling back to [ACTIVE].
         *
         * @param status Serialized status name, or `null`.
         * @return Matching [TripStatus], or [ACTIVE] if unrecognized.
         */
        fun fromString(status: String?): TripStatus {
            return entries.find { it.name.equals(status, ignoreCase = true) } ?: ACTIVE
        }
    }
}
