package dev.mh.seerahpori

import android.content.Context
import android.net.Uri
import android.util.Base64
import android.webkit.*
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import org.jsoup.nodes.Document
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.URI
import java.util.UUID
import kotlin.coroutines.resume

enum class LessonTool(val id:String,val limit:Int) {
    Notes("notes",5000), Homework("homework",5000), Quiz("quiz",0), Ask("ask",2000);

    companion object {
        fun available(doc:Document):List<LessonTool> =
            doc.select(".class-tabs__bar [role=tab]").mapNotNull { node ->
                val suffix=node.attr("aria-controls").substringAfterLast("-panel-","")
                entries.firstOrNull { it.id==suffix }
            }.distinct()
    }
}

internal class Attachment private constructor(val mime:String,val bytes:ByteArray,val filename:String) {
    val image get()=mime.startsWith("image/")
    companion object {
        private val formats=mapOf("image/jpeg" to "jpg","image/webp" to "webp","image/png" to "png",
            "audio/mpeg" to "mp3","audio/mp4" to "m4a","audio/x-m4a" to "m4a","audio/ogg" to "ogg",
            "audio/wav" to "wav","audio/x-wav" to "wav","audio/aac" to "aac","audio/webm" to "webm","audio/3gpp" to "3gp")
        fun allowed(mime:String,n:Int)=mime in formats && n in 1..(if(mime.startsWith("image/")) 5 else 12)*1024*1024
        suspend fun read(context:Context,uri:Uri,image:Boolean):Attachment=withContext(Dispatchers.IO) {
            require(uri.scheme=="content")
            val resolver=context.contentResolver
            val mime=resolver.getType(uri)?.lowercase().orEmpty()
            require(allowed(mime,1) && image==mime.startsWith("image/"))
            val bytes=checkNotNull(resolver.openInputStream(uri)).use { input ->
                val out=ByteArrayOutputStream()
                val buf=ByteArray(32768)
                while(true) {
                    ensureActive()
                    val n=input.read(buf)
                    if(n<0) break
                    require(allowed(mime,out.size()+n))
                    out.write(buf,0,n)
                }
                require(out.size()>0)
                out.toByteArray()
            }
            if(image) {
                val options=android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds=true }
                android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.size,options)
                require(options.outWidth>0 && options.outHeight>0 && options.outMimeType==mime)
            }
            Attachment(mime,bytes,"homework."+formats.getValue(mime))
        }
    }
}

internal data class Answer(val body:String="",val link:String="",val attachment:Attachment?=null) {
    fun valid(tool:LessonTool):Boolean {
        if(tool==LessonTool.Quiz || body.length>tool.limit || link.length>2000) return false
        if((attachment!=null || link.isNotEmpty()) && tool!=LessonTool.Homework) return false
        if(link.isNotEmpty()) {
            val u=runCatching { URI(link) }.getOrNull() ?: return false
            if(u.scheme !in setOf("https","http") || u.host.isNullOrBlank() || u.userInfo!=null) return false
        }
        return body.isNotBlank() || link.isNotBlank() || attachment!=null
    }
    override fun toString()="Answer(private)"
}

internal data class ToolSnapshot(
    val status:String="",val task:String="",val entries:List<String> = emptyList(),val empty:String="",
    val error:String="",val canWrite:Boolean=false,val confirmed:Boolean=false,val result:String="",
    val image:Boolean=false,val audio:Boolean=false,val hint:String="",
    val question:String="",val at:Int=-1,val total:Int=0,val progress:String="",
    val options:List<String> = emptyList(),val selected:Int=-1,val answered:List<Boolean> = emptyList(),
    val jumps:List<Boolean> = emptyList(),val back:Boolean=false,val next:Boolean=false,
    val submit:Boolean=false,val restart:Boolean=false,val label:String="",val linkAllowed:Boolean=false
) {
    override fun toString()="ToolSnapshot(private)"
    fun acknowledges(tool:LessonTool,before:ToolSnapshot,answer:Answer):Boolean {
        if(error.isNotBlank()) return false
        return when(tool) {
            LessonTool.Notes,LessonTool.Ask -> {
                val message=answer.body.trim()
                message.isNotEmpty() && entries.count { row->row.lines().any { it.trim()==message } ||
                    (message.contains('\n') && row.contains(message)) } >
                    before.entries.count { row->row.lines().any { it.trim()==message } ||
                        (message.contains('\n') && row.contains(message)) }
            }
            LessonTool.Homework,LessonTool.Quiz -> confirmed && !before.confirmed
        }
    }
    companion object {
        fun decode(o:JSONObject):ToolSnapshot {
            fun str(k:String)=o.optString(k,"").take(9000)
            fun flag(k:String)=o.optBoolean(k,false)
            fun array(k:String)=o.optJSONArray(k) ?: JSONArray()
            fun words(k:String,max:Int)=array(k).let { a-> List(minOf(max,a.length())) { a.optString(it).take(9000) } }
            fun flags(k:String)=array(k).let { a-> List(minOf(100,a.length())) { a.optBoolean(it) } }
            return ToolSnapshot(str("status"),str("task"),words("entries",80),str("empty"),
                str("error"),flag("canWrite"),flag("confirmed"),str("result"),flag("image"),flag("audio"),
                str("hint"),str("question"),o.optInt("at",-1),o.optInt("total",0).coerceIn(0,100),
                str("progress"),words("options",12),o.optInt("selected",-1),flags("answered"),flags("jumps"),
                flag("back"),flag("next"),flag("submit"),flag("restart"),str("label"),flag("linkAllowed"))
        }
    }
}

/** The classroom is native. This separate, unmounted renderer runs the site's own form handlers.
 * No JavaScript interface, password access, arbitrary navigation or native completion event. */
internal class ToolSession(context:Context,private val url:String,private val tab:LessonTool) {
    companion object {
        fun samePage(expected:String,actual:String?)=Student.lesson(expected)==expected && expected==actual
    }
    private val program=context.assets.open("lesson-tools.js").bufferedReader().use { it.readText() }
    private var closed=false
    private var login=false
    private var failed=false
    private var ready=false
    private val view=WebView(context).apply {
        require(samePage(this@ToolSession.url,this@ToolSession.url))
        configureForStudy()
        settings.cacheMode=WebSettings.LOAD_NO_CACHE
        settings.blockNetworkImage=true
        importantForAutofill=android.view.View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        webViewClient=object:WebViewClient() {
            override fun shouldOverrideUrlLoading(v:WebView,r:WebResourceRequest):Boolean {
                if(!r.isForMainFrame) return true
                val dest=r.url.toString()
                if(Site.login(dest)) login=true
                return !samePage(this@ToolSession.url,dest)
            }
            override fun shouldInterceptRequest(v:WebView,r:WebResourceRequest):WebResourceResponse? {
                val dest=r.url.toString()
                if((r.isForMainFrame && samePage(this@ToolSession.url,dest)) ||
                    (!r.isForMainFrame && dest.startsWith(Site.ROOT+"/") && Site.trusted(dest))) return null
                return WebResourceResponse("text/plain","utf-8",ByteArrayInputStream(ByteArray(0)))
            }
            override fun onPageStarted(v:WebView,dest:String?,icon:android.graphics.Bitmap?) {
                if(!samePage(this@ToolSession.url,dest)) { login=Site.login(dest); failed=true; v.stopLoading() }
            }
            override fun onPageFinished(v:WebView,dest:String?) {
                if(Site.login(dest)) login=true
                ready=samePage(this@ToolSession.url,dest)
            }
            override fun onReceivedError(v:WebView,r:WebResourceRequest,e:WebResourceError) {
                if(r.isForMainFrame) failed=true
            }
            override fun onReceivedHttpError(v:WebView,r:WebResourceRequest,e:WebResourceResponse) {
                if(r.isForMainFrame) { failed=true;login=e.statusCode==401 }
            }
            override fun onRenderProcessGone(v:WebView,d:RenderProcessGoneDetail):Boolean {
                failed=true;closed=true;v.destroy();return true
            }
        }
        loadUrl(this@ToolSession.url)
    }

    private suspend fun invoke(args:JSONObject):JSONObject {
        if(login) throw SignInNeeded()
        check(!closed && !failed && samePage(url,view.url))
        args.put("url",url).put("tab",tab.id)
        val raw=withTimeoutOrNull(8000L) {
            suspendCancellableCoroutine<String?> { task ->
                view.evaluateJavascript("JSON.stringify("+program+"("+args+"))") {
                    if(task.isActive) task.resume(it)
                }
            }
        }
        check(!closed && !failed && samePage(url,view.url))
        val obj=JSONObject(JSONTokener(checkNotNull(raw)).nextValue() as String)
        if(obj.optString("state")=="login") throw SignInNeeded()
        return obj
    }
    suspend fun discover():List<LessonTool> {
        repeat(45) {
            if(login) throw SignInNeeded()
            check(!failed && !closed)
            if(ready) {
                val fields=invoke(JSONObject().put("op","discover")).optJSONArray("tabs")
                if(fields!=null && fields.length()>0) return LessonTool.entries.filter { tool ->
                    (0 until fields.length()).any { fields.optString(it)==tool.id }
                }
            }
            delay(300)
        }
        return emptyList()
    }
    suspend fun read():ToolSnapshot {
        repeat(75) {
            if(login) throw SignInNeeded()
            check(!failed && !closed)
            if(ready) {
                val v=invoke(JSONObject().put("op","read"))
                when(v.optString("state")) {
                    "ok" -> return ToolSnapshot.decode(v)
                    "wait" -> Unit
                    else -> error("Unexpected lesson")
                }
            }
            delay(330)
        }
        error("Panel unavailable")
    }
    suspend fun perform(op:String,before:ToolSnapshot,answer:Answer,index:Int):ToolSnapshot {
        fun args(action:String)=JSONObject().put("op",action).put("at",before.at)
            .put("index",index).put("question",before.question).put("options",JSONArray(before.options))
            .put("label",before.label).put("task",before.task)
            .put("total",before.total).put("selected",before.selected).put("answered",JSONArray(before.answered))
            .put("submit",before.submit).put("restart",before.restart).put("confirmed",before.confirmed)
            .put("result",before.result)
            .put("body",answer.body).put("link",answer.link)
        val attachmentId=answer.attachment?.let { UUID.randomUUID().toString() }
        if(tab!=LessonTool.Quiz) {
            check(op=="submit" && answer.valid(tab) && before.canWrite)
            check(invoke(args("prepare")).getString("state")=="prepared")
            answer.attachment?.let { file ->
                check(tab==LessonTool.Homework && (if(file.image) before.image else before.audio))
                // Bound the JavaScript messages and keep the file out of WebView storage.
                val step=96*1024
                for(offset in file.bytes.indices step step) {
                    val length=minOf(step,file.bytes.size-offset)
                    val data=Base64.encodeToString(file.bytes,offset,length,Base64.NO_WRAP)
                    check(invoke(args("attach").put("mime",file.mime).put("filename",file.filename)
                        .put("offset",offset).put("size",file.bytes.size).put("data",data)
                        .put("attachmentId",attachmentId))
                        .getString("state")=="prepared")
                }
            }
            delay(350)
        }
        val command=args(op)
        answer.attachment?.let { file ->
            command.put("file",file.filename).put("mime",file.mime).put("size",file.bytes.size)
                .put("attachmentId",attachmentId)
        }
        check(invoke(command).getString("state")=="clicked")
        repeat(if(op=="submit") 20 else 12) {
            delay(if(op=="submit") 550 else 150)
            val now=read()
            if(now.error.isNotBlank()) return now
            when(op) {
                "submit" -> if(now.acknowledges(tab,before,answer)) return now
                "restart" -> if(now.question.isNotBlank()) return now
                "select" -> if(now.selected==index || now.at!=before.at) return now
                else -> if(now.at!=before.at) return now
            }
        }
        error("Unconfirmed action")
    }
    fun close() {
        if(!closed) {
            closed=true
            view.stopLoading()
            view.webViewClient=WebViewClient()
            view.destroy()
        }
    }
}
