package com.ttech.driverecord.domain

import com.ttech.track.data.TrackFiles
import com.ttech.track.data.TrackRecorder
import com.ttech.track.domain.IdleTrim
import com.ttech.track.domain.TrackFilter
import com.ttech.track.domain.TrackPoint
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** 記録中の画面に出す、いまの状況 */
data class LiveDrive(
    val id: String,
    val trigger: String,
    val startTimeMs: Long,
    val points: Int,
    val rejected: Int,
    val distanceM: Double,
    val speedMps: Double,
    val maxSpeedMps: Double,
    val accuracyM: Double?,
    val lastPoint: TrackPoint?,
    val updatedAtMs: Long,
    val carBreaks: List<CarBreakSpan> = emptyList(),
    /** Android Auto が切れて、再接続を待っているときの、切れた時刻 */
    val disconnectedAtMs: Long? = null,
) {
    /** 経過時間。自動記録では、Android Auto が切れている間は進まない */
    fun elapsedMs(nowMs: Long): Long = connectedDurationMs(startTimeMs, disconnectedAtMs ?: nowMs, carBreaks)
}

val DriveJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

/** 車が「動いている」とみなす速度(m/s)。これ未満が続く出発前・到着後は、記録から除く */
private const val CAR_MOVING_MPS = 1.5

/**
 * 1回のドライブの記録。点の受け取り・除去・ファイルへの追記は共通の [TrackRecorder] に任せ、
 * ここでは、きっかけ(自動・手動)の記録と、終了時の統計・概要の作成をする。
 * 途中でアプリが止まっても、点はファイルに残っているので、[recover] で概要を作り直せる。
 */
class DriveRecorder(
    private val files: TrackFiles,
    filter: TrackFilter = TrackFilter(),
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val recorder = TrackRecorder(files, filter, clock)
    private var trigger: String = Trigger.MANUAL
    private val carBreaks = ArrayList<CarBreakSpan>()
    private var startMs = 0L
    private var disconnectedAtMs: Long? = null

    val isActive: Boolean get() = recorder.isActive

    /** 記録を始める。すでに記録中なら、その ID をそのまま返す */
    fun start(trigger: String): String {
        recorder.currentId?.let { return it }
        this.trigger = trigger
        carBreaks.clear()
        disconnectedAtMs = null
        val id = recorder.start()
        startMs = id.toLong()
        // 途中で止まったときに、きっかけ(自動・手動)が分かるように、開始の時点で概要を書いておく
        writeProgress(id)
        return id
    }

    /** 記録の途中の概要を書く。途中でアプリが止まったら、[recover] がこれを使って復旧する */
    private fun writeProgress(id: String) {
        val progress = DriveSummary(
            id = id, startTimeMs = startMs, endTimeMs = startMs, trigger = trigger, finished = false,
            carBreaks = carBreaks.toList(), disconnectedAtMs = disconnectedAtMs,
        )
        files.writeMeta(id, DriveJson.encodeToString(progress))
    }

    /** 点を1つ受け取る。記録に加えたら true、除いたら false */
    fun onPoint(p: TrackPoint): Boolean = recorder.onPoint(p)

    /**
     * Android Auto が切れた。このまま再接続せずに記録を終えたら、この時刻までを記録にする
     * (再接続を待っている間は、車を降りたあとの時間なので含めない)。手動の記録では無視する。
     */
    fun onDisconnected(atMs: Long) {
        val id = recorder.currentId ?: return
        if (trigger != Trigger.ANDROID_AUTO || disconnectedAtMs != null) return
        disconnectedAtMs = atMs
        writeProgress(id)
    }

    /** Android Auto の切断・再接続から検知した休憩を1件加える(記録中でなければ無視) */
    fun addBreak(startMs: Long, endMs: Long) {
        val id = recorder.currentId ?: return
        carBreaks.add(CarBreakSpan(startMs, endMs))
        disconnectedAtMs = null
        writeProgress(id)
    }

    fun live(): LiveDrive? = recorder.live()?.let {
        LiveDrive(
            id = it.id, trigger = trigger, startTimeMs = it.startTimeMs, points = it.points, rejected = it.rejected,
            distanceM = it.distanceM, speedMps = it.speedMps, maxSpeedMps = it.maxSpeedMps, accuracyM = it.accuracyM,
            lastPoint = it.lastPoint, updatedAtMs = it.updatedAtMs,
            carBreaks = carBreaks.toList(), disconnectedAtMs = disconnectedAtMs,
        )
    }

    /**
     * 記録を終える。短すぎる(または点が無い)ドライブは記録に残さず、null を返す。
     * 残すときは、出発前・到着後の停止を除いて統計を計算し、概要を保存して返す。
     * 自動記録では、Android Auto が切れたあとの点を捨て、つながっていた時間を記録の時間にする。
     */
    fun finish(minDistanceM: Int): DriveSummary? {
        val cutMs = disconnectedAtMs
        val finished = recorder.stop(idleMovingMps = CAR_MOVING_MPS, endMs = cutMs) ?: return null
        disconnectedAtMs = null
        val all = finished.points
        val breaks = carBreaks.toList()
        carBreaks.clear()
        val connection = if (trigger == Trigger.ANDROID_AUTO) Connection(startMs, cutMs ?: clock(), breaks) else null
        val stats = DriveStatsCalculator.compute(all, breaks, connection?.durationMs)
        if (all.size < 2 || stats.distanceM < minDistanceM) {
            files.delete(finished.id)
            return null
        }
        val summary = DriveSummary.from(finished.id, stats, all, trigger, finished = true, carBreaks = breaks).withConnection(connection)
        files.writeMeta(finished.id, DriveJson.encodeToString(summary))
        return summary
    }

    /** Android Auto につながっていた区間。[endMs] は最後に切れた時刻(つながったまま終えたら、終えた時刻) */
    private class Connection(val startMs: Long, val endMs: Long, breaks: List<CarBreakSpan>) {
        val durationMs = connectedDurationMs(startMs, endMs, breaks)
    }

    companion object {
        /** 開始・終了の時刻も、点の時刻ではなく、つながった・切れた時刻にそろえる */
        private fun DriveSummary.withConnection(c: Connection?): DriveSummary =
            if (c == null) this else copy(startTimeMs = c.startMs, endTimeMs = c.endMs, connectedMs = c.durationMs)

        /**
         * 記録の途中でアプリが終了した(終わっていない)記録を、ファイルの点から復旧する。
         * 短すぎるものは捨てる。復旧した概要の一覧を返す。
         */
        fun recover(files: TrackFiles, minDistanceM: Int, activeId: String? = null): List<DriveSummary> {
            val recovered = ArrayList<DriveSummary>()
            for (id in files.ids()) {
                if (id == activeId) continue
                val meta = files.readMeta(id)?.let { runCatching { DriveJson.decodeFromString<DriveSummary>(it) }.getOrNull() }
                if (meta != null && meta.finished) continue
                val raw = files.readTrack(id)
                val cutMs = meta?.disconnectedAtMs
                val points = IdleTrim.trim(if (cutMs != null) raw.filter { it.timeMs <= cutMs } else raw, CAR_MOVING_MPS)
                if (points.size != raw.size) {
                    files.csvFile(id).delete()
                    files.openWriter(id).use { w -> points.forEach(w::append) }
                }
                val breaks = meta?.carBreaks.orEmpty()
                // 切れる前にアプリが終了していたら、最後に受け取った点の時刻までつながっていたとみなす
                val endMs = cutMs ?: raw.lastOrNull()?.timeMs
                val connection = if (meta?.trigger == Trigger.ANDROID_AUTO && endMs != null) Connection(meta.startTimeMs, endMs, breaks) else null
                val stats = DriveStatsCalculator.compute(points, breaks, connection?.durationMs)
                if (points.size < 2 || stats.distanceM < minDistanceM) {
                    files.delete(id)
                    continue
                }
                val summary = DriveSummary.from(id, stats, points, meta?.trigger ?: Trigger.MANUAL, finished = true, carBreaks = breaks)
                    .withConnection(connection)
                    .copy(startLabel = meta?.startLabel, endLabel = meta?.endLabel)
                files.writeMeta(id, DriveJson.encodeToString(summary))
                recovered.add(summary)
            }
            return recovered
        }
    }
}
