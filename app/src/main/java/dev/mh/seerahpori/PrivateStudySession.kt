package dev.mh.seerahpori

/** No provider-stable account identifier is available. Keep private checkpoints in the
 * current in-app session only, never infer an owner from the course slug or contact details.
 * Tickets reject callbacks from a classroom or request that belonged to a previous login. */
internal object PrivateStudySession {
    private var round=0L
    private var last:Page?=null
    private val seconds=linkedMapOf<String,Int>()

    @Synchronized fun ticket():Long=round
    @Synchronized fun current(ticket:Long)=ticket==round
    @Synchronized fun invalidate(expected:Long?=null) {
        if(expected!=null && expected!=round) return
        round++
        last=null
        seconds.clear()
    }
    @Synchronized fun recent():Page?=last
    @Synchronized fun visit(ticket:Long,page:Page) {
        if(ticket==round) last=page
    }
    @Synchronized fun publicVisit(ticket:Long) {
        if(ticket==round) last=null
    }
    @Synchronized fun position(ticket:Long,link:String):Int=
        if(ticket==round) seconds[link] ?: 0 else 0
    @Synchronized fun save(ticket:Long,link:String,value:Int) {
        if(ticket==round) seconds[link]=value.coerceIn(0,86400)
    }
}

/** The previous account's library is never the placeholder for a new authenticated read. */
internal data class DashboardSnapshot(val generation:Int=0,val library:Library=Library()) {
    fun checking()=DashboardSnapshot(generation+1,Library())
    fun signOut()=DashboardSnapshot(generation+1,Library(LibraryState.SignedOut))
    fun finish(request:Int,result:Library):DashboardSnapshot=
        if(request==generation) copy(library=result) else this
}
