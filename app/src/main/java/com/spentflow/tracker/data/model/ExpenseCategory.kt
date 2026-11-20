package com.spentflow.tracker.data.model

enum class ExpenseCategory(val displayName: String, val iconName: String) {
    FOOD_DINING("Food & Dining", "Restaurant"),
    TRAVEL("Travel & Transport", "Flight"),
    LODGING("Lodging & Hotel", "Hotel"),
    OFFICE_SUPPLIES("Office Supplies", "Work"),
    UTILITIES("Utilities & Bills", "Receipt"),
    SOFTWARE_SERVICES("Software & Subscriptions", "Computer"),
    ENTERTAINMENT("Entertainment", "Movie"),
    MILEAGE("Mileage & Gas", "DirectionsCar"),
    OTHER("Other / General", "Category");

    companion object {
        private val lookup: Map<String, ExpenseCategory> = buildMap {
            for (item in ExpenseCategory.entries) {
                put(item.name.uppercase(), item)
                put(item.displayName.uppercase(), item)
            }
        }

        fun fromString(name: String?): ExpenseCategory {
            if (name.isNullOrBlank()) return OTHER
            return lookup[name.trim().uppercase()] ?: OTHER
        }
    }
}
