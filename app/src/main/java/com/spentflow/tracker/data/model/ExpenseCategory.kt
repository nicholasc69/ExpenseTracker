package com.spentflow.tracker.data.model

/**
 * Predefined spending categories for classifying expenses.
 *
 * @property displayName Human-readable category label displayed in the UI and exports.
 * @property iconName Material icon identifier associated with this category.
 */
enum class ExpenseCategory(val displayName: String, val iconName: String) {
    /** Meals, restaurants, groceries, and coffee. */
    FOOD_DINING("Food & Dining", "Restaurant"),

    /** Flights, trains, taxis, rideshares, and public transit. */
    TRAVEL("Travel & Transport", "Flight"),

    /** Hotels, rentals, and overnight accommodations. */
    LODGING("Lodging & Hotel", "Hotel"),

    /** Stationery, equipment, and workplace supplies. */
    OFFICE_SUPPLIES("Office Supplies", "Work"),

    /** Phone, internet, electricity, and recurring utility bills. */
    UTILITIES("Utilities & Bills", "Receipt"),

    /** SaaS subscriptions, software licenses, and cloud services. */
    SOFTWARE_SERVICES("Software & Subscriptions", "Computer"),

    /** Client entertainment, events, and recreation. */
    ENTERTAINMENT("Entertainment", "Movie"),

    /** Fuel, EV charging, parking, and mileage reimbursements. */
    MILEAGE("Mileage & Gas", "DirectionsCar"),

    /** Fallback category for miscellaneous or uncategorized expenses. */
    OTHER("Other / General", "Category");

    companion object {
        private val lookup: Map<String, ExpenseCategory> = buildMap {
            for (item in ExpenseCategory.entries) {
                put(item.name.uppercase(), item)
                put(item.displayName.uppercase(), item)
            }
        }

        /**
         * Resolves an [ExpenseCategory] from either its enum constant name or [displayName],
         * ignoring surrounding whitespace and case.
         *
         * @param name Serialized category name or display label, possibly `null` or blank.
         * @return The matching [ExpenseCategory], or [OTHER] if blank or unrecognized.
         */
        fun fromString(name: String?): ExpenseCategory {
            if (name.isNullOrBlank()) return OTHER
            return lookup[name.trim().uppercase()] ?: OTHER
        }
    }
}
