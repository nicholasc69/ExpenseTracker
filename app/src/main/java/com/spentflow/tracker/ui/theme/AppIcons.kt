package com.spentflow.tracker.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Lightweight, lazily cached Material 24dp [ImageVector] catalog containing only the extended
 * icons used by SpentFlow.
 *
 * Replaces `androidx.compose.material:material-icons-extended` (~35 MB / 15,000+ classes) so
 * debug compilation, D8 dexing, and APK packaging stay fast while keeping core icons in
 * `material-icons-core`.
 */
object AppIcons {

    private fun materialVector(
        name: String,
        autoMirror: Boolean = false,
        vararg paths: String
    ): ImageVector {
        val builder = ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
            autoMirror = autoMirror
        )
        for (pathData in paths) {
            builder.addPath(
                pathData = PathParser().parsePathString(pathData).toNodes(),
                pathFillType = PathFillType.NonZero,
                fill = SolidColor(Color.Black),
                fillAlpha = 1f,
                stroke = null,
                strokeAlpha = 1f,
                strokeLineWidth = 1f,
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Bevel,
                strokeLineMiter = 1f
            )
        }
        return builder.build()
    }

    val AddAPhoto: ImageVector by lazy {
        materialVector(
            "AddAPhoto",
            paths = arrayOf(
                "M3,4V1h2v3h3v2H5v3H3V6H0V4H3zM6,10V7h3V4h7l1.83,2H21c1.1,0 2,0.9 2,2v12c0,1.1 -0.9,2 -2,2H5c-1.1,0 -2,-0.9 -2,-2V10H6zM13,19c2.76,0 5,-2.24 5,-5s-2.24,-5 -5,-5 -5,2.24 -5,5 2.24,5 5,5zM9.8,14c0,1.77 1.43,3.2 3.2,3.2s3.2,-1.43 3.2,-3.2 -1.43,-3.2 -3.2,-3.2 -3.2,1.43 -3.2,3.2z"
            )
        )
    }

    val Analytics: ImageVector by lazy {
        materialVector(
            "Analytics",
            paths = arrayOf(
                "M19,3H5C3.9,3 3,3.9 3,5v14c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2V5C21,3.9 20.1,3 19,3zM9,17H7v-5h2V17zM13,17h-2v-3h2V17zM13,12h-2v-2h2V12zM17,17h-2V7h2V17z"
            )
        )
    }

    val AnalyticsOutlined: ImageVector by lazy {
        materialVector(
            "AnalyticsOutlined",
            paths = arrayOf(
                "M19,3H5C3.9,3 3,3.9 3,5v14c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2V5C21,3.9 20.1,3 19,3zM19,19H5V5h14V19z",
                "M7,12h2v5h-2z",
                "M15,7h2v10h-2z",
                "M11,14h2v3h-2z",
                "M11,10h2v2h-2z"
            )
        )
    }

    val AttachFile: ImageVector by lazy {
        materialVector(
            "AttachFile",
            paths = arrayOf(
                "M16.5,6v11.5c0,2.21 -1.79,4 -4,4s-4,-1.79 -4,-4V5c0,-1.38 1.12,-2.5 2.5,-2.5s2.5,1.12 2.5,2.5v10.5c0,0.55 -0.45,1 -1,1s-1,-0.45 -1,-1V6H10v9.5c0,1.38 1.12,2.5 2.5,2.5s2.5,-1.12 2.5,-2.5V5c0,-2.21 -1.79,-4 -4,-4S7,2.79 7,5v12.5c0,3.04 2.46,5.5 5.5,5.5s5.5,-2.46 5.5,-5.5V6H16.5z"
            )
        )
    }

    val AutoAwesome: ImageVector by lazy {
        materialVector(
            "AutoAwesome",
            paths = arrayOf(
                "M19,9l1.25,-2.75L23,5l-2.75,-1.25L19,1l-1.25,2.75L15,5l2.75,1.25L19,9zM11.5,9.5L9,4 6.5,9.5 1,12l5.5,2.5L9,20l2.5,-5.5L17,12 11.5,9.5zM19,15l-1.25,2.75L15,19l2.75,1.25L19,23l1.25,-2.75L23,19l-2.75,-1.25L19,15z"
            )
        )
    }

    val CalendarToday: ImageVector by lazy {
        materialVector(
            "CalendarToday",
            paths = arrayOf(
                "M20,3h-1V1h-2v2H7V1H5v2H4c-1.1,0 -2,0.9 -2,2v16c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V5c0,-1.1 -0.9,-2 -2,-2zM20,21H4V8h16v13z"
            )
        )
    }

    val Category: ImageVector by lazy {
        materialVector(
            "Category",
            paths = arrayOf(
                "M12,2l-5.5,9h11z",
                "M17.5,17.5m-4.5,0a4.5,4.5 0,1 1,9 0a4.5,4.5 0,1 1,-9 0",
                "M3,13.5h8v8H3z"
            )
        )
    }

    val ChevronLeft: ImageVector by lazy {
        materialVector(
            "ChevronLeft",
            paths = arrayOf("M15.41,7.41L14,6l-6,6 6,6 1.41,-1.41L10.83,12z")
        )
    }

    val ChevronRight: ImageVector by lazy {
        materialVector(
            "ChevronRight",
            paths = arrayOf("M10,6L8.59,7.41 13.17,12l-4.58,4.59L10,18l6,-6z")
        )
    }

    val CloudDownload: ImageVector by lazy {
        materialVector(
            "CloudDownload",
            paths = arrayOf(
                "M19.35,10.04C18.67,6.59 15.64,4 12,4 9.11,4 6.6,5.64 5.35,8.04 2.34,8.36 0,10.91 0,14c0,3.31 2.69,6 6,6h13c2.76,0 5,-2.24 5,-5 0,-2.64 -2.05,-4.78 -4.65,-4.96zM17,13l-5,5 -5,-5h3V9h4v4h3z"
            )
        )
    }

    val CloudUpload: ImageVector by lazy {
        materialVector(
            "CloudUpload",
            paths = arrayOf(
                "M19.35,10.04C18.67,6.59 15.64,4 12,4 9.11,4 6.6,5.64 5.35,8.04 2.34,8.36 0,10.91 0,14c0,3.31 2.69,6 6,6h13c2.76,0 5,-2.24 5,-5 0,-2.64 -2.05,-4.78 -4.65,-4.96zM14,13v4h-4v-4H7l5,-5 5,5h-3z"
            )
        )
    }

    val Computer: ImageVector by lazy {
        materialVector(
            "Computer",
            paths = arrayOf(
                "M20,18c1.1,0 1.99,-0.9 1.99,-2L22,6c0,-1.1 -0.9,-2 -2,-2H4c-1.1,0 -2,0.9 -2,2v10c0,1.1 0.9,2 2,2H0v2h24v-2h-4zM4,6h16v10H4V6z"
            )
        )
    }

    val Dashboard: ImageVector by lazy {
        materialVector(
            "Dashboard",
            paths = arrayOf("M3,13h8V3H3v10zM3,21h8v-6H3v6zM13,21h8V11h-8v10zM13,3v6h8V3h-8z")
        )
    }

    val DashboardOutlined: ImageVector by lazy {
        materialVector(
            "DashboardOutlined",
            paths = arrayOf(
                "M19,5v2h-4V5h4M9,5v6H5V5h4m10,8v6h-4v-6h4M9,17v2H5v-2h4M21,3h-8v6h8V3zM11,3H3v10h8V3zM21,11h-8v10h8V11zM11,15H3v6h8v-6z"
            )
        )
    }

    val DeleteSweep: ImageVector by lazy {
        materialVector(
            "DeleteSweep",
            paths = arrayOf(
                "M15,16h4v2h-4zM15,8h7v2h-7zM15,12h6v2h-6zM3,18c0,1.1 0.9,2 2,2h6c1.1,0 2,-0.9 2,-2V8H3v10zM14,5h-3l-1,-1H6L5,5H2v2h12V5z"
            )
        )
    }

    val Description: ImageVector by lazy {
        materialVector(
            "Description",
            paths = arrayOf(
                "M14,2H6c-1.1,0 -1.99,0.9 -1.99,2L4,20c0,1.1 0.89,2 1.99,2H18c1.1,0 2,-0.9 2,-2V8l-6,-6zM16,18H8v-2h8v2zM16,14H8v-2h8v2zM13,9V3.5L18.5,9H13z"
            )
        )
    }

    val DescriptionOutlined: ImageVector by lazy {
        materialVector(
            "DescriptionOutlined",
            paths = arrayOf(
                "M8,16h8v2H8zM8,12h8v2H8zM14,2H6c-1.1,0 -2,0.9 -2,2v16c0,1.1 0.89,2 1.99,2H18c1.1,0 2,-0.9 2,-2V8l-6,-6zM18,20H6V4h7v5h5v11z"
            )
        )
    }

    val DirectionsCar: ImageVector by lazy {
        materialVector(
            "DirectionsCar",
            paths = arrayOf(
                "M18.92,6.01C18.72,5.42 18.16,5 17.5,5h-11c-0.66,0 -1.21,0.42 -1.42,1.01L3,12v8c0,0.55 0.45,1 1,1h1c0.55,0 1,-0.45 1,-1v-1h12v1c0,0.55 0.45,1 1,1h1c0.55,0 1,-0.45 1,-1v-8l-2.08,-5.99zM6.5,16c-0.83,0 -1.5,-0.67 -1.5,-1.5S5.67,13 6.5,13s1.5,0.67 1.5,1.5S7.33,16 6.5,16zM17.5,16c-0.83,0 -1.5,-0.67 -1.5,-1.5s0.67,-1.5 1.5,-1.5 1.5,0.67 1.5,1.5 -0.67,1.5 -1.5,1.5zM5,11l1.5,-4.5h11L19,11H5z"
            )
        )
    }

    val DocumentScanner: ImageVector by lazy {
        materialVector(
            "DocumentScanner",
            paths = arrayOf(
                "M7,3H4v3H2V1h5V3zM22,6V1h-5v2h3v3H22zM7,21H4v-3H2v5h5V21zM20,18v3h-3v2h5v-5H20zM19,18c0,1.1 -0.9,2 -2,2H7c-1.1,0 -2,-0.9 -2,-2V6c0,-1.1 0.9,-2 2,-2h10c1.1,0 2,0.9 2,2V18zM15,8H9v2h6V8zM15,11H9v2h6V11zM15,14H9v2h6V14z"
            )
        )
    }

    val Flight: ImageVector by lazy {
        materialVector(
            "Flight",
            paths = arrayOf(
                "M21,16v-2l-8,-5V3.5c0,-0.83 -0.67,-1.5 -1.5,-1.5S10,2.67 10,3.5V9l-8,5v2l8,-2.5V19l-2,1.5V22l3.5,-1 3.5,1v-1.5L13,19v-5.5l8,2.5z"
            )
        )
    }

    val FlightTakeoff: ImageVector by lazy {
        materialVector(
            "FlightTakeoff",
            paths = arrayOf(
                "M2.5,19h19v2h-19v-2zM22.07,9.64c-0.21,-0.8 -1.04,-1.28 -1.84,-1.06L14.92,10l-6.9,-6.43 -1.93,0.51 4.14,7.17 -4.97,1.33 -1.97,-1.54 -1.45,0.39 1.82,3.16 0.77,1.33 1.6,-0.43 5.31,-1.42 4.35,-1.16L21,11.49c0.81,-0.23 1.28,-1.05 1.07,-1.85z"
            )
        )
    }

    val FlightTakeoffOutlined: ImageVector by lazy {
        materialVector(
            "FlightTakeoffOutlined",
            paths = arrayOf(
                "M2.5,19h19v2h-19v-2zM22.07,9.64c-0.21,-0.8 -1.04,-1.28 -1.84,-1.06L14.92,10l-6.9,-6.43 -1.93,0.51 4.14,7.17 -4.97,1.33 -1.97,-1.54 -1.45,0.39 2.59,4.49s7.12,-1.9 16.57,-4.43c0.81,-0.23 1.28,-1.05 1.07,-1.85z"
            )
        )
    }

    val Hotel: ImageVector by lazy {
        materialVector(
            "Hotel",
            paths = arrayOf(
                "M7,13c1.66,0 3,-1.34 3,-3S8.66,7 7,7s-3,1.34 -3,3 1.34,3 3,3zM19,7h-8v7H3V5H1v15h2v-3h18v3h2v-9c0,-2.21 -1.79,-4 -4,-4z"
            )
        )
    }

    val Key: ImageVector by lazy {
        materialVector(
            "Key",
            paths = arrayOf(
                "M21,10h-8.35C11.83,7.67 9.61,6 7,6c-3.31,0 -6,2.69 -6,6s2.69,6 6,6c2.61,0 4.83,-1.67 5.65,-4H13l2,2 2,-2 2,2 4,-4.04L21,10zM7,15c-1.65,0 -3,-1.35 -3,-3s1.35,-3 3,-3 3,1.35 3,3 -1.35,3 -3,3z"
            )
        )
    }

    val Movie: ImageVector by lazy {
        materialVector(
            "Movie",
            paths = arrayOf(
                "M18,4l2,4h-3l-2,-4h-2l2,4h-3l-2,-4H8l2,4H7L5,4H4c-1.1,0 -1.99,0.9 -1.99,2L2,18c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V4h-4z"
            )
        )
    }

    val Paid: ImageVector by lazy {
        materialVector(
            "Paid",
            paths = arrayOf(
                "M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM12.88,17.76V19h-1.75v-1.29c-0.74,-0.18 -2.39,-0.77 -3.02,-2.96l1.65,-0.67c0.06,0.22 0.58,2.09 2.4,2.09 0.93,0 1.98,-0.48 1.98,-1.61 0,-0.96 -0.7,-1.46 -2.28,-2.03 -1.1,-0.39 -3.35,-1.03 -3.35,-3.31 0,-0.1 0.01,-2.4 2.62,-2.96V5h1.75v1.24c1.84,0.32 2.51,1.79 2.66,2.23l-1.58,0.67c-0.11,-0.35 -0.59,-1.34 -1.9,-1.34 -0.7,0 -1.81,0.37 -1.81,1.39 0,0.95 0.86,1.31 2.64,1.9 2.4,0.83 3.01,2.05 3.01,3.45 0,2.63 -2.5,3.13 -3.02,3.22z"
            )
        )
    }

    val PhotoCamera: ImageVector by lazy {
        materialVector(
            "PhotoCamera",
            paths = arrayOf(
                "M12,12m-3.2,0a3.2,3.2 0,1 1,6.4 0a3.2,3.2 0,1 1,-6.4 0",
                "M9,2L7.17,4H4c-1.1,0 -2,0.9 -2,2v12c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V6c0,-1.1 -0.9,-2 -2,-2h-3.17L15,2H9zM12,17c-2.76,0 -5,-2.24 -5,-5s2.24,-5 5,-5 5,2.24 5,5 -2.24,5 -5,5z"
            )
        )
    }

    val PhotoLibrary: ImageVector by lazy {
        materialVector(
            "PhotoLibrary",
            paths = arrayOf(
                "M22,16V4c0,-1.1 -0.9,-2 -2,-2H8c-1.1,0 -2,0.9 -2,2v12c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2zM11,12l2.03,2.71L16,11l4,5H8l3,-4zM2,6v14c0,1.1 0.9,2 2,2h14v-2H4V6H2z"
            )
        )
    }

    val PictureAsPdf: ImageVector by lazy {
        materialVector(
            "PictureAsPdf",
            paths = arrayOf(
                "M20,2H8c-1.1,0 -2,0.9 -2,2v12c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2V4c0,-1.1 -0.9,-2 -2,-2zM11.5,9.5c0,0.83 -0.67,1.5 -1.5,1.5H9v2H7.5V7H10c0.83,0 1.5,0.67 1.5,1.5v1zM16.5,11.5c0,0.83 -0.67,1.5 -1.5,1.5h-2.5V7H15c0.83,0 1.5,0.67 1.5,1.5v3zM20.5,8.5H19v1h1.5V11H19v2h-1.5V7h3v1.5zM9,9.5h1v-1H9v1zM4,6H2v14c0,1.1 0.9,2 2,2h14v-2H4V6zM14,11.5h1v-3h-1v3z"
            )
        )
    }

    val Receipt: ImageVector by lazy {
        materialVector(
            "Receipt",
            paths = arrayOf(
                "M18,17H6v-2h12v2zM18,13H6v-2h12v2zM18,9H6V7h12v2zM3,22l1.5,-1.5L6,22l1.5,-1.5L9,22l1.5,-1.5L12,22l1.5,-1.5L15,22l1.5,-1.5L18,22l1.5,-1.5L21,22V2l-1.5,1.5L18,2l-1.5,1.5L15,2l-1.5,1.5L12,2l-1.5,1.5L9,2 7.5,3.5 6,2 4.5,3.5 3,2v20z"
            )
        )
    }

    val ReceiptOutlined: ImageVector by lazy {
        materialVector(
            "ReceiptOutlined",
            paths = arrayOf(
                "M19.5,3.5L18,2l-1.5,1.5L15,2l-1.5,1.5L12,2l-1.5,1.5L9,2 7.5,3.5 6,2 4.5,3.5 3,2v20l1.5,-1.5L6,22l1.5,-1.5L9,22l1.5,-1.5L12,22l1.5,-1.5L15,22l1.5,-1.5L18,22l1.5,-1.5L21,22V2l-1.5,1.5zM19,19.09H5V4.91h14v14.18zM6,15h12v2H6zM6,11h12v2H6zM6,7h12v2H6z"
            )
        )
    }

    val ReceiptLong: ImageVector by lazy {
        materialVector(
            "ReceiptLong",
            autoMirror = true,
            paths = arrayOf(
                "M19.5,3.5L18,2l-1.5,1.5L15,2l-1.5,1.5L12,2l-1.5,1.5L9,2 7.5,3.5 6,2v14H3v3c0,1.66 1.34,3 3,3h12c1.66,0 3,-1.34 3,-3V2l-1.5,1.5zM15,20H6c-0.55,0 -1,-0.45 -1,-1v-1h10v2zM19,19c0,0.55 -0.45,1 -1,1s-1,-0.45 -1,-1v-3H8V5h11v14z",
                "M9,7h6v2H9z",
                "M16,7h2v2h-2z",
                "M9,10h6v2H9z",
                "M16,10h2v2h-2z"
            )
        )
    }

    val Restaurant: ImageVector by lazy {
        materialVector(
            "Restaurant",
            paths = arrayOf(
                "M11,9H9V2H7v7H5V2H3v7c0,2.12 1.66,3.84 3.75,3.97V22h2.5v-9.03C11.34,12.84 13,11.12 13,9V2h-2v7zM16,6v8h2.5v8H21V2c-2.76,0 -5,2.24 -5,4z"
            )
        )
    }

    val SmartButton: ImageVector by lazy {
        materialVector(
            "SmartButton",
            paths = arrayOf(
                "M22,9v6c0,1.1 -0.9,2 -2,2h-1l0,-2h1V9H4v6h6v2H4c-1.1,0 -2,-0.9 -2,-2V9c0,-1.1 0.9,-2 2,-2h16C21.1,7 22,7.9 22,9zM14.5,19l1.09,-2.41L18,15.5l-2.41,-1.09L14.5,12l-1.09,2.41L11,15.5l2.41,1.09L14.5,19zM17,14l0.62,-1.38L19,12l-1.38,-0.62L17,10l-0.62,1.38L15,12l1.38,0.62L17,14z"
            )
        )
    }

    val TableView: ImageVector by lazy {
        materialVector(
            "TableView",
            paths = arrayOf(
                "M19,7H9C7.9,7 7,7.9 7,9v10c0,1.1 0.9,2 2,2h10c1.1,0 2,-0.9 2,-2V9C21,7.9 20.1,7 19,7zM19,9v2H9V9H19zM13,15v-2h2v2H13zM15,17v2h-2v-2H15zM11,15H9v-2h2V15zM17,13h2v2h-2V13zM9,17h2v2H9V17zM17,19v-2h2v2H17zM6,17H5c-1.1,0 -2,-0.9 -2,-2V5c0,-1.1 0.9,-2 2,-2h10c1.1,0 2,0.9 2,2v1h-2V5H5v10h1V17z"
            )
        )
    }

    val Tune: ImageVector by lazy {
        materialVector(
            "Tune",
            paths = arrayOf(
                "M3,17v2h6v-2H3zM3,5v2h10V5H3zM13,21v-2h8v-2h-8v-2h-2v6h2zM7,9v2H3v2h4v2h2V9H7zM21,13v-2H11v2h10zM15,9h2V7h4V5h-4V3h-2v6z"
            )
        )
    }

    val ViewAgenda: ImageVector by lazy {
        materialVector(
            "ViewAgenda",
            paths = arrayOf(
                "M19,13H5c-1.1,0 -2,0.9 -2,2v4c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2v-4c0,-1.1 -0.9,-2 -2,-2z",
                "M19,3H5C3.9,3 3,3.9 3,5v4c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2V5C21,3.9 20.1,3 19,3z"
            )
        )
    }

    val ViewHeadline: ImageVector by lazy {
        materialVector(
            "ViewHeadline",
            paths = arrayOf("M4,15h16v-2H4v2zM4,19h16v-2H4v2zM4,11h16V9H4v2zM4,5v2h16V5H4z")
        )
    }

    val Visibility: ImageVector by lazy {
        materialVector(
            "Visibility",
            paths = arrayOf(
                "M12,4.5C7,4.5 2.73,7.61 1,12c1.73,4.39 6,7.5 11,7.5s9.27,-3.11 11,-7.5c-1.73,-4.39 -6,-7.5 -11,-7.5zM12,17c-2.76,0 -5,-2.24 -5,-5s2.24,-5 5,-5 5,2.24 5,5 -2.24,5 -5,5zM12,9c-1.66,0 -3,1.34 -3,3s1.34,3 3,3 3,-1.34 3,-3 -1.34,-3 -3,-3z"
            )
        )
    }

    val VisibilityOff: ImageVector by lazy {
        materialVector(
            "VisibilityOff",
            paths = arrayOf(
                "M12,7c2.76,0 5,2.24 5,5 0,0.65 -0.13,1.26 -0.36,1.83l2.92,2.92c1.51,-1.26 2.7,-2.89 3.43,-4.75 -1.73,-4.39 -6,-7.5 -11,-7.5 -1.4,0 -2.74,0.25 -3.98,0.7l2.16,2.16C10.74,7.13 11.35,7 12,7zM2,4.27l2.28,2.28 0.46,0.46C3.08,8.3 1.78,10.02 1,12c1.73,4.39 6,7.5 11,7.5 1.55,0 3.03,-0.3 4.38,-0.84l0.42,0.42L19.73,22 21,20.73 3.27,3 2,4.27zM7.53,9.8l1.55,1.55c-0.05,0.21 -0.08,0.43 -0.08,0.65 0,1.66 1.34,3 3,3 0.22,0 0.44,-0.03 0.65,-0.08l1.55,1.55c-0.67,0.33 -1.41,0.53 -2.2,0.53 -2.76,0 -5,-2.24 -5,-5 0,-0.79 0.2,-1.53 0.53,-2.2zM11.84,9.02l3.15,3.15 0.02,-0.16c0,-1.66 -1.34,-3 -3,-3l-0.17,0.01z"
            )
        )
    }

    val Work: ImageVector by lazy {
        materialVector(
            "Work",
            paths = arrayOf(
                "M20,6h-4V4c0,-1.11 -0.89,-2 -2,-2h-4c-1.11,0 -2,0.89 -2,2v2H4c-1.11,0 -1.99,0.89 -1.99,2L2,19c0,1.11 0.89,2 2,2h16c1.11,0 2,-0.89 2,-2V8c0,-1.11 -0.89,-2 -2,-2zM14,6h-4V4h4v2z"
            )
        )
    }
}
