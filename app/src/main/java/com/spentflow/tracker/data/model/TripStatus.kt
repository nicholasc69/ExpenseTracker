package com.spentflow.tracker.data.model

enum class TripStatus(val label: String) {
    UPCOMING("Upcoming"),
    ACTIVE("Active"),
    COMPLETED("Completed");

    companion object {
        fun fromString(status: String?): TripStatus {
            return entries.find { it.name.equals(status, ignoreCase = true) } ?: ACTIVE
        }
    }
}
