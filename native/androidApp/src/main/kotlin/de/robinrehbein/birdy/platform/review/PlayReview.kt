package de.robinrehbein.birdy.platform.review

import android.app.Activity
import android.content.Context
import com.google.android.play.core.review.ReviewManagerFactory
import de.robinrehbein.birdy.platform.Review

/**
 * Google Play In-App Review wrapper. Never crashes if Play Store is missing or the Activity
 * closes while `requestReviewFlow()` is in flight.
 */
class PlayReview(
    private val context: Context,
    private val activity: () -> Activity?,
) : Review {
    override fun requestReview(onComplete: (requested: Boolean) -> Unit) {
        val act = activity()?.takeUnless { it.isFinishing || it.isDestroyed }
        if (act == null) {
            onComplete(false)
            return
        }
        runCatching {
            val manager = ReviewManagerFactory.create(context)
            manager.requestReviewFlow().addOnCompleteListener { task ->
                if (!task.isSuccessful) {
                    onComplete(false)
                    return@addOnCompleteListener
                }
                val current = activity()?.takeUnless { it.isFinishing || it.isDestroyed }
                if (current == null) {
                    onComplete(false)
                    return@addOnCompleteListener
                }
                manager.launchReviewFlow(current, task.result).addOnCompleteListener {
                    onComplete(true)
                }
            }
        }.onFailure {
            onComplete(false)
        }
    }
}
