package dev.mh.seerahpori

/** Invented read-only course metadata. Never establish a session or open a lesson. */
internal object ProgressFixture {
    const val inconsistent="Example inconsistent progress"
    const val absent="Example missing progress"
    const val started="Example partially finished"
    const val finished="Example completed course"
    const val fresh="Example not yet started"
    fun row(body:String,attr:String="")="<div class='my-course__progress-row' "+attr+">"+body+"</div>"
    fun pair(done:String,total:String,percent:String?=null) =
        row("<span>"+done+"/"+total+" ক্লাস সম্পন্ন</span>"+(percent?.let { "<strong>"+it+"%</strong>" } ?: ""))
    fun card(title:String,slug:String,body:String) =
        "<article class='my-course'><h3 class='my-course__title'>"+title+"</h3>"+body+
        "<a class='my-course__cta' href='/learn/"+slug+"/example'>Continue</a></article>"
    fun html() = EnrollmentHomeFixture.heading+
        card(inconsistent,"example-beyond",pair("৯","৮"))+
        card(absent,"example-absent","")+
        card(started,"example-started",pair("২","১০","২০"))+
        card(finished,"example-finished",pair("৮","৮","১০০"))+
        card(fresh,"example-fresh",pair("০","৫","০"))
}
