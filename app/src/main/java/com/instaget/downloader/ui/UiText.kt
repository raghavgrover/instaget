package com.instaget.downloader.ui

import android.content.Context
import androidx.annotation.StringRes
import com.instaget.downloader.R
import com.instaget.downloader.data.ScrapeErrors

/** Translated text for values that reach the UI as English strings or raw codes. */
object UiText {

    /**
     * Translates a failure [message] from the scrapers / download worker. Messages we don't have
     * a translation for (network library errors and the like) fall back to [fallback].
     */
    fun error(context: Context, message: String?, @StringRes fallback: Int): String {
        val res = when (message) {
            ScrapeErrors.PASTE_IG_LINK -> R.string.err_paste_ig_link
            ScrapeErrors.INVALID_IG_LINK, ScrapeErrors.IG_INVALID_URL -> R.string.label_invalid_url
            ScrapeErrors.IG_SHARE_LINK -> R.string.err_share_link
            ScrapeErrors.IG_FETCH_FAILED -> R.string.err_ig_fetch_failed
            ScrapeErrors.IG_STORY_VIDEO_LOGIN -> R.string.err_story_video_login
            ScrapeErrors.IG_STORY_ACCOUNT_LINK -> R.string.err_story_account_link
            ScrapeErrors.IG_STORIES_UNAVAILABLE -> R.string.err_stories_unavailable
            ScrapeErrors.PASTE_THREADS_LINK -> R.string.err_paste_threads_link
            ScrapeErrors.INVALID_THREADS_LINK, ScrapeErrors.THREADS_INVALID_URL -> R.string.err_invalid_threads_link
            ScrapeErrors.THREADS_OPEN_FAILED -> R.string.err_threads_open_failed
            ScrapeErrors.THREADS_PARSE_FAILED -> R.string.err_threads_parse_failed
            ScrapeErrors.NETWORK -> R.string.err_network
            ScrapeErrors.SAVE_FAILED -> R.string.msg_save_failed
            else -> null
        }
        if (res != null) return context.getString(res)
        // "HTTP 403" etc. from the download worker: keep the code, it helps support.
        if (message != null && message.startsWith("HTTP ")) {
            return context.getString(R.string.err_download_failed_detail, message)
        }
        return context.getString(fallback)
    }

    /** Label for a scraper media type ("video", "image", "carousel", "text"). */
    fun mediaType(context: Context, mediaType: String): String = context.getString(
        when (mediaType.lowercase()) {
            "video" -> R.string.media_type_video
            "image", "photo" -> R.string.media_type_photo
            "carousel" -> R.string.media_type_carousel
            else -> R.string.media_type_text
        }
    )

    /** Body of the "Download Credits" dialog. */
    fun creditsMessage(context: Context, isPremium: Boolean, balance: Int): String {
        if (isPremium) return context.getString(R.string.credits_premium)
        val statusLine = when {
            balance > 3 -> context.getString(R.string.credits_good, balance)
            balance > 0 -> context.resources.getQuantityString(R.plurals.credits_low, balance, balance)
            else -> context.getString(R.string.credits_out)
        }
        return statusLine + "\n\n" + context.getString(R.string.credits_explainer)
    }
}
