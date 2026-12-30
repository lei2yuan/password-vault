package com.example.passwordvault.ui.components

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** 回归：负 hashCode 的标题曾让 LetterAvatar 数组索引为负，导致首页渲染即崩溃 */
class AvatarColorIndexTest {

    @Test
    fun negativeHashCode_returnsValidPaletteIndex() {
        val negativeTitle = (0..100_000).asSequence()
            .map { "site$it" }
            .first { it.hashCode() < 0 }
        assertThat(negativeTitle.hashCode()).isLessThan(0)
        assertThat(avatarColorIndex(negativeTitle, 6)).isIn(0..5)
    }

    @Test
    fun sameTitle_returnsStableIndex() {
        val title = "示例网站"
        assertThat(avatarColorIndex(title, 6)).isEqualTo(avatarColorIndex(title, 6))
        assertThat(avatarColorIndex(title, 6)).isIn(0..5)
    }
}
