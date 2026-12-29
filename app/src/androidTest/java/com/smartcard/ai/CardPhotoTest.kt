package com.smartcard.ai

import android.graphics.*
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.smartcard.ai.data.db.AppDatabase
import com.smartcard.ai.data.repository.CardRepository
import com.smartcard.ai.notification.FollowUpNotificationManager
import com.smartcard.ai.ocr.OcrEngine
import com.smartcard.ai.ui.screens.scan.Crop
import com.smartcard.ai.ui.screens.scan.CardOutline
import com.smartcard.ai.ui.screens.scan.Corner
import com.smartcard.ai.ui.screens.scan.Photo
import com.smartcard.ai.ui.screens.scan.ScanViewModel
import com.smartcard.ai.ui.screens.verify.VerifyViewModel
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class CardPhotoTest {
    @Test fun tiltedCardExcludesBackground() {
        val source = Bitmap.createBitmap(400,400,Bitmap.Config.ARGB_8888)
        val canvas = Canvas(source)
        canvas.drawColor(Color.MAGENTA)
        canvas.drawPath(Path().apply {
            moveTo(60f,80f); lineTo(360f,120f); lineTo(340f,320f); lineTo(40f,280f); close()
        }, Paint().apply { color = Color.WHITE })
        val shape = CardOutline(listOf(Corner(.16f,.21f),Corner(.89f,.31f),
            Corner(.84f,.79f),Corner(.11f,.69f)))
        val trimmed = requireNotNull(shape.straighten(source))
        for (card in listOf(Photo(trimmed), Photo(trimmed).rotate())) {
            val result = card.render()
            for (x in 0 until result.width) for (y in 0 until result.height)
                assertEquals(Color.WHITE, result.getPixel(x,y))
        }
    }

    private fun makeSide(title: String, subtitle: String): Bitmap {
        val photo = Bitmap.createBitmap(1000, 600, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(photo)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 58f }
        canvas.drawText(title, 100f, 180f, paint)
        canvas.drawText(subtitle, 100f, 340f, paint)
        return photo
    }

    @Test fun editAndSaveBothFormats() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val repo = CardRepository(database.cardDao())
        val engine = OcrEngine(context)
        val files = mutableListOf<File>()
        try {
            val front = Photo(makeSide("Green River Ltd", "Alex Kim"), crop = Crop(.05f,.05f,.95f,.95f))
            val back = Photo(makeSide("hello@example.org", "9876543210"))
            val rotated = front.rotate().render()
            assertEquals(540, rotated.width)
            assertEquals(900, rotated.height)
            val scanner = ScanViewModel(engine)
            scanner.front = front
            scanner.reverse = true
            assertTrue(scanner.cancelCamera())
            assertSame(front, scanner.current)
            for (two in listOf(false, true)) {
                val result = engine.processCard(front.render(), if (two) back.render() else null)
                assertTrue(result.rawText.contains("Green", ignoreCase = true))
                if (two) assertTrue(result.rawText.contains("example.org", ignoreCase = true))
                val vm = VerifyViewModel(repo, FollowUpNotificationManager(context), engine.imageProcessor)
                val saved = CompletableDeferred<Long>()
                withContext(Dispatchers.Main) {
                    vm.setInitialOcrResult(result)
                    vm.saveCardDirectly(requireNotNull(vm.cardState.value)) { saved.complete(it) }
                }
                val card = requireNotNull(repo.getCardByIdDirect(withTimeout(15000) { saved.await() }))
                files.add(File(card.frontImagePath))
                if (card.backImagePath.isNotBlank()) files.add(File(card.backImagePath))
                assertEquals(two, card.backImagePath.isNotBlank())
                assertEquals(900, BitmapFactory.decodeFile(card.frontImagePath).width)
                if (two) {
                    assertNotEquals(card.frontImagePath, card.backImagePath)
                    assertEquals(1000, BitmapFactory.decodeFile(card.backImagePath).width)
                }
            }
        } finally {
            files.forEach { it.delete() }
            database.close()
        }
    }
}
