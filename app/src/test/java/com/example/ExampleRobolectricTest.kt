package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("LTB Messenger", appName)
  }

  @Test
  fun `generate real docx document with valid ooxml structure`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val docx = com.example.tools.DocumentGenerators.generateDocxFile(
      context = context,
      title = "Devoir Physique",
      body = "# Introduction\nLa loi d'Ohm relie U, R et I."
    )
    org.junit.Assert.assertTrue(docx.exists() && docx.length() > 100)

    val entryNames = mutableSetOf<String>()
    var documentXmlContent = ""
    java.util.zip.ZipInputStream(docx.inputStream()).use { zip ->
      var entry = zip.nextEntry
      while (entry != null) {
        entryNames.add(entry.name)
        if (entry.name == "word/document.xml") {
          documentXmlContent = zip.bufferedReader().readText()
        }
        entry = zip.nextEntry
      }
    }
    org.junit.Assert.assertTrue(entryNames.contains("[Content_Types].xml"))
    org.junit.Assert.assertTrue(entryNames.contains("_rels/.rels"))
    org.junit.Assert.assertTrue(entryNames.contains("word/document.xml"))
    org.junit.Assert.assertTrue(documentXmlContent.contains("Devoir Physique"))
    org.junit.Assert.assertTrue(documentXmlContent.contains("La loi d&apos;Ohm relie U, R et I."))
  }

  @Test
  fun `verify all five languages resolve strings`() {
    val langs = com.example.core.AppLanguage.entries
    assertEquals(5, langs.size)
    langs.forEach { lang ->
      val strings = com.example.core.stringsFor(lang)
      org.junit.Assert.assertTrue(strings.navHome.isNotBlank())
      org.junit.Assert.assertTrue(strings.aiTitle.isNotBlank())
      org.junit.Assert.assertTrue(strings.openAiChat.isNotBlank())
      org.junit.Assert.assertTrue(strings.createdByCredit.contains("santavio philopin Fran Pérez GAMBO"))
    }
  }
}
