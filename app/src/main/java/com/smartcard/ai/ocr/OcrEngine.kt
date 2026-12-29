package com.smartcard.ai.ocr

import android.content.Context
import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

data class OcrProcessResult(
    val rawText: String,
    val extractedInfo: ExtractedInformation,
    val classification: ClassificationResult,
    val processedImage: ImageAnalysisResult,
    val backImage: ImageAnalysisResult? = null,
    val capturePlace: String = "",
    val alternateCompany: String = ""
)

class OcrEngine(private val context: Context) {

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private val informationExtractor = InformationExtractor()
    private val languages = LanguageReader(context)
    private val cardClassifier = CardClassifier()
    val imageProcessor = ImageProcessor(context)

    suspend fun processCard(front: Bitmap, back: Bitmap?) = processCard(front, back, CardLanguage.selected(context))

    internal suspend fun processCard(front: Bitmap, back: Bitmap?, language: CardLanguage): OcrProcessResult = withContext(Dispatchers.Default) {
        val first = readSide(front, language)
        val second = back?.let { readSide(it, language) }
        val text = listOfNotNull(first.text, second?.text).filter { it.isNotBlank() }.joinToString("\n\n")
        val fields = if (second == null) first.fields else combineSides(first.fields, second.fields)
        OcrProcessResult(text, fields, cardClassifier.classify(text, fields),
            imageProcessor.analyze(front), back?.let(imageProcessor::analyze),
            alternateCompany = if (first.fields.company.isBlank()) second?.alternateCompany.orEmpty()
                else first.alternateCompany)
    }

    private suspend fun readSide(bitmap: Bitmap, language: CardLanguage): CardReading {
        var best = readOrientations(bitmap.height > bitmap.width) { angle ->
            recognizeWithMlKit(bitmap, angle)
        }
        if (language == CardLanguage.ENGLISH && best.orientationClear && !best.needsRetry) return best
        if (best.needsRetry && !best.orientationClear) {
            val enhanced = imageProcessor.enhanceForOcr(bitmap)
            best = best.betterOf(recognizeWithMlKit(enhanced, best.rotation, enhanced = true))
        }
        val reading = try {
            val angle = if (best.confidence >= .7f && best.usable) best.rotation else 0
            var other = languages.read(bitmap, language, angle)
            if (angle != best.rotation && other.confidence < .4f) {
                val retry = languages.read(bitmap, language, best.rotation)
                if (retry.confidence > other.confidence) other = retry
            }
            multilingualResult(best, other, language)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) { best }
        return if (reading.usable || reading.confidence >= .45f) reading else CardReading("", ExtractedInformation())
    }

    private suspend fun recognizeWithMlKit(bitmap: Bitmap, rotation: Int, enhanced: Boolean = false): CardReading {
        val inputImage = InputImage.fromBitmap(bitmap, rotation)
        // Allow extra time for model initialization only on the first scan.
        val timeout = if (rotation == 0 && !enhanced) 20_000L else 3_000L
        val result = withTimeoutOrNull(timeout) {
            suspendCancellableCoroutine<Text?> { continuation ->
                recognizer.process(inputImage)
                    .addOnSuccessListener { if (continuation.isActive) continuation.resume(it) }
                    .addOnFailureListener {
                        if (continuation.isActive) continuation.resume(null)
                    }
                    .addOnCanceledListener { if (continuation.isActive) continuation.resume(null) }
            }
        } ?: return CardReading("", ExtractedInformation(), rotation)

        val lines = result.textBlocks.flatMap { it.lines }
        val boxes = lines.mapNotNull { line ->
            val box = line.boundingBox ?: return@mapNotNull null
            CardLine(line.text, box.left, box.top, box.width(), box.height())
        }
        val confidence = lines.map { it.confidence }.filter { it > 0f }.average()
        return CardReading(result.text, informationExtractor.extract(result.text, boxes), rotation,
            if (confidence.isNaN()) 0f else confidence.toFloat())
    }
}
