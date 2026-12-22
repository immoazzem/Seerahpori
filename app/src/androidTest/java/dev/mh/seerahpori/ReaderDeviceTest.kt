package dev.mh.seerahpori

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith

/** Real Android PDF and file descriptor APIs are required. No account or network required. */
@RunWith(AndroidJUnit4::class)
class ReaderDeviceTest {
    @Test fun rendersLocalPdfAndCleansTemporaryFile() {
        val pdf=android.graphics.pdf.PdfDocument()
        repeat(2) { i ->
            val page=pdf.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(200,300,i+1).create())
            page.canvas.drawColor(if(i==0) android.graphics.Color.RED else android.graphics.Color.BLUE)
            pdf.finishPage(page)
        }
        val bytes=java.io.ByteArrayOutputStream().also { pdf.writeTo(it) }.toByteArray()
        pdf.close()
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val before=context.cacheDir.listFiles().orEmpty().map { it.name }.toSet()
        StudyPdf.fromStream(context) { it.write(bytes) }.use { reader ->
            Assert.assertEquals(2,reader.count)
            val image=reader.page(1)
            Assert.assertEquals(2200,image.height)
            val pixel=image.getPixel(200,200)
            Assert.assertTrue(android.graphics.Color.blue(pixel)>200)
            Assert.assertTrue(android.graphics.Color.red(pixel)<40)
            val out=java.io.ByteArrayOutputStream()
            reader.export(out) { false }
            Assert.assertArrayEquals(bytes,out.toByteArray())
            Assert.assertTrue(context.cacheDir.listFiles().orEmpty().none { it.name.startsWith("study-") && it.name !in before })
            image.recycle()
        }
    }
}
