package com.spentflow.tracker.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies that every custom [AppIcons] vector path parses cleanly into a non-empty 24x24 [androidx.compose.ui.graphics.vector.ImageVector].
 */
class AppIconsTest {

    @Test
    fun allAppIconsParseCleanlyWithoutErrors() {
        val allIcons = listOf(
            AppIcons.AddAPhoto,
            AppIcons.Analytics,
            AppIcons.AnalyticsOutlined,
            AppIcons.AttachFile,
            AppIcons.AutoAwesome,
            AppIcons.CalendarToday,
            AppIcons.Category,
            AppIcons.ChevronLeft,
            AppIcons.ChevronRight,
            AppIcons.CloudDownload,
            AppIcons.CloudUpload,
            AppIcons.Computer,
            AppIcons.Dashboard,
            AppIcons.DashboardOutlined,
            AppIcons.DeleteSweep,
            AppIcons.Description,
            AppIcons.DescriptionOutlined,
            AppIcons.DirectionsCar,
            AppIcons.DocumentScanner,
            AppIcons.Flight,
            AppIcons.FlightTakeoff,
            AppIcons.FlightTakeoffOutlined,
            AppIcons.Hotel,
            AppIcons.Key,
            AppIcons.Movie,
            AppIcons.Paid,
            AppIcons.PhotoCamera,
            AppIcons.PhotoLibrary,
            AppIcons.PictureAsPdf,
            AppIcons.Receipt,
            AppIcons.ReceiptOutlined,
            AppIcons.ReceiptLong,
            AppIcons.Restaurant,
            AppIcons.SmartButton,
            AppIcons.TableView,
            AppIcons.Tune,
            AppIcons.ViewAgenda,
            AppIcons.ViewHeadline,
            AppIcons.Visibility,
            AppIcons.VisibilityOff,
            AppIcons.Work
        )

        allIcons.forEach { icon ->
            assertEquals("Expected 24f viewportWidth for ${icon.name}", 24f, icon.viewportWidth, 0.001f)
            assertEquals("Expected 24f viewportHeight for ${icon.name}", 24f, icon.viewportHeight, 0.001f)
            assertTrue("Expected at least one path in ${icon.name}", icon.root.size > 0)
        }
    }
}
