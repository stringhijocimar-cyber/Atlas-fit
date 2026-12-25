package br.com.atlasfit

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BioDocumentImportTest {
    private fun xlsx(vararg rows: List<String>): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            fun file(name: String, xml: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(xml.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            file("xl/workbook.xml", """<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><workbookPr/></workbook>""")
            val sheet = buildString {
                append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><dimension ref="A1"/><sheetData>""")
                rows.forEachIndexed { i, row ->
                    append("<row r=\"${i+1}\">")
                    row.forEachIndexed { j, text ->
                        if(text.startsWith("#NUM#"))append("<c r=\"${'A'+j}${i+1}\" t=\"n\"><v>${text.removePrefix("#NUM#")}</v></c>")
                        else append("<c r=\"${'A'+j}${i+1}\" t=\"inlineStr\"><is><t>$text</t></is></c>")
                    }
                    append("</row>")
                }
                append("</sheetData></worksheet>")
            }
            file("xl/worksheets/sheet1.xml", sheet)
        }
        return output.toByteArray()
    }

    @Test fun vendorHeadersAndMultipleRows() {
        val bytes = xlsx(
            listOf("Tempo de pesagem", "Peso corporal (kg)(kg)", "Percentagem de gordura corporal (%)", "Massa muscular (kg)(kg)", "Teor de água (kg)(kg)", "Peso corporal desengordurado (kg)(kg)", "Percentagem de gordura corporal (%)"),
            listOf("2025-10-01 08:00:00", "70,25", "20", "45.25", "42", "56", "21"),
            listOf("2025-10-01 09:00:00", "71", "21", "46", "43", "56.09", "110")
        )
        val result = BioDocumentImport.excel(bytes)
        assertEquals(2, result.rows.size)
        val first = result.rows[0]
        assertEquals("2025-10-01", first.getString("date"))
        assertEquals(70.25, first.getDouble("weight"), 0.0001)
        assertEquals(20.0, first.getDouble("fat"), 0.0001)
        assertEquals("kg", first.getString("muscleUnit"))
        assertEquals(42.0, first.getDouble("waterKg"), 0.0001)
        assertEquals(56.0, first.getDouble("leanKg"), 0.0001)
        assertNotEquals(first.getString("source"), result.rows[1].getString("source"))
        assertTrue(result.warnings.isNotEmpty())
    }

    @Test fun excelSerialDateTimesPreserveSeparateMeasurementsOnSameDay() {
        val result=BioDocumentImport.excel(xlsx(
            listOf("Tempo de pesagem","Peso (kg)"),
            listOf("#NUM#45931.25","81.9"),
            listOf("#NUM#45931.75","82.1"),
            listOf("#NUM#45930","82.3")
        )).rows
        assertEquals(result[0].getString("date"),result[1].getString("date"))
        assertEquals("Excel · 06:00:00",result[0].getString("source"))
        assertEquals("Excel · 18:00:00",result[1].getString("source"))
        assertEquals("Excel",result[2].getString("source"))
    }

    @Test fun verticalReportAndMissingDate() {
        val result = BioDocumentImport.excel(xlsx(listOf("Peso (kg)", "70.5"), listOf("Gordura corporal (%)", "19.5")))
        assertEquals("", result.rows.single().getString("date"))
        assertEquals(70.5, result.rows.single().getDouble("weight"), 0.0001)
        assertTrue(result.warnings.isNotEmpty())
    }

    @Test fun pdfLabelsAndUnits() {
        val result = BioDocumentImport.pdfPages(listOf("Data da avaliação: 01/10/2025\nPeso: 70,2 kg\nGordura corporal: 19,5 %\nMassa muscular\n43,2 kg\nIMC: 22,4\nGordura subcutânea: 12 kg\n"))
        val row = result.rows.single()
        assertEquals("2025-10-01", row.getString("date"))
        assertEquals(70.2, row.getDouble("weight"), 0.0001)
        assertEquals(19.5, row.getDouble("fat"), 0.0001)
        assertEquals(43.2, row.getDouble("muscle"), 0.0001)
        assertEquals("kg", row.getString("muscleUnit"))
        assertEquals(12.0, row.getDouble("subcutaneousKg"), 0.0001)
    }

    @Test fun pdfRejectsRangeAndScans() {
        val rows = BioDocumentImport.pdfPages(listOf("Data: 01/10/2025\nPeso: 70 kg\nGordura corporal: 15 - 20 %"))
        assertFalse(rows.rows.single().has("fat"))
        assertThrows(IllegalArgumentException::class.java) { BioDocumentImport.pdfPages(listOf("")) }
    }

    @Test fun refusesUnrecognizedDocument() {
        assertThrows(IllegalArgumentException::class.java) { BioDocumentImport.excel(xlsx(listOf("hello", "world"))) }
    }
}
