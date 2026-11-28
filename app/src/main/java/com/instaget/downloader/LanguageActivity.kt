package com.instaget.downloader

import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.updatePadding
import com.instaget.downloader.databinding.ActivityLanguageBinding
import com.instaget.downloader.databinding.ItemLanguagePillBinding
import com.instaget.downloader.i18n.LocaleManager

/**
 * Language picker. Shown once before anything else on first launch, and again whenever the
 * user taps the globe icon ([EXTRA_FROM_SETTINGS]).
 *
 * Tapping a capsule switches the app language straight away — the activity is recreated in
 * the new language, so the screen itself is the preview.
 */
class LanguageActivity : AppCompatActivity() {

    companion object {
        private const val EXTRA_FROM_SETTINGS = "from_settings"

        /** Opens the picker from inside the app; closing it returns to the caller. */
        fun settingsIntent(context: Context): Intent =
            Intent(context, LanguageActivity::class.java).putExtra(EXTRA_FROM_SETTINGS, true)

        // Each language is always written in its own script, whatever the UI language.
        private val LANGUAGE_NAMES = mapOf(
            "en" to R.string.lang_name_en,
            "hi" to R.string.lang_name_hi,
            "id" to R.string.lang_name_id,
            "pt" to R.string.lang_name_pt
        )
    }

    private lateinit var binding: ActivityLanguageBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLanguageBinding.inflate(layoutInflater)
        setContentView(binding.root)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            view.updatePadding(top = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top)
            insets
        }
        val basePaddingBottom = binding.bottomBar.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(binding.bottomBar) { view, insets ->
            val navBarBottom = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            view.updatePadding(bottom = basePaddingBottom + navBarBottom)
            insets
        }
        WindowInsetsControllerCompat(window, binding.root).isAppearanceLightStatusBars = false

        val fromSettings = intent.getBooleanExtra(EXTRA_FROM_SETTINGS, false)
        val current = LocaleManager.currentLanguage(this)

        LocaleManager.SUPPORTED.forEach { tag ->
            val pill = ItemLanguagePillBinding.inflate(layoutInflater, binding.pillContainer, true)
            pill.tvLanguageName.setText(LANGUAGE_NAMES.getValue(tag))
            stylePill(pill, selected = tag == current)
            pill.pill.setOnClickListener {
                if (tag != LocaleManager.currentLanguage(this)) LocaleManager.setLanguage(this, tag)
            }
        }

        binding.btnContinue.setText(if (fromSettings) R.string.btn_done else R.string.btn_continue)
        binding.btnContinue.setOnClickListener {
            LocaleManager.markLanguageChosen(this)
            if (!fromSettings) {
                val next = if (WelcomeActivity.isTermsAccepted(this)) MainActivity::class.java
                           else WelcomeActivity::class.java
                startActivity(Intent(this, next))
            }
            finish()
        }
    }

    private fun stylePill(pill: ItemLanguagePillBinding, selected: Boolean) {
        val primary = ContextCompat.getColor(this, R.color.colorPrimary)
        pill.pill.isSelected = selected
        pill.ivSelected.visibility = if (selected) View.VISIBLE else View.GONE
        if (selected) {
            pill.pill.setCardBackgroundColor(primary)
            pill.pill.strokeColor = primary
            pill.tvLanguageName.setTextColor(ContextCompat.getColor(this, R.color.white))
            pill.tvLanguageName.typeface = Typeface.DEFAULT_BOLD
        }
    }
}
