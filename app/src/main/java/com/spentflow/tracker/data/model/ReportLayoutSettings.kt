package com.spentflow.tracker.data.model

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class PdfPaperSize(val label: String, val portraitWidth: Int, val portraitHeight: Int) {
    A4("A4 (595×842)", 595, 842),
    LETTER("US Letter (612×792)", 612, 792);

    companion object {
        fun fromString(value: String?): PdfPaperSize =
            entries.find { it.name.equals(value, ignoreCase = true) } ?: A4
    }
}

enum class PdfOrientation(val label: String) {
    PORTRAIT("Portrait"),
    LANDSCAPE("Landscape");

    companion object {
        fun fromString(value: String?): PdfOrientation =
            entries.find { it.name.equals(value, ignoreCase = true) } ?: PORTRAIT
    }
}

enum class PdfGroupingMode(val label: String) {
    CHRONOLOGICAL("Chronological"),
    CATEGORY("Group by Category"),
    PAYMENT_METHOD("Group by Payment");

    companion object {
        fun fromString(value: String?): PdfGroupingMode =
            entries.find { it.name.equals(value, ignoreCase = true) } ?: CHRONOLOGICAL
    }
}

enum class ReceiptAppendixLayout(val label: String, val itemsPerPage: Int) {
    ONE_FULL_PAGE("1 / Page", 1),
    TWO_PER_PAGE("2 / Page", 2),
    FOUR_GRID("4 Grid", 4),
    NONE("No Receipts", 0);

    companion object {
        fun fromString(value: String?): ReceiptAppendixLayout =
            entries.find { it.name.equals(value, ignoreCase = true) } ?: TWO_PER_PAGE
    }
}

enum class PdfColorTheme(
    val label: String,
    val primaryBannerHex: String,
    val summaryBgHex: String,
    val summaryTextHex: String,
    val groupHeaderBgHex: String
) {
    EMERALD("Emerald", "#0F172A", "#ECFDF5", "#047857", "#F0FDF4"),
    NAVY("Corporate Navy", "#1E3A5F", "#EFF6FF", "#1D4ED8", "#F0F9FF"),
    SLATE("Monochrome Slate", "#27272A", "#F4F4F5", "#27272A", "#F8FAFC"),
    ROYAL("Royal Purple", "#3B0764", "#F5F3FF", "#6D28D9", "#FAF5FF");

    companion object {
        fun fromString(value: String?): PdfColorTheme =
            entries.find { it.name.equals(value, ignoreCase = true) } ?: EMERALD
    }
}

data class ReportLayoutSettings(
    val submitterName: String = "",
    val companyName: String = "",
    val paperSize: PdfPaperSize = PdfPaperSize.A4,
    val orientation: PdfOrientation = PdfOrientation.PORTRAIT,
    val groupingMode: PdfGroupingMode = PdfGroupingMode.CHRONOLOGICAL,
    val receiptLayout: ReceiptAppendixLayout = ReceiptAppendixLayout.TWO_PER_PAGE,
    val colorTheme: PdfColorTheme = PdfColorTheme.EMERALD,
    val includeSignatureBlock: Boolean = true
) {
    val pageWidth: Int
        get() = if (orientation == PdfOrientation.PORTRAIT) paperSize.portraitWidth else paperSize.portraitHeight

    val pageHeight: Int
        get() = if (orientation == PdfOrientation.PORTRAIT) paperSize.portraitHeight else paperSize.portraitWidth
}

object ReportSettingsStore {
    private const val PREFS_NAME = "spentflow_prefs"
    private const val KEY_SUBMITTER_NAME = "report_submitter_name"
    private const val KEY_COMPANY_NAME = "report_company_name"
    private const val KEY_PAPER_SIZE = "report_paper_size"
    private const val KEY_ORIENTATION = "report_orientation"
    private const val KEY_GROUPING_MODE = "report_grouping_mode"
    private const val KEY_RECEIPT_LAYOUT = "report_receipt_layout"
    private const val KEY_COLOR_THEME = "report_color_theme"
    private const val KEY_INCLUDE_SIGNATURE = "report_include_signature"

    private val _settingsFlow = MutableStateFlow(ReportLayoutSettings())
    val settingsFlow: StateFlow<ReportLayoutSettings> = _settingsFlow.asStateFlow()

    fun load(context: Context): ReportLayoutSettings {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val rawSubmitter = prefs.getString(KEY_SUBMITTER_NAME, "")?.trim().orEmpty()
        val rawCompany = prefs.getString(KEY_COMPANY_NAME, "")?.trim().orEmpty()
        val loaded = ReportLayoutSettings(
            submitterName = if (rawSubmitter == "John Doe") "" else rawSubmitter,
            companyName = if (rawCompany == "SpentFlow Corporate") "" else rawCompany,
            paperSize = PdfPaperSize.fromString(prefs.getString(KEY_PAPER_SIZE, PdfPaperSize.A4.name)),
            orientation = PdfOrientation.fromString(prefs.getString(KEY_ORIENTATION, PdfOrientation.PORTRAIT.name)),
            groupingMode = PdfGroupingMode.fromString(prefs.getString(KEY_GROUPING_MODE, PdfGroupingMode.CHRONOLOGICAL.name)),
            receiptLayout = ReceiptAppendixLayout.fromString(prefs.getString(KEY_RECEIPT_LAYOUT, ReceiptAppendixLayout.TWO_PER_PAGE.name)),
            colorTheme = PdfColorTheme.fromString(prefs.getString(KEY_COLOR_THEME, PdfColorTheme.EMERALD.name)),
            includeSignatureBlock = prefs.getBoolean(KEY_INCLUDE_SIGNATURE, true)
        )
        _settingsFlow.value = loaded
        return loaded
    }

    fun save(context: Context, settings: ReportLayoutSettings) {
        val normalized = settings.copy(
            submitterName = settings.submitterName.trim(),
            companyName = settings.companyName.trim()
        )
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit {
            putString(KEY_SUBMITTER_NAME, normalized.submitterName)
            putString(KEY_COMPANY_NAME, normalized.companyName)
            putString(KEY_PAPER_SIZE, normalized.paperSize.name)
            putString(KEY_ORIENTATION, normalized.orientation.name)
            putString(KEY_GROUPING_MODE, normalized.groupingMode.name)
            putString(KEY_RECEIPT_LAYOUT, normalized.receiptLayout.name)
            putString(KEY_COLOR_THEME, normalized.colorTheme.name)
            putBoolean(KEY_INCLUDE_SIGNATURE, normalized.includeSignatureBlock)
        }
        _settingsFlow.value = normalized
    }
}
