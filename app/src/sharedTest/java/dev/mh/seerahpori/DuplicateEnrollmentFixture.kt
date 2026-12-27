package dev.mh.seerahpori

/** Invented enrollment cards and destinations. Never send them to the publisher. */
internal object DuplicateEnrollmentFixture {
    const val conflict = "Example conflicting records"
    const val identical = "Example identical copies"
    const val shared = "Example shared destination"
    fun marker(phase:Int)="Example agreed counts "+(phase+1)
    fun card(name:String,slug:String,lesson:String,done:String?,total:String="8",attributes:String=""):String {
        val progress=done?.let { ProgressFixture.pair(it,total) }.orEmpty()
        return "<article class='my-course' "+attributes+"><h3 class='my-course__title'>"+name+"</h3>"+
            progress+"<a class='my-course__cta' href='/learn/"+slug+"/"+lesson+"'>Continue</a></article>"
    }
    const val unclear="Example mixed action types"
    fun mixed(knownFirst:Boolean):String {
        // Different kinds of visible action in the same CTA slot; not two course witnesses.
        val lesson="<a class='my-course__cta' href='/learn/"+QuizFixture.slug+"/next'>Class</a>"
        val other="<a class='my-course__cta' href='/courses/example-preview'>Course info</a>"
        return "<article class='my-course'><h3 class='my-course__title'>"+unclear+"</h3>"+
            ProgressFixture.pair("4","4")+(if(knownFirst) lesson+other else other+lesson)+"</article>"
    }
    fun html(phase:Int):String {
        require(phase in 0..2)
        fun records(first:String,second:String,resolved:String)=when(phase) {
            0 -> first+second
            1 -> second+first
            else -> resolved
        }
        val known=card(identical,"duplicate-identical","same","4","4")
        return EnrollmentHomeFixture.heading+
            records(card(conflict,"duplicate-mixed","lesson-a","8"),card(conflict,"duplicate-mixed","lesson-b","2"),
                card(conflict,"duplicate-mixed","lesson-c","3"))+
            known+known+
            records(card(shared,"duplicate-shared","common","1","4"),card(shared,"duplicate-shared","common","2","4"),
                card(shared,"duplicate-shared","common","2","4"))+
            records(card(marker(phase),"duplicate-marker","first","1","4"),card(marker(phase),"duplicate-marker","second","1","4"),
                card(marker(phase),"duplicate-marker","third","1","4"))+
            (if(phase==2) mixed(false) else "")
    }
}
