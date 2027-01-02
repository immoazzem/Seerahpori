package android.os
object Looper {
    private val fakeMain=ThreadLocal.withInitial { false }
    private val main=Any()
    fun myLooper():Any?=if(fakeMain.get()) main else null
    fun getMainLooper():Any=main
    fun setFakeMain(value:Boolean) { fakeMain.set(value) }
}
