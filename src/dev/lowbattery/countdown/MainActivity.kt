package dev.lowbattery.countdown

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.Window
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import dev.lowbattery.countdown.M3.Companion.MATCH
import dev.lowbattery.countdown.M3.Companion.WRAP
import dev.lowbattery.countdown.M3.Companion.lp
import kotlin.math.abs

class MainActivity : Activity() {
    private val h = Handler(Looper.getMainLooper())
    private lateinit var prefs: SharedPreferences
    private lateinit var m: M3

    private lateinit var heroLevel: TextView
    private lateinit var heroState: TextView
    private lateinit var heroEstimate: TextView
    private lateinit var heroBar: M3.Progress
    private lateinit var heroCard: LinearLayout
    private lateinit var mainBar: LinearLayout
    private lateinit var mainLabel: TextView
    private lateinit var mainSwitch: M3.Toggle
    private var shownActive: Boolean? = null
    private var shownPaused: Boolean? = null
    private var createdLang = ""
    private lateinit var diag: TextView
    private lateinit var testDesc: TextView
    private lateinit var permCard: View
    private lateinit var testCard: View
    private lateinit var diagCard: View
    private val permIcon = arrayOfNulls<TextView>(PERMS)
    private val permRow = arrayOfNulls<View>(PERMS)

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        prefs = getSharedPreferences(WatchService.PREFS, MODE_PRIVATE)
        m = M3(this)
        createdLang = Lang.current(this)

        val root = m.setupScreen(this)

        // Top app bar: headline on the left, settings in the top-right corner (one row saves height)
        val bar = LinearLayout(this)
        bar.gravity = Gravity.CENTER_VERTICAL
        bar.minimumHeight = m.dp(64)
        val title = m.headlineMedium(getString(R.string.app_name), m.onSurface)
        title.setPadding(m.dp(8), 0, 0, 0)
        bar.addView(title, LinearLayout.LayoutParams(0, WRAP, 1f))
        val gear = m.iconButton(R.drawable.ic_settings, getString(R.string.settings_title))
        gear.setOnClickListener { startActivity(Intent(this, SettingsActivity::class.java)) }
        bar.addView(gear)
        root.addView(bar, lp(MATCH, WRAP, 0).apply {
            rightMargin = -m.dp(4)
            bottomMargin = m.dp(8)
        })

        root.addView(mainSwitchBar(), lp(MATCH, WRAP, 0))
        root.addView(hero(), lp(MATCH, WRAP, m.dp(12)))
        testCard = testCard()
        root.addView(testCard, lp(MATCH, WRAP, m.dp(12)))
        permCard = permCard()
        root.addView(permCard, lp(MATCH, WRAP, m.dp(12)))
        diagCard = diagCard()
        root.addView(diagCard, lp(MATCH, WRAP, m.dp(12)))

        WatchService.createChannels(this) // also removes the old "Battery monitoring" channel
    }

    // ---------------------------------------------------------------- sections

    /**
     * "Low-battery alerts" on/off, like the main switch at the top of a Settings page ("Use Wi-Fi").
     * Same as the Quick Settings tile: pausing ends an alert that is showing.
     */
    private fun mainSwitchBar(): View {
        mainBar = LinearLayout(this)
        mainBar.gravity = Gravity.CENTER_VERTICAL
        mainBar.minimumHeight = m.dp(72)
        mainBar.setPadding(m.dp(24), 0, m.dp(8), 0)
        mainLabel = m.text(getString(R.string.tile_label), 20f, "google-sans", 400, m.onSurface)
        mainBar.addView(mainLabel, LinearLayout.LayoutParams(0, WRAP, 1f))
        mainSwitch = M3.Toggle(this, m)
        mainSwitch.contentDescription = getString(R.string.tile_label)
        mainSwitch.isChecked = !BatteryTile.paused(this)
        mainBar.addView(mainSwitch)
        mainBar.foreground = m.pressRipple()
        mainBar.clipToOutline = true
        mainBar.setOnClickListener { mainSwitch.toggle() }
        mainSwitch.setOnCheckedChangeListener { _, on ->
            if (on == BatteryTile.paused(this)) BatteryTile.setPaused(this, !on)
            h.post(refresh)
        }
        return mainBar
    }

    private fun hero(): View {
        val c = m.card(m.primaryContainer)
        heroCard = c
        c.setPadding(m.dp(20), m.dp(20), m.dp(20), m.dp(20))
        heroState = m.labelLarge("", m.onPrimaryContainer)
        c.addView(heroState)
        heroLevel = m.text("—", 64f, "google-sans", 400, m.onPrimaryContainer)
        heroLevel.fontFeatureSettings = "tnum"
        c.addView(heroLevel, lp(WRAP, WRAP, m.dp(6)))
        heroBar = M3.Progress(
            this, m.onPrimaryContainer, (m.onPrimaryContainer and 0x00FFFFFF) or 0x33000000, m.dp(8).toFloat()
        )
        c.addView(heroBar, lp(MATCH, WRAP, m.dp(14)))
        heroEstimate = m.bodyMedium("", m.onPrimaryContainer)
        c.addView(heroEstimate, lp(MATCH, WRAP, m.dp(10)))
        return c
    }

    /**
     * Active: the colored (primary) look. Inactive (paused, or every alert switched off in
     * Settings): neutral gray, so it is obvious at a glance that nothing will warn you.
     */
    private fun showActive(active: Boolean, paused: Boolean) {
        if (shownPaused != paused) { // only on change: this runs every second
            shownPaused = paused
            mainSwitch.isChecked = !paused
            mainBar.background = m.shape(if (!paused) m.primaryContainer else m.surfaceContainerHighest, 28f)
            mainLabel.setTextColor(if (!paused) m.onPrimaryContainer else m.onSurface)
        }
        if (shownActive == active) return
        shownActive = active
        val bg = if (active) m.primaryContainer else m.surfaceContainerHigh
        val fg = if (active) m.onPrimaryContainer else m.onSurfaceVariant
        heroCard.background = m.shape(bg, 24f)
        heroState.setTextColor(fg)
        heroLevel.setTextColor(fg)
        heroEstimate.setTextColor(if (active) fg else m.onSurface)
        heroBar.active = if (active) fg else m.outline
        heroBar.track = (fg and 0x00FFFFFF) or 0x33000000
        heroBar.invalidate()
    }

    private fun testCard(): View {
        val c = m.sectionCard(getString(R.string.test_title), "")
        testDesc = c.getChildAt(1) as TextView // filled in refresh, follows the countdown setting
        // Two buttons side by side keep the card short.
        val row = LinearLayout(this)
        val t1 = m.filledButton(getString(R.string.test_now_short))
        t1.setPadding(m.dp(16), 0, m.dp(16), 0)
        t1.setOnClickListener { WatchService.send(this, WatchService.ACTION_TEST) }
        row.addView(t1, LinearLayout.LayoutParams(0, WRAP, 1f))
        val t2 = m.tonalButton(getString(R.string.test_delayed_short))
        t2.setPadding(m.dp(16), 0, m.dp(16), 0)
        t2.setOnClickListener {
            Monitor.scheduleDelayedTest(this, 15_000)
            Toast.makeText(this, R.string.test_delayed_toast, Toast.LENGTH_LONG).show()
        }
        row.addView(t2, LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = m.dp(8) })
        c.addView(row, lp(MATCH, WRAP, m.dp(16)))
        return c
    }

    private fun permCard(): View {
        val c = m.sectionCard(getString(R.string.perms_title), null)
        val names = listOf(
            R.string.perm_notifications, R.string.perm_overlay, R.string.perm_battery, R.string.perm_fullscreen
        )
        names.forEachIndexed { i, name ->
            val row = LinearLayout(this)
            row.gravity = Gravity.CENTER_VERTICAL
            row.minimumHeight = m.dp(48)
            row.addView(m.bodyLarge(getString(name), m.onSurface), LinearLayout.LayoutParams(0, WRAP, 1f))
            val icon = m.text("", 16f, "google-sans-text", 700, m.onPrimary)
            icon.gravity = Gravity.CENTER
            row.addView(icon, LinearLayout.LayoutParams(m.dp(28), m.dp(28)))
            permIcon[i] = icon
            permRow[i] = row
            c.addView(row, lp(MATCH, WRAP, if (i == 0) m.dp(8) else 0))
        }
        val permBtn = m.filledButton(getString(R.string.perms_grant))
        permBtn.setOnClickListener { requestPerms() }
        c.addView(permBtn, lp(MATCH, WRAP, m.dp(12)))
        return c
    }

    private fun diagCard(): View {
        val c = m.sectionCard(getString(R.string.diag_title), null)
        diag = m.bodyMedium("", m.onSurfaceVariant)
        c.addView(diag, lp(MATCH, WRAP, m.dp(8)))
        return c
    }

    // ---------------------------------------------------------------- actions

    /** Notifications, overlay, battery optimization exemption, full-screen intents. */
    private fun permState(): BooleanArray {
        val notif = Build.VERSION.SDK_INT < 33 ||
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        val fsi = Build.VERSION.SDK_INT < 34 ||
            getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
        val battery = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)
        return booleanArrayOf(notif, Settings.canDrawOverlays(this), battery, fsi)
    }

    private fun requestPerms() {
        val s = permState()
        val pkg = Uri.parse("package:$packageName")
        when {
            !s[0] -> requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
            !s[1] -> startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkg))
            !s[2] -> startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg))
            !s[3] && Build.VERSION.SDK_INT >= 34 ->
                startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, pkg))
        }
    }

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(Lang.wrap(base))
    }

    override fun onResume() {
        super.onResume()
        // Android < 13 does not recreate this screen when the language was changed in Settings.
        if (Lang.current(this) != createdLang) return recreate()
        Monitor.check(this, true) // e.g. the user opens the app at 3%: alert right away
        h.post(refresh)
    }

    override fun onPause() {
        super.onPause()
        h.removeCallbacks(refresh)
    }

    private var lastSeenLevel = -2
    private var lastSeenPlugged = false

    private val refresh = object : Runnable {
        override fun run() {
            val s = WatchService.instance
            // The service runs only during an alert; otherwise read the battery directly.
            val level: Int
            val plugged: Boolean
            if (s != null && s.level >= 0) {
                level = s.level; plugged = s.plugged
            } else {
                val b = Monitor.read(this@MainActivity)
                level = b.level; plugged = b.plugged
            }
            // React at once when the battery changes while this screen is open (e.g. 3% reached):
            // the alarms would also catch it, but only within a few minutes.
            if (level != lastSeenLevel || plugged != lastSeenPlugged) {
                lastSeenLevel = level
                lastSeenPlugged = plugged
                Monitor.check(this@MainActivity, true)
            }
            val countdownLabel = WatchService.countdownLabel(this@MainActivity, prefs.getInt("countdownStart", 120))
            if (level >= 0) {
                heroLevel.text = "$level%"
                heroBar.set(level / 100f)
                heroState.setText(if (plugged) R.string.state_charging else R.string.state_battery)
                val watching = when {
                    AlertModes.warn(this@MainActivity) ->
                        getString(R.string.hero_watching, prefs.getInt("warnLevel", 3))
                    AlertModes.countdown(this@MainActivity) -> getString(R.string.hero_countdown_only, countdownLabel)
                    else -> getString(R.string.hero_all_off)
                }
                val paused = BatteryTile.paused(this@MainActivity)
                val active = !paused && AlertModes.anyEnabled(this@MainActivity)
                showActive(active, paused)
                if (paused) heroState.setText(R.string.tile_paused)
                // No time estimate here: it can be off, and only the countdown needs one.
                heroEstimate.text = if (paused) getString(R.string.hero_paused) else watching
            } else {
                heroState.setText(R.string.state_starting)
            }

            testDesc.text = getString(R.string.test_desc, countdownLabel)

            val st = permState()
            st.forEachIndexed { i, ok ->
                permIcon[i]?.apply {
                    text = if (ok) "✓" else "✕"
                    setTextColor(if (ok) m.onPrimary else m.surface)
                    background = m.shape(if (ok) m.primary else m.error, 100f)
                }
                // Only the missing permissions are listed.
                permRow[i]?.visibility = if (ok) View.GONE else View.VISIBLE
            }
            // Only bother the user with permissions when something is missing. Test/diagnostics are
            // useless until everything is granted, so they make room for the permissions card
            // (everything fits without scrolling).
            val all = st.all { it }
            permCard.visibility = if (all) View.GONE else View.VISIBLE
            testCard.visibility = if (all) View.VISIBLE else View.GONE
            diagCard.visibility = if (all) View.VISIBLE else View.GONE

            val bm = getSystemService(BatteryManager::class.java)
            val cc = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
            val cur = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
            val z = prefs.getLong("zeroCc", Long.MIN_VALUE)
            diag.text = listOf(
                getString(R.string.diag_charge, cc / 1000),
                // Devices disagree on the sign of CURRENT_NOW (Pixel: negative while discharging,
                // Poco F1: positive), so the direction comes from the charger state instead.
                if (plugged) getString(R.string.diag_current_charging, abs(cur) / 1000)
                else getString(R.string.diag_current_discharging, -abs(cur) / 1000),
                if (z == Long.MIN_VALUE) getString(R.string.diag_calib_none)
                else getString(R.string.diag_calib, z / 1000, prefs.getInt("calibrations", 0)),
            ).joinToString("\n")
            h.postDelayed(this, 1000)
        }
    }

    private companion object {
        const val PERMS = 4
    }
}
