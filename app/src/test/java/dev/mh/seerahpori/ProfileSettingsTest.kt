package dev.mh.seerahpori

import org.junit.Assert.*
import org.junit.Test

class ProfileSettingsTest {
    @Test fun ignoresRowsOutsideTheProfilePanel() {
        val doc=ProfileSettingsFixture.doc()
        doc.body().prepend(ProfileSettingsFixture.row("Email","outside@example.invalid",false))
        assertFalse(StudyPages.profile(doc).fields.any { it.value=="outside@example.invalid" })
    }
    @Test fun ignoresHiddenAccountRows() {
        val doc=ProfileSettingsFixture.doc()
        doc.selectFirst(".profile-rows")!!.append(ProfileSettingsFixture.row("Email","hidden@example.invalid",false))
        doc.select(".profile-row").last()!!.attr("hidden","")
        assertFalse(StudyPages.profile(doc).fields.any { it.value=="hidden@example.invalid" })
    }
    @Test fun hiddenDescendantMustNotBecomePartOfTheRevealedContact() {
        val doc=ProfileSettingsFixture.doc()
        doc.select(".profile-row__value").last()!!.append("<span hidden>from-a-hidden-control</span>")
        assertEquals("a@example.invalid",StudyPages.profile(doc).fields.last().value)
    }
    @Test fun readOnlyOptionsContainFieldLabelsAndStatusButNeverAccountValues() {
        val actual=StudyPages.profile(ProfileSettingsFixture.doc()).editing
        assertEquals(listOf(ProfileSetting("name","নাম",false),ProfileSetting("mobile","মোবাইল নম্বর",true),
            ProfileSetting("email","ইমেইল",false)),actual)
        assertFalse(actual.toString().contains("Fixture"))
        assertFalse(actual.toString().contains("example.invalid"))
    }
    @Test fun lockIsReadFromTheRowNotGuessedFromTheIdentifierType() {
        val actual=StudyPages.profile(ProfileSettingsFixture.doc(emailLocked=true)).editing
        assertEquals(listOf("email"),actual.filter { it.locked }.map { it.key })
    }
    @Test fun ambiguousOrInactiveAffordancesNeverAdvertiseEditability() {
        fun checkChange(change:(org.jsoup.nodes.Document)->Unit) {
            val doc=ProfileSettingsFixture.doc();change(doc)
            assertTrue(StudyPages.profile(doc).editing.isEmpty())
        }
        checkChange { it.select("button").last()!!.attr("hidden","") }
        checkChange { it.select("button").last()!!.attr("type","submit") }
        checkChange { it.select("button").last()!!.attr("disabled","") }
        checkChange { it.select("button").last()!!.attr("aria-disabled","true") }
        checkChange { it.select("button").last()!!.attr("form","other") }
        checkChange { it.select("button").last()!!.wrap("<form></form>") }
        checkChange { it.select(".profile-row__hint").remove() }
        checkChange { it.selectFirst(".profile-row__tag")!!.text("other") }
        checkChange { it.select(".is-locked").append("<button type=button>Change</button>") }
        checkChange { it.select(".profile-rows").append(ProfileSettingsFixture.row("নাম","duplicate",false)) }
        checkChange { it.select(".profile-row__label").last()!!.text("অজানা") }
        checkChange { it.select(".profile-row__edit").first()!!.attr("style"," display: none !important; ") }
        checkChange { it.select("main").wrap("<form></form>") }
    }
    @Test fun fetchIsOnlyTheFixedProfileReadAndRequiresAnActiveReadySession() {
        val ready=Library(LibraryState.Ready)
        var reads=0
        val read:(String)->org.jsoup.nodes.Document={ url ->
            assertEquals(StudyRoutes.PROFILE,url);reads++;ProfileSettingsFixture.doc()
        }
        assertThrows(SignInNeeded::class.java){ AccountProfiles.load(Library(LibraryState.Checking),{true},read) }
        assertThrows(SignInNeeded::class.java){ AccountProfiles.load(ready,{false},read) }
        assertEquals(0,reads)
        assertEquals("Fixture learner A",AccountProfiles.load(ready,{true},read).name)
        assertEquals(1,reads)
        var current=true
        assertThrows(SignInNeeded::class.java){ AccountProfiles.load(ready,{current}){ url -> read(url).also{current=false} } }
        assertEquals(2,reads)
        assertThrows(SignInNeeded::class.java){ AccountProfiles.load(ready,{true}){ org.jsoup.Jsoup.parse(ProfileSettingsFixture.doc().outerHtml(),Site.ROOT+"/login") } }
        assertThrows(IllegalStateException::class.java){ AccountProfiles.load(ready,{true}){ org.jsoup.Jsoup.parse("<h1>Sign in</h1>",StudyRoutes.PROFILE) } }
    }
}
