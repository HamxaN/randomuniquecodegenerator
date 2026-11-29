package com.hamxanadeem.arcade.ui

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.gms.ads.AdView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.hamxanadeem.arcade.R
import com.hamxanadeem.arcade.ads.Ads
import com.hamxanadeem.arcade.ads.Billing
import com.hamxanadeem.arcade.audio.Sfx
import com.hamxanadeem.arcade.data.Store
import com.hamxanadeem.arcade.game.GameKind
import com.hamxanadeem.arcade.game.PreviewView

/** Home: four live, self-playing previews. Tap one to play. */
class HubActivity : AppCompatActivity() {

    private val bests = HashMap<GameKind, TextView>()
    private lateinit var banner: FrameLayout
    private var adView: AdView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Kit.immersive(this)
        val root = FrameLayout(this).apply { setBackgroundResource(R.drawable.bg_hub) }
        val col = Kit.column(this)
        val pad = Kit.dp(this, 16)
        col.setPadding(pad, Kit.dp(this, 36), pad, Kit.dp(this, 70))

        val head = Kit.row(this, Gravity.CENTER_VERTICAL)
        val titles = Kit.column(this, Gravity.START)
        titles.addView(Kit.text(this, getString(R.string.app_name), 34f, bold = true))
        titles.addView(Kit.text(this, getString(R.string.tagline), 15f, color = 0xB3FFFFFF.toInt()))
        head.addView(titles, Kit.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        head.addView(Kit.button(this, "⚙") { settings() }.apply {
            contentDescription = getString(R.string.settings)
            minWidth = Kit.dp(this@HubActivity, 52)
        })
        col.addView(head, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val grid = GridLayout(this).apply { columnCount = 2 }
        val screenW = resources.displayMetrics.widthPixels
        val gap = Kit.dp(this, 12)
        val cardW = (screenW - pad * 2 - gap * 2) / 2
        for (k in GameKind.entries) {
            grid.addView(card(k, cardW, (cardW * 1.38f).toInt()), GridLayout.LayoutParams().apply {
                width = cardW
                height = (cardW * 1.38f).toInt()
                setMargins(gap / 2, gap / 2, gap / 2, gap / 2)
            })
        }
        col.addView(grid, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = Kit.dp(this@HubActivity, 18)
        })
        root.addView(ScrollView(this).apply {
            addView(col)
            isVerticalScrollBarEnabled = false
        }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        banner = FrameLayout(this)
        root.addView(banner, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
        setContentView(root)
        Billing.start(this)
        Ads.start(this) { showBanner() }
    }

    private fun card(k: GameKind, w: Int, h: Int): View {
        val frame = FrameLayout(this)
        frame.background = GradientDrawable().apply {
            cornerRadius = w * 0.08f
            setColor(k.bgBottom)
            setStroke(Kit.dp(this@HubActivity, 2), (k.a and 0x00FFFFFF) or 0x88000000.toInt())
        }
        frame.clipToOutline = true
        frame.addView(PreviewView(this, k), FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        // A dark fade at the bottom for the title.
        frame.addView(View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, intArrayOf(0xF0000000.toInt(), Color.TRANSPARENT))
        }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (h * 0.45f).toInt(), Gravity.BOTTOM))
        val info = Kit.column(this, Gravity.START)
        val p = Kit.dp(this, 12)
        info.setPadding(p, p, p, p)
        info.addView(Kit.text(this, k.title, 19f, bold = true))
        val best = Kit.text(this, "", 13f, bold = true, color = k.b)
        bests[k] = best
        info.addView(best)
        frame.addView(info, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
        frame.contentDescription = "${k.title}. ${k.tagline}"
        frame.isClickable = true
        frame.isFocusable = true
        frame.foreground = getDrawable(android.R.drawable.list_selector_background)
        frame.setOnClickListener {
            Sfx.play(Sfx.CLICK)
            startActivity(Intent(this, PlayActivity::class.java).putExtra(PlayActivity.EXTRA_GAME, k.name))
        }
        return frame
    }

    private fun showBanner() {
        adView?.destroy()
        adView = Ads.banner(this, banner)
    }

    override fun onResume() {
        super.onResume()
        Kit.immersive(this)
        adView?.resume()
        Billing.onChange = { showBanner() }
        for ((k, v) in bests) {
            val b = Store.best(this, k)
            v.text = if (k == GameKind.SORT) getString(R.string.level_n, Store.sortLevel(this)) else getString(R.string.best_n, b)
        }
    }

    override fun onPause() {
        adView?.pause()
        super.onPause()
    }

    override fun onDestroy() {
        adView?.destroy()
        super.onDestroy()
    }

    private fun settings() {
        val col = Kit.column(this, Gravity.START)
        val pad = Kit.dp(this, 22)
        col.setPadding(pad, Kit.dp(this, 8), pad, 0)
        fun switch(label: Int, on: Boolean, set: (Boolean) -> Unit) = MaterialSwitch(this).apply {
            text = getString(label)
            isChecked = on
            minHeight = Kit.dp(this@HubActivity, 48)
            setOnCheckedChangeListener { _, v -> set(v) }
        }
        col.addView(switch(R.string.sound, Store.sound(this)) {
            Store.setSound(this, it)
            Sfx.enabled = it
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        col.addView(switch(R.string.haptics, Store.haptics(this)) { Store.setHaptics(this, it) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        fun full() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = Kit.dp(this@HubActivity, 8) }
        if (Store.adsRemoved(this)) {
            col.addView(Kit.text(this, getString(R.string.ads_removed), 16f, bold = true, color = 0xFF69F0AE.toInt()), full())
        } else {
            val label = Billing.price?.let { getString(R.string.remove_ads, it) } ?: getString(R.string.remove_ads_plain)
            col.addView(Kit.button(this, label, 0xFF69F0AE.toInt()) {
                if (!Billing.buy(this)) Kit.toast(this, getString(R.string.billing_unavailable))
            }, full())
            col.addView(Kit.button(this, getString(R.string.restore)) { Billing.restore() }, full())
        }
        if (Ads.privacyOptionsRequired) {
            col.addView(Kit.button(this, getString(R.string.privacy_options)) { Ads.showPrivacyOptions(this) }, full())
        }
        col.addView(Kit.text(this, getString(R.string.about_ads), 13f, color = 0xB3FFFFFF.toInt()), full())
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.settings)
            .setView(ScrollView(this).apply { addView(col) })
            .setPositiveButton(R.string.done, null)
            .show()
    }
}
