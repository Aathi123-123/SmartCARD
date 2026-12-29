package com.smartcard.ai

import android.graphics.*
import androidx.test.platform.app.InstrumentationRegistry
import com.smartcard.ai.ocr.*
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.Assert.assertTrue

class BilingualTest {
    @Test fun capturedSample() = runBlocking {
        org.junit.Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("sample") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = com.smartcard.ai.data.db.AppDatabase.getDatabase(context).openHelper.readableDatabase
        val path = db.query("SELECT frontImagePath FROM cards WHERE email='ali@example.com' AND name LIKE 'Mohammed Ali%' AND company LIKE 'Al Noor Trading%' LIMIT 1").use {
            check(it.moveToFirst())
            it.getString(0)
        }
        val photo = requireNotNull(BitmapFactory.decodeFile(path))
        val r = engine.processCard(photo,null,CardLanguage.AUTO)
        assertTrue(r.rawText, (english + arabic).all { r.rawText.contains(it,true) } &&
            r.extractedInfo.name == english[1] && r.extractedInfo.company.equals(english[0],true) &&
            r.extractedInfo.designation == english[2] && r.extractedInfo.email == "ali@example.com" &&
            r.extractedInfo.phone.filter(Char::isDigit) == "12025550142")
    }
    private val engine = OcrEngine(InstrumentationRegistry.getInstrumentation().targetContext)
    private val english = listOf("Al Noor Trading LLC", "Mohammed Ali", "Sales Manager")
    private val arabic = listOf("شركة النور", "محمد علي", "مدير المبيعات")

    private fun sample(left: List<String>, right: List<String>, contact: Boolean): Bitmap {
        val bitmap = Bitmap.createBitmap(1500,900,Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 66f }
        left.forEachIndexed { i,line -> canvas.drawText(line,65f,150f+150*i,paint) }
        paint.textAlign = Paint.Align.RIGHT
        right.forEachIndexed { i,line -> canvas.drawText(line,1435f,150f+150*i,paint) }
        if (contact) {
            paint.textAlign = Paint.Align.LEFT
            canvas.drawText("ali@example.com",65f,635f,paint)
            canvas.drawText("+1 202 555 0142",65f,765f,paint)
        }
        return bitmap
    }

    private fun checkCard(twoSides: Boolean, reversed: Boolean = false) = runBlocking {
        val front = if (reversed) sample(arabic.drop(1) + arabic.first(), english.drop(1) + english.first(), true)
            else sample(english,if(twoSides) emptyList() else arabic,true)
        val back = if(twoSides) sample(emptyList(),arabic,false) else null
        val result = engine.processCard(front,back,CardLanguage.AUTO)
        val f = result.extractedInfo
        val missing = (english + arabic).filterNot { result.rawText.contains(it,true) }
        assertTrue("Missing $missing. OCR: ${result.rawText} Fields: ${f.name}, ${f.company}, ${f.designation}, ${f.email}, ${f.phone}",
            missing.isEmpty() && f.email == "ali@example.com" &&
                f.phone.filter(Char::isDigit) == "12025550142" &&
                listOf(f.company, f.name, f.designation).mapIndexed { i, field ->
                    field.equals(english[i], true) || field == arabic[i]
                }.all { it })
    }
    @Test fun columns() = checkCard(false)
    @Test fun reversedColumnsWithCompanyLast() = checkCard(false, reversed = true)
    @Test fun frontAndBack() = checkCard(true)
}
