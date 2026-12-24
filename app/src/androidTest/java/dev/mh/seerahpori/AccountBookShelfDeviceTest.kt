package dev.mh.seerahpori

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Synthetic A/B entitlement only; deliberately supplies no network reader or browser state. */
@RunWith(AndroidJUnit4::class)
class AccountBookShelfDeviceTest {
    @Test fun parsesSyntheticShelfAndRejectsAccessAfterTheOwnerChanges() {
        val a=StudyRoutes.SHELF+"/fixture-reader-a"
        val b=StudyRoutes.SHELF+"/fixture-reader-b"
        fun shelf(url:String)=AccountBookPages.parse(Jsoup.parse("""<main class="dash">
            <header class="my-courses__head"><h1>আমার বই</h1></header><h2 class="my-books__heading">ই-বুক</h2>
            <ul class="shelf"><li class="shelf__item"><div class="shelf__body"><h3 class="shelf__title">Synthetic title</h3>
            <a class="shelf__read" href="$url">Read</a></div></li></ul></main>"""))
        val displayed=shelf(a)
        assertEquals(a,AccountBookAccess.authorize(a,displayed,{true},{displayed}).url)
        var readerOpened=false
        try {
            AccountBookAccess.document(a,displayed,{true},{shelf(b)}) { readerOpened=true; error("No private content request") }
            fail("Revoked account route was accepted")
        } catch(_:BookAccessChanged) { }
        assertFalse(readerOpened)
    }
}
