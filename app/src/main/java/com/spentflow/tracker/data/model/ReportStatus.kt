package com.spentflow.tracker.data.model

/**
 * Lifecycle status of an expense [Report].
 *
 * @property label Human-readable status label displayed in the UI.
 */
enum class ReportStatus(val label: String) {
    /** Report saved locally and ready for editing or export. */
    SAVED("Saved");

    companion object {
        /**
         * Resolves a serialized status string into a [ReportStatus].
         *
         * Always returns [SAVED], normalizing any legacy persisted statuses (such as `"DRAFT"`).
         *
         * @param status Serialized status string, or `null`.
         * @return [SAVED].
         */
        fun fromString(status: String?): ReportStatus {
            return SAVED
        }
    }
}
