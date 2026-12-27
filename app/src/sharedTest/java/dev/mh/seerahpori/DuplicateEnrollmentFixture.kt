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
                card(marker(phase),"duplicate-marker","third","1","4"))
    }
}
