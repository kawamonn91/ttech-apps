package com.ttech.driverecord.share

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import com.ttech.driverecord.map.ShareShape
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 直接開ける SNS。ここに足すときは、AndroidManifest.xml の queries にもパッケージ名を足す。
 * @property pasteText 画像と一緒に渡した文章を投稿欄に入れてくれないアプリか。そのときは、文章をコピーして貼り付けてもらう
 * @property shape 渡す画像の形
 */
enum class Sns(val label: String, val packageName: String, val pasteText: Boolean, val shape: ShareShape = ShareShape.Post) {
    X("X", "com.twitter.android", false),
    Line("LINE", "jp.naver.line.android", true),
    InstagramPost("Instagram 投稿", "com.instagram.android", true),
    // 距離などは画像に載っているので、文章は渡さない
    InstagramStory("Instagram ストーリー", "com.instagram.android", false, ShareShape.Story),
    Facebook("Facebook", "com.facebook.katana", true),
    Threads("Threads", "com.instagram.barcelona", false),
    Bluesky("Bluesky", "xyz.blueskyweb.app", false),
    ;

    /**
     * アプリの中の、画像を受け取る画面([activities] はクラス名)から、直接開くものを選ぶ。
     * Instagram は投稿・ストーリー・リール・DM で画面が分かれている。公式の ADD_TO_STORY は Facebook のアプリIDが要るので使わない。
     * null のとき(名前が変わって見つからないときも)は、アプリだけを指定して開き、どの画面かは利用者が選ぶ。
     */
    fun pickActivity(activities: List<String>): String? = when (this) {
        InstagramPost -> activities.firstOrNull { it.substringAfterLast('.') == "ShareHandlerActivity" }
        InstagramStory -> activities.firstOrNull { it.substringAfterLast('.').contains("Story") }
        else -> null
    }
}

object SnsShare {
    private const val KEEP_MS = 24 * 60 * 60 * 1000L
    private const val PREFIX = "drive-share-"

    /** この端末に入っていて、画像を受け取れる SNS */
    fun installed(context: Context): List<Sns> = Sns.entries.filter { receivers(context, it).isNotEmpty() }

    private fun receivers(context: Context, sns: Sns): List<String> =
        context.packageManager.queryIntentActivities(Intent(Intent.ACTION_SEND).setType("image/png").setPackage(sns.packageName), 0)
            .map { it.activityInfo.name }

    /** 共有する画像を一時ファイルに書く。記録の id は開始時刻なので、ファイル名には使わない */
    suspend fun writeImage(context: Context, bitmap: Bitmap): Uri = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val now = System.currentTimeMillis()
        // 共有先が読み終わる前に消さないよう、古いものだけ片付ける
        dir.listFiles { f -> f.name.startsWith(PREFIX) && now - f.lastModified() > KEEP_MS }?.forEach { it.delete() }
        val file = File(dir, "$PREFIX$now.png")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    /** [sns] が null なら、端末の共有シートを開く。開けなかったら false */
    fun open(context: Context, image: Uri, text: String, sns: Sns?): Boolean {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, image)
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = ClipData.newUri(context.contentResolver, "image", image)
            sns?.let {
                setPackage(it.packageName)
                it.pickActivity(receivers(context, it))?.let { name -> component = ComponentName(it.packageName, name) }
            }
        }
        val intent = if (sns == null) Intent.createChooser(send, "ドライブを共有").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) else send
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    fun copyText(context: Context, text: String) {
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("ドライブの投稿文", text))
    }
}
