package com.instaget.downloader.data

/**
 * English failure messages produced by the scrapers, view models and download worker. They are
 * what analytics records; the UI maps them to translated text in [com.instaget.downloader.ui.UiText].
 */
object ScrapeErrors {
    const val PASTE_IG_LINK = "Please paste an Instagram link"
    const val INVALID_IG_LINK = "Invalid Instagram URL"
    const val IG_SHARE_LINK = "Could not open this share link — copy the post link instead"
    const val IG_INVALID_URL = "Invalid Instagram URL — could not extract shortcode"
    const val IG_FETCH_FAILED = "Could not fetch media — post may be private or Instagram changed their API"
    const val IG_STORY_VIDEO_LOGIN =
        "This story is a video but Instagram requires a logged-in session to download it. Only picture stories can be downloaded anonymously."
    const val IG_STORY_ACCOUNT_LINK = "Story link has no story ID — copy the link of a single story"
    const val IG_STORIES_UNAVAILABLE = "Stories can't be downloaded right now — Instagram requires a login to view them"

    const val PASTE_THREADS_LINK = "Please paste a Threads link"
    const val INVALID_THREADS_LINK = "Invalid Threads Link"
    const val THREADS_OPEN_FAILED = "Could not open this Threads link — please check your connection and try again"
    const val THREADS_INVALID_URL = "Invalid Threads URL — expected threads.net/@username/post/ID"
    const val THREADS_PARSE_FAILED = "Could not parse post — it may be private or Threads blocked the request"

    const val NETWORK = "Network error"
    const val SAVE_FAILED = "Failed to save file"
}
