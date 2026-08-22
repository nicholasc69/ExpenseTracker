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
        fun fromString(name: String?): ExpenseCategory {
            return entries.find { it.name.equals(name, ignoreCase = true) || it.displayName.equals(name, ignoreCase = true) } ?: OTHER
        }
    }
}
