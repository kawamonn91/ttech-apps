package com.ttech.driverecord.map

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.ttech.driverecord.domain.DriveShare
import com.ttech.driverecord.domain.DriveSummary
import com.ttech.driverecord.domain.ShareOptions
import com.ttech.track.data.TrackFiles
import com.ttech.track.domain.Format
import com.ttech.track.domain.MapStyle
import com.ttech.track.domain.RouteSegments
import com.ttech.track.domain.TrackPoint
import com.ttech.track.map.RouteImageRenderer
import com.ttech.track.map.RouteStyle
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 画像の形。
 * @property bottomSpacePx 下に空ける高さ。ストーリーの画面では、下の端に返信欄などが重なる
 */
enum class ShareShape(val width: Int, val height: Int, val paddingPx: Int, val bottomSpacePx: Int) {
    Post(1080, 1350, 120, 0),
    Story(1080, 1920, 220, 240),
}

/**
 * ドライブごとの、地図の上に赤いルートを描いた画像。一覧のサムネイルと、共有する画像に使う。
 * 出来上がった画像は端末に保存し、二度目からは作り直さない。
 * 地図が取得できなかった(通信できなかった)ときは保存せず、次に開いたときに作り直す。
 */
class DriveImages(private val files: TrackFiles, private val renderer: RouteImageRenderer) {
    companion object {
        private const val DENSITY = 2.6f
    }

    /** 保存済みの画像を返す。無ければ作って保存する。作れなかったら null */
    suspend fun ensure(summary: DriveSummary, points: List<TrackPoint>, dark: Boolean): Boolean {
        if (files.hasImage(summary.id)) return true
        val result = render(summary, points, dark, ShareOptions(hideEnds = false, showMaxSpeed = true)) ?: return false
        if (!result.tilesLoaded) return false
        save(summary.id, result.bitmap)
        return true
    }

    /** いま作る(地図が取れなくても、ルートだけの画像を返す)。載せる内容は [options] で選ぶ */
    suspend fun render(summary: DriveSummary, points: List<TrackPoint>, dark: Boolean, options: ShareOptions, shape: ShareShape = ShareShape.Post): RouteImageRenderer.Result? {
        val route = RouteSegments.from(DriveShare.points(points, options))
        if (route.isEmpty) return null
        return renderer.render(
            route = route,
            mapStyle = if (dark) MapStyle.Dark else MapStyle.Light,
            routeStyle = RouteStyle.Red,
            width = shape.width,
            height = shape.height,
            paddingPx = shape.paddingPx,
            density = DENSITY,
            bottomInsetPx = 470 + shape.bottomSpacePx,
            overlay = { canvas, _ -> drawOverlay(canvas, summary, dark, options, shape) },
        )
    }

    suspend fun regenerate(summary: DriveSummary, points: List<TrackPoint>, dark: Boolean): Boolean {
        files.imageFile(summary.id).delete()
        return ensure(summary, points, dark)
    }

    private suspend fun save(id: String, bitmap: Bitmap) = withContext(Dispatchers.IO) {
        FileOutputStream(files.imageFile(id)).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    }

    /** 一覧用に、小さく読み込む */
    suspend fun thumbnail(id: String, maxSide: Int = 720): Bitmap? = withContext(Dispatchers.IO) {
        val file = files.imageFile(id)
        if (!file.exists()) return@withContext null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    /** 画像の下に重ねる、日時・距離・時間・速度のカード */
    private fun drawOverlay(canvas: Canvas, s: DriveSummary, dark: Boolean, options: ShareOptions, shape: ShareShape) {
        val w = canvas.width.toFloat()
        val h = (canvas.height - shape.bottomSpacePx).toFloat()
        val margin = 44f
        val panel = RectF(margin, h - 440f, w - margin, h - margin - 22f)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (dark) Color.argb(214, 10, 14, 20) else Color.argb(226, 255, 255, 255) }
        canvas.drawRoundRect(panel, 40f, 40f, bg)
        val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = if (dark) Color.argb(60, 255, 255, 255) else Color.argb(40, 0, 0, 0)
        }
        canvas.drawRoundRect(panel, 40f, 40f, edge)

        val strong = if (dark) Color.WHITE else Color.parseColor("#111827")
        val soft = if (dark) Color.parseColor("#9AA4B2") else Color.parseColor("#6B7280")
        fun paint(size: Float, color: Int, bold: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
        val left = panel.left + 44f

        // 日時と、ブランド名
        val date = Format.date(s.startTimeMs)
        val range = if (options.hideEnds) date else "$date  ${Format.time(s.startTimeMs)} → ${Format.time(s.endTimeMs)}"
        canvas.drawText(range, left, panel.top + 58f, paint(34f, soft))
        val brand = "ドライブ記録"
        val brandPaint = paint(28f, soft)
        canvas.drawText(brand, panel.right - 44f - brandPaint.measureText(brand), panel.top + 58f, brandPaint)

        // 距離(大きく)
        val distNum = Format.distanceKmNumber(s.distanceM)
        val bigPaint = paint(150f, strong, bold = true)
        canvas.drawText(distNum, left, panel.top + 192f, bigPaint)
        canvas.drawText("km", left + bigPaint.measureText(distNum) + 16f, panel.top + 192f, paint(52f, soft, bold = true))

        // 時間・平均速度・最高速度
        val colW = (panel.width() - 88f) / 3f
        val stats = listOfNotNull(
            "時間" to Format.duration(s.durationMs),
            "平均" to Format.speedKmh(s.avgMovingSpeedMps),
            if (options.showMaxSpeed) "最高" to Format.speedKmh(s.maxSpeedMps) else null,
        )
        stats.forEachIndexed { i, (label, value) ->
            val x = left + colW * i
            canvas.drawText(label, x, panel.top + 246f, paint(30f, soft))
            canvas.drawText(value, x, panel.top + 294f, paint(44f, strong, bold = true))
        }
        // 出発地 → 到着地
        val from = s.startLabel.takeUnless { options.hideEnds }
        val to = s.endLabel.takeUnless { options.hideEnds }
        if (from != null || to != null) {
            val line = "${from ?: "出発地"}  →  ${to ?: "到着地"}"
            val linePaint = paint(30f, soft)
            var text = line
            while (linePaint.measureText(text) > panel.width() - 88f && text.length > 4) text = text.dropLast(2)
            if (text != line) text += "…"
            canvas.drawText(text, left, panel.bottom - 30f, linePaint)
        }
    }
}
