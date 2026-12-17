package com.spentflow.tracker.data.model

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Supported PDF page sizes measured in PostScript points (1/72 inch) in portrait orientation.
 *
 * @property label Human-readable paper size label including point dimensions.
 * @property portraitWidth Page width in points when oriented in portrait.
 * @property portraitHeight Page height in points when oriented in portrait.
 */
enum class PdfPaperSize(val label: String, val portraitWidth: Int, val portraitHeight: Int) {
    /** ISO A4 paper size (595 × 842 pt). */
    A4("A4 (595×842)", 595, 842),

    /** North American US Letter paper size (612 × 792 pt). */
    LETTER("US Letter (612×792)", 612, 792);

    companion object {
        /**
         * Parses a [PdfPaperSize] from its enum name (case-insensitive), falling back to [A4].
         *
         * @param value Serialized paper size name, or `null`.
         * @return Matching [PdfPaperSize], or [A4] if unrecognized.
         */
        fun fromString(value: String?): PdfPaperSize =
            entries.find { it.name.equals(value, ignoreCase = true) } ?: A4
    }
}

/**
 * Supported page orientations for exported PDF expense reports.
 *
 * @property label Human-readable orientation label.
 */
enum class PdfOrientation(val label: String) {
    /** Vertical page layout (height greater than width). */
    PORTRAIT("Portrait"),

    /** Horizontal page layout (width greater than height). */
    LANDSCAPE("Landscape");

    companion object {
        /**
         * Parses a [PdfOrientation] from its enum name (case-insensitive), falling back to [PORTRAIT].
         *
         * @param value Serialized orientation name, or `null`.
         * @return Matching [PdfOrientation], or [PORTRAIT] if unrecognized.
         */
        fun fromString(value: String?): PdfOrientation =
            entries.find { it.name.equals(value, ignoreCase = true) } ?: PORTRAIT
    }
}

/**
 * Ordering and section-grouping strategy for expense line items in exported PDF reports.
 *
 * @property label Human-readable grouping mode label.
 */
enum class PdfGroupingMode(val label: String) {
    /** Flat chronological listing without category or payment sub-groups. */
    CHRONOLOGICAL("Chronological"),

    /** Grouped into sections by [ExpenseCategory] with per-category subtotals. */
    CATEGORY("Group by Category"),

    /** Grouped into sections by [PaymentMethod] with per-method subtotals. */
    PAYMENT_METHOD("Group by Payment");

    companion object {
        /**
         * Parses a [PdfGroupingMode] from its enum name (case-insensitive), falling back to [CHRONOLOGICAL].
         *
         * @param value Serialized grouping mode name, or `null`.
         * @return Matching [PdfGroupingMode], or [CHRONOLOGICAL] if unrecognized.
         */
        fun fromString(value: String?): PdfGroupingMode =
            entries.find { it.name.equals(value, ignoreCase = true) } ?: CHRONOLOGICAL
    }
}

/**
 * Layout density for the receipt image appendix pages appended to exported PDF reports.
 *
 * @property label Human-readable layout label.
 * @property itemsPerPage Maximum number of receipt images rendered per appendix page (`0` omits receipts).
 */
enum class ReceiptAppendixLayout(val label: String, val itemsPerPage: Int) {
    /** Renders one full-size receipt image per appendix page. */
    ONE_FULL_PAGE("1 / Page", 1),

    /** Renders two receipt images per appendix page. */
    TWO_PER_PAGE("2 / Page", 2),

    /** Renders up to four receipt images in a 2×2 grid per appendix page. */
    FOUR_GRID("4 Grid", 4),

    /** Omits receipt images from the exported PDF entirely. */
    NONE("No Receipts", 0);

    companion object {
        /**
         * Parses a [ReceiptAppendixLayout] from its enum name (case-insensitive), falling back to [TWO_PER_PAGE].
         *
         * @param value Serialized receipt layout name, or `null`.
         * @return Matching [ReceiptAppendixLayout], or [TWO_PER_PAGE] if unrecognized.
         */
        fun fromString(value: String?): ReceiptAppendixLayout =
            entries.find { it.name.equals(value, ignoreCase = true) } ?: TWO_PER_PAGE
    }
}

/**
 * Visual color palette applied to PDF report banners, summary callouts, and group headers.
 *
 * @property label Human-readable theme name.
 * @property primaryBannerHex Hex color (`#RRGGBB`) for the top report header banner.
 * @property summaryBgHex Hex background color (`#RRGGBB`) for summary boxes.
 * @property summaryTextHex Hex accent/text color (`#RRGGBB`) for summary highlights.
 * @property groupHeaderBgHex Hex background color (`#RRGGBB`) for grouped section headers.
 */
enum class PdfColorTheme(
    val label: String,
    val primaryBannerHex: String,
    val summaryBgHex: String,
    val summaryTextHex: String,
    val groupHeaderBgHex: String
) {
    /** Dark slate banner paired with emerald green accents. */
    EMERALD("Emerald", "#0F172A", "#ECFDF5", "#047857", "#F0FDF4"),

    /** Deep corporate navy banner paired with blue accents. */
    NAVY("Corporate Navy", "#1E3A5F", "#EFF6FF", "#1D4ED8", "#F0F9FF"),

    /** Neutral monochrome zinc/slate palette. */
    SLATE("Monochrome Slate", "#27272A", "#F4F4F5", "#27272A", "#F8FAFC"),

    /** Deep purple banner paired with violet accents. */
    ROYAL("Royal Purple", "#3B0764", "#F5F3FF", "#6D28D9", "#FAF5FF");

    companion object {
        /**
         * Parses a [PdfColorTheme] from its enum name (case-insensitive), falling back to [EMERALD].
         *
         * @param value Serialized color theme name, or `null`.
         * @return Matching [PdfColorTheme], or [EMERALD] if unrecognized.
         */
        fun fromString(value: String?): PdfColorTheme =
            entries.find { it.name.equals(value, ignoreCase = true) } ?: EMERALD
    }
}

/**
 * User-configurable layout, branding, and formatting options for PDF expense report exports.
 *
 * @property submitterName Default submitter name printed on reports and applied to newly created reports.
 * @property companyName Optional company or organization name printed in the report header.
 * @property paperSize Target paper size for generated PDF pages.
 * @property orientation Page orientation (portrait or landscape).
 * @property groupingMode Grouping and sorting mode for expense rows in the PDF.
 * @property receiptLayout Density layout for the receipt image appendix.
 * @property colorTheme Color palette applied to PDF styling elements.
 * @property includeSignatureBlock Whether to append a submitter/approver signature section at the end.
 */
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
    /** Effective page width in PostScript points after accounting for [orientation]. */
    val pageWidth: Int
        get() = if (orientation == PdfOrientation.PORTRAIT) paperSize.portraitWidth else paperSize.portraitHeight

    /** Effective page height in PostScript points after accounting for [orientation]. */
    val pageHeight: Int
        get() = if (orientation == PdfOrientation.PORTRAIT) paperSize.portraitHeight else paperSize.portraitWidth
}

/**
 * SharedPreferences-backed singleton store for persisting and observing [ReportLayoutSettings].
 */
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

    /** Reactive [StateFlow] emitting the latest loaded or saved [ReportLayoutSettings]. */
    val settingsFlow: StateFlow<ReportLayoutSettings> = _settingsFlow.asStateFlow()

    /**
     * Loads persisted [ReportLayoutSettings] from private `SharedPreferences` and updates [settingsFlow].
     *
     * Clears legacy placeholder defaults (`"John Doe"` and `"SpentFlow Corporate"`) to empty strings.
     *
     * @param context Any Android [Context]; its application context is used for preference access.
     * @return The hydrated [ReportLayoutSettings].
     */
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

    /**
     * Persists [settings] to private `SharedPreferences` after trimming string fields and updates [settingsFlow].
     *
     * @param context Any Android [Context]; its application context is used for preference access.
     * @param settings New [ReportLayoutSettings] configuration to save.
     */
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
