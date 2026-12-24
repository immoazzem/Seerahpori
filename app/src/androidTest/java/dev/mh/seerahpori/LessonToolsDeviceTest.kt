package dev.mh.seerahpori

import android.annotation.SuppressLint
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Exercise the actual adapter in Android WebView with a synthetic, network-disabled classroom. */
@RunWith(AndroidJUnit4::class)
class LessonToolsDeviceTest {
    private val url="https://example.invalid/learn/test/unit"
    private val markup="""
        <!doctype html><html><head><meta charset="utf-8"></head><body>
        <div class="class-tabs__bar">
        <button role="tab" aria-controls="x-panel-notes" aria-selected="true">Notes</button>
        <button role="tab" aria-controls="x-panel-homework">Work</button>
        <button role="tab" aria-controls="x-panel-ask">Ask</button>
        <button role="tab" aria-controls="x-panel-quiz">Quiz</button>
        </div><section><div class="class-tabs__head"><p>Lesson</p></div>
        <div role="tabpanel" id="x-panel-notes"><div class="note-panel">
        <textarea class="note-panel__input" maxlength="5000"></textarea>
        <button class="note-panel__add" disabled>Add</button>
        <div class="note-list"><div class="note-list__empty">Empty</div></div></div></div>
        <div role="tabpanel" id="x-panel-homework" hidden><div class="hw-panel">
          <p class="hw-task__text">Summarise</p><form class="hw-form">
          <textarea maxlength="5000"></textarea><input type="url">
          <div class="hw-media"><input type="file" accept="image/*"><input type="file" accept="audio/*"></div>
          <button type="button" class="hw-form__submit">Send</button></form>
        </div></div>
        <div role="tabpanel" id="x-panel-ask" hidden><div class="chat">
          <div class="chat__list"></div><textarea class="chat__input" maxlength="2000"></textarea>
          <button class="chat__send is-mic">Ask</button></div></div>
        <div role="tabpanel" id="x-panel-quiz" hidden><div class="quiz">
          <button class="quiz-step__dot is-current">1</button><button class="quiz-step__dot">2</button>
          <div class="quiz-q"><b class="quiz-q__text">Question one</b>
          <label class="quiz-opt"><input type="radio" name="a"><span class="quiz-opt__text">First</span></label>
          <label class="quiz-opt"><input type="radio" name="a"><span class="quiz-opt__text">Second</span></label></div>
          <button class="quiz-step__back" disabled>Back</button><button class="quiz-step__next" disabled>Next</button>
        </div></div></section>
        <script>
        const q=s=>document.querySelector(s), a=s=>Array.from(document.querySelectorAll(s));
        a('[role=tab]').forEach(t=>t.onclick=()=>{
          a('[role=tab]').forEach(b=>b.setAttribute('aria-selected',String(b===t)));
          a('[role=tabpanel]').forEach(p=>p.hidden=p.id!==t.getAttribute('aria-controls'));
        });
        const note=q('.note-panel__input'), ask=q('.chat__input');
        note.oninput=()=>q('.note-panel__add').disabled=!note.value;
        ask.oninput=()=>q('.chat__send').classList.toggle('is-mic',!ask.value);
        function append(area,list) {
          const item=document.createElement('p'); item.innerText=area.value;
          q(list).append(item); area.value=''; area.dispatchEvent(new Event('input'));
        }
        q('.note-panel__add').onclick=()=>append(note,'.note-list');
        q('.chat__send').onclick=()=>append(ask,'.chat__list');
        q('.hw-form__submit').onclick=()=>{
          const f=q('.hw-media input').files[0];
          if(f && f.size===6 && q('input[type=url]').value==='https://example.invalid/task')
            q('.hw-form').outerHTML='<p>Submitted</p>';
        };
        const next=q('.quiz-step__next'), dots=a('.quiz-step__dot');
        a('input[type=radio]').forEach(r=>r.onchange=()=>next.disabled=false);
        next.onclick=()=>{
          if(next.innerText==='Submit') q('.quiz').innerHTML='<div class="quiz-result">Score 2</div>';
          else {
            dots[0].classList.remove('is-current'); dots[1].classList.add('is-current');
            q('.quiz-q__text').innerText='Question two'; next.innerText='Submit';
            a('input[type=radio]').forEach(r=>r.checked=false); next.disabled=true;
          }
        };
        </script></body></html>
    """.trimIndent()

    @SuppressLint("SetJavaScriptEnabled")
    @Test fun lessonFormsAndScopedActions() {
        val inst=InstrumentationRegistry.getInstrumentation()
        val ctx=inst.targetContext
        val program=ctx.assets.open("lesson-tools.js").bufferedReader().use {it.readText()}
        val ready=CountDownLatch(1)
        lateinit var view:WebView
        inst.runOnMainSync {
            view=WebView(ctx)
            view.settings.blockNetworkLoads=true
            view.settings.javaScriptEnabled=true
            view.webViewClient=object:WebViewClient() {
                override fun onPageFinished(v:WebView,u:String?) {ready.countDown()}
            }
            view.loadDataWithBaseURL(url,markup,"text/html","utf-8",null)
        }
        fun invoke(tab:String,op:String="read",params:JSONObject=JSONObject(),page:String=url):JSONObject {
            val response=CountDownLatch(1)
            var raw:String?=null
            params.put("tab",tab).put("op",op).put("url",page)
            inst.runOnMainSync {
                view.evaluateJavascript("JSON.stringify("+program+"("+params+"))") {
                    raw=it
                    response.countDown()
                }
            }
            assertTrue("Adapter timeout",response.await(10,TimeUnit.SECONDS))
            return JSONObject(JSONTokener(checkNotNull(raw)).nextValue() as String)
        }
        fun state(expected:String,r:JSONObject)=assertEquals(expected,r.getString("state"))
        try {
            assertTrue("Fixture timeout",ready.await(20,TimeUnit.SECONDS))
            state("changed",invoke("notes",page=url+"2"))
            assertEquals(4,invoke("notes","discover").getJSONArray("tabs").length())
            for(tab in listOf("notes","ask")) {
                if(tab=="ask") state("wait",invoke(tab))
                val input=JSONObject().put("body","A বাংলা <sample>").put("link","")
                val data=invoke(tab)
                state("ok",data)
                assertTrue(data.getBoolean("canWrite"))
                assertEquals(0,data.getJSONArray("entries").length())
                state("changed",invoke(tab,"submit",input))
                state("prepared",invoke(tab,"prepare",input))
                assertEquals(0,invoke(tab).getJSONArray("entries").length())
                state("clicked",invoke(tab,"submit",input))
                state("changed",invoke(tab,"submit",input))
                assertEquals(input.getString("body"),invoke(tab).getJSONArray("entries").getString(0))
            }
            state("wait",invoke("homework"))
            val task=invoke("homework")
            assertTrue(task.getBoolean("image") && task.getBoolean("audio") && task.getBoolean("linkAllowed"))
            val work=JSONObject().put("body","My work").put("link","https://example.invalid/task")
            state("changed",invoke("homework","prepare",work))
            work.put("task",task.getString("task"))
            state("prepared",invoke("homework","prepare",work))
            work.put("mime","image/png").put("filename","homework.png").put("size",6).put("data","QUJD")
                .put("attachmentId","12345678-1234-4234-8234-123456789abc")
            state("changed",invoke("homework","attach",work.put("offset",3)))
            state("prepared",invoke("homework","attach",work.put("offset",0)))
            val wrong=JSONObject(work.toString()).put("offset",3)
                .put("attachmentId","99999999-9999-4999-8999-999999999999")
            state("changed",invoke("homework","attach",wrong))
            state("prepared",invoke("homework","attach",work.put("offset",3)))
            // Text-only submission with an unreviewed file must not dispatch.
            state("changed",invoke("homework","submit",JSONObject().put("task",work.getString("task"))
                .put("body",work.getString("body")).put("link",work.getString("link"))))
            val staged=work.put("file","homework.png")
            state("changed",invoke("homework","submit",JSONObject(staged.toString()).put("size",7)))
            state("changed",invoke("homework","submit",JSONObject(staged.toString())
                .put("attachmentId","99999999-9999-4999-8999-999999999999")))
            state("clicked",invoke("homework","submit",staged))
            assertTrue(invoke("homework").getBoolean("confirmed"))
            state("wait",invoke("quiz"))
            val first=invoke("quiz")
            assertFalse(first.getBoolean("next"))
            state("changed",invoke("quiz","next",first))
            state("clicked",invoke("quiz","select",first.put("index",1)))
            assertEquals(1,invoke("quiz").getInt("selected"))
            state("clicked",invoke("quiz","next",first))
            state("changed",invoke("quiz","select",first))
            val last=invoke("quiz")
            assertEquals(1,last.getInt("at"))
            state("clicked",invoke("quiz","select",last.put("index",0)))
            state("changed",invoke("quiz","next",last))
            val review=invoke("quiz")
            assertTrue(review.getBoolean("submit"))
            state("clicked",invoke("quiz","select",JSONObject(review.toString()).put("index",1)))
            state("changed",invoke("quiz","submit",review))
            assertEquals(1,invoke("quiz").getInt("selected"))
            state("clicked",invoke("quiz","submit",invoke("quiz")))
            assertTrue(invoke("quiz").getBoolean("confirmed"))
            state("changed",invoke("quiz","submit",review))
        } finally {inst.runOnMainSync { view.destroy() }}
    }
}
