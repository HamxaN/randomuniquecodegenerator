package com.hamxanadeem.arcade.ui

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import com.hamxanadeem.arcade.R
import com.hamxanadeem.arcade.ads.Ads
import com.hamxanadeem.arcade.audio.Sfx
import com.hamxanadeem.arcade.core.Cue
import com.hamxanadeem.arcade.data.Store
import com.hamxanadeem.arcade.game.ArcadeView
import com.hamxanadeem.arcade.game.GameKind
import com.hamxanadeem.arcade.game.Session
import com.hamxanadeem.arcade.game.SortSession

/** Plays one game: the canvas, a pause button, and the game-over / solved panels. */
class PlayActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_GAME = "game"
    }

    private lateinit var kind: GameKind
    private lateinit var view: ArcadeView
    private lateinit var overlay: FrameLayout
    private lateinit var bestLabel: TextView
    private var sortBar: LinearLayout? = null
    private val handler = Handler(Looper.getMainLooper())
    private var revived = false
    private var showing = false
    private var inAd = false

    private val watch = object : Runnable {
        override fun run() {
            check()
            handler.postDelayed(this, 120)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Kit.immersive(this)
        kind = GameKind.valueOf(intent.getStringExtra(EXTRA_GAME) ?: GameKind.ORBIT.name)
        val root = FrameLayout(this)
        view = ArcadeView(this)
        root.addView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        val top = Kit.row(this, Gravity.CENTER_VERTICAL)
        val p = Kit.dp(this, 14)
        top.setPadding(p, Kit.dp(this, 28), p, 0)
        top.addView(Kit.button(this, "❚❚") { pause() }.apply {
            contentDescription = getString(R.string.pause)
            minWidth = Kit.dp(this@PlayActivity, 52)
        })
        top.addView(View(this), Kit.lp(0, 1, 1f))
        bestLabel = Kit.text(this, "", 15f, bold = true, color = kind.b)
        top.addView(bestLabel)
        root.addView(top, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP))

        if (kind == GameKind.SORT) {
            val bar = Kit.row(this)
            val m = Kit.dp(this, 6)
            bar.addView(Kit.button(this, getString(R.string.undo)) {
                view.withSession { (it as SortSession).undo() }
            }, Kit.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f, m))
            bar.addView(Kit.button(this, getString(R.string.restart)) {
                view.withSession { (it as SortSession).restart() }
            }, Kit.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f, m))
            bar.addView(Kit.button(this, getString(R.string.hint), kind.a) { hint() }, Kit.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.2f, m))
            bar.setPadding(p, 0, p, Kit.dp(this, 24))
            root.addView(bar, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
            sortBar = bar
        }

        overlay = FrameLayout(this).apply {
            setBackgroundColor(0x99000000.toInt())
            visibility = View.GONE
            isClickable = true
        }
        root.addView(overlay, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        setContentView(root)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (showing) finish() else pause()
            }
        })
        start()
    }

    private fun start() {
        val s = Session.create(kind, demo = false, sortLevel = Store.sortLevel(this))
        s.onCue = { cue -> cue(cue) }
        view.session = s
        view.paused = false
        revived = false
        Ads.runStarted()
        updateBest()
    }

    private fun updateBest() {
        bestLabel.text = if (kind == GameKind.SORT) "" else getString(R.string.best_n, Store.best(this, kind))
    }

    /** Sound and haptics for a moment in the game (called on the game thread). */
    private fun cue(c: Cue) {
        Sfx.play(when (c.kind) {
            Cue.Kind.TAP -> Sfx.TAP
            Cue.Kind.SCORE -> Sfx.SCORE
            Cue.Kind.PERFECT -> Sfx.PERFECT
            Cue.Kind.GOOD -> Sfx.GOOD
            Cue.Kind.MISS -> Sfx.MISS
            Cue.Kind.COIN -> Sfx.COIN
            Cue.Kind.DIE -> Sfx.DIE
            Cue.Kind.WIN -> Sfx.WIN
            Cue.Kind.MOVE -> Sfx.MOVE
            Cue.Kind.BAD -> Sfx.BAD
        })
        if (!Store.haptics(this)) return
        val effect = when (c.kind) {
            Cue.Kind.DIE, Cue.Kind.MISS -> HapticFeedbackConstants.LONG_PRESS
            Cue.Kind.PERFECT, Cue.Kind.WIN, Cue.Kind.COIN -> HapticFeedbackConstants.VIRTUAL_KEY
            Cue.Kind.TAP, Cue.Kind.MOVE -> HapticFeedbackConstants.KEYBOARD_TAP
            else -> return
        }
        view.post { view.performHapticFeedback(effect) }
    }

    override fun onResume() {
        super.onResume()
        Kit.immersive(this)
        handler.post(watch)
    }

    override fun onPause() {
        handler.removeCallbacks(watch)
        if (!showing && !inAd) pause()
        super.onPause()
    }

    private fun check() {
        if (showing) return
        val s = view.session ?: return
        if (s is SortSession) {
            if (s.justSolved) {
                s.ackSolved()
                solved(s)
            }
            return
        }
        if (s.over) gameOver(s)
    }

    // ---- Panels ------------------------------------------------------------------------

    private fun panel(build: LinearLayout.() -> Unit) {
        overlay.removeAllViews()
        val col = Kit.column(this)
        Kit.glass(col)
        col.build()
        overlay.addView(col, FrameLayout.LayoutParams(Kit.dp(this, 320), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        overlay.visibility = View.VISIBLE
        overlay.alpha = 0f
        overlay.animate().alpha(1f).setDuration(180).start()
        col.scaleX = 0.9f
        col.scaleY = 0.9f
        col.animate().scaleX(1f).scaleY(1f).setDuration(220).start()
        showing = true
    }

    private fun hidePanel() {
        overlay.visibility = View.GONE
        showing = false
        Kit.immersive(this)
    }

    private fun LinearLayout.addButton(label: String, color: Int? = null, action: () -> Unit) {
        addView(Kit.button(this@PlayActivity, label, color, action),
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = Kit.dp(this@PlayActivity, 10) })
    }

    private fun pause() {
        if (showing) return
        view.paused = true
        panel {
            addView(Kit.text(this@PlayActivity, getString(R.string.paused), 28f, bold = true))
            addButton(getString(R.string.resume), kind.b) {
                hidePanel()
                view.paused = false
            }
            addButton(getString(R.string.restart)) {
                hidePanel()
                start()
            }
            addButton(getString(R.string.home)) { finish() }
        }
    }

    private fun gameOver(s: Session) {
        val score = s.score
        val newBest = Store.submit(this, kind, score)
        Store.addRun(this)
        Ads.runFinished()
        updateBest()
        panel {
            addView(Kit.text(this@PlayActivity, getString(if (newBest) R.string.new_best else R.string.game_over), 26f, bold = true, color = if (newBest) kind.b else 0xFFFFFFFF.toInt()))
            addView(Kit.text(this@PlayActivity, score.toString(), 64f, bold = true))
            addView(Kit.text(this@PlayActivity, getString(R.string.best_n, Store.best(this@PlayActivity, kind)), 16f, color = 0xB3FFFFFF.toInt()))
            if (!revived && Ads.rewardedReady()) {
                addButton(getString(R.string.keep_going), kind.b) {
                    inAd = true
                    Ads.showRewarded(this@PlayActivity, onReward = {
                        revived = true
                        view.withSession { it.revive() }
                    }, onClosed = {
                        inAd = false
                        if (revived) {
                            hidePanel()
                            view.paused = false
                        } else {
                            Kit.immersive(this@PlayActivity)
                        }
                    })
                }
            }
            addButton(getString(R.string.play_again), if (revived || !Ads.rewardedReady()) kind.b else null) { between { start() } }
            addButton(getString(R.string.share)) { share(score) }
            addButton(getString(R.string.home)) { between { finish() } }
        }
    }

    private fun solved(s: SortSession) {
        val level = s.game.level
        Store.setSortLevel(this, level + 1)
        Store.addRun(this)
        Ads.runFinished()
        panel {
            addView(Kit.text(this@PlayActivity, getString(R.string.solved), 28f, bold = true, color = kind.b))
            addView(Kit.text(this@PlayActivity, getString(R.string.solved_body, level, s.game.moves), 16f, color = 0xCCFFFFFF.toInt()).apply { gravity = Gravity.CENTER })
            addButton(getString(R.string.next_level), kind.b) {
                between {
                    hidePanel()
                    view.withSession { (it as SortSession).load(level + 1) }
                }
            }
            addButton(getString(R.string.home)) { between { finish() } }
        }
    }

    private fun hint() {
        if (showing) return
        if (!Ads.rewardedReady()) {
            Kit.toast(this, getString(R.string.ad_not_ready))
            return
        }
        inAd = true
        Ads.showRewarded(this, onReward = {
            view.withSession { (it as SortSession).showHint() }
        }, onClosed = {
            inAd = false
            Kit.immersive(this)
        })
    }

    private fun between(go: () -> Unit) {
        inAd = true
        Ads.betweenRuns(this, Store.runs(this)) {
            inAd = false
            hidePanel()
            go()
        }
    }

    private fun share(score: Int) {
        val text = getString(R.string.share_text, score, kind.title)
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), getString(R.string.share)))
    }
}
