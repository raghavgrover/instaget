package com.instaget.downloader.ui.home

import com.instaget.downloader.analytics.Analytics
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.instaget.downloader.data.InstagramScraper
import com.instaget.downloader.data.MediaInfo
import com.instaget.downloader.data.ScrapeErrors
import com.instaget.downloader.data.db.AppDatabase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class ScrapeState {
    object Idle : ScrapeState()
    object Loading : ScrapeState()
    data class Success(val info: MediaInfo) : ScrapeState()
    data class AlreadyDownloaded(val shortcode: String) : ScrapeState()
    data class Error(val message: String) : ScrapeState()
}

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val scraper = InstagramScraper()
    private val dao = AppDatabase.getInstance(application).mediaDao()

    private val _scrapeState = MutableStateFlow<ScrapeState>(ScrapeState.Idle)
    val scrapeState: StateFlow<ScrapeState> = _scrapeState.asStateFlow()

    fun fetchMedia(url: String) {
        if (url.isBlank()) {
            _scrapeState.value = ScrapeState.Error(ScrapeErrors.PASTE_IG_LINK)
            return
        }
        if (!url.contains("instagram.com")) {
            _scrapeState.value = ScrapeState.Error(ScrapeErrors.INVALID_IG_LINK)
            return
        }

        Analytics.fetchStarted(Analytics.PLATFORM_INSTAGRAM)
        viewModelScope.launch {
            _scrapeState.value = ScrapeState.Loading

            val shortcode = scraper.extractShortcode(url)
            if (shortcode != null) {
                val existing = dao.getByShortcode(shortcode)
                if (existing != null) {
                    _scrapeState.value = ScrapeState.AlreadyDownloaded(shortcode)
                    return@launch
                }
            }

            val result = scraper.fetchMediaInfo(url)
            _scrapeState.value = if (result.isSuccess) {
                val info = result.getOrThrow()
                Analytics.fetchSucceeded(Analytics.PLATFORM_INSTAGRAM, info.mediaType)
                ScrapeState.Success(info)
            } else {
                val message = result.exceptionOrNull()?.message
                Analytics.fetchFailed(Analytics.PLATFORM_INSTAGRAM, message)
                ScrapeState.Error(message ?: "Download failed")
            }
        }
    }

    fun reset() {
        _scrapeState.value = ScrapeState.Idle
    }
}
