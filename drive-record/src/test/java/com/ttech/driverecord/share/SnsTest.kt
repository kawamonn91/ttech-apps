package com.ttech.driverecord.share

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SnsTest {
    private val base = "com.instagram.share.handleractivity"
    private val instagram = listOf(
        "com.instagram.direct.share.handler.DirectShareHandlerActivity",
        "$base.ClipsShareHandlerActivity",
        "$base.StoryShareHandlerActivity",
        "$base.ShareHandlerActivity",
    )

    @Test
    fun `Instagramの投稿とストーリーを別の画面で開く`() {
        assertEquals("$base.ShareHandlerActivity", Sns.InstagramPost.pickActivity(instagram))
        assertEquals("$base.StoryShareHandlerActivity", Sns.InstagramStory.pickActivity(instagram))
    }

    @Test
    fun `見つからないときやほかのアプリでは画面を指定しない`() {
        assertNull(Sns.InstagramStory.pickActivity(listOf("com.instagram.NewActivity")))
        assertNull(Sns.InstagramPost.pickActivity(emptyList()))
        assertNull(Sns.X.pickActivity(listOf("a.ShareHandlerActivity")))
    }
}
