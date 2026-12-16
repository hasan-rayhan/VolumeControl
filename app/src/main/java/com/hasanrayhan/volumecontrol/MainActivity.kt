package com.hasanrayhan.volumecontrol

import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private class Item(val stream: Int, val title: String, val icon: String)
    private class Row(val item: Item, val seek: SeekBar, val value: TextView)

    private lateinit var am: AudioManager
    private val rows = mutableListOf<Row>()
    private var updating = false

    private val items = listOf(
        Item(AudioManager.STREAM_MUSIC, "মিডিয়া (গান/ভিডিও)", "🎵"),
        Item(AudioManager.STREAM_RING, "রিংটোন", "🔔"),
        Item(AudioManager.STREAM_NOTIFICATION, "নোটিফিকেশন", "💬"),
        Item(AudioManager.STREAM_ALARM, "অ্যালার্ম", "⏰"),
        Item(AudioManager.STREAM_VOICE_CALL, "কল", "📞"),
        Item(AudioManager.STREAM_SYSTEM, "সিস্টেম", "⚙️")
    )

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            refresh()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        setContentView(buildUi())
    }

    override fun onResume() {
        super.onResume()
        contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, observer)
        refresh()
    }

    override fun onPause() {
        super.onPause()
        contentResolver.unregisterContentObserver(observer)
    }

    // ---------- UI ----------

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun buildUi(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(20), dp(16), dp(24))
        }

        root.addView(TextView(this).apply {
            text = "ভলিউম কন্ট্রোল"
            textSize = 26f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#2D2A4A"))
        })
        root.addView(TextView(this).apply {
            text = "ফোনের সব ধরনের ভলিউম এক জায়গায়"
            textSize = 14f
            setTextColor(Color.parseColor("#7A7894"))
            setPadding(0, dp(2), 0, dp(14))
        })

        // Ringer mode
        val modeCard = card()
        modeCard.addView(label("রিংগার মোড"))
        val modeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, 0)
        }
        modeRow.addView(modeButton("🔔 সাধারণ", AudioManager.RINGER_MODE_NORMAL))
        modeRow.addView(modeButton("📳 ভাইব্রেট", AudioManager.RINGER_MODE_VIBRATE))
        modeRow.addView(modeButton("🔕 সাইলেন্ট", AudioManager.RINGER_MODE_SILENT))
        modeCard.addView(modeRow)
        root.addView(modeCard)

        // Quick actions
        val quick = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(4), 0, dp(4))
        }
        quick.addView(actionButton("সব মিউট") { setAll(false) })
        quick.addView(actionButton("সব ম্যাক্স") { setAll(true) })
        root.addView(quick)

        // Streams
        for (item in items) root.addView(streamCard(item))

        return ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#F4F3FB"))
            isFillViewport = true
            addView(root)
        }
    }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(Color.WHITE, 18)
        setPadding(dp(16), dp(14), dp(16), dp(14))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(12) }
    }

    private fun label(t: String) = TextView(this).apply {
        text = t
        textSize = 16f
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(Color.parseColor("#2D2A4A"))
    }

    private fun modeButton(t: String, mode: Int) = Button(this).apply {
        text = t
        isAllCaps = false
        textSize = 13f
        setTextColor(Color.WHITE)
        background = rounded(Color.parseColor("#6C5CE7"), 12)
        layoutParams = LinearLayout.LayoutParams(0, dp(44), 1f).apply {
            marginEnd = dp(6)
        }
        setOnClickListener { setRinger(mode) }
    }

    private fun actionButton(t: String, onClick: () -> Unit) = Button(this).apply {
        text = t
        isAllCaps = false
        setTextColor(Color.parseColor("#6C5CE7"))
        background = rounded(Color.parseColor("#E4E1FA"), 12)
        layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f).apply {
            marginEnd = dp(8)
            bottomMargin = dp(8)
        }
        setOnClickListener { onClick() }
    }

    private fun stepButton(t: String, onClick: () -> Unit) = Button(this).apply {
        text = t
        textSize = 20f
        setTextColor(Color.parseColor("#6C5CE7"))
        background = rounded(Color.parseColor("#E4E1FA"), 22)
        minWidth = 0
        minHeight = 0
        setPadding(0, 0, 0, 0)
        layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
        setOnClickListener { onClick() }
    }

    private fun streamCard(item: Item): View {
        val c = card()
        val max = am.getStreamMaxVolume(item.stream)

        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        header.addView(TextView(this).apply {
            text = "${item.icon}  ${item.title}"
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#2D2A4A"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        val value = TextView(this).apply {
            textSize = 15f
            setTextColor(Color.parseColor("#6C5CE7"))
            setTypeface(typeface, Typeface.BOLD)
        }
        header.addView(value)
        c.addView(header)

        val seek = SeekBar(this).apply {
            this.max = max
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    if (updating) return
                    if (fromUser) setVol(item.stream, p)
                    value.text = "${p * 100 / max}%"
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, 0)
        }
        controls.addView(stepButton("−") { seek.progress = (seek.progress - 1).coerceAtLeast(0); setVol(item.stream, seek.progress) })
        controls.addView(seek)
        controls.addView(stepButton("+") { seek.progress = (seek.progress + 1).coerceAtMost(seek.max); setVol(item.stream, seek.progress) })
        c.addView(controls)

        rows.add(Row(item, seek, value))
        return c
    }

    // ---------- Logic ----------

    private fun refresh() {
        updating = true
        for (r in rows) {
            val v = am.getStreamVolume(r.item.stream)
            r.seek.progress = v
            r.value.text = "${v * 100 / r.seek.max.coerceAtLeast(1)}%"
        }
        updating = false
    }

    private fun setVol(stream: Int, v: Int) {
        try {
            am.setStreamVolume(stream, v, 0)
        } catch (e: SecurityException) {
            askDndAccess()
        }
    }

    private fun setAll(max: Boolean) {
        for (r in rows) {
            setVol(r.item.stream, if (max) am.getStreamMaxVolume(r.item.stream) else 0)
        }
        refresh()
    }

    private fun setRinger(mode: Int) {
        try {
            am.ringerMode = mode
        } catch (e: SecurityException) {
            askDndAccess()
        }
        refresh()
    }

    private fun askDndAccess() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!nm.isNotificationPolicyAccessGranted) {
            Toast.makeText(
                this,
                "রিং/নোটিফিকেশন মিউট করতে \"Do Not Disturb\" অ্যাক্সেস অন করুন",
                Toast.LENGTH_LONG
            ).show()
            startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
        }
        refresh()
    }
}
