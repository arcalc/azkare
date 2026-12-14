package com.arcalc.azkare.wallpaper

import android.app.KeyguardManager
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.TypedValue
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.SurfaceHolder
import androidx.compose.ui.graphics.toArgb
import com.arcalc.azkare.AzkareApp
import com.arcalc.azkare.data.local.DhikrEntity
import com.arcalc.azkare.data.preferences.AzkareSettings
import com.arcalc.azkare.data.preferences.SettingsDataStore
import com.arcalc.azkare.data.preferences.WallpaperAutoPreset
import com.arcalc.azkare.data.preferences.WallpaperCategoryFilter
import com.arcalc.azkare.data.preferences.WallpaperPositionMode
import com.arcalc.azkare.data.preferences.WallpaperScreenProfile
import com.arcalc.azkare.ui.theme.ArabicFonts
import com.arcalc.azkare.ui.theme.paletteForTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import kotlin.random.Random

class AzkareLiveWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = AzkareWallpaperEngine()

    inner class AzkareWallpaperEngine : Engine() {

        private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        private val handler = Handler(Looper.getMainLooper())
        private val app by lazy { applicationContext as AzkareApp }
        private val statePrefs: SharedPreferences by lazy {
            applicationContext.getSharedPreferences(
                SettingsDataStore.WALLPAPER_STATE_PREFS,
                Context.MODE_PRIVATE
            )
        }
        private val keyguardManager by lazy {
            applicationContext.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        }

        private var currentSettings = AzkareSettings()
        private var allAdhkarList: List<DhikrEntity> = emptyList()

        private var homeIndex = 0
        private var homeLastRotatedMs = 0L
        private var lockIndex = 0
        private var lockLastRotatedMs = 0L
        private var antiBurnInStep = 0

        private var isVisibleEngine = false
        private var surfaceWidth = 0
        private var surfaceHeight = 0

        private var currentXOffset = 0.5f
        private var lastLauncherPage = -1

        private var fadeAlphaMultiplier = 1f
        private var fadeStartMs = 0L
        private val fadeDurationMs = 240L

        private var cachedHomeUri: String = ""
        private var cachedHomeBitmap: Bitmap? = null
        private var cachedLockUri: String = ""
        private var cachedLockBitmap: Bitmap? = null

        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)
        private val sourcePaint = TextPaint(Paint.ANTI_ALIAS_FLAG)

        private val cycleRunnable = object : Runnable {
            override fun run() {
                if (!isVisibleEngine) return
                val isLock = isCurrentlyLockScreen()
                advanceDhikr(isLock = isLock, withCrossfade = true)
                scheduleNextCycleIfEnabled(isLock)
            }
        }

        private val fadeRunnable = object : Runnable {
            override fun run() {
                if (!isVisibleEngine) {
                    fadeAlphaMultiplier = 1f
                    return
                }
                val elapsed = System.currentTimeMillis() - fadeStartMs
                if (elapsed >= fadeDurationMs) {
                    fadeAlphaMultiplier = 1f
                    drawFrame()
                } else {
                    val t = (elapsed.toFloat() / fadeDurationMs.toFloat()).coerceIn(0f, 1f)
                    fadeAlphaMultiplier = 0.15f + 0.85f * t
                    drawFrame()
                    handler.postDelayed(this, 16L)
                }
            }
        }

        private val unlockAndScreenReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_USER_PRESENT -> {
                        // Device unlocked -> rotate Home profile (and Lock if not separated)
                        advanceDhikr(isLock = false, withCrossfade = true)
                        if (currentSettings.lockScreenSeparateEnabled) {
                            advanceDhikr(isLock = true, withCrossfade = false)
                        }
                    }
                    Intent.ACTION_SCREEN_ON -> {
                        val isLock = isCurrentlyLockScreen()
                        checkElapsedRotation(isLock)
                        if (isVisibleEngine) {
                            drawFrame()
                        }
                    }
                }
            }
        }

        private val prefChangeListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == SettingsDataStore.KEY_WALLPAPER_SETTINGS_PING) {
                engineScope.launch {
                    val latest = app.container.settingsStore.getCurrent()
                    applyUpdatedSettings(latest)
                }
            }
        }

        private val gestureDetector = GestureDetector(
            this@AzkareLiveWallpaperService,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onDoubleTap(e: MotionEvent): Boolean {
                    advanceDhikr(isLock = isCurrentlyLockScreen(), withCrossfade = true)
                    return true
                }
            }
        )

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(true)
            loadPersistedRotationState()

            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_USER_PRESENT)
                addAction(Intent.ACTION_SCREEN_ON)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(unlockAndScreenReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(unlockAndScreenReceiver, filter)
            }
            statePrefs.registerOnSharedPreferenceChangeListener(prefChangeListener)

            engineScope.launch {
                app.container.repoSyncManager.seedFromAssetsIfEmpty()
                allAdhkarList = withContext(Dispatchers.IO) { app.container.dao.getAllDhikrOnce() }
                val latest = app.container.settingsStore.getCurrent()
                applyUpdatedSettings(latest)
            }

            engineScope.launch {
                app.container.settingsStore.settingsFlow.collectLatest { settings ->
                    applyUpdatedSettings(settings)
                }
            }
        }

        private suspend fun applyUpdatedSettings(settings: AzkareSettings) {
            val homeUriChanged = settings.homeWallpaper.imageUri != cachedHomeUri ||
                settings.homeWallpaper.useCustomPhoto != currentSettings.homeWallpaper.useCustomPhoto
            val lockUriChanged = settings.lockWallpaper.imageUri != cachedLockUri ||
                settings.lockWallpaper.useCustomPhoto != currentSettings.lockWallpaper.useCustomPhoto
            currentSettings = settings
            if (homeUriChanged || lockUriChanged) {
                loadCustomBitmapsIfNeeded()
            }
            if (isVisibleEngine) {
                val isLock = isCurrentlyLockScreen()
                scheduleNextCycleIfEnabled(isLock)
                drawFrame()
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            surfaceWidth = width
            surfaceHeight = height
            engineScope.launch {
                loadCustomBitmapsIfNeeded()
                drawFrame()
            }
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            isVisibleEngine = visible
            if (visible) {
                val isLock = isCurrentlyLockScreen()
                if (allAdhkarList.isEmpty()) {
                    engineScope.launch {
                        allAdhkarList = withContext(Dispatchers.IO) { app.container.dao.getAllDhikrOnce() }
                        checkElapsedRotation(isLock)
                        drawFrame()
                        scheduleNextCycleIfEnabled(isLock)
                    }
                } else {
                    checkElapsedRotation(isLock)
                    drawFrame()
                    scheduleNextCycleIfEnabled(isLock)
                }
            } else {
                // Zero battery drain when hidden or screen off
                handler.removeCallbacks(cycleRunnable)
                handler.removeCallbacks(fadeRunnable)
                fadeAlphaMultiplier = 1f
            }
        }

        override fun onOffsetsChanged(
            xOffset: Float,
            yOffset: Float,
            xOffsetStep: Float,
            yOffsetStep: Float,
            xPixelOffset: Int,
            yPixelOffset: Int
        ) {
            super.onOffsetsChanged(xOffset, yOffset, xOffsetStep, yOffsetStep, xPixelOffset, yPixelOffset)
            if (isCurrentlyLockScreen() || !currentSettings.wallpaperMultiPageEnabled) return

            currentXOffset = xOffset.coerceIn(0f, 1f)
            if (xOffsetStep > 0.01f && xOffsetStep < 0.99f) {
                val page = (xOffset / xOffsetStep).roundToInt()
                if (lastLauncherPage != -1 && page != lastLauncherPage) {
                    advanceDhikr(isLock = false, withCrossfade = false)
                }
                lastLauncherPage = page
            } else if (isVisibleEngine) {
                drawFrame()
            }
        }

        override fun onTouchEvent(event: MotionEvent) {
            gestureDetector.onTouchEvent(event)
            super.onTouchEvent(event)
        }

        override fun onDestroy() {
            handler.removeCallbacks(cycleRunnable)
            handler.removeCallbacks(fadeRunnable)
            runCatching { unregisterReceiver(unlockAndScreenReceiver) }
            runCatching { statePrefs.unregisterOnSharedPreferenceChangeListener(prefChangeListener) }
            cachedHomeBitmap?.recycle()
            cachedHomeBitmap = null
            cachedLockBitmap?.recycle()
            cachedLockBitmap = null
            engineScope.cancel()
            super.onDestroy()
        }

        private fun isCurrentlyLockScreen(): Boolean {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val flags = wallpaperFlags
                if (flags == WallpaperManager.FLAG_LOCK) return true
                if (flags == WallpaperManager.FLAG_SYSTEM && keyguardManager?.isKeyguardLocked != true) {
                    return false
                }
            }
            return keyguardManager?.isKeyguardLocked == true
        }

        private fun activeProfile(isLock: Boolean): WallpaperScreenProfile {
            return if (currentSettings.lockScreenSeparateEnabled && isLock) {
                currentSettings.lockWallpaper
            } else {
                currentSettings.homeWallpaper
            }
        }

        private fun filteredAdhkar(profile: WallpaperScreenProfile): List<DhikrEntity> {
            if (allAdhkarList.isEmpty()) return emptyList()
            val allowed = profile.categoryFilter.categoryIds
            if (allowed.isEmpty()) return allAdhkarList
            val filtered = allAdhkarList.filter { it.categoryId in allowed }
            return filtered.ifEmpty { allAdhkarList }
        }

        private fun loadPersistedRotationState() {
            val now = System.currentTimeMillis()
            homeIndex = statePrefs.getInt("home_index", 0).coerceAtLeast(0)
            homeLastRotatedMs = statePrefs.getLong("home_last_rotated_ms", now)
            lockIndex = statePrefs.getInt("lock_index", 0).coerceAtLeast(0)
            lockLastRotatedMs = statePrefs.getLong("lock_last_rotated_ms", now)
            antiBurnInStep = statePrefs.getInt("anti_burn_in_step", 0).coerceAtLeast(0)
        }

        private fun persistRotationState() {
            statePrefs.edit()
                .putInt("home_index", homeIndex)
                .putLong("home_last_rotated_ms", homeLastRotatedMs)
                .putInt("lock_index", lockIndex)
                .putLong("lock_last_rotated_ms", lockLastRotatedMs)
                .putInt("anti_burn_in_step", antiBurnInStep)
                .apply()
        }

        private fun checkElapsedRotation(isLock: Boolean) {
            val profile = activeProfile(isLock)
            val intervalSec = profile.cycleSeconds
            if (intervalSec <= 0) return

            val lastMs = if (isLock && currentSettings.lockScreenSeparateEnabled) lockLastRotatedMs else homeLastRotatedMs
            val now = System.currentTimeMillis()
            if (now - lastMs >= intervalSec * 1000L) {
                advanceDhikr(isLock = isLock, withCrossfade = false)
            }
        }

        private fun advanceDhikr(isLock: Boolean, withCrossfade: Boolean) {
            val useLockSlot = isLock && currentSettings.lockScreenSeparateEnabled
            val profile = activeProfile(isLock)
            val pool = filteredAdhkar(profile)
            if (pool.isEmpty()) return

            val currentIdx = (if (useLockSlot) lockIndex else homeIndex) % pool.size
            val nextIdx = if (profile.shuffleMode && pool.size > 1) {
                var candidate = Random.nextInt(pool.size)
                if (candidate == currentIdx) {
                    candidate = (currentIdx + 1) % pool.size
                }
                candidate
            } else {
                (currentIdx + 1) % pool.size
            }

            val now = System.currentTimeMillis()
            if (useLockSlot) {
                lockIndex = nextIdx
                lockLastRotatedMs = now
            } else {
                homeIndex = nextIdx
                homeLastRotatedMs = now
            }
            antiBurnInStep = (antiBurnInStep + 1) % 4
            persistRotationState()

            if (isVisibleEngine) {
                if (withCrossfade) {
                    startCrossfade()
                } else {
                    drawFrame()
                }
            }
        }

        private fun startCrossfade() {
            handler.removeCallbacks(fadeRunnable)
            fadeStartMs = System.currentTimeMillis()
            fadeAlphaMultiplier = 0.15f
            handler.post(fadeRunnable)
        }

        private fun scheduleNextCycleIfEnabled(isLock: Boolean) {
            handler.removeCallbacks(cycleRunnable)
            val sec = activeProfile(isLock).cycleSeconds
            if (isVisibleEngine && sec > 0) {
                handler.postDelayed(cycleRunnable, sec * 1000L)
            }
        }

        private suspend fun loadCustomBitmapsIfNeeded() {
            val reqW = surfaceWidth.coerceAtLeast(1080)
            val reqH = surfaceHeight.coerceAtLeast(1920)

            // Home bitmap
            val homeProfile = currentSettings.homeWallpaper
            if (!homeProfile.useCustomPhoto || homeProfile.imageUri.isBlank()) {
                cachedHomeUri = ""
                cachedHomeBitmap?.recycle()
                cachedHomeBitmap = null
            } else if (homeProfile.imageUri != cachedHomeUri || cachedHomeBitmap == null || cachedHomeBitmap!!.isRecycled) {
                val bmp = withContext(Dispatchers.IO) {
                    decodeSampledBitmap(Uri.parse(homeProfile.imageUri), reqW, reqH)
                }
                cachedHomeBitmap?.recycle()
                cachedHomeBitmap = bmp
                cachedHomeUri = homeProfile.imageUri
            }

            // Lock bitmap
            val lockProfile = currentSettings.lockWallpaper
            if (!currentSettings.lockScreenSeparateEnabled || !lockProfile.useCustomPhoto || lockProfile.imageUri.isBlank()) {
                cachedLockUri = ""
                cachedLockBitmap?.recycle()
                cachedLockBitmap = null
            } else if (lockProfile.imageUri == homeProfile.imageUri && cachedHomeBitmap != null) {
                cachedLockUri = lockProfile.imageUri
                cachedLockBitmap = null // reuse home bitmap
            } else if (lockProfile.imageUri != cachedLockUri || cachedLockBitmap == null || cachedLockBitmap!!.isRecycled) {
                val bmp = withContext(Dispatchers.IO) {
                    decodeSampledBitmap(Uri.parse(lockProfile.imageUri), reqW, reqH)
                }
                cachedLockBitmap?.recycle()
                cachedLockBitmap = bmp
                cachedLockUri = lockProfile.imageUri
            }
        }

        private fun decodeSampledBitmap(uri: Uri, reqW: Int, reqH: Int): Bitmap? {
            return runCatching {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                var inSampleSize = 1
                if (opts.outHeight > reqH || opts.outWidth > reqW) {
                    val halfH = opts.outHeight / 2
                    val halfW = opts.outWidth / 2
                    while ((halfH / inSampleSize) >= reqH && (halfW / inSampleSize) >= reqW) {
                        inSampleSize *= 2
                    }
                }
                val decodeOpts = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
                contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
            }.getOrNull()
        }

        private fun drawFrame() {
            if (surfaceWidth <= 0 || surfaceHeight <= 0) return
            val holder = surfaceHolder
            var canvas: Canvas? = null
            try {
                canvas = holder.lockCanvas() ?: return
                renderToCanvas(canvas, surfaceWidth, surfaceHeight)
            } catch (_: Throwable) {
            } finally {
                if (canvas != null) {
                    runCatching { holder.unlockCanvasAndPost(canvas) }
                }
            }
        }

        private fun renderToCanvas(canvas: Canvas, w: Int, h: Int) {
            val isLock = isCurrentlyLockScreen()
            val profile = activeProfile(isLock)
            val palette = paletteForTheme(currentSettings.themeId)

            val customBmp = if (isLock && currentSettings.lockScreenSeparateEnabled) {
                if (profile.imageUri == currentSettings.homeWallpaper.imageUri) cachedHomeBitmap else cachedLockBitmap
            } else {
                cachedHomeBitmap
            }

            // 1. Background Layer (Custom Photo or Active Azkare Theme)
            if (profile.useCustomPhoto && customBmp != null && !customBmp.isRecycled) {
                drawCenterCroppedBitmap(canvas, customBmp, w, h)
                bgPaint.shader = null
                bgPaint.color = Color.argb(65, 0, 0, 0)
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)
            } else {
                val bgTop = palette.background.toArgb()
                val bgBottom = palette.surfaceElevated.toArgb()
                bgPaint.shader = LinearGradient(
                    0f, 0f, 0f, h.toFloat(),
                    bgTop, bgBottom, Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)
                bgPaint.shader = null
            }

            val pool = filteredAdhkar(profile)
            if (pool.isEmpty()) return
            val idx = (if (isLock && currentSettings.lockScreenSeparateEnabled) lockIndex else homeIndex) % pool.size
            val dhikr = pool.getOrNull(idx) ?: return

            val displayText = if (profile.showTashkeel) dhikr.arabicText else dhikr.plainText
            val dm = resources.displayMetrics
            val sideMargin = dp(12f, dm)
            val cardPadding = dp(18f, dm)
            val boxWidth = (w * profile.maxWidthPercent.coerceIn(0.60f, 0.96f))
                .coerceAtMost(w - sideMargin * 2)
            val maxTextWidth = (boxWidth - cardPadding * 2).toInt().coerceAtLeast(100)

            val typeface = ArabicFonts.resolveTypeface(
                this@AzkareLiveWallpaperService,
                profile.fontKey,
                currentSettings.customFontPath
            )
            val effectiveAlpha = (profile.textOpacity * fadeAlphaMultiplier).coerceIn(0.05f, 1.0f)
            val alphaInt = (effectiveAlpha * 255).toInt().coerceIn(20, 255)
            val mainTextColor = if (profile.useCustomPhoto) {
                Color.argb(alphaInt, 250, 248, 240)
            } else {
                val c = palette.textPrimary.toArgb()
                Color.argb(alphaInt, Color.red(c), Color.green(c), Color.blue(c))
            }

            textPaint.apply {
                this.typeface = typeface
                textSize = sp(profile.fontSizeSp, dm)
                color = mainTextColor
                setShadowLayer(6f, 0f, 2f, Color.argb((140 * fadeAlphaMultiplier).toInt(), 0, 0, 0))
            }

            val mainLayout = StaticLayout.Builder.obtain(
                displayText, 0, displayText.length, textPaint, maxTextWidth
            )
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(0f, 1.45f)
                .setIncludePad(false)
                .build()

            val showSource = profile.showSource && dhikr.virtueOrSource.isNotBlank()
            val sourceLayout = if (showSource) {
                val srcColor = if (profile.useCustomPhoto) {
                    Color.argb((alphaInt * 0.85f).toInt(), 225, 225, 225)
                } else {
                    val c = palette.primary.toArgb()
                    Color.argb(alphaInt, Color.red(c), Color.green(c), Color.blue(c))
                }
                sourcePaint.apply {
                    this.typeface = typeface
                    textSize = sp((profile.fontSizeSp * 0.58f).coerceAtLeast(12f), dm)
                    color = srcColor
                    setShadowLayer(4f, 0f, 1f, Color.argb((120 * fadeAlphaMultiplier).toInt(), 0, 0, 0))
                }
                StaticLayout.Builder.obtain(
                    dhikr.virtueOrSource, 0, dhikr.virtueOrSource.length, sourcePaint, maxTextWidth
                )
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .setLineSpacing(0f, 1.3f)
                    .setIncludePad(false)
                    .build()
            } else null

            val spacingBetween = if (sourceLayout != null) dp(12f, dm) else 0f
            val totalContentHeight = mainLayout.height + spacingBetween + (sourceLayout?.height ?: 0)
            val boxHeight = totalContentHeight + cardPadding * 2

            // Compute X/Y percentages based on Automatic vs Manual mode
            val (targetX, targetY) = resolveTargetPosition(profile, isLock)

            val parallaxShift = if (!isLock && currentSettings.wallpaperMultiPageEnabled) {
                (currentXOffset - 0.5f) * dp(24f, dm)
            } else 0f

            val safeTop = dp(56f, dm)
            val safeBottom = h - dp(80f, dm)
            val boxLeft = ((w * targetX) - (boxWidth / 2f) + parallaxShift)
                .coerceIn(sideMargin, (w - sideMargin - boxWidth).coerceAtLeast(sideMargin))
            val boxTop = ((h * targetY) - (boxHeight / 2f))
                .coerceIn(safeTop, (safeBottom - boxHeight).coerceAtLeast(safeTop))

            val boxRect = RectF(
                boxLeft,
                boxTop,
                boxLeft + boxWidth,
                boxTop + boxHeight
            )

            // Soft translucent scrim behind text for high legibility over any wallpaper
            val scrimAlpha = (profile.scrimOpacity * fadeAlphaMultiplier * 255).toInt().coerceIn(0, 230)
            if (scrimAlpha > 0) {
                val scrimBase = if (profile.useCustomPhoto) Color.BLACK else palette.surface.toArgb()
                scrimPaint.color = Color.argb(scrimAlpha, Color.red(scrimBase), Color.green(scrimBase), Color.blue(scrimBase))
                val corner = dp(20f, dm)
                canvas.drawRoundRect(boxRect, corner, corner, scrimPaint)
            }

            canvas.save()
            canvas.translate(boxLeft + cardPadding, boxTop + cardPadding)
            mainLayout.draw(canvas)
            if (sourceLayout != null) {
                canvas.translate(0f, mainLayout.height + spacingBetween)
                sourceLayout.draw(canvas)
            }
            canvas.restore()
        }

        private fun resolveTargetPosition(profile: WallpaperScreenProfile, isLock: Boolean): Pair<Float, Float> {
            if (profile.positionMode == WallpaperPositionMode.MANUAL) {
                return profile.xPercent.coerceIn(0.05f, 0.95f) to profile.yPercent.coerceIn(0.10f, 0.90f)
            }
            return when (profile.autoPreset) {
                WallpaperAutoPreset.SMART_AUTO_SAFE -> {
                    0.50f to (if (isLock) 0.56f else 0.48f)
                }
                WallpaperAutoPreset.BELOW_TOP_WIDGET -> {
                    0.50f to (if (isLock) 0.54f else 0.36f)
                }
                WallpaperAutoPreset.ABOVE_APP_DOCK -> {
                    0.50f to (if (isLock) 0.68f else 0.64f)
                }
                WallpaperAutoPreset.ANTI_BURN_IN -> {
                    val offsets = if (isLock) {
                        listOf(0.50f to 0.54f, 0.48f to 0.58f, 0.52f to 0.56f, 0.50f to 0.62f)
                    } else {
                        listOf(0.50f to 0.46f, 0.48f to 0.52f, 0.52f to 0.50f, 0.50f to 0.58f)
                    }
                    offsets[antiBurnInStep % offsets.size]
                }
            }
        }

        private fun drawCenterCroppedBitmap(canvas: Canvas, bitmap: Bitmap, w: Int, h: Int) {
            val bw = bitmap.width.toFloat()
            val bh = bitmap.height.toFloat()
            val scale = maxOf(w / bw, h / bh)
            val scaledW = bw * scale
            val scaledH = bh * scale
            val left = (w - scaledW) / 2f
            val top = (h - scaledH) / 2f
            val dest = Rect(left.toInt(), top.toInt(), (left + scaledW).toInt(), (top + scaledH).toInt())
            canvas.drawBitmap(bitmap, null, dest, null)
        }

        private fun dp(value: Float, dm: android.util.DisplayMetrics): Float =
            TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, dm)

        private fun sp(value: Float, dm: android.util.DisplayMetrics): Float =
            TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value, dm)
    }
}
