package com.spentflow.tracker.data.model

import android.content.Context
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
    CHRONOLOGICAL("Chronological (Date)"),
    CATEGORY("By Category + Subtotals"),
    PAYMENT_METHOD("By Payment Method + Subtotals");

    companion object {
        fun fromString(value: String?): PdfGroupingMode =
            entries.find { it.name.equals(value, ignoreCase = true) } ?: CHRONOLOGICAL
    }
}

enum class ReceiptAppendixLayout(val label: String, val itemsPerPage: Int) {
    TWO_PER_PAGE("Standard (2 per page)", 2),
    FOUR_GRID("Compact Grid (4 per page)", 4),
    ONE_FULL_PAGE("Full Page (1 per page)", 1),
    NONE("Summary Only (No Receipts)", 0);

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
    EMERALD("Emerald Brand", "#064E3B", "#ECFDF5", "#065F46", "#D1FAE5"),
    CORPORATE_SLATE("Corporate Navy/Slate", "#1E293B", "#F1F5F9", "#0F172A", "#E2E8F0"),
    MONOCHROME("Monochrome (B&W Print)", "#111827", "#F3F4F6", "#111827", "#E5E7EB");

    companion object {
        fun fromString(value: String?): PdfColorTheme =
            entries.find { it.name.equals(value, ignoreCase = true) } ?: EMERALD
    }
}

data class ReportLayoutSettings(
    val submitterName: String = "John Doe",
    val companyName: String = "SpentFlow Corporate",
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
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val loaded = ReportLayoutSettings(
            submitterName = prefs.getString(KEY_SUBMITTER_NAME, "John Doe")?.takeIf { it.isNotBlank() } ?: "John Doe",
            companyName = prefs.getString(KEY_COMPANY_NAME, "SpentFlow Corporate") ?: "SpentFlow Corporate",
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
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_SUBMITTER_NAME, settings.submitterName.ifBlank { "John Doe" })
            .putString(KEY_COMPANY_NAME, settings.companyName)
            .putString(KEY_PAPER_SIZE, settings.paperSize.name)
            .putString(KEY_ORIENTATION, settings.orientation.name)
            .putString(KEY_GROUPING_MODE, settings.groupingMode.name)
            .putString(KEY_RECEIPT_LAYOUT, settings.receiptLayout.name)
            .putString(KEY_COLOR_THEME, settings.colorTheme.name)
            .putBoolean(KEY_INCLUDE_SIGNATURE, settings.includeSignatureBlock)
            .apply()
        _settingsFlow.value = settings
    }
}
