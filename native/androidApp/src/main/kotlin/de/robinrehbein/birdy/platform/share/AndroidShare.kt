package de.robinrehbein.birdy.platform.share

import android.app.Activity
import android.content.Context
import android.content.Intent
import de.robinrehbein.birdy.platform.Share

/**
 * Android native share sheet using [Intent.ACTION_SEND].
 */
class AndroidShare(
    private val context: Context,
    private val activity: () -> Activity?,
) : Share {
    override fun shareText(title: String, text: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(sendIntent, title)
        val act = activity()?.takeUnless { it.isFinishing || it.isDestroyed }
        runCatching {
            if (act != null) {
                act.startActivity(chooser)
            } else {
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(chooser)
            }
        }
    }
}
