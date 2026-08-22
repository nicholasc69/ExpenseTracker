package com.spentflow.tracker.data.model

enum class ReportStatus(val label: String) {
    SAVED("Saved");

    companion object {
        fun fromString(status: String?): ReportStatus {
            return SAVED
        }
    }
}
