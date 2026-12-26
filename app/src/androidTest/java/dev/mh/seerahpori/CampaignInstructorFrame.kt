package dev.mh.seerahpori

import android.app.Activity
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.test.core.app.ActivityScenario

/** Observe the live, read-only semantics tree on Android's UI thread. Do not nest an
 * Espresso/Compose idle wait inside another wait while an async guide is being laid out. */
internal fun <A:Activity> ActivityScenario<A>.instructorFrame(tag:String?=null,texts:Set<String> = emptySet()):Boolean {
    var present=false
    onActivity { activity->
        check(Looper.myLooper()==Looper.getMainLooper())
        fun matches(n:SemanticsNode):Boolean {
            if(tag!=null && n.config.getOrNull(SemanticsProperties.TestTag)==tag) return true
            if(texts.isNotEmpty() && n.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text in texts }) return true
            return n.children.any(::matches)
        }
        fun visit(v:View):Boolean {
            if(v is RootForTest && matches(v.semanticsOwner.rootSemanticsNode)) return true
            return v is ViewGroup && (0 until v.childCount).any {visit(v.getChildAt(it))}
        }
        present=visit(activity.window.decorView)
    }
    return present
}
