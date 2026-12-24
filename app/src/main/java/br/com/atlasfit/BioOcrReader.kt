package br.com.atlasfit

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/** On-device bundled Latin OCR; no network call or cloud model for health reports. */
internal object BioOcrReader {
    fun image(bytes: ByteArray): BioDocumentImport.Result {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Imagem inválida." }
        require(bounds.outWidth.toLong() * bounds.outHeight <= 55_000_000L) { "Imagem muito grande. Exporte em resolução menor." }
        var sample = 1
        while (bounds.outWidth / sample > 4200 || bounds.outHeight / sample > 6000) sample *= 2
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }) ?: error("Imagem indisponível.")
        return try { report(bitmap) } finally { bitmap.recycle() }
    }

    private fun report(bitmap: Bitmap): BioDocumentImport.Result {
        val aspect = bitmap.width.toDouble() / bitmap.height
        require(aspect in 0.68..0.75 && bitmap.width >= 800) {
            "Use o relatório Unique Health original, vertical, completo e sem recorte."
        }
        val recognized = mutableListOf<UniqueHealthImport.Word>()
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val supplements = listOf(UniqueHealthImport.Region(956,652,1135,734), UniqueHealthImport.Region(1072,2190,1167,2260))
            for ((i,r) in (UniqueHealthImport.regions + supplements).withIndex()) {
                // Tiny contrast-limited measurements may require a second crop. Never duplicate an already detected numeric token.
                if (i >= UniqueHealthImport.regions.size && recognized.any { w ->
                    r.contains(w) && Regex("^[0-9]+(?:[.,][0-9]+)?(?:kg)?$", RegexOption.IGNORE_CASE).matches(w.text.trim())
                }) continue
                val left = (r.left / 2400.0 * bitmap.width).roundToInt().coerceIn(0, bitmap.width-1)
                val right = (r.right / 2400.0 * bitmap.width).roundToInt().coerceIn(left+1, bitmap.width)
                val top = (r.top / 3377.0 * bitmap.height).roundToInt().coerceIn(0, bitmap.height-1)
                val bottom = (r.bottom / 3377.0 * bitmap.height).roundToInt().coerceIn(top+1, bitmap.height)
                val part = Bitmap.createBitmap(bitmap,left,top,right-left,bottom-top)
                val target = minOf(1500,part.width*4).coerceAtLeast(part.width)
                val tile = if (target > part.width) Bitmap.createScaledBitmap(part,target,(part.height*target.toDouble()/part.width).roundToInt().coerceAtLeast(1),true) else part
                try {
                    val result = Tasks.await(recognizer.process(InputImage.fromBitmap(tile,0)), 45, TimeUnit.SECONDS)
                    for (block in result.textBlocks) for (line in block.lines) for (element in line.elements) {
                        val box = element.boundingBox ?: continue
                        val x = (left + box.exactCenterX() * part.width / tile.width) * 2400.0 / bitmap.width
                        val y = (top + box.exactCenterY() * part.height / tile.height) * 3377.0 / bitmap.height
                        if (recognized.none { old -> old.text == element.text && kotlin.math.abs(old.x-x)<7 && kotlin.math.abs(old.y-y)<7 })
                            recognized.add(UniqueHealthImport.Word(element.text,x,y))
                    }
                } finally {
                    if (tile !== part) tile.recycle()
                    if (part !== bitmap) part.recycle()
                }
            }
        } finally { recognizer.close() }
        return UniqueHealthImport.parse(recognized)
    }

    /** Render PDF pages locally; intended for the full-page Unique Health layout. */
    fun pdf(context: Context, bytes: ByteArray): BioDocumentImport.Result {
        val temp = File.createTempFile("bio-local-", ".pdf", context.cacheDir)
        try {
            temp.writeBytes(bytes)
            val rows = mutableListOf<org.json.JSONObject>()
            val warnings = mutableListOf<String>()
            ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                // PdfRenderer owns the descriptor. A second close is harmless on Android.
                PdfRenderer(descriptor).use { renderer ->
                    require(renderer.pageCount in 1..5) { "Para OCR, selecione um PDF de até 5 páginas." }
                    for (index in 0 until renderer.pageCount) renderer.openPage(index).use pageUse@{ page ->
                        val height = (2400.0 * page.height / page.width).roundToInt()
                        if (height !in 3000..3600) {
                            warnings.add("Página ${index+1} ignorada: proporção diferente do laudo completo.")
                            return@pageUse
                        }
                        val bitmap = Bitmap.createBitmap(2400,height,Bitmap.Config.ARGB_8888)
                        try {
                            bitmap.eraseColor(Color.WHITE)
                            page.render(bitmap,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            val result = runCatching { report(bitmap) }
                            result.onSuccess { rows.addAll(it.rows); warnings.addAll(it.warnings) }
                                .onFailure { warnings.add("Página ${index+1}: layout ou medidas não reconhecidos.") }
                        } finally { bitmap.recycle() }
                    }
                }
            }
            require(rows.isNotEmpty()) { "PDF sem laudo Unique Health reconhecível. Use a imagem original ou uma planilha." }
            return BioDocumentImport.Result(rows, warnings.distinct())
        } finally { temp.delete() }
    }
}
