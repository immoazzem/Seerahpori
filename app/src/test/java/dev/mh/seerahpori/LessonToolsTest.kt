package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class LessonToolsTest {
    private fun sample(vararg tabs:String)=Jsoup.parse("""<div class="class-tabs__bar">""" +
        tabs.joinToString("") { """<button class="class-tabs__tab" role="tab" id="r1-tab-$it" aria-controls="r1-panel-$it">Tool</button>""" }+
        """</div><button role=tab id='other-tab-quiz'>Unrelated</button>""")

    @Test fun classSpecificTabsAndNoGuessing() {
        assertEquals(listOf(LessonTool.Notes,LessonTool.Homework,LessonTool.Ask),
            LessonTool.available(sample("resources","notes","homework","ask","unknown","ask")))
        assertEquals(listOf(LessonTool.Quiz),LessonTool.available(sample("quiz")))
        assertTrue(LessonTool.available(sample()).isEmpty())
    }
    @Test fun limitsAndIndependentSubmissionMethods() {
        assertFalse(Answer("   ").valid(LessonTool.Notes))
        assertTrue(Answer("ক".repeat(5000)).valid(LessonTool.Notes))
        assertFalse(Answer("a".repeat(5001)).valid(LessonTool.Notes))
        assertFalse(Answer("x".repeat(2001)).valid(LessonTool.Ask))
        assertTrue(Answer(link="https://example.org/my-work").valid(LessonTool.Homework))
        assertTrue(Answer("Work").valid(LessonTool.Homework))
        assertFalse(Answer(link="file:///tmp/test").valid(LessonTool.Homework))
        assertFalse(Answer("work","https://other@wrong.example/test").valid(LessonTool.Homework))
        assertFalse(Answer("note","https://example.org").valid(LessonTool.Notes))
        assertFalse(Answer("test").valid(LessonTool.Quiz))
    }
    @Test fun photoAndVoiceLimitsAreDifferent() {
        assertTrue(Attachment.allowed("image/webp",5*1024*1024))
        assertFalse(Attachment.allowed("image/heic",10))
        assertFalse(Attachment.allowed("image/png",5*1024*1024+1))
        assertTrue(Attachment.allowed("audio/mp4",12*1024*1024))
        assertFalse(Attachment.allowed("audio/mp4",12*1024*1024+1))
        assertFalse(Attachment.allowed("audio/*",20))
        assertFalse(Attachment.allowed("image/jpeg",0))
    }
    @Test fun documentScope() {
        assertTrue(ToolSession.samePage(fakeFirst,fakeFirst))
        listOf(Site.DASHBOARD, fakeFirst+"?next=outside",fakeFirst+"2",
            fakeFirst.replace("https:","http:"),fakeFirst.replace("www.",""),"about:blank").forEach {
            assertFalse(it,ToolSession.samePage(fakeFirst,it))
        }
        assertFalse(ToolSession.samePage(Site.DASHBOARD,Site.DASHBOARD))
    }
    @Test fun membershipAndReceiptAreSpecificToAction() {
        val note=ToolSnapshot(entries=listOf("Original"))
        assertFalse(note.acknowledges(LessonTool.Notes,note,Answer("test")))
        assertFalse(note.copy(entries=listOf("Original","other")).acknowledges(LessonTool.Notes,note,Answer("test")))
        assertTrue(note.copy(entries=listOf("Original","test")).acknowledges(LessonTool.Notes,note,Answer("test")))
        assertFalse(note.copy(error="failed",entries=listOf("test")).acknowledges(LessonTool.Notes,note,Answer("test")))
        assertFalse(note.copy(status="Sent?").acknowledges(LessonTool.Homework,note,Answer("text")))
    }
}
