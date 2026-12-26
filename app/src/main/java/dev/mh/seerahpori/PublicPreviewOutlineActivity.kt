package dev.mh.seerahpori

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

/** Full-screen course navigation gets a real Android back-stack entry, not a text-input dialog.
 * Non-exported; the caller supplied the known preview and the course link on that exact page. */
class PublicPreviewOutlineActivity:ComponentActivity() {
    companion object {
        const val FROM="dev.mh.seerahpori.outline.from"
        const val COURSE="dev.mh.seerahpori.outline.course"
        const val CHOICE="dev.mh.seerahpori.outline.choice"
    }
    // Fixed labels only for instrumentation; no titles, URLs or account data are logged.
    private fun trace(action:String) {
        if((applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE)!=0)
            android.util.Log.i("OutlineNav",action)
    }
    override fun dispatchKeyEvent(event:android.view.KeyEvent):Boolean {
        val handled=super.dispatchKeyEvent(event)
        if(event.keyCode==android.view.KeyEvent.KEYCODE_BACK) trace("outline window BACK action="+event.action+" handled="+handled)
        return handled
    }
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        val from=intent.getStringExtra(FROM)
        val course=intent.getStringExtra(COURSE)
        if(from==null || course==null || Student.preview(from)?.url!=course) {finish();return}
        enableEdgeToEdge()
        onBackPressedDispatcher.addCallback(this,object:OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { trace("activity Back callback -> finish");finish() }
        })
        val english=StudyStore(this).english
        setContent { StudyTheme(english) {
            PublicPreviewOutlineScreen(from,course,{ target ->
                // The clicked row was revalidated against current public HTML by the screen.
                if(target!=from && Student.preview(target)?.url==course) {
                    trace("sibling result -> finish")
                    setResult(RESULT_OK,Intent().putExtra(FROM,from).putExtra(CHOICE,target))
                    finish()
                }
            },{trace("visible lesson control -> finish");finish()})
        } }
    }
}
