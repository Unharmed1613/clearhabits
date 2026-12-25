package eu.clearhabits.app.widget

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import android.os.Parcel
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import eu.clearhabits.app.R
import eu.clearhabits.app.core.WeekProgress
import eu.clearhabits.app.ui.theme.DarkColors
import eu.clearhabits.app.ui.theme.LightColors
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The widget as real views. The day is Tuesday, 22 December 2026. */
@RunWith(AndroidJUnit4::class)
class WidgetViewsTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val today = LocalDate.of(2026, 12, 22)

    private fun row(id: Long = 1, name: String = "Lesen", open: Boolean = true, week: WeekProgress? = null) =
        WidgetRow(id, name, "teal", "read", week, checked = !open, open)

    private fun context(night: Boolean = false, fontScale: Float = 1f): Context {
        val config = Configuration(instrumentation.targetContext.resources.configuration)
        config.setLocales(LocaleList(Locale.GERMANY))
        config.fontScale = fontScale
        config.uiMode = config.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv() or
            if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
        return instrumentation.targetContext.createConfigurationContext(config)
    }

    private fun draw(context: Context, height: Int, width: Int = 220, views: () -> RemoteViews): View {
        lateinit var view: View
        instrumentation.runOnMainSync {
            view = views().apply(context, FrameLayout(context))
            val density = context.resources.displayMetrics.density
            view.measure(
                View.MeasureSpec.makeMeasureSpec((width * density).roundToInt(), View.MeasureSpec.EXACTLY),
                if (height == 0) View.MeasureSpec.UNSPECIFIED
                else View.MeasureSpec.makeMeasureSpec((height * density).roundToInt(), View.MeasureSpec.EXACTLY),
            )
            view.layout(0, 0, view.measuredWidth, view.measuredHeight)
        }
        return view
    }

    private fun drawRow(row: WidgetRow, context: Context = context(), width: Int = 220) =
        draw(context, 0, width) { widgetRowViews(context, row, today) }

    private fun drawAll(content: WidgetContent, context: Context = context(), width: Int = 220) =
        draw(context, 150, width) { widgetViews(context, 1, content) }

    private fun View.text(id: Int) = findViewById<TextView>(id)

    @Test
    fun openAndDoneDifferInMoreThanColour() {
        val open = drawRow(row())
        val done = drawRow(row(open = false))

        assertTrue(open.text(R.id.widget_name).textSize > done.text(R.id.widget_name).textSize)
        assertEquals(View.VISIBLE, open.findViewById<View>(R.id.widget_ring).visibility)
        assertEquals(View.GONE, open.findViewById<View>(R.id.widget_tick).visibility)
        assertEquals(View.GONE, done.findViewById<View>(R.id.widget_ring).visibility)
        assertEquals(View.VISIBLE, done.findViewById<View>(R.id.widget_tick).visibility)
    }

    @Test
    fun textAndGroundFollowTheTheme() {
        for ((night, colors) in listOf(false to LightColors, true to DarkColors)) {
            val context = context(night)
            assertEquals(colors.heading.toArgb(), drawRow(row(), context).text(R.id.widget_name).currentTextColor)
            assertEquals(colors.body.toArgb(), drawRow(row(open = false), context).text(R.id.widget_name).currentTextColor)
        }
    }

    @Test
    fun aLongNameStaysOnOneLineAndTheRowIsLargeEnoughToTap() {
        val density = context().resources.displayMetrics.density
        for (row in listOf(row(name = "Donaudampfschiff ".repeat(12)), row(name = "Donau ".repeat(33), open = false, week = WeekProgress(1, 3)))) {
            val view = drawRow(row)
            assertEquals(1, view.text(R.id.widget_name).lineCount)
            assertTrue(view.height >= 48 * density)
            assertTrue(view.findViewById<View>(if (row.open) R.id.widget_ring else R.id.widget_tick).width > 0)
        }
    }

    @Test
    fun atTheLeastWidthTheNameAndTheCircleKeepTheirPlace() {
        val density = context().resources.displayMetrics.density
        for (fontScale in listOf(1f, 2f)) {
            val view = drawRow(row(week = WeekProgress(1, 3)), context(fontScale = fontScale), width = 160)
            assertTrue(view.text(R.id.widget_name).width >= 50 * density)
            assertEquals((24 * density).roundToInt(), view.findViewById<View>(R.id.widget_ring).width)
        }
    }

    @Test
    fun aRowSaysItsStateToTalkBack() {
        assertEquals("Lesen, nicht abgehakt", drawRow(row()).contentDescription)
        assertEquals("Lesen, abgehakt, 1 von 3 diese Woche", drawRow(row(open = false, week = WeekProgress(1, 3))).contentDescription)
    }

    @Test
    fun theHeaderNamesTheDayAndWhatIsOpen() {
        val some = drawAll(WidgetContent(today, listOf(row(1), row(2), row(3, open = false)), null))
        assertEquals("Di., 22. Dez.", some.text(R.id.widget_day).text.toString())
        assertEquals("2 offen", some.text(R.id.widget_open).text.toString())
        assertTrue(some.findViewById<View>(R.id.widget_header).height >= 48 * context().resources.displayMetrics.density)

        val none = drawAll(WidgetContent(today, listOf(row(3, open = false)), null))
        assertEquals("Alles erledigt", none.text(R.id.widget_open).text.toString())
        assertEquals(View.GONE, none.findViewById<View>(R.id.widget_message).visibility)
    }

    /** The day tells a widget that is still on yesterday from one of today. */
    @Test
    fun theDayIsNeverCutOff() {
        for (width in listOf(110, 180, 220)) for (fontScale in listOf(1f, 2f)) {
            val done = WidgetContent(today, listOf(row(3, open = false)), null)
            val day = drawAll(done, context(fontScale = fontScale), width).text(R.id.widget_day)
            val where = "$width dp, font $fontScale: ${day.width} px"
            assertEquals(where, 0, day.layout.getEllipsisCount(0))
            assertTrue(where, day.layout.getLineWidth(0) <= day.width && day.layout.height <= day.height)
        }
    }

    @Test
    fun withoutRowsThereIsAMessage() {
        val view = drawAll(WidgetContent(today, emptyList(), WidgetMessage.NO_HABITS))
        assertEquals("Tippe hier, um eine Gewohnheit anzulegen.", view.text(R.id.widget_message).text.toString())
        assertEquals(View.VISIBLE, view.findViewById<View>(R.id.widget_message).visibility)
        assertEquals(View.GONE, view.findViewById<View>(R.id.widget_list).visibility)
        assertEquals("", view.text(R.id.widget_open).text.toString())
    }

    @Test
    fun manyHabitsFitIntoOneUpdate() {
        val rows = List(50) { row(it + 1L, "Donaudampfschiff ".repeat(6), week = WeekProgress(1, 3)) }
        val parcel = Parcel.obtain()
        try {
            widgetViews(context(), 1, WidgetContent(today, rows, null)).writeToParcel(parcel, 0)
            assertTrue("${parcel.dataSize()}", parcel.dataSize() < 500_000)
        } finally {
            parcel.recycle()
        }
    }
}
