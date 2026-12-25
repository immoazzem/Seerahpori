package dev.mh.seerahpori

import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/** A read-only projection of the provider's current profile screen. No edit or save target is retained. */
internal object AccountProfiles {
    private val keys = mapOf("নাম" to "name", "মোবাইল নম্বর" to "mobile", "ইমেইল" to "email")
    private const val tag = "এটি দিয়ে লগইন করেছেন"
    private const val reason = "যে নম্বর বা ইমেইল দিয়ে লগইন করেছেন, সেটি এখান থেকে বদলানো যায় না।"
    private val hideStyle = Regex("""(?:^|;)\s*(?:display\s*:\s*none|visibility\s*:\s*(?:hidden|collapse))\s*(?:!\s*important)?\s*(?:;|$)""",RegexOption.IGNORE_CASE)
    private fun hidden(el:Element) = el.hasAttr("hidden") || el.hasAttr("inert") ||
        el.attr("aria-hidden").equals("true",true) || el.normalName() in setOf("script","style","template","noscript") ||
        hideStyle.containsMatchIn(el.attr("style"))

    fun load(library:Library,current:()->Boolean,read:(String)->Document):Profile {
        if(library.status != LibraryState.Ready || !current()) throw SignInNeeded()
        val doc=read(StudyRoutes.PROFILE)
        if(!current() || doc.location()!=StudyRoutes.PROFILE) throw SignInNeeded()
        val profile=parse(doc)
        if(!current()) throw SignInNeeded()
        return profile
    }

    fun parse(doc:Document):Profile {
        // Work only with the visible profile region, not navigation, templates or a second panel.
        val main = doc.select("main.dash").singleOrNull { node -> !hidden(node) && node.parents().none(::hidden) }
        checkNotNull(main)
        val view=main.clone()
        view.getAllElements().filter(::hidden).forEach { it.remove() }
        val hero=checkNotNull(view.children().singleOrNull { it.hasClass("profile-hero") })
        val panel=checkNotNull(view.children().singleOrNull { it.hasClass("profile-panel") })
        val rows=checkNotNull(panel.children().singleOrNull { it.hasClass("profile-rows") })
        val name=hero.select(".profile-hero__name").singleOrNull()?.text()?.trim()?.take(240).orEmpty()
        check(name.isNotBlank())
        val summary=mutableListOf<ProfileField>()
        val options=mutableListOf<ProfileSetting>()
        val rowList=rows.children().filter { it.hasClass("profile-row") }
        for(row in rowList) {
            val body=row.children().singleOrNull { it.hasClass("profile-row__main") } ?: continue
            val label=body.children().singleOrNull { it.hasClass("profile-row__label") } ?: continue
            val text=label.ownText().trim().take(80)
            val value=body.children().singleOrNull { it.hasClass("profile-row__value") } ?: continue
            if(text.isNotBlank() && text!="নাম" && !text.equals("Name",true)) summary.add(ProfileField(text,value.text().trim().take(240),row.hasClass("is-locked")))
            val key=keys[text] ?: continue
            val controls=row.select("button,a,input,select,textarea,form,[role=button],[contenteditable]")
            val tags=label.select(".profile-row__tag")
            val hints=body.children().filter { it.hasClass("profile-row__hint") }
            val edit=controls.singleOrNull()
            val inForm=row.closest("form")!=null || main.closest("form")!=null
            val verifiedLocked=!inForm && row.hasClass("is-locked") && key!="name" && controls.isEmpty() &&
                tags.singleOrNull()?.text()==tag && hints.singleOrNull()?.text()==reason
            val verifiedEdit=!inForm && !row.hasClass("is-locked") && tags.isEmpty() && hints.isEmpty() &&
                edit!=null && edit.parent()===row && edit.normalName()=="button" && edit.hasClass("profile-row__edit") &&
                edit.attr("type").equals("button",true) && !edit.hasAttr("disabled") && !edit.attr("aria-disabled").equals("true",true) &&
                !edit.hasAttr("form") && !edit.hasAttr("formaction") && edit.text()=="সম্পাদনা"
            if(verifiedLocked || verifiedEdit) options.add(ProfileSetting(key,text,verifiedLocked))
        }
        val confirmed=options.takeIf { it.size==keys.size && rowList.size==keys.size &&
            it.map { item->item.key }.toSet()==keys.values.toSet() && it.count { item->item.locked }==1 }.orEmpty()
        return Profile(name,hero.select(".profile-hero__joined").singleOrNull()?.text()?.take(240).orEmpty(),summary,
            panel.select(".profile-google > .profile-google__state").singleOrNull()?.text()?.take(240).orEmpty(),confirmed)
    }
}
