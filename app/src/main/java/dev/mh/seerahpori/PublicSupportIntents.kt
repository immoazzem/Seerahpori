package dev.mh.seerahpori

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

internal object PublicSupportIntents {
    fun target(action:PublicSupportAction):Intent? {
        if(!PublicSupportRoutes.valid(action)) return null
        return Intent(if(action.channel==SupportChannel.Dial) Intent.ACTION_DIAL else Intent.ACTION_VIEW,
            Uri.parse(action.url))
    }

    // Dispatch only from a user-tapped Help control. No CALL/SEND permission, body or draft.
    fun open(action:PublicSupportAction,title:String,resolves:(Intent)->Boolean,launch:(Intent)->Unit):Boolean {
        val intent=target(action) ?: return false
        return try {
            if(!resolves(intent)) false
            else { launch(Intent.createChooser(intent,title)); true }
        } catch(_:ActivityNotFoundException) { false }
          catch(_:SecurityException) { false }
    }

    fun open(context:Context,action:PublicSupportAction,title:String):Boolean =
        open(action,title,{ it.resolveActivity(context.packageManager)!=null },{ context.startActivity(it) })
}
