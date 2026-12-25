package br.com.atlasfit

import org.json.JSONObject
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.text.Normalizer
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

/** Offline, conservative extraction. No invented dates, values or conversions between kg and %. */
internal object BioDocumentImport {
    data class Result(val rows: List<JSONObject>, val warnings: List<String>)
    private data class Metric(val key: String, val unit: String)
    private data class Cell(val text: String, val numeric: Boolean = false, val percent: Boolean = false)
    private fun norm(s: String) = Normalizer.normalize(s.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").replace(Regex("[^a-z0-9%]+"), " ").trim()
    private fun base(s: String) = norm(s.replace(Regex("\\([^)]*\\)"), ""))
        .replace(Regex(" (kg|cm|bpm|kcal|%)$"), "").trim()
    private val aliases = mutableMapOf<String, Metric>().apply {
        fun add(key: String, unit: String, vararg names: String) { names.forEach { put(norm(it), Metric(key, unit)) } }
        add("weight", "kg", "peso", "peso corporal", "weight")
        add("fat", "%", "gordura corporal", "percentagem de gordura corporal", "percentual de gordura corporal", "percentual de gordura", "taxa de gordura corporal", "body fat", "pbf")
        add("fatKg", "kg", "massa adiposa", "massa de gordura corporal", "teor de materias gordas", "massa de gordura", "body fat mass")
        add("leanKg", "kg", "massa livre de gordura", "peso corporal desengordurado", "massa magra", "fat free mass")
        add("skeletalKg", "kg", "musculo esqueletico", "massa muscular esqueletica", "quantidade muscular esqueletica", "skeletal muscle mass")
        add("muscle", "kg", "massa muscular", "muscle mass")
        add("musclePct", "%", "taxa muscular", "proporcao muscular", "percentual muscular")
        add("water", "%", "agua corporal", "teor de humidade corporal", "teor de umidade corporal", "percentual de agua corporal")
        add("waterKg", "kg", "agua total", "teor de agua", "agua corporal total", "total body water")
        add("intracellularKg", "kg", "agua intracelular", "volume de agua intracelular")
        add("extracellularKg", "kg", "agua extracelular", "volume de agua extracelular")
        add("subcutaneousKg", "kg", "volume de gordura subcutanea")
        add("subcutaneousPct", "%", "taxa de gordura subcutanea", "percentual de gordura subcutanea")
        add("trunkFatKg", "kg", "gordura do tronco", "massa de gordura do tronco")
        add("boneKg", "kg", "massa ossea", "massa ossea estimada")
        add("proteinKg", "kg", "massa proteica", "teor proteico", "massa de proteina")
        add("bmi", "", "imc", "bmi", "indice de massa corporal")
        add("visceralLevel", "", "nivel de gordura visceral", "gordura visceral")
        add("bmrKcal", "kcal", "bmr", "tmb", "metabolismo basal", "taxa metabolica basal")
        add("whr", "", "relacao cintura quadril", "rcq", "whr")
        add("heartRate", "bpm", "frequencia cardiaca", "batimentos cardiacos")
        add("waist", "cm", "cintura", "circunferencia da cintura")
        add("chest", "cm", "peitoral", "circunferencia do peito")
        add("arm", "cm", "braco", "circunferencia do braco")
        add("armLeftFatKg", "kg", "gordura braco esquerdo", "gordura do braco esquerdo", "gordura da mao esquerda")
        add("armRightFatKg", "kg", "gordura braco direito", "gordura do braco direito", "gordura da mao direita")
        add("legLeftFatKg", "kg", "gordura perna esquerda", "gordura da perna esquerda", "gordura do pe esquerdo")
        add("legRightFatKg", "kg", "gordura perna direita", "gordura da perna direita", "gordura do pe direito")
        add("armLeftMuscleKg", "kg", "musculo braco esquerdo", "massa muscular da mao esquerda", "massa muscular do braco esquerdo")
        add("armRightMuscleKg", "kg", "musculo braco direito", "massa muscular da mao direita", "massa muscular do braco direito")
        add("legLeftMuscleKg", "kg", "musculo perna esquerda", "massa muscular do pe esquerdo", "massa muscular da perna esquerda")
        add("legRightMuscleKg", "kg", "musculo perna direita", "massa muscular do pe direito", "massa muscular da perna direita")
        add("trunkMuscleKg", "kg", "musculo do tronco", "massa muscular do tronco")
    }
    private fun metric(label: String, value: String = ""): Metric? {
        val b = base(label)
        val both = norm("$label $value")
        val unit = when {
            "%" in both -> "%"
            Regex("\\bkg\\b").containsMatchIn(both) -> "kg"
            Regex("\\bcm\\b").containsMatchIn(both) -> "cm"
            Regex("\\bkcal\\b").containsMatchIn(both) -> "kcal"
            "batimentos min" in both || "bpm" in both -> "bpm"
            else -> null
        }
        val m = when (b) {
            "gordura subcutanea" -> if (unit == "kg") Metric("subcutaneousKg", "kg") else if (unit == "%") Metric("subcutaneousPct", "%") else null
            "gordura corporal" -> if (unit == "kg") Metric("fatKg", "kg") else aliases[b]
            "agua corporal", "agua corporal total" -> if (unit == "kg") Metric("waterKg", "kg") else if (unit == "%") Metric("water", "%") else aliases[b]
            "massa muscular" -> if (unit == "%") Metric("musclePct", "%") else if (unit == "kg") Metric("muscle", "kg") else null
            else -> aliases[b]
        } ?: return null
        // Explicit contradictory units are rejected, never converted.
        return m.takeIf { unit == null || unit == m.unit }
    }
    private val dateLabels = setOf("data", "date", "data da avaliacao", "data de avaliacao", "data da medicao", "data de medicao", "data do exame", "data da pesagem", "tempo de pesagem", "data hora", "data e hora")
    private fun isDate(s: String) = base(s) in dateLabels
    private val isoDate = Regex("^\\s*(\\d{4}-\\d{2}-\\d{2})(?:[ T].*)?\\s*$")
    private val brDate = Regex("^\\s*(\\d{1,2}/\\d{1,2}/\\d{4})(?:[ T].*)?\\s*$")
    private val brFormat = DateTimeFormatter.ofPattern("d/M/uuuu").withResolverStyle(ResolverStyle.STRICT)
    private fun date(c: Cell, macDates: Boolean = false): LocalDate? {
        val s = c.text.trim()
        return runCatching {
            val d = isoDate.matchEntire(s)?.groupValues?.get(1)?.let(LocalDate::parse)
                ?: brDate.matchEntire(s)?.groupValues?.get(1)?.let { LocalDate.parse(it, brFormat) }
                ?: if (c.numeric) {
                    val serial = s.toDouble()
                    require(serial in 1.0..100000.0 && (macDates || serial.toInt() != 60))
                    if (macDates) LocalDate.of(1904, 1, 1).plusDays(serial.toLong())
                    else LocalDate.of(1899, 12, 30).plusDays(serial.toLong() + if (serial < 60) 1 else 0)
                } else null
            d?.takeIf { it.year >= 1900 && it <= LocalDate.now() }
        }.getOrNull()
    }
    private fun time(c:Cell):String? {
        val text=c.text.trim()
        val explicit=Regex("[ T]((?:[01][0-9]|2[0-3]):[0-5][0-9](?::[0-5][0-9])?)$").find(text)?.groupValues?.get(1)
        if(explicit!=null)return explicit
        val serial=text.toDoubleOrNull()?.takeIf{c.numeric&&it.isFinite()&&it in 1.0..100000.0}?:return null
        val fraction=serial-kotlin.math.floor(serial)
        if(fraction<=0.0)return null // a whole-date cell does not establish a measurement time
        val seconds=kotlin.math.round(fraction*86400.0).toInt()
        if(seconds !in 1..86399)return null
        return java.time.LocalTime.ofSecondOfDay(seconds.toLong()).format(DateTimeFormatter.ofPattern("HH:mm:ss",Locale.ROOT))
    }
    private val number = Regex("^\\s*([+-]?\\d+(?:[.,]\\d+)?)(?:\\s*(?:kg|%|cm|bpm|kcal|batimentos/min|kg/m[²2]))?\\s*$", RegexOption.IGNORE_CASE)
    private fun put(row: JSONObject, label: String, cell: Cell, warnings: MutableList<String>) {
        val m = metric(label, cell.text) ?: return
        if (cell.text.isBlank() || cell.text.trim() in listOf("-", "—", "--")) return
        val parsed = number.matchEntire(cell.text)?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull()
        val value = parsed?.let { if (cell.numeric && cell.percent && m.unit == "%") it * 100 else it }
        if (value == null || !value.isFinite() || value < 0 || (m.unit == "%" && value > 100) || (m.key == "weight" && value == 0.0)) {
            warnings.add("Indicador inválido/ambíguo ignorado: ${label.take(70)}")
            return
        }
        if (row.has(m.key)) {
            if (row.optDouble(m.key) != value) warnings.add("Campo repetido com valores diferentes: ${label.take(70)}. Confira o primeiro valor reconhecido.")
            return
        }
        row.put(m.key, value)
        if (m.key == "muscle") row.put("muscleUnit", m.unit)
    }
    private fun hasMetric(row: JSONObject) = row.keys().asSequence().any { it != "date" && it != "source" && !it.endsWith("Unit") }
    private fun row(source: String, date: LocalDate?) = JSONObject().put("date", date?.toString().orEmpty()).put("source", source)
    private fun result(rows: List<JSONObject>, warnings: List<String>): Result {
        require(rows.isNotEmpty()) { "Nenhum indicador reconhecido. Confira se o arquivo possui data e medidas com nomes e unidades." }
        require(rows.size <= 500) { "Limite de 500 avaliações por arquivo." }
        return Result(rows, warnings.distinct().take(30))
    }

    private fun xml(bytes: ByteArray): Element {
        val f = DocumentBuilderFactory.newInstance()
        f.isNamespaceAware = true
        f.setExpandEntityReferences(false)
        // Decode explicitly as UTF-8 (OOXML exports normally use UTF-8). Reject all DTDs
        // before parsing even on Android implementations without SAX security flags.
        val content = Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString().removePrefix("\uFEFF")
        require(!content.contains("<!DOCTYPE") && !content.contains("<!ENTITY")) { "XML com declaração não permitida." }
        runCatching { f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        runCatching { f.setFeature("http://xml.org/sax/features/external-general-entities", false) }
        runCatching { f.setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        val builder = f.newDocumentBuilder()
        builder.setEntityResolver { _, _ -> throw IllegalArgumentException("Entidades externas não permitidas.") }
        return builder.parse(org.xml.sax.InputSource(java.io.StringReader(content))).documentElement
    }
    private fun Element.elements(name: String): List<Element> {
        val ns = getElementsByTagNameNS("*", name)
        return (0 until ns.length).map { ns.item(it) as Element }
    }
    private fun Element.value(name: String) = elements(name).firstOrNull()?.textContent.orEmpty()
    private fun Element.richText() = elements("t").joinToString("") { it.textContent }
    private fun column(ref: String): Int? {
        val letters = Regex("^([A-Z]{1,3})[0-9]+$").matchEntire(ref)?.groupValues?.get(1) ?: return null
        return letters.fold(0) { acc, c -> acc * 26 + (c - 'A') + 1 }.minus(1).takeIf { it in 0..511 }
    }
    fun excel(bytes: ByteArray): Result {
        val files = mutableMapOf<String, ByteArray>()
        var total = 0L
        var count = 0
        ZipInputStream(ByteArrayInputStream(bytes)).use { zin ->
            while (true) {
                val entry = zin.nextEntry ?: break
                require(++count <= 256) { "Planilha muito complexa." }
                if (!entry.isDirectory && (entry.name in setOf("xl/workbook.xml", "xl/sharedStrings.xml", "xl/styles.xml") ||
                        Regex("xl/worksheets/sheet[0-9]+\\.xml").matches(entry.name))) {
                    val out = java.io.ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    while (true) {
                        val n = zin.read(buf)
                        if (n < 0) break
                        total += n
                        require(total <= 20_000_000 && out.size() + n <= 8_000_000) { "Planilha muito grande." }
                        out.write(buf, 0, n)
                    }
                    files[entry.name] = out.toByteArray()
                } else {
                    val buf = ByteArray(8192)
                    while (true) {
                        val n = zin.read(buf)
                        if (n < 0) break
                        total += n
                        require(total <= 20_000_000) { "Planilha muito grande." }
                    }
                }
                zin.closeEntry()
            }
        }
        val workbook = files["xl/workbook.xml"]?.let(::xml) ?: error("Selecione uma planilha .xlsx válida.")
        val macDates = workbook.elements("workbookPr").firstOrNull()?.getAttribute("date1904") in listOf("1", "true")
        val strings = files["xl/sharedStrings.xml"]?.let(::xml)?.elements("si")?.map { it.richText() }.orEmpty()
        val styles = files["xl/styles.xml"]?.let(::xml)
        val percents = styles?.elements("numFmt")?.filter { '%' in it.getAttribute("formatCode") }?.mapNotNull { it.getAttribute("numFmtId").toIntOrNull() }.orEmpty().toSet() + setOf(9, 10)
        val percentStyles = styles?.elements("cellXfs")?.firstOrNull()?.elements("xf")?.map { it.getAttribute("numFmtId").toIntOrNull() in percents }.orEmpty()
        val rows = mutableListOf<JSONObject>()
        val warnings = mutableListOf<String>()
        for ((name, data) in files.filterKeys { it.startsWith("xl/worksheets/") }.toSortedMap()) {
            val table = xml(data).elements("row").map { r ->
                r.elements("c").mapNotNull { c ->
                    val col = column(c.getAttribute("r")) ?: return@mapNotNull null
                    // Ignore formulas, including stale cached results.
                    if (c.elements("f").isNotEmpty()) return@mapNotNull null
                    val raw = c.value("v")
                    val cell = when (c.getAttribute("t")) {
                        "s" -> Cell(strings.getOrNull(raw.toIntOrNull() ?: -1).orEmpty())
                        "inlineStr" -> Cell(c.richText())
                        "str", "d" -> Cell(raw)
                        "", "n" -> Cell(raw, true, percentStyles.getOrNull(c.getAttribute("s").toIntOrNull() ?: 0) == true)
                        else -> Cell("")
                    }
                    col to cell
                }.toMap()
            }
            require(table.size <= 550) { "Limite de 500 avaliações por arquivo." }
            val headerIndex = table.indexOfFirst { line -> line.values.any { isDate(it.text) } && line.values.any { metric(it.text) != null || base(it.text) == "massa muscular" } }
            if (headerIndex >= 0) {
                val header = table[headerIndex]
                val dateColumn = header.entries.first { isDate(it.value.text) }.key
                for (line in table.drop(headerIndex + 1)) {
                    val timestamp = line[dateColumn]
                    val time = timestamp?.let(::time)
                    val source = if (time == null) "Excel" else "Excel · $time"
                    val entry = row(source, timestamp?.let { date(it, macDates) })
                    for ((col, label) in header) line[col]?.let { put(entry, label.text, it, warnings) }
                    if (hasMetric(entry)) {
                        if (entry.optString("date").isBlank()) warnings.add("Data ausente ou inválida: informe na conferência.")
                        rows.add(entry)
                    }
                }
            } else {
                // Two-column label/value report; do not merge distinct sheets.
                val dates = table.mapNotNull { line ->
                    val label = line.entries.firstOrNull { isDate(it.value.text) } ?: return@mapNotNull null
                    line[label.key + 1]?.let { date(it, macDates) }
                }.distinct()
                if (dates.size > 1) { warnings.add("Uma aba contém várias datas sem estrutura de tabela; foi ignorada."); continue }
                val entry = row("Excel", dates.singleOrNull())
                for (line in table) {
                    val label = line.entries.minByOrNull { it.key } ?: continue
                    line[label.key + 1]?.let { put(entry, label.value.text, it, warnings) }
                }
                if (hasMetric(entry)) {
                    if (entry.optString("date").isBlank()) warnings.add("Data ausente ou inválida: informe na conferência.")
                    rows.add(entry)
                } else if (table.isNotEmpty()) warnings.add("Aba sem indicadores reconhecidos: ${name.substringAfterLast('/')}.")
            }
        }
        return result(rows, warnings)
    }

    fun pdfPages(pages: List<String>): Result {
        val rows = mutableListOf<JSONObject>()
        val warnings = mutableListOf<String>()
        require(pages.any { it.any(Char::isLetter) }) { "PDF sem texto selecionável. Use um PDF exportado com texto ou a planilha Excel; imagens digitalizadas ainda não são lidas." }
        for ((index, page) in pages.withIndex()) {
            val lines = page.lines().map(String::trim).filter(String::isNotBlank)
            val pairs = mutableListOf<Pair<String, String>>()
            // Only exact recognized labels or date labels. Do not interpret reference ranges.
            val linePair = Regex("^(.+?)\\s*[:=]\\s*(.+)$")
            val numberPair = Regex("^(.+?)\\s+([+-]?\\d+(?:[.,]\\d+)?(?:\\s*(?:kg|%|cm|bpm|kcal|kg/m[²2]))?)$", RegexOption.IGNORE_CASE)
            for ((i, line) in lines.withIndex()) {
                val datePair = Regex("^(.+?)\\s+(\\d{4}-\\d{2}-\\d{2}(?:[ T].*)?|\\d{1,2}/\\d{1,2}/\\d{4}(?:[ T].*)?)$")
            val pair = linePair.matchEntire(line) ?: datePair.matchEntire(line) ?: numberPair.matchEntire(line)
                if (pair != null) {
                    val label = pair.groupValues[1].trim()
                    val v = pair.groupValues[2].trim()
                    if (isDate(label) || metric(label, v) != null) { pairs.add(label to v); continue }
                }
                val next = lines.getOrNull(i + 1) ?: continue
                if (isDate(line) || (metric(line, next) != null && number.matches(next))) pairs.add(line to next)
            }
            val dates = pairs.filter { isDate(it.first) }.mapNotNull { date(Cell(it.second)) }.distinct()
            if (dates.size > 1) { warnings.add("Página ${index + 1} tem mais de uma data. Não foi importada."); continue }
            val entry = row("PDF · página ${index + 1}", dates.singleOrNull())
            for ((label, value) in pairs) put(entry, label, Cell(value), warnings)
            if (hasMetric(entry)) {
                if (entry.optString("date").isBlank()) warnings.add("PDF: data ausente ou inválida; informe na conferência.")
                rows.add(entry)
            } else warnings.add("Página ${index + 1} sem indicadores reconhecidos.")
        }
        return result(rows, warnings)
    }
}
