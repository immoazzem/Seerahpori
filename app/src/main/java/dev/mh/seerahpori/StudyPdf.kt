package dev.mh.seerahpori

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.*
import android.print.*
import kotlinx.coroutines.*
import java.io.*
import java.net.URI
import javax.net.ssl.HttpsURLConnection
import kotlin.math.*

/** Use only explicit download actions. Never give Drive the learner's site credentials. */
internal object PdfTransfer {
    const val LIMIT = 64 * 1024 * 1024
    fun fetch(raw:String, output:OutputStream, checkActive:()->Unit) {
        require(StudyDocuments.downloadId(raw)!=null)
        var url=URI(raw)
        repeat(6) {
            checkActive()
            require(StudyDocuments.downloadTarget(url.toString()))
            val connection=url.toURL().openConnection() as HttpsURLConnection
            try {
                connection.instanceFollowRedirects=false
                connection.connectTimeout=12000
                connection.readTimeout=25000
                connection.useCaches=false
                connection.setRequestProperty("Accept","application/pdf, application/octet-stream")
                when(connection.responseCode) {
                    301,302,303,307,308 -> url=url.resolve(checkNotNull(connection.getHeaderField("Location")))
                    200 -> {
                        check(connection.contentLengthLong<=LIMIT)
                        connection.inputStream.buffered().use { copyPdf(it,output,LIMIT,checkActive) }
                        return
                    }
                    else -> throw IOException("Document unavailable")
                }
            } finally { connection.disconnect() }
        }
        throw IOException("Too many redirects")
    }

    fun copyPdf(input:InputStream, output:OutputStream, limit:Int, checkActive:()->Unit) {
        val head=ByteArray(5)
        DataInputStream(input).readFully(head)
        require(head.contentEquals("%PDF-".toByteArray()) && limit>=5)
        output.write(head)
        val buffer=ByteArray(32768)
        var count=5
        while(true) {
            checkActive()
            val n=input.read(buffer)
            if(n<0) break
            count+=n
            require(count<=limit)
            output.write(buffer,0,n)
        }
    }
}

internal class StudyPdf private constructor(
    private val renderer:PdfRenderer,
    private val source:FileInputStream
): Closeable {
    val count=renderer.pageCount
    private var closed=false

    companion object {
        fun open(context:Context,url:String,checkActive:()->Unit):StudyPdf =
            fromStream(context) { PdfTransfer.fetch(url,it,checkActive);checkActive() }

        internal fun fromStream(context:Context,write:(OutputStream)->Unit):StudyPdf {
            val temp=File.createTempFile("study-", ".pdf", context.cacheDir)
            try {
                // Unlink before receiving bytes. Only our open descriptors can see the contents.
                val output=temp.outputStream()
                output.use { stream ->
                    val input=temp.inputStream()
                    try {
                        val handle=ParcelFileDescriptor.open(temp,ParcelFileDescriptor.MODE_READ_ONLY)
                        try {
                            check(temp.delete())
                            write(stream)
                            stream.flush()
                            val renderer=PdfRenderer(handle)
                            if(renderer.pageCount<1) {
                                renderer.close()
                                error("Empty document")
                            }
                            return StudyPdf(renderer,input)
                        } catch(e:Throwable) { handle.close();throw e }
                    } catch(e:Throwable) { input.close();throw e }
                }
            } finally { if(temp.exists()) temp.delete() }
        }
    }

    @Synchronized fun page(index:Int):Bitmap {
        check(!closed)
        return renderer.openPage(index).use { page ->
            check(page.width>0 && page.height>0)
            val scale=2200f/max(page.width,page.height)
            val image=Bitmap.createBitmap(max(1,(page.width*scale).toInt()),max(1,(page.height*scale).toInt()),Bitmap.Config.ARGB_8888)
            image.eraseColor(Color.WHITE)
            page.render(image,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            image
        }
    }

    @Synchronized fun export(output:OutputStream,cancel:()->Boolean) {
        check(!closed)
        source.channel.position(0)
        val data=ByteArray(32768)
        while(true) {
            if(cancel()) throw InterruptedIOException()
            val n=source.read(data)
            if(n<0) break
            output.write(data,0,n)
        }
    }
    @Synchronized override fun close() {
        if(!closed) {
            closed=true
            try { renderer.close() } finally { source.close() }
        }
    }
}

internal class BookPrintAdapter(private val pdf:StudyPdf,private val title:String,private val allowed:()->Boolean={true}):PrintDocumentAdapter() {
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    override fun onLayout(oldAttributes:PrintAttributes?,newAttributes:PrintAttributes,cancellationSignal:CancellationSignal,
                          callback:LayoutResultCallback,extras:Bundle?) {
        if(cancellationSignal.isCanceled || !allowed()) callback.onLayoutCancelled()
        else callback.onLayoutFinished(PrintDocumentInfo.Builder(title).setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .setPageCount(pdf.count).build(),oldAttributes!=newAttributes)
    }
    override fun onWrite(pages:Array<out PageRange>,destination:ParcelFileDescriptor,signal:CancellationSignal,callback:WriteResultCallback) {
        scope.launch {
            val done=withContext(Dispatchers.IO) {
                runCatching {
                    ParcelFileDescriptor.AutoCloseOutputStream(destination).use { out ->
                        pdf.export(out) { signal.isCanceled || !isActive || !allowed() }
                    }
                }.isSuccess
            }
            when {
                signal.isCanceled || !allowed() -> callback.onWriteCancelled()
                done -> callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                else -> callback.onWriteFailed(null)
            }
        }
    }
    override fun onFinish() { scope.cancel() }
}
