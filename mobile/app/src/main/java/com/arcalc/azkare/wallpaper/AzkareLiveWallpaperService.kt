package com.arcalc.azkare.wallpaper

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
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
import com.arcalc.azkare.data.preferences.WallpaperVerticalAlignment
import com.arcalc.azkare.ui.theme.ArabicFonts
import com.arcalc.azkare.ui.theme.paletteForTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AzkareLiveWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = AzkareWallpaperEngine()

    inner class AzkareWallpaperEngine : Engine() {

        private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        private val handler = Handler(Looper.getMainLooper())
        private val app by lazy { applicationContext as AzkareApp }

        private var currentSettings = AzkareSettings()
        private var adhkarList: List<DhikrEntity> = emptyList()
        private var currentIndex = 0
        private var isVisibleEngine = false
        private var surfaceWidth = 0
        private var surfaceHeight = 0

        private var cachedBitmapUri: String = ""
        private var cachedBitmap: Bitmap? = null

        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)
        private val sourcePaint = TextPaint(Paint.ANTI_ALIAS_FLAG)

        private val cycleRunnable = object : Runnable {
            override fun run() {
                if (!isVisibleEngine) return
                advanceDhikr()
                scheduleNextCycleIfEnabled()
            }
        }

        private val unlockReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == Intent.ACTION_USER_PRESENT) {
                    advanceDhikr()
                }
            }
        }

        private val gestureDetector = GestureDetector(
            this@AzkareLiveWallpaperService,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onDoubleTap(e: MotionEvent): Boolean {
                    advanceDhikr()
                    return true
                }
            }
        )

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(true)

            val filter = IntentFilter(Intent.ACTION_USER_PRESENT)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(unlockReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(unlockReceiver, filter)
            }

            engineScope.launch {
                app.container.repoSyncManager.seedFromAssetsIfEmpty()
                adhkarList = withContext(Dispatchers.IO) { app.container.dao.getAllDhikrOnce() }
                drawFrame()
            }

            engineScope.launch {
                app.container.settingsStore.settingsFlow.collectLatest { settings ->
                    val uriChanged = settings.wallpaperImageUri != cachedBitmapUri ||
                        settings.wallpaperUseCustomPhoto != currentSettings.wallpaperUseCustomPhoto
                    currentSettings = settings
                    if (uriChanged) {
                        loadCustomBitmapIfNeeded()
                    }
                    if (isVisibleEngine) {
                        scheduleNextCycleIfEnabled()
                        drawFrame()
                    }
                }
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            surfaceWidth = width
            surfaceHeight = height
            engineScope.launch {
                loadCustomBitmapIfNeeded()
                drawFrame()
            }
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            isVisibleEngine = visible
            if (visible) {
                if (adhkarList.isEmpty()) {
                    engineScope.launch {
                        adhkarList = withContext(Dispatchers.IO) { app.container.dao.getAllDhikrOnce() }
                        drawFrame()
                    }
                } else {
                    drawFrame()
                }
                scheduleNextCycleIfEnabled()
            } else {
                // Zero battery drain when hidden or screen off
                handler.removeCallbacks(cycleRunnable)
            }
        }

        override fun onTouchEvent(event: MotionEvent) {
            gestureDetector.onTouchEvent(event)
            super.onTouchEvent(event)
        }

        override fun onDestroy() {
            handler.removeCallbacks(cycleRunnable)
            runCatching { unregisterReceiver(unlockReceiver) }
            cachedBitmap?.recycle()
            cachedBitmap = null
            engineScope.cancel()
            super.onDestroy()
        }

        private fun advanceDhikr() {
            if (adhkarList.isEmpty()) return
            currentIndex = (currentIndex + 1) % adhkarList.size
            if (isVisibleEngine) {
                drawFrame()
            }
        }

        private fun scheduleNextCycleIfEnabled() {
            handler.removeCallbacks(cycleRunnable)
            val sec = currentSettings.wallpaperCycleSeconds
            if (isVisibleEngine && sec > 0) {
                handler.postDelayed(cycleRunnable, sec * 1000L)
            }
        }

        private suspend fun loadCustomBitmapIfNeeded() {
            val uriStr = currentSettings.wallpaperImageUri
            if (!currentSettings.wallpaperUseCustomPhoto || uriStr.isBlank()) {
                cachedBitmapUri = ""
                cachedBitmap?.recycle()
                cachedBitmap = null
                return
            }
            if (uriStr == cachedBitmapUri && cachedBitmap != null && !cachedBitmap!!.isRecycled) {
                return
            }
            val loaded = withContext(Dispatchers.IO) {
                decodeSampledBitmap(Uri.parse(uriStr), surfaceWidth.coerceAtLeast(1080), surfaceHeight.coerceAtLeast(1920))
            }
            cachedBitmap?.recycle()
            cachedBitmap = loaded
            cachedBitmapUri = uriStr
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
            val palette = paletteForTheme(currentSettings.themeId)
            val customBmp = cachedBitmap

            // 1. Background Layer (Custom Photo or Active Azkare Theme)
            if (currentSettings.wallpaperUseCustomPhoto && customBmp != null && !customBmp.isRecycled) {
                drawCenterCroppedBitmap(canvas, customBmp, w, h)
                // Subtle dark vignette for legibility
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

            val dhikr = adhkarList.getOrNull(currentIndex) ?: return
            val displayText = if (currentSettings.showTashkeel) dhikr.arabicText else dhikr.plainText
            val dm = resources.displayMetrics
            val horizontalMargin = dp(24f, dm)
            val cardPadding = dp(20f, dm)
            val maxTextWidth = (w - (horizontalMargin * 2) - (cardPadding * 2)).toInt().coerceAtLeast(100)

            val typeface = ArabicFonts.resolveTypeface(
                this@AzkareLiveWallpaperService,
                currentSettings.fontKey,
                currentSettings.customFontPath
            )
            val alphaInt = (currentSettings.wallpaperTextOpacity * 255).toInt().coerceIn(60, 255)
            val mainTextColor = if (currentSettings.wallpaperUseCustomPhoto) {
                Color.argb(alphaInt, 250, 248, 240)
            } else {
                val c = palette.textPrimary.toArgb()
                Color.argb(alphaInt, Color.red(c), Color.green(c), Color.blue(c))
            }

            textPaint.apply {
                this.typeface = typeface
                textSize = sp(currentSettings.wallpaperFontSizeSp, dm)
                color = mainTextColor
                setShadowLayer(6f, 0f, 2f, Color.argb(140, 0, 0, 0))
            }

            val mainLayout = StaticLayout.Builder.obtain(
                displayText, 0, displayText.length, textPaint, maxTextWidth
            )
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(0f, 1.45f)
                .setIncludePad(false)
                .build()

            val showSource = currentSettings.wallpaperShowSource && dhikr.virtueOrSource.isNotBlank()
            val sourceLayout = if (showSource) {
                val srcColor = if (currentSettings.wallpaperUseCustomPhoto) {
                    Color.argb((alphaInt * 0.82f).toInt(), 225, 225, 225)
                } else {
                    val c = palette.primary.toArgb()
                    Color.argb(alphaInt, Color.red(c), Color.green(c), Color.blue(c))
                }
                sourcePaint.apply {
                    this.typeface = typeface
                    textSize = sp((currentSettings.wallpaperFontSizeSp * 0.58f).coerceAtLeast(12f), dm)
                    color = srcColor
                    setShadowLayer(4f, 0f, 1f, Color.argb(120, 0, 0, 0))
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

            // Safe top/bottom bounds avoiding status bar and launcher dock
            val safeTop = dp(88f, dm)
            val safeBottom = h - dp(128f, dm)
            val availableH = (safeBottom - safeTop).coerceAtLeast(boxHeight)

            val boxTop = when (currentSettings.wallpaperAlignment) {
                WallpaperVerticalAlignment.TOP -> safeTop
                WallpaperVerticalAlignment.CENTER -> safeTop + (availableH - boxHeight) / 2f
                WallpaperVerticalAlignment.BOTTOM -> (safeBottom - boxHeight).coerceAtLeast(safeTop)
            }

            val boxRect = RectF(
                horizontalMargin,
                boxTop,
                w - horizontalMargin,
                boxTop + boxHeight
            )

            // Soft translucent scrim behind text for high legibility over any wallpaper
            val scrimAlpha = if (currentSettings.wallpaperUseCustomPhoto) 115 else 75
            val scrimBase = if (currentSettings.wallpaperUseCustomPhoto) Color.BLACK else palette.surface.toArgb()
            scrimPaint.color = Color.argb(scrimAlpha, Color.red(scrimBase), Color.green(scrimBase), Color.blue(scrimBase))
            val corner = dp(20f, dm)
            canvas.drawRoundRect(boxRect, corner, corner, scrimPaint)

            canvas.save()
            canvas.translate(horizontalMargin + cardPadding, boxTop + cardPadding)
            mainLayout.draw(canvas)
            if (sourceLayout != null) {
                canvas.translate(0f, mainLayout.height + spacingBetween)
                sourceLayout.draw(canvas)
            }
            canvas.restore()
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
