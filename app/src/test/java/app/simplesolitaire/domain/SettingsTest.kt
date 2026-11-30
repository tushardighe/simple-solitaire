package app.simplesolitaire.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** PRD 8: reading the Solitaire tab. */
class SettingsTest {

    @Test
    fun `no sheet gives the defaults`() {
        val report = SheetSettings.parse(null)
        assertEquals(Settings(autoFinish = true, helpButton = true, colour = Accent.Rose, sounds = true), report.settings)
        assertFalse(report.recognised)
        assertTrue(report.lines.none { it.fromSheet })
        assertEquals(listOf("auto_finish", "help_button", "colour", "sounds"), report.lines.map { it.key.key })
    }

    @Test
    fun `the sheet of the PRD is read`() {
        val report = SheetSettings.parse("setting,value\nauto_finish,no\nhelp_button,no\ncolour,plum\nsounds,no\n")
        assertEquals(Settings(autoFinish = false, helpButton = false, colour = Accent.Plum, sounds = false), report.settings)
        assertTrue(report.recognised)
        assertTrue(report.lines.all { it.fromSheet })
    }

    @Test
    fun `names and values are trimmed and case-insensitive`() {
        val report = SheetSettings.parse("\"Setting\",\"Value\"\n\" Auto Finish \",\" NO \"\n\"COLOUR\",\" Lavender\"\n\"help-button\",\"Off\"")
        assertFalse(report.settings.autoFinish)
        assertFalse(report.settings.helpButton)
        assertEquals(Accent.Lavender, report.settings.colour)
    }

    @Test
    fun `yes and no may be written several ways`() {
        for (yes in listOf("yes", "TRUE", "on", "1", "Y")) assertTrue(yes, SheetSettings.parse("sounds,$yes").settings.sounds)
        for (no in listOf("no", "False", "OFF", "0", "n", "0.0")) assertFalse(no, SheetSettings.parse("sounds,$no").settings.sounds)
    }

    @Test
    fun `unknown rows are ignored`() {
        val report = SheetSettings.parse("setting,value\nboard_size,6\nnotes,\"hello, there\"\nsounds,no")
        assertFalse(report.settings.sounds)
        assertEquals(4, report.lines.size)
    }

    @Test
    fun `an invalid value falls back to the default and is reported`() {
        val report = SheetSettings.parse("setting,value\ncolour,green\nsounds,maybe\nauto_finish,no")
        assertEquals(Accent.Rose, report.settings.colour)
        assertTrue(report.settings.sounds)
        assertFalse(report.settings.autoFinish)
        val colour = report.lines.first { it.key == SettingKey.Colour }
        assertEquals("green", colour.rejected)
        assertEquals("rose", colour.value)
        assertFalse(colour.fromSheet)
        assertEquals("maybe", report.lines.first { it.key == SettingKey.Sounds }.rejected)
        assertNull(report.lines.first { it.key == SettingKey.AutoFinish }.rejected)
    }

    @Test
    fun `a tab with no setting in it is not recognised`() {
        assertFalse(SheetSettings.parse("name,phone\nAsha,12345\n").recognised)
        assertFalse(SheetSettings.parse("").recognised)
    }

    @Test
    fun `the sheet id is found in whatever link is pasted`() {
        val id = "1AbCdEfGhIjKlMnOpQrStUvWxYz0123456789-_abcd"
        val links = listOf(
            "https://docs.google.com/spreadsheets/d/$id/edit?usp=sharing",
            "https://docs.google.com/spreadsheets/d/$id/edit#gid=0",
            "https://docs.google.com/spreadsheets/u/0/d/$id/htmlview",
            "docs.google.com/spreadsheets/d/$id",
            "  $id  ",
        )
        for (link in links) assertEquals(link, id, SheetSettings.sheetId(link))
        assertNull(SheetSettings.sheetId("https://example.com/sheet"))
        assertNull(SheetSettings.sheetId("hello"))
        assertEquals(
            "https://docs.google.com/spreadsheets/d/$id/gviz/tq?tqx=out:csv&sheet=Solitaire&headers=1",
            SheetSettings.fetchUrl("https://docs.google.com/spreadsheets/d/$id/edit"),
        )
    }
}
