package com.example.overlay

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.text.TextUtils
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.example.FloatHubApplication
import com.example.MainActivity
import com.example.R
import com.example.data.local.FloatingAppEntity
import com.example.data.local.FloatHubPreferences
import com.example.data.local.WindowSizePreset
import com.example.window.WindowSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

class BubbleOverlayService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private lateinit var app: FloatHubApplication

    private val bubbleViews = LinkedHashMap<String, BubbleHolder>()
    private var controlStripView: View? = null
    private var controlStripParams: WindowManager.LayoutParams? = null
    private var controlStripPackage: String? = null

    private var currentPrefs = FloatHubPreferences()
    private var currentApps: List<FloatingAppEntity> = emptyList()
    private var currentSessions: Map<String, WindowSession> = emptyMap()

    private class BubbleHolder(
        val root: FrameLayout,
        val iconView: ImageView,
        val statusDot: View,
        val params: WindowManager.LayoutParams,
        var currentAnimator: ValueAnimator? = null,
    )

    override fun onCreate() {
        super.onCreate()
        app = application as FloatHubApplication
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        createNotificationChannel()
        startForegroundCompat()

        if (!Settings.canDrawOverlays(this)) {
            _isRunning.value = false
            stopSelf()
            return
        }

        _isRunning.value = true

        serviceScope.launch {
            combine(
                app.appsRepository.enabledBubbles,
                app.settingsRepository.preferences,
                app.windowSessionManager.sessions,
                app.windowSessionManager.activeControlPackage,
            ) { apps, prefs, sessions, activeCtrlPkg ->
                OverlaySnapshot(apps, prefs, sessions, activeCtrlPkg)
            }.collect { snap ->
                currentPrefs = snap.prefs
                currentApps = snap.apps.take(snap.prefs.maxActiveBubbles)
                currentSessions = snap.sessions
                reconcileBubbles(currentApps, snap.prefs, snap.sessions)
                reconcileControlStrip(snap.activeControlPkg, snap.prefs, snap.sessions)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            serviceScope.launch {
                app.settingsRepository.setOverlayServiceEnabled(false)
            }
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        _isRunning.value = false
        removeAllViews()
        serviceScope.cancel()
    }

    private data class OverlaySnapshot(
        val apps: List<FloatingAppEntity>,
        val prefs: FloatHubPreferences,
        val sessions: Map<String, WindowSession>,
        val activeControlPkg: String?,
    )

    private fun startForegroundCompat() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.overlay_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.overlay_channel_description)
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = Intent(this, BubbleOverlayService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.overlay_notification_title))
            .setContentText(getString(R.string.overlay_notification_text))
            .setContentIntent(openPending)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, getString(R.string.overlay_notification_stop), stopPending)
            .build()
    }

    private fun reconcileBubbles(
        apps: List<FloatingAppEntity>,
        prefs: FloatHubPreferences,
        sessions: Map<String, WindowSession>,
    ) {
        if (!Settings.canDrawOverlays(this)) return

        val desiredPackages = apps.map { it.packageName }.toSet()
        val toRemove = bubbleViews.keys.filter { it !in desiredPackages }
        for (pkg in toRemove) {
            bubbleViews.remove(pkg)?.let { holder ->
                holder.currentAnimator?.cancel()
                safeRemoveView(holder.root)
            }
        }

        val (screenW, screenH) = getUsableScreenSize()
        val sizePx = dp(prefs.bubbleSizeDp)

        for (entity in apps) {
            val isOpen = sessions[entity.packageName]?.isOpen == true
            val existing = bubbleViews[entity.packageName]
            if (existing == null) {
                addBubble(entity, prefs, isOpen, screenW, screenH, sizePx)
            } else {
                updateBubbleStyle(existing, prefs, isOpen, sizePx)
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun addBubble(
        entity: FloatingAppEntity,
        prefs: FloatHubPreferences,
        isOpen: Boolean,
        screenW: Int,
        screenH: Int,
        sizePx: Int,
    ) {
        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        val root = FrameLayout(this).apply {
            alpha = prefs.bubbleOpacity
            elevation = dp(8).toFloat()
            contentDescription = getString(R.string.cd_app_icon, entity.appLabel)
        }

        val iconView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            val pad = dp(8)
            setPadding(pad, pad, pad, pad)
        }

        val statusDot = View(this)

        root.addView(
            iconView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        root.addView(
            statusDot,
            FrameLayout.LayoutParams(dp(12), dp(12)).apply {
                gravity = Gravity.BOTTOM or Gravity.END
                marginEnd = dp(3)
                bottomMargin = dp(3)
            },
        )

        val maxX = (screenW - sizePx).coerceAtLeast(0)
        val safeTop = dp(48)
        val safeBottom = (screenH - sizePx - dp(56)).coerceAtLeast(safeTop)

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (entity.bubbleXFraction * maxX).roundToInt().coerceIn(0, maxX)
            y = (entity.bubbleYFraction * screenH).roundToInt().coerceIn(safeTop, safeBottom)
        }

        val holder = BubbleHolder(root, iconView, statusDot, params)
        updateBubbleStyle(holder, prefs, isOpen, sizePx)

        serviceScope.launch {
            val bitmap = app.iconCache.loadIcon(entity.packageName, 144)
            if (bitmap != null) {
                iconView.setImageBitmap(bitmap)
            }
        }

        var downRawX = 0f
        var downRawY = 0f
        var startX = 0
        var startY = 0
        var isDragging = false

        root.setOnTouchListener { _, event ->
            val (wNow, hNow) = getUsableScreenSize()
            val curSize = params.width
            val limitX = (wNow - curSize).coerceAtLeast(0)
            val minY = dp(40)
            val maxY = (hNow - curSize - dp(48)).coerceAtLeast(minY)

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    holder.currentAnimator?.cancel()
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = params.x
                    startY = params.y
                    isDragging = false
                    root.animate().scaleX(1.08f).scaleY(1.08f).setDuration(90).start()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downRawX).roundToInt()
                    val dy = (event.rawY - downRawY).roundToInt()
                    if (!isDragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                        isDragging = true
                    }
                    if (isDragging) {
                        params.x = (startX + dx).coerceIn(0, limitX)
                        params.y = (startY + dy).coerceIn(minY, maxY)
                        safeUpdateView(root, params)
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    root.animate().scaleX(1f).scaleY(1f).setDuration(110).start()
                    if (!isDragging && event.actionMasked == MotionEvent.ACTION_UP) {
                        app.windowSessionManager.toggleBubble(entity.packageName, entity.appLabel)
                    } else if (isDragging) {
                        val targetX = if (currentPrefs.edgeSnapping) {
                            val center = params.x + curSize / 2
                            if (center < wNow / 2) dp(6) else (limitX - dp(6)).coerceAtLeast(0)
                        } else {
                            params.x
                        }
                        animateSnapAndSave(holder, entity.packageName, targetX, params.y, limitX, hNow)
                    }
                    true
                }
                else -> false
            }
        }

        try {
            windowManager.addView(root, params)
            bubbleViews[entity.packageName] = holder
        } catch (_: Exception) {
            // Permission revoked mid-flight or restricted display context
        }
    }

    private fun updateBubbleStyle(
        holder: BubbleHolder,
        prefs: FloatHubPreferences,
        isOpen: Boolean,
        sizePx: Int,
    ) {
        val bgColor = Color.parseColor(if (isOpen) "#E80C223B" else "#DF0E182B")
        val strokeColor = Color.parseColor(if (isOpen) "#38BDF8" else "#5A818CF8")
        holder.root.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(bgColor)
            setStroke(dp(if (isOpen) 2 else 1), strokeColor)
        }
        holder.root.alpha = prefs.bubbleOpacity

        holder.statusDot.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor(if (isOpen) "#38BDF8" else "#34D399"))
            setStroke(dp(2), Color.parseColor("#0B1220"))
        }

        if (holder.params.width != sizePx || holder.params.height != sizePx) {
            holder.params.width = sizePx
            holder.params.height = sizePx
            safeUpdateView(holder.root, holder.params)
        }
    }

    private fun animateSnapAndSave(
        holder: BubbleHolder,
        packageName: String,
        targetX: Int,
        finalY: Int,
        maxX: Int,
        screenH: Int,
    ) {
        val fromX = holder.params.x
        val animator = ValueAnimator.ofInt(fromX, targetX).apply {
            duration = 190L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                holder.params.x = anim.animatedValue as Int
                safeUpdateView(holder.root, holder.params)
            }
        }
        holder.currentAnimator = animator
        animator.start()

        val xFrac = if (maxX > 0) targetX.toFloat() / maxX.toFloat() else 0.94f
        val yFrac = if (screenH > 0) finalY.toFloat() / screenH.toFloat() else 0.30f
        serviceScope.launch {
            app.appsRepository.saveBubblePosition(packageName, xFrac, yFrac)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun reconcileControlStrip(
        activePackage: String?,
        prefs: FloatHubPreferences,
        sessions: Map<String, WindowSession>,
    ) {
        if (!prefs.showWindowControlStrip || activePackage == null || !Settings.canDrawOverlays(this)) {
            removeControlStrip()
            return
        }

        val session = sessions[activePackage] ?: run {
            removeControlStrip()
            return
        }

        if (controlStripPackage == activePackage && controlStripView != null) {
            return
        }

        removeControlStrip()
        val (screenW, _) = getUsableScreenSize()

        val strip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(6), dp(6), dp(6))
            elevation = dp(10).toFloat()
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(24).toFloat()
                setColor(Color.parseColor("#EB0B1220"))
                setStroke(dp(1), Color.parseColor("#7038BDF8"))
            }
        }

        val iconView = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(24), dp(24)).apply {
                marginEnd = dp(8)
            }
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        serviceScope.launch {
            app.iconCache.loadIcon(activePackage, 96)?.let { iconView.setImageBitmap(it) }
        }
        strip.addView(iconView)

        val titleView = TextView(this).apply {
            text = session.appLabel
            setTextColor(Color.parseColor("#EAF2FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(6)
            }
        }
        strip.addView(titleView)

        // Preset resize buttons (re-dispatch launch bounds where freeform is supported)
        listOf("S" to WindowSizePreset.COMPACT, "M" to WindowSizePreset.BALANCED, "L" to WindowSizePreset.WIDE)
            .forEach { (label, preset) ->
                val chip = TextView(this).apply {
                    text = label
                    gravity = Gravity.CENTER
                    setTextColor(
                        Color.parseColor(if (session.sizePreset == preset) "#082F49" else "#BAE6FD")
                    )
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dp(12).toFloat()
                        setColor(
                            Color.parseColor(if (session.sizePreset == preset) "#38BDF8" else "#1D2C48")
                        )
                    }
                    layoutParams = LinearLayout.LayoutParams(dp(28), dp(28)).apply {
                        marginEnd = dp(4)
                    }
                    setOnClickListener {
                        app.windowSessionManager.resizeAndRelaunch(activePackage, session.appLabel, preset)
                    }
                }
                strip.addView(chip)
            }

        val maxBtn = makeControlIconButton(
            android.R.drawable.ic_menu_crop,
            getString(R.string.cd_maximize_window),
        ) {
            app.windowSessionManager.resizeAndRelaunch(
                activePackage,
                session.appLabel,
                WindowSizePreset.MAXIMIZED,
            )
        }
        val minBtn = makeControlIconButton(
            android.R.drawable.arrow_down_float,
            getString(R.string.cd_minimize_window),
        ) {
            app.windowSessionManager.minimizeWindow(activePackage, session.appLabel, returnToHome = true)
        }
        val closeBtn = makeControlIconButton(
            android.R.drawable.ic_menu_close_clear_cancel,
            getString(R.string.cd_close_window),
        ) {
            app.windowSessionManager.closeControlStrip(activePackage)
        }

        strip.addView(maxBtn)
        strip.addView(minBtn)
        strip.addView(closeBtn)

        val stripWidth = (screenW - dp(24)).coerceAtMost(dp(360))
        val params = WindowManager.LayoutParams(
            stripWidth,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(44)
        }

        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        strip.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startX = params.x
                    startY = params.y
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = startX + (event.rawX - downX).roundToInt()
                    params.y = (startY + (event.rawY - downY).roundToInt()).coerceAtLeast(dp(24))
                    safeUpdateView(strip, params)
                    true
                }
                else -> false
            }
        }

        try {
            windowManager.addView(strip, params)
            controlStripView = strip
            controlStripParams = params
            controlStripPackage = activePackage
        } catch (_: Exception) {
            controlStripView = null
            controlStripPackage = null
        }
    }

    private fun makeControlIconButton(
        resId: Int,
        desc: String,
        onClick: () -> Unit,
    ): ImageButton = ImageButton(this).apply {
        setImageResource(resId)
        imageTintList = ColorStateList.valueOf(Color.parseColor("#E0F2FE"))
        background = null
        contentDescription = desc
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        val pad = dp(6)
        setPadding(pad, pad, pad, pad)
        layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
        setOnClickListener { onClick() }
    }

    private fun removeControlStrip() {
        controlStripView?.let { safeRemoveView(it) }
        controlStripView = null
        controlStripParams = null
        controlStripPackage = null
    }

    private fun removeAllViews() {
        removeControlStrip()
        for (holder in bubbleViews.values) {
            holder.currentAnimator?.cancel()
            safeRemoveView(holder.root)
        }
        bubbleViews.clear()
    }

    private fun safeUpdateView(view: View, params: WindowManager.LayoutParams) {
        try {
            windowManager.updateViewLayout(view, params)
        } catch (_: Exception) {
        }
    }

    private fun safeRemoveView(view: View) {
        try {
            windowManager.removeView(view)
        } catch (_: Exception) {
        }
    }

    private fun overlayWindowType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    private fun getUsableScreenSize(): Pair<Int, Int> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            return bounds.width() to bounds.height()
        }
        val metrics = DisplayMetrics()
        val display = getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)
        @Suppress("DEPRECATION")
        display?.getRealMetrics(metrics)
        return if (metrics.widthPixels > 0 && metrics.heightPixels > 0) {
            metrics.widthPixels to metrics.heightPixels
        } else {
            resources.displayMetrics.widthPixels to resources.displayMetrics.heightPixels
        }
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics,
        ).roundToInt()

    companion object {
        private const val CHANNEL_ID = "floathub_overlay_channel"
        private const val NOTIFICATION_ID = 4107
        private const val ACTION_STOP = "com.example.overlay.ACTION_STOP"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun start(context: Context): Boolean {
            if (!Settings.canDrawOverlays(context)) return false
            val intent = Intent(context, BubbleOverlayService::class.java)
            return try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
                true
            } catch (_: Exception) {
                false
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, BubbleOverlayService::class.java)
            context.stopService(intent)
        }
    }
}
