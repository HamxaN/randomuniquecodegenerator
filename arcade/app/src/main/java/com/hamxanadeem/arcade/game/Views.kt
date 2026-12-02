package com.hamxanadeem.arcade.game

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Outline
import android.os.SystemClock
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.ViewOutlineProvider

/** Runs a [Session] on its own thread at the display's pace. */
class ArcadeView(context: Context) : SurfaceView(context), SurfaceHolder.Callback, Runnable {
    @Volatile var session: Session? = null
    @Volatile var paused = false
    private val lock = Any()
    private var thread: Thread? = null
    @Volatile private var running = false

    init {
        holder.addCallback(this)
    }

    fun <T> withSession(block: (Session) -> T): T? = synchronized(lock) { session?.let(block) }

    override fun surfaceCreated(holder: SurfaceHolder) {
        running = true
        thread = Thread(this, "arcade").also { it.start() }
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        running = false
        try {
            thread?.join(500)
        } catch (_: InterruptedException) {
        }
        thread = null
    }

    override fun run() {
        var last = SystemClock.uptimeMillis()
        while (running) {
            val now = SystemClock.uptimeMillis()
            val dt = ((now - last).coerceIn(0, 50)) / 1000.0
            last = now
            val c: Canvas? = try {
                holder.lockHardwareCanvas()
            } catch (_: Exception) {
                null
            }
            synchronized(lock) {
                val s = session
                if (s != null && !paused) {
                    // Small fixed steps keep the physics steady on any frame rate.
                    var left = dt
                    while (left > 0) {
                        val step = minOf(left, 1.0 / 120)
                        s.update(step)
                        left -= step
                    }
                }
                if (c != null) s?.draw(c, c.width, c.height, now)
            }
            if (c != null) {
                try {
                    holder.unlockCanvasAndPost(c)
                } catch (_: Exception) {
                }
            }
            val spent = SystemClock.uptimeMillis() - now
            if (spent < 8) {
                try {
                    Thread.sleep(8 - spent)
                } catch (_: InterruptedException) {
                }
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> if (!paused) withSession { it.touch(event.x, event.y, width, height) }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> withSession { it.release() }
        }
        return true
    }
}

/** A live, self-playing preview of a game for the home screen cards. */
class PreviewView(context: Context, val kind: GameKind) : View(context) {
    private val session = Session.create(kind, demo = true)
    private var last = 0L

    init {
        clipToOutline = true
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, view.width * 0.08f)
            }
        }
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onDraw(canvas: Canvas) {
        val now = SystemClock.uptimeMillis()
        val dt = if (last == 0L) 0.0 else ((now - last).coerceAtMost(50)) / 1000.0
        last = now
        var left = dt
        while (left > 0) {
            val step = minOf(left, 1.0 / 60)
            session.update(step)
            left -= step
        }
        session.draw(canvas, width, height, now)
        if (isShown) postInvalidateOnAnimation()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        last = 0L
        postInvalidateOnAnimation()
    }
}
