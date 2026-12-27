package com.example.tools

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Base64
import androidx.core.content.FileProvider
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.StringReader
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ParsedDocumentResult(
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val pageCount: Int,
    val extractedText: String,
    val firstPagePreview: Bitmap? = null
)

data class InstalledApkInfo(
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val apkSizeBytes: Long,
    val sourcePath: String,
    val sha256Signature: String
)

object DocumentGenerators {

    fun generateDocxFile(
        context: Context,
        title: String,
        body: String,
        fileNamePrefix: String = "LTB_Document"
    ): File {
        val dir = File(context.filesDir, "generated_docs").apply { mkdirs() }
        val safeName = title.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(32).ifBlank { fileNamePrefix }
        val outFile = File(dir, "${safeName}_${System.currentTimeMillis()}.docx")

        val contentTypesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""

        val relsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

        val escapedTitle = escapeXml(title.ifBlank { "Document LTB AI" })
        val paragraphsXml = body.split("\n").joinToString("\n") { line ->
            val trimmed = line.trim()
            val isHeading = trimmed.startsWith("#")
            val cleanLine = escapeXml(trimmed.trimStart('#').trim())
            if (isHeading) {
                """<w:p><w:r><w:rPr><w:b/><w:sz w:val="28"/><w:color w:val="0284C7"/></w:rPr><w:t xml:space="preserve">$cleanLine</w:t></w:r></w:p>"""
            } else {
                """<w:p><w:r><w:rPr><w:sz w:val="22"/></w:rPr><w:t xml:space="preserve">$cleanLine</w:t></w:r></w:p>"""
            }
        }

        val documentXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>
    <w:p>
      <w:r>
        <w:rPr><w:b/><w:sz w:val="36"/><w:color w:val="0F172A"/></w:rPr>
        <w:t xml:space="preserve">$escapedTitle</w:t>
      </w:r>
    </w:p>
    <w:p>
      <w:r>
        <w:rPr><w:i/><w:sz w:val="18"/><w:color w:val="64748B"/></w:rPr>
        <w:t>Généré avec LTB Messenger &amp; LTB AI</w:t>
      </w:r>
    </w:p>
    $paragraphsXml
    <w:sectPr><w:pgSz w:w="11906" w:h="16838"/></w:sectPr>
  </w:body>
</w:document>"""

        ZipOutputStream(FileOutputStream(outFile)).use { zip ->
            zip.putNextEntry(ZipEntry("[Content_Types].xml"))
            zip.write(contentTypesXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("_rels/.rels"))
            zip.write(relsXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("word/document.xml"))
            zip.write(documentXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        return outFile
    }

    fun generatePdfFile(
        context: Context,
        title: String,
        body: String,
        fileNamePrefix: String = "LTB_Report"
    ): Pair<File, Int> {
        val dir = File(context.filesDir, "generated_docs").apply { mkdirs() }
        val safeName = title.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(32).ifBlank { fileNamePrefix }
        val outFile = File(dir, "${safeName}_${System.currentTimeMillis()}.pdf")

        val pdfDocument = PdfDocument()
        val pageWidth = 595 // A4 width at 72dpi
        val pageHeight = 842 // A4 height at 72dpi
        val margin = 48f
        val maxLineWidth = pageWidth - margin * 2

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(2, 132, 199)
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(2, 132, 199)
            textSize = 13.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 9f
        }
        val dividerPaint = Paint().apply {
            color = Color.rgb(226, 232, 240)
            strokeWidth = 1f
        }

        val wrappedLines = mutableListOf<Pair<String, Boolean>>()
        for (rawLine in body.split("\n")) {
            val isHeading = rawLine.trimStart().startsWith("#")
            val clean = rawLine.trimStart('#', ' ')
            if (clean.isBlank()) {
                wrappedLines.add("" to false)
                continue
            }
            val paint = if (isHeading) headingPaint else bodyPaint
            var remaining = clean
            while (remaining.isNotEmpty()) {
                val measured = paint.breakText(remaining, true, maxLineWidth, null)
                val count = if (measured > 0) measured else remaining.length.coerceAtMost(75)
                val slice = if (count < remaining.length) {
                    val lastSpace = remaining.substring(0, count).lastIndexOf(' ')
                    if (lastSpace > 10) remaining.substring(0, lastSpace) else remaining.substring(0, count)
                } else remaining
                wrappedLines.add(slice to isHeading)
                remaining = remaining.removePrefix(slice).trimStart()
            }
        }

        var pageNumber = 1
        var lineIndex = 0

        try {
            while (lineIndex < wrappedLines.size || pageNumber == 1) {
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                val page = pdfDocument.startPage(pageInfo)
                val canvas: Canvas = page.canvas
                var y = margin + 12f

                if (pageNumber == 1) {
                    canvas.drawText("LTB MESSENGER & LTB AI", margin, y, subtitlePaint)
                    y += 22f
                    canvas.drawText(title.ifBlank { "Document PDF" }.take(64), margin, y, titlePaint)
                    y += 14f
                    canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
                    y += 24f
                }

                while (lineIndex < wrappedLines.size && y < pageHeight - margin - 24f) {
                    val (text, isHeading) = wrappedLines[lineIndex]
                    if (text.isEmpty()) {
                        y += 10f
                    } else {
                        if (isHeading) y += 6f
                        canvas.drawText(text, margin, y, if (isHeading) headingPaint else bodyPaint)
                        y += if (isHeading) 20f else 16.5f
                    }
                    lineIndex++
                }

                canvas.drawLine(margin, pageHeight - 36f, pageWidth - margin, pageHeight - 36f, dividerPaint)
                canvas.drawText("LTB AI • Page $pageNumber", margin, pageHeight - 20f, footerPaint)
                pdfDocument.finishPage(page)
                pageNumber++
                if (lineIndex >= wrappedLines.size) break
            }

            FileOutputStream(outFile).use { pdfDocument.writeTo(it) }
        } finally {
            pdfDocument.close()
        }
        val totalPages = (pageNumber - 1).coerceAtLeast(1)
        return outFile to totalPages
    }

    fun generateXlsxFile(
        context: Context,
        title: String,
        rows: List<List<String>>,
        sheetName: String = "Feuille1",
        fileNamePrefix: String = "LTB_Tableau"
    ): File {
        val dir = File(context.filesDir, "generated_docs").apply { mkdirs() }
        val safeName = title.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(32).ifBlank { fileNamePrefix }
        val outFile = File(dir, "${safeName}_${System.currentTimeMillis()}.xlsx")
        val safeSheetName = escapeXml(sheetName.replace(Regex("[\\\\/?*\\[\\]:]"), " ").trim().take(31).ifBlank { "Feuille1" })

        val contentTypesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""

        val rootRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        val workbookRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

        val workbookXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="$safeSheetName" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>"""

        val stylesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="2">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
  </fonts>
  <fills count="3">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF0284C7"/></patternFill></fill>
  </fills>
  <borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="2">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
  </cellXfs>
</styleSheet>"""

        val effectiveRows = if (rows.isEmpty()) listOf(listOf(title.ifBlank { "Tableau LTB AI" })) else rows
        val sheetRowsXml = buildString {
            effectiveRows.forEachIndexed { rIdx, row ->
                val excelRowNum = rIdx + 1
                append("""<row r="$excelRowNum">""")
                row.forEachIndexed { cIdx, rawVal ->
                    val cellRef = "${excelColumnLetter(cIdx)}$excelRowNum"
                    val trimmed = rawVal.trim()
                    val numVal = trimmed.replace(",", ".").toDoubleOrNull()
                    val styleAttr = if (rIdx == 0) """ s="1"""" else ""
                    if (numVal != null && trimmed.isNotEmpty() && !trimmed.startsWith("0") && rIdx > 0) {
                        append("""<c r="$cellRef"$styleAttr><v>$numVal</v></c>""")
                    } else {
                        append("""<c r="$cellRef" t="inlineStr"$styleAttr><is><t xml:space="preserve">${escapeXml(trimmed)}</t></is></c>""")
                    }
                }
                append("</row>\n")
            }
        }

        val sheetXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <sheetData>
    $sheetRowsXml
  </sheetData>
</worksheet>"""

        ZipOutputStream(FileOutputStream(outFile)).use { zip ->
            zip.putNextEntry(ZipEntry("[Content_Types].xml"))
            zip.write(contentTypesXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("_rels/.rels"))
            zip.write(rootRelsXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("xl/workbook.xml"))
            zip.write(workbookXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("xl/_rels/workbook.xml.rels"))
            zip.write(workbookRelsXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("xl/styles.xml"))
            zip.write(stylesXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
            zip.write(sheetXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        return outFile
    }

    private fun excelColumnLetter(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.append(('A' + (n % 26)))
            n = (n / 26) - 1
        }
        return sb.reverse().toString()
    }

    fun openBase64Attachment(
        context: Context,
        base64Data: String,
        fileName: String,
        mimeType: String
    ): Boolean {
        return try {
            val bytes = Base64.decode(base64Data, Base64.DEFAULT)
            val dir = File(context.cacheDir, "received_attachments").apply { mkdirs() }
            val safeName = fileName.replace(Regex("[^a-zA-Z0-9._\\-]"), "_").take(80).ifBlank { "fichier_ltb" }
            val outFile = File(dir, safeName)
            FileOutputStream(outFile).use { it.write(bytes) }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType.ifBlank { "*/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(viewIntent, safeName))
            true
        } catch (_: Exception) {
            false
        }
    }

    fun shareFile(context: Context, file: File, mimeType: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, file.name))
    }

    fun writeFileToUri(context: Context, sourceFile: File, targetUri: Uri) {
        context.contentResolver.openOutputStream(targetUri)?.use { out ->
            sourceFile.inputStream().use { input ->
                input.copyTo(out)
            }
        }
    }

    fun parseDocumentUri(context: Context, uri: Uri): ParsedDocumentResult {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri) ?: "application/octet-stream"
        var name = "document"
        var size = 0L
        resolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
            }
        }

        val lowerName = name.lowercase()
        return when {
            mime == "application/pdf" || lowerName.endsWith(".pdf") -> parsePdf(context, uri, name, mime, size)
            lowerName.endsWith(".docx") || mime.contains("wordprocessingml") -> parseDocx(context, uri, name, mime, size)
            lowerName.endsWith(".xlsx") || mime.contains("spreadsheetml") -> parseXlsx(context, uri, name, mime, size)
            else -> {
                val text = resolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                ParsedDocumentResult(
                    fileName = name,
                    mimeType = mime,
                    sizeBytes = size,
                    pageCount = 1,
                    extractedText = text.take(25000)
                )
            }
        }
    }

    private fun parsePdf(
        context: Context,
        uri: Uri,
        name: String,
        mime: String,
        size: Long
    ): ParsedDocumentResult {
        var pageCount = 0
        var preview: Bitmap? = null
        try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    pageCount = renderer.pageCount
                    if (pageCount > 0) {
                        renderer.openPage(0).use { page ->
                            val scale = (900f / page.width.coerceAtLeast(1)).coerceAtMost(2f)
                            val bmp = Bitmap.createBitmap(
                                (page.width * scale).toInt().coerceAtLeast(1),
                                (page.height * scale).toInt().coerceAtLeast(1),
                                Bitmap.Config.ARGB_8888
                            )
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            preview = bmp
                        }
                    }
                }
            }
        } catch (_: Exception) {
            // Best-effort render
        }

        val rawText = try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
            extractReadablePdfStrings(bytes)
        } catch (_: Exception) {
            ""
        }

        return ParsedDocumentResult(
            fileName = name,
            mimeType = mime,
            sizeBytes = size,
            pageCount = pageCount.coerceAtLeast(1),
            extractedText = rawText.ifBlank { "Document PDF ($pageCount page(s)) prêt pour l'analyse visuelle LTB AI." },
            firstPagePreview = preview
        )
    }

    private fun extractReadablePdfStrings(bytes: ByteArray): String {
        val text = String(bytes, Charsets.ISO_8859_1)
        val matches = Regex("\\(([^()]{2,200})\\)").findAll(text)
            .map { it.groupValues[1] }
            .filter { segment -> segment.count { it.isLetterOrDigit() || it == ' ' } > segment.length * 0.65 }
            .take(400)
            .joinToString(" ")
        return matches.replace(Regex("\\s+"), " ").trim().take(12000)
    }

    private fun parseDocx(
        context: Context,
        uri: Uri,
        name: String,
        mime: String,
        size: Long
    ): ParsedDocumentResult {
        val sb = StringBuilder()
        context.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(input).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (entry.name == "word/document.xml") {
                        val xml = zip.bufferedReader().readText()
                        sb.append(extractXmlTextTags(xml, setOf("t", "w:t")))
                    }
                    entry = zip.nextEntry
                }
            }
        }
        val text = sb.toString().trim()
        return ParsedDocumentResult(
            fileName = name,
            mimeType = mime,
            sizeBytes = size,
            pageCount = ((text.length / 1800) + 1).coerceAtLeast(1),
            extractedText = text.take(20000).ifBlank { "Document Word (.docx) sans texte extractible." }
        )
    }

    private fun parseXlsx(
        context: Context,
        uri: Uri,
        name: String,
        mime: String,
        size: Long
    ): ParsedDocumentResult {
        val sharedStrings = mutableListOf<String>()
        val sheetContent = StringBuilder()
        context.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(input).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    when {
                        entry.name == "xl/sharedStrings.xml" -> {
                            val xml = zip.bufferedReader().readText()
                            sharedStrings.addAll(extractXmlTextList(xml, setOf("t")))
                        }
                        entry.name.startsWith("xl/worksheets/sheet") && entry.name.endsWith(".xml") -> {
                            val xml = zip.bufferedReader().readText()
                            sheetContent.append(extractXmlTextTags(xml, setOf("v", "t"))).append("\n")
                        }
                    }
                    entry = zip.nextEntry
                }
            }
        }
        val combined = buildString {
            if (sharedStrings.isNotEmpty()) {
                append(sharedStrings.joinToString(" | "))
                append("\n")
            }
            append(sheetContent.toString())
        }.trim()
        return ParsedDocumentResult(
            fileName = name,
            mimeType = mime,
            sizeBytes = size,
            pageCount = 1,
            extractedText = combined.take(20000).ifBlank { "Classeur Excel (.xlsx) vide." }
        )
    }

    private fun extractXmlTextTags(xml: String, targetTags: Set<String>): String {
        return try {
            val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
            val parser = factory.newPullParser()
            parser.setInput(StringReader(xml))
            val out = StringBuilder()
            var event = parser.eventType
            var insideTarget = false
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        val tag = parser.name
                        insideTarget = tag in targetTags || tag.endsWith(":t")
                        if (tag == "w:p" || tag == "row") out.append("\n")
                    }
                    XmlPullParser.TEXT -> {
                        if (insideTarget) out.append(parser.text).append(" ")
                    }
                    XmlPullParser.END_TAG -> {
                        insideTarget = false
                    }
                }
                event = parser.next()
            }
            out.toString().replace(Regex("[ ]+"), " ")
        } catch (_: Exception) {
            ""
        }
    }

    private fun extractXmlTextList(xml: String, targetTags: Set<String>): List<String> {
        val result = mutableListOf<String>()
        try {
            val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
            val parser = factory.newPullParser()
            parser.setInput(StringReader(xml))
            var event = parser.eventType
            var insideTarget = false
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> insideTarget = parser.name in targetTags
                    XmlPullParser.TEXT -> if (insideTarget) result.add(parser.text)
                    XmlPullParser.END_TAG -> insideTarget = false
                }
                event = parser.next()
            }
        } catch (_: Exception) {
        }
        return result
    }

    fun inspectInstalledApk(context: Context): InstalledApkInfo {
        val pm = context.packageManager
        val appInfo = context.applicationInfo
        val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
        }
        val sourceFile = File(appInfo.sourceDir)
        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.versionCode.toLong()
        }

        val sha256 = try {
            val sigBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkgInfo.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
            } else {
                @Suppress("DEPRECATION")
                pkgInfo.signatures?.firstOrNull()?.toByteArray()
            }
            if (sigBytes != null) {
                MessageDigest.getInstance("SHA-256").digest(sigBytes)
                    .joinToString(":") { "%02X".format(it) }
            } else "N/A"
        } catch (_: Exception) {
            "N/A"
        }

        return InstalledApkInfo(
            packageName = context.packageName,
            versionName = pkgInfo.versionName ?: "1.0",
            versionCode = versionCode,
            minSdk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) appInfo.minSdkVersion else 24,
            targetSdk = appInfo.targetSdkVersion,
            apkSizeBytes = if (sourceFile.exists()) sourceFile.length() else 0L,
            sourcePath = appInfo.sourceDir,
            sha256Signature = sha256
        )
    }

    fun exportInstalledApkCopy(context: Context): File? {
        return try {
            val source = File(context.applicationInfo.sourceDir)
            if (!source.exists()) return null
            val outDir = File(context.filesDir, "exported_apks").apply { mkdirs() }
            val dest = File(outDir, "LTB_Messenger_v1.0.apk")
            source.copyTo(dest, overwrite = true)
            dest
        } catch (_: Exception) {
            null
        }
    }

    fun compressUriImageToBase64(context: Context, uri: Uri, maxBytes: Int = 220_000): String? {
        return try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            val original = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            val maxDim = 900
            val scale = minOf(
                maxDim.toFloat() / original.width.coerceAtLeast(1),
                maxDim.toFloat() / original.height.coerceAtLeast(1),
                1f
            )
            val resized = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    original,
                    (original.width * scale).toInt().coerceAtLeast(1),
                    (original.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else original

            var quality = 82
            val out = ByteArrayOutputStream()
            do {
                out.reset()
                resized.compress(Bitmap.CompressFormat.JPEG, quality, out)
                quality -= 12
            } while (out.size() > maxBytes && quality >= 30)

            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    fun decodeUriToBitmap(context: Context, uri: Uri): Bitmap? {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val raw = BitmapFactory.decodeStream(stream) ?: return null
                val maxDim = 1280
                val scale = minOf(
                    maxDim.toFloat() / raw.width.coerceAtLeast(1),
                    maxDim.toFloat() / raw.height.coerceAtLeast(1),
                    1f
                )
                if (scale < 1f) {
                    Bitmap.createScaledBitmap(
                        raw,
                        (raw.width * scale).toInt().coerceAtLeast(1),
                        (raw.height * scale).toInt().coerceAtLeast(1),
                        true
                    )
                } else raw
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun escapeXml(input: String): String = input
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
