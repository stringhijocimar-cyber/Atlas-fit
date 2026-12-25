package br.com.atlasfit

import org.json.JSONObject
import java.text.Normalizer
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

/**
 * Geometry is expressed in a 2400 × 3377 reference canvas, not in screen pixels.
 * This reader accepts the complete Unique Health report with the two-column layout.
 * OCR tokens must be located inside labeled measured-value slots, never reference bars.
 */
internal object UniqueHealthImport {
    data class Word(val text: String, val x: Double, val y: Double)
    data class Region(val left: Int, val top: Int, val right: Int, val bottom: Int) {
        fun contains(w: Word) = w.x >= left && w.x < right && w.y >= top && w.y < bottom
    }
    val regions = listOf(
        Region(0, 0, 2400, 490), Region(0, 490, 1180, 1450),
        Region(0, 1450, 1180, 2670), Region(1190, 490, 2350, 1620),
        Region(1190, 1620, 2350, 2660), Region(1190, 2660, 2350, 3180)
    )
    private fun norm(s: String) = Normalizer.normalize(s.lowercase(java.util.Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").replace(Regex("[^a-z0-9]+"), " ").trim()
    private val number = Regex("^([0-9]+(?:[.,][0-9]+)?)(?:\\s*(?:kg|cm|%|kcal|bpm))?$", RegexOption.IGNORE_CASE)
    private fun num(s: String) = number.matchEntire(s.trim())?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull()?.takeIf { it.isFinite() }
    private val br = DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT)
    private val headerDate = Regex("\\b(\\d{2}/\\d{2}/\\d{4})\\b")
    private val clock = Regex("\\b([01]\\d|2[0-3]):[0-5]\\d(?::[0-5]\\d)?\\b")
    private val historyDate = Regex("^([0-9]{2})\\.([0-9]{2})\\.([0-9]{2})$")
    private fun dateValid(d: LocalDate?, today: LocalDate) = d?.takeIf { it.year >= 2000 && it <= today }
    private fun epoch(s: String, today: LocalDate): LocalDate? {
        val m = historyDate.matchEntire(s.trim()) ?: return null
        // This vendor prints the history axis as MM.dd.yy (not the header format).
        return dateValid(runCatching {
            LocalDate.of(2000 + m.groupValues[3].toInt(), m.groupValues[1].toInt(), m.groupValues[2].toInt())
        }.getOrNull(), today)
    }
    private fun time(s: String) = clock.find(s)?.value?.take(5)
    private fun row(date: LocalDate?, time: String?) = JSONObject()
        .put("date", date?.toString().orEmpty()).put("source", if (time == null) "Unique Health" else "Unique Health · $time")
    private fun put(row: JSONObject, key: String, n: Double?, max: Double, min: Double = 0.0) {
        if (n != null && n.isFinite() && n > 0.0 && n in min..max) row.put(key, n)
    }

    fun parse(words: List<Word>, today: LocalDate = LocalDate.now()): BioDocumentImport.Result {
        // A small amount of OCR position jitter is expected; sort rows then horizontal position.
        fun tokens(r: Region) = words.filter(r::contains).sortedWith(compareBy<Word> { (it.y / 16).toInt() }.thenBy { it.x })
        fun text(r: Region) = tokens(r).joinToString(" ") { it.text }
        fun has(r: Region, vararg keys: String): Boolean {
            val t = norm(text(r))
            fun close(a: String, b: String): Boolean {
                if (a == b) return true
                if (a.length < 5 || b.length < 4 || kotlin.math.abs(a.length-b.length)>1) return false
                if (a.length == b.length) return a.zip(b).count { it.first != it.second } <= 1
                val longer = if (a.length > b.length) a else b
                val shorter = if (a.length > b.length) b else a
                return longer.indices.any { i -> longer.removeRange(i,i+1) == shorter }
            }
            val pieces = t.split(' ')
            return keys.all { k -> t.contains(k) || pieces.any { close(k,it) } }
        }
        fun value(r: Region): Double? {
            val candidates = tokens(r).mapNotNull { num(it.text) }.distinct()
            return candidates.singleOrNull()
        }
        require(has(Region(0, 60, 650, 215), "unique", "health") &&
            has(Region(1120, 65, 2390, 215), "composicao", "humana") &&
            has(Region(0, 490, 1180, 588), "composicao", "corpo") &&
            has(Region(0, 895, 1180, 980), "sintese", "corpo")) {
            "Não reconheci o relatório Unique Health completo. Use a imagem original, sem recortes, na posição vertical."
        }
        val warnings = mutableListOf<String>()
        val header = text(Region(310, 345, 810, 420))
        val date = dateValid(headerDate.find(header)?.groupValues?.get(1)?.let { runCatching { LocalDate.parse(it, br) }.getOrNull() }, today)
        val reportTime = time(header)
        val current = row(date, reportTime)
        if (date == null) warnings.add("Data da avaliação não reconhecida: selecione a data correta na conferência.")
        fun slot(key: String, box: Region, max: Double, label: Region, vararg expected: String) {
            if (has(label, *expected)) put(current, key, value(box), max)
        }
        slot("ageYears", Region(830, 345, 1010, 410), 120.0, Region(815, 260, 1230, 348), "idade")
        slot("heightCm", Region(1320, 345, 1570, 410), 250.0, Region(1300, 265, 1730, 345), "altura")
        slot("physicalScore", Region(1800, 330, 1925, 412), 100.0, Region(1800, 250, 2350, 330), "pontuacao", "fisica")
        slot("weight", Region(965, 682, 1125, 722), 500.0, Region(965, 650, 1125, 685), "peso")
        // The composition rows have label, measurement, and a separate reference interval.
        fun comp(key: String, y: Int, max: Double, vararg expected: String) =
            slot(key, Region(389, y-27, 488, y+27), max, Region(135, y-27, 385, y+27), *expected)
        comp("waterKg", 618, 200.0, "agua", "total")
        comp("fatKg", 683, 300.0, "massa", "gorda")
        comp("proteinKg", 748, 100.0, "massa", "proteica")
        comp("mineralKg", 813, 50.0, "minerais")
        // Far-right value ONLY; the centre contains cutoffs and is never read.
        fun gauge(key: String, y: Int, max: Double, vararg expected: String) =
            slot(key, Region(1072, y-28, 1167, y+28), max, Region(64, y-32, 310, y+32), *expected)
        gauge("bmi", 1014, 150.0, "imc")
        gauge("heartRate", 1087, 300.0, "frequencia", "cardiaca")
        gauge("bmrKcal", 1160, 10000.0, "bmr")
        gauge("adiposityIndex", 1233, 1000.0, "adiposidade")
        gauge("proteinPct", 1306, 100.0, "proteica")
        gauge("whr", 1378, 3.0, "cintura", "quadril")
        gauge("muscle", 1583, 300.0, "massa", "muscular")
        if (current.has("muscle")) current.put("muscleUnit", "kg")
        gauge("skeletalKg", 1655, 200.0, "muscular", "esqueletica")
        gauge("skeletalPct", 1728, 100.0, "musculo", "esqueletico")
        gauge("boneKg", 1801, 30.0, "massa", "ossea")
        gauge("fat", 2007, 100.0, "relacao", "gordura")
        gauge("subcutaneousKg", 2079, 300.0, "gordura", "subcutanea")
        gauge("subcutaneousPct", 2152, 100.0, "gordura", "subcutanea")
        gauge("visceralLevel", 2225, 100.0, "gordura", "visceral")
        gauge("leanKg", 2296, 350.0, "livre", "gordura")
        if (has(Region(0, 2470, 390, 2545), "agua", "extracelular"))
            put(current, "extracellularKg", value(Region(365, 2482, 490, 2540)), 150.0)
        if (has(Region(0, 2545, 390, 2615), "agua", "intracelular"))
            put(current, "intracellularKg", value(Region(365, 2555, 490, 2615)), 150.0)
        slot("bodyAgeYears", Region(2220, 742, 2310, 797), 120.0, Region(1770, 735, 2150, 801), "idade", "corpo")
        if (has(Region(1770, 885, 2080, 940), "massa", "celular")) {
            // Last value with kg is the measurement; reference numbers in parentheses are not kg values.
            val cell = Regex("([0-9]+(?:[.,][0-9]+)?)\\s*kg\\b", RegexOption.IGNORE_CASE).findAll(text(Region(2065, 884, 2310, 940))).toList()
            if (cell.size == 1) put(current, "cellMassKg", cell.single().groupValues[1].replace(',', '.').toDoubleOrNull(), 200.0)
        }
        // Segment values use explicit kg suffixes, and their reference proportions are separate indexes.
        fun segment(key: String, ratio: String, r: Region, vararg expected: String) {
            if (!has(r, *expected)) return
            val s = text(r)
            fun suffix(unit: String): Double? {
                val matches = Regex("([0-9]+(?:[.,][0-9]+)?)\\s*$unit", RegexOption.IGNORE_CASE).findAll(s).toList()
                return matches.singleOrNull()?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull()
            }
            put(current, key, suffix("kg\\b"), 200.0)
            // Not a body fat percentage; this may exceed 100% of a vendor reference.
            put(current, ratio, suffix("%"), 1000.0)
        }
        segment("armLeftFatKg", "armLeftFatRefPct", Region(1190, 1720, 1650, 1806), "braco", "esquerdo", "gorda")
        segment("armRightFatKg", "armRightFatRefPct", Region(1970, 1720, 2345, 1810), "braco", "direito", "gorda")
        segment("trunkFatKg", "trunkFatRefPct", Region(1190, 1845, 1650, 1940), "tronco", "gorda")
        segment("legLeftFatKg", "legLeftFatRefPct", Region(1190, 1980, 1650, 2070), "perna", "esquerda", "gorda")
        segment("legRightFatKg", "legRightFatRefPct", Region(1970, 1980, 2345, 2070), "perna", "direita", "gorda")
        segment("armLeftMuscleKg", "armLeftMuscleRefPct", Region(1190, 2230, 1650, 2340), "braco", "esquerdo", "muscular")
        segment("armRightMuscleKg", "armRightMuscleRefPct", Region(1970, 2230, 2345, 2340), "braco", "direito", "muscular")
        segment("trunkMuscleKg", "trunkMuscleRefPct", Region(1190, 2365, 1650, 2450), "tronco", "muscular")
        segment("legLeftMuscleKg", "legLeftMuscleRefPct", Region(1190, 2500, 1650, 2610), "perna", "esquerda", "muscular")
        segment("legRightMuscleKg", "legRightMuscleRefPct", Region(1970, 2500, 2345, 2610), "perna", "direita", "muscular")
        val rows = mutableListOf<JSONObject>()
        fun hasMeasure(r: JSONObject) = r.keys().asSequence().any { key -> key !in setOf("date","source","ageYears","heightCm","physicalScore","bodyAgeYears") && !key.endsWith("Unit") }
        // The history has exactly eight time columns. Zeros are missing, not genuine historical measurements.
        for (x in listOf(1466, 1578, 1690, 1802, 1914, 2026, 2138, 2250)) {
            val dayTokens = tokens(Region(x-47, 3060, x+47, 3111))
            val day = dayTokens.mapNotNull { epoch(it.text, today) }.distinct().singleOrNull()
            val tm = time(text(Region(x-47, 3109, x+47, 3151)))
            if (day == null || tm == null) continue
            val past = row(day, tm)
            if (has(Region(1200, 2745, 1400, 2825), "peso"))
                put(past, "weight", value(Region(x-48, 2740, x+48, 2790)), 500.0)
            if (has(Region(1200, 2850, 1400, 2935), "muscular", "esqueletica"))
                put(past, "skeletalKg", value(Region(x-48, 2846, x+48, 2896)), 200.0)
            if (has(Region(1200, 2952, 1400, 3033), "relacao", "gordura"))
                put(past, "fat", value(Region(x-48, 2950, x+48, 3000)), 100.0)
            if (!hasMeasure(past)) continue
            if (day == date && tm == reportTime) {
                // Fill missing current slots from the equivalent timestamp, never overwrite.
                for (key in listOf("weight","skeletalKg","fat")) if (!current.has(key) && past.has(key)) current.put(key, past.get(key))
            } else rows.add(past)
        }
        if (hasMeasure(current)) rows.add(current)
        require(rows.isNotEmpty()) { "Nenhuma medida reconhecida. Use o arquivo original de alta resolução." }
        warnings.add("Confira todos os números com o original. Campos ilegíveis ou vazios não foram inventados; zeros do histórico foram ignorados.")
        if (!current.has("weight")) warnings.add("Peso atual não localizado; se necessário, registre-o manualmente.")
        return BioDocumentImport.Result(rows.sortedWith(compareBy<JSONObject> { it.optString("date") }.thenBy { it.optString("source") }), warnings)
    }
}
