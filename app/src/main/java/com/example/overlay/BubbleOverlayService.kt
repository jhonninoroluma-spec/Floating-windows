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
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.Display
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.example.FloatHubApplication
import com.example.MainActivity
import com.example.R
import com.example.data.local.FloatingAppEntity
import com.example.data.local.FloatHubPreferences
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
import kotlin.math.hypot
import kotlin.math.roundToInt

class BubbleOverlayService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private lateinit var app: FloatHubApplication

    private val bubbleViews = LinkedHashMap<String, BubbleHolder>()

    // Bottom-center Messenger-style Liquid Glass X dismiss target
    private var dismissTargetView: FrameLayout? = null
    private var dismissTargetIcon: TextView? = null
    private var dismissTargetParams: WindowManager.LayoutParams? = null
    private var isOverDismissZone = false

    // Liquid Glass edge-resize corner grip + live preview frame (replaces S/M/L/X bar)
    private var resizeGripView: FrameLayout? = null
    private var resizeGripParams: WindowManager.LayoutParams? = null
    private var resizeGripPackage: String? = null
    private var resizePreviewView: FrameLayout? = null
    private var resizePreviewBadge: TextView? = null
    private var resizePreviewParams: WindowManager.LayoutParams? = null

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
                app.windowSessionManager.activeResizePackage,
            ) { apps, prefs, sessions, activeResizePkg ->
                OverlaySnapshot(apps, prefs, sessions, activeResizePkg)
            }.collect { snap ->
                currentPrefs = snap.prefs
                currentApps = snap.apps.take(snap.prefs.maxActiveBubbles)
                currentSessions = snap.sessions
                reconcileBubbles(currentApps, snap.prefs, snap.sessions)
                reconcileResizeEdgeGrip(snap.activeResizePkg, snap.prefs, snap.sessions)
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
        val activeResizePkg: String?,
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
            elevation = dp(12).toFloat()
            contentDescription = getString(R.string.cd_app_icon, entity.appLabel)
        }

        val iconView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            val pad = dp(9)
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
        val safeBottom = (screenH - sizePx - dp(64)).coerceAtLeast(safeTop)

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
            val maxY = (hNow - curSize - dp(24)).coerceAtLeast(minY)

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    holder.currentAnimator?.cancel()
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = params.x
                    startY = params.y
                    isDragging = false
                    isOverDismissZone = false
                    root.animate().scaleX(1.08f).scaleY(1.08f).setDuration(90).start()
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downRawX).roundToInt()
                    val dy = (event.rawY - downRawY).roundToInt()
                    if (!isDragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                        isDragging = true
                        showDismissTarget(wNow, hNow)
                    }
                    if (isDragging) {
                        params.x = (startX + dx).coerceIn(0, limitX)
                        params.y = (startY + dy).coerceIn(minY, maxY)
                        safeUpdateView(root, params)

                        val bubbleCenterX = params.x + curSize / 2f
                        val bubbleCenterY = params.y + curSize / 2f
                        val targetCenterX = wNow / 2f
                        val targetCenterY = hNow - dp(76).toFloat()
                        val distance = hypot(bubbleCenterX - targetCenterX, bubbleCenterY - targetCenterY)
                        val hovered = distance < dp(78)

                        if (hovered != isOverDismissZone) {
                            isOverDismissZone = hovered
                            updateDismissTargetHover(hovered)
                            if (hovered) {
                                root.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                root.animate().scaleX(0.84f).scaleY(0.84f).setDuration(110).start()
                            } else {
                                root.animate().scaleX(1.08f).scaleY(1.08f).setDuration(110).start()
                            }
                        }
                    }
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    root.animate().scaleX(1f).scaleY(1f).setDuration(110).start()
                    val shouldDismiss = isDragging && isOverDismissZone && event.actionMasked == MotionEvent.ACTION_UP
                    if (isDragging) {
                        hideDismissTarget()
                    }
                    if (shouldDismiss) {
                        root.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        dismissBubble(entity.packageName, entity.appLabel)
                    } else if (!isDragging && event.actionMasked == MotionEvent.ACTION_UP) {
                        // Direct tap: launch floating window over the currently open app (no S/M/L/X bar!)
                        app.windowSessionManager.toggleBubble(entity.packageName, entity.appLabel)
                    } else if (isDragging) {
                        val targetX = if (currentPrefs.edgeSnapping) {
                            val center = params.x + curSize / 2
                            if (center < wNow / 2) dp(8) else (limitX - dp(8)).coerceAtLeast(0)
                        } else {
                            params.x
                        }
                        val clampedY = params.y.coerceIn(dp(48), (hNow - curSize - dp(72)).coerceAtLeast(dp(48)))
                        params.y = clampedY
                        animateSnapAndSave(holder, entity.packageName, targetX, clampedY, limitX, hNow)
                    }
                    isOverDismissZone = false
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

    /**
     * Liquid Glass multi-layer oval drawable with frosted translucency, specular sheen highlight,
     * and luminous edge rim stroke.
     */
    private fun createLiquidGlassBubbleBackground(isOpen: Boolean): LayerDrawable {
        val baseGlass = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            if (isOpen) {
                intArrayOf(
                    Color.parseColor("#8838BDF8"),
                    Color.parseColor("#B50E2240"),
                    Color.parseColor("#AA3730A3"),
                )
            } else {
                intArrayOf(
                    Color.parseColor("#66E0F2FE"),
                    Color.parseColor("#B0101D35"),
                    Color.parseColor("#9C182644"),
                )
            },
        ).apply {
            shape = GradientDrawable.OVAL
            setStroke(
                dp(if (isOpen) 2 else 1),
                Color.parseColor(if (isOpen) "#E67DD3FC" else "#99FFFFFF"),
            )
        }

        val specularTop = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                Color.parseColor("#66FFFFFF"),
                Color.parseColor("#00FFFFFF"),
            ),
        ).apply {
            shape = GradientDrawable.OVAL
        }

        return LayerDrawable(arrayOf(baseGlass, specularTop)).apply {
            setLayerInset(1, dp(5), dp(2), dp(5), dp(24))
        }
    }

    private fun updateBubbleStyle(
        holder: BubbleHolder,
        prefs: FloatHubPreferences,
        isOpen: Boolean,
        sizePx: Int,
    ) {
        holder.root.background = createLiquidGlassBubbleBackground(isOpen)
        holder.root.alpha = prefs.bubbleOpacity

        holder.statusDot.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor(if (isOpen) "#38BDF8" else "#34D399"))
            setStroke(dp(2), Color.parseColor("#CC0A1426"))
        }

        if (holder.params.width != sizePx || holder.params.height != sizePx) {
            holder.params.width = sizePx
            holder.params.height = sizePx
            safeUpdateView(holder.root, holder.params)
        }
    }

    private fun dismissBubble(packageName: String, appLabel: String) {
        bubbleViews.remove(packageName)?.let { holder ->
            holder.currentAnimator?.cancel()
            holder.root.animate()
                .scaleX(0f)
                .scaleY(0f)
                .alpha(0f)
                .setDuration(150L)
                .withEndAction { safeRemoveView(holder.root) }
                .start()
        }
        serviceScope.launch {
            app.appsRepository.setBubbleEnabled(packageName, false)
            app.windowSessionManager.hideBubbleSession(packageName, appLabel)
        }
    }

    // --- Messenger-style Liquid Glass Bottom-Center X Dismiss Target ---

    private fun showDismissTarget(screenW: Int, screenH: Int) {
        if (dismissTargetView != null || !Settings.canDrawOverlays(this)) return

        val size = dp(66)
        val container = FrameLayout(this).apply {
            contentDescription = getString(R.string.cd_dismiss_bubble_zone)
            background = createDismissZoneBackground(hovered = false)
            elevation = dp(14).toFloat()
            alpha = 0f
            scaleX = 0.5f
            scaleY = 0.5f
            translationY = dp(40).toFloat()
        }

        val icon = TextView(this).apply {
            text = "×"
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#F1F5F9"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 30f)
            includeFontPadding = false
        }
        container.addView(
            icon,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )

        val params = WindowManager.LayoutParams(
            size,
            size,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(44)
        }

        try {
            windowManager.addView(container, params)
            dismissTargetView = container
            dismissTargetIcon = icon
            dismissTargetParams = params
            container.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .translationY(0f)
                .setDuration(220L)
                .setInterpolator(OvershootInterpolator(1.2f))
                .start()
        } catch (_: Exception) {
            dismissTargetView = null
        }
    }

    private fun updateDismissTargetHover(hovered: Boolean) {
        val view = dismissTargetView ?: return
        view.background = createDismissZoneBackground(hovered)
        dismissTargetIcon?.setTextColor(
            Color.parseColor(if (hovered) "#FFFFFF" else "#F1F5F9")
        )
        view.animate()
            .scaleX(if (hovered) 1.24f else 1f)
            .scaleY(if (hovered) 1.24f else 1f)
            .setDuration(140L)
            .setInterpolator(OvershootInterpolator(1.3f))
            .start()
    }

    private fun hideDismissTarget() {
        val view = dismissTargetView ?: return
        dismissTargetView = null
        dismissTargetIcon = null
        dismissTargetParams = null
        view.animate()
            .alpha(0f)
            .scaleX(0.6f)
            .scaleY(0.6f)
            .translationY(dp(36).toFloat())
            .setDuration(160L)
            .withEndAction { safeRemoveView(view) }
            .start()
    }

    private fun createDismissZoneBackground(hovered: Boolean): LayerDrawable {
        val base = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            if (hovered) {
                intArrayOf(
                    Color.parseColor("#E6FB7185"),
                    Color.parseColor("#E6E11D48"),
                )
            } else {
                intArrayOf(
                    Color.parseColor("#88FFFFFF"),
                    Color.parseColor("#B00F172A"),
                )
            },
        ).apply {
            shape = GradientDrawable.OVAL
            setStroke(
                dp(if (hovered) 2 else 1),
                Color.parseColor(if (hovered) "#FFFFE4E6" else "#CCFFFFFF"),
            )
        }
        val sheen = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                Color.parseColor("#55FFFFFF"),
                Color.parseColor("#00FFFFFF"),
            ),
        ).apply { shape = GradientDrawable.OVAL }
        return LayerDrawable(arrayOf(base, sheen)).apply {
            setLayerInset(1, dp(8), dp(2), dp(8), dp(34))
        }
    }

    // --- Liquid Glass Edge-Resize Corner Handle (Replaces S / M / L / X Top Bar) ---

    @SuppressLint("ClickableViewAccessibility")
    private fun reconcileResizeEdgeGrip(
        activePackage: String?,
        prefs: FloatHubPreferences,
        sessions: Map<String, WindowSession>,
    ) {
        if (!prefs.showWindowControlStrip || activePackage == null || !Settings.canDrawOverlays(this)) {
            removeResizeGrip()
            return
        }
        val session = sessions[activePackage] ?: run {
            removeResizeGrip()
            return
        }
        val bounds = session.bounds ?: run {
            removeResizeGrip()
            return
        }

        val (screenW, screenH) = getUsableScreenSize()
        val gripSize = dp(42)

        if (resizeGripPackage == activePackage && resizeGripView != null && resizeGripParams != null) {
            // Keep edge handle synced with saved bounds corner
            val p = resizeGripParams!!
            p.x = (bounds.right - gripSize / 2).coerceIn(dp(24), (screenW - gripSize).coerceAtLeast(dp(24)))
            p.y = (bounds.bottom - gripSize / 2).coerceIn(dp(80), (screenH - gripSize).coerceAtLeast(dp(80)))
            safeUpdateView(resizeGripView!!, p)
            return
        }

        removeResizeGrip()

        val grip = FrameLayout(this).apply {
            contentDescription = getString(R.string.cd_resize_edge, session.appLabel)
            elevation = dp(11).toFloat()
            background = createLiquidGlassCornerGrip()
        }

        val glyph = TextView(this).apply {
            text = "⤢"
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#E0F2FE"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            includeFontPadding = false
        }
        grip.addView(
            glyph,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )

        val params = WindowManager.LayoutParams(
            gripSize,
            gripSize,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (bounds.right - gripSize / 2).coerceIn(dp(24), (screenW - gripSize).coerceAtLeast(dp(24)))
            y = (bounds.bottom - gripSize / 2).coerceIn(dp(80), (screenH - gripSize).coerceAtLeast(dp(80)))
        }

        var originLeft = bounds.left
        var originTop = bounds.top
        var downRawX = 0f
        var downRawY = 0f
        var startRight = bounds.right
        var startBottom = bounds.bottom
        var liveRect = Rect(bounds)

        grip.setOnTouchListener { _, event ->
            val curBounds = currentSessions[activePackage]?.bounds ?: bounds
            val (wNow, hNow) = getUsableScreenSize()
            val minW = dp(200)
            val minH = dp(240)

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    originLeft = curBounds.left
                    originTop = curBounds.top
                    startRight = curBounds.right
                    startBottom = curBounds.bottom
                    downRawX = event.rawX
                    downRawY = event.rawY
                    liveRect = Rect(curBounds)
                    grip.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    grip.animate().scaleX(1.16f).scaleY(1.16f).setDuration(90).start()
                    showResizePreview(liveRect)
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downRawX).roundToInt()
                    val dy = (event.rawY - downRawY).roundToInt()
                    val newRight = (startRight + dx).coerceIn((originLeft + minW).coerceAtMost(wNow - dp(8)), wNow - dp(8))
                    val newBottom = (startBottom + dy).coerceIn((originTop + minH).coerceAtMost(hNow - dp(24)), hNow - dp(24))
                    liveRect = Rect(originLeft, originTop, newRight, newBottom)

                    params.x = (newRight - gripSize / 2).coerceIn(dp(24), (wNow - gripSize).coerceAtLeast(dp(24)))
                    params.y = (newBottom - gripSize / 2).coerceIn(dp(80), (hNow - gripSize).coerceAtLeast(dp(80)))
                    safeUpdateView(grip, params)
                    updateResizePreview(liveRect)
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    grip.animate().scaleX(1f).scaleY(1f).setDuration(110).start()
                    hideResizePreview()
                    if (event.actionMasked == MotionEvent.ACTION_UP) {
                        app.windowSessionManager.applyResizedBounds(activePackage, session.appLabel, liveRect)
                    }
                    true
                }

                else -> false
            }
        }

        try {
            windowManager.addView(grip, params)
            resizeGripView = grip
            resizeGripParams = params
            resizeGripPackage = activePackage
        } catch (_: Exception) {
            resizeGripView = null
            resizeGripPackage = null
        }
    }

    private fun createLiquidGlassCornerGrip(): LayerDrawable {
        val base = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(
                Color.parseColor("#8838BDF8"),
                Color.parseColor("#CC0F1E38"),
                Color.parseColor("#B06366F1"),
            ),
        ).apply {
            shape = GradientDrawable.OVAL
            setStroke(dp(1), Color.parseColor("#E6BAE6FD"))
        }
        val gloss = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                Color.parseColor("#66FFFFFF"),
                Color.parseColor("#00FFFFFF"),
            ),
        ).apply { shape = GradientDrawable.OVAL }
        return LayerDrawable(arrayOf(base, gloss)).apply {
            setLayerInset(1, dp(5), dp(2), dp(5), dp(22))
        }
    }

    private fun showResizePreview(rect: Rect) {
        if (resizePreviewView != null) {
            updateResizePreview(rect)
            return
        }
        val frame = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(20).toFloat()
                setColor(Color.parseColor("#2238BDF8"))
                setStroke(dp(2), Color.parseColor("#CC7DD3FC"))
            }
        }
        val badge = TextView(this).apply {
            text = "${rect.width()} × ${rect.height()}"
            setTextColor(Color.parseColor("#EAF2FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(dp(12), dp(6), dp(12), dp(6))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#CC0B1220"))
                setStroke(dp(1), Color.parseColor("#99FFFFFF"))
            }
        }
        frame.addView(
            badge,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
            ).apply { gravity = Gravity.CENTER },
        )

        val params = WindowManager.LayoutParams(
            rect.width().coerceAtLeast(100),
            rect.height().coerceAtLeast(100),
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = rect.left
            y = rect.top
        }

        try {
            windowManager.addView(frame, params)
            resizePreviewView = frame
            resizePreviewBadge = badge
            resizePreviewParams = params
        } catch (_: Exception) {
            resizePreviewView = null
        }
    }

    private fun updateResizePreview(rect: Rect) {
        val view = resizePreviewView ?: return
        val params = resizePreviewParams ?: return
        params.x = rect.left
        params.y = rect.top
        params.width = rect.width().coerceAtLeast(100)
        params.height = rect.height().coerceAtLeast(100)
        resizePreviewBadge?.text = "${rect.width()} × ${rect.height()}"
        safeUpdateView(view, params)
    }

    private fun hideResizePreview() {
        resizePreviewView?.let { safeRemoveView(it) }
        resizePreviewView = null
        resizePreviewBadge = null
        resizePreviewParams = null
    }

    private fun removeResizeGrip() {
        hideResizePreview()
        resizeGripView?.let { safeRemoveView(it) }
        resizeGripView = null
        resizeGripParams = null
        resizeGripPackage = null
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
            duration = 200L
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

    private fun removeAllViews() {
        hideDismissTarget()
        removeResizeGrip()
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
