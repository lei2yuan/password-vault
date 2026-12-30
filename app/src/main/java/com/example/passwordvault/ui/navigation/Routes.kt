package com.example.passwordvault.ui.navigation

/** Navigation Compose 路由定义；敏感内容不作为路由参数传递 */
object Routes {
    const val SETUP = "setup"
    const val UNLOCK = "unlock"
    const val HOME = "home"
    const val SEARCH = "search"
    const val CATEGORIES = "categories"
    const val SETTINGS = "settings"
    const val DETAIL = "detail/{entryId}"
    const val EDITOR = "editor?entryId={entryId}"
    const val GENERATOR = "generator?returnTo={returnTo}"
    const val BACKUP = "backup"
    const val TRASH = "trash"
    const val ABOUT = "about"
    const val PRIVACY = "privacy"

    fun detail(entryId: String) = "detail/$entryId"
    fun editor(entryId: String? = null) = if (entryId == null) "editor" else "editor?entryId=$entryId"
    fun generator(returnToEditor: Boolean = false) = if (returnToEditor) "generator?returnTo=editor" else "generator"
}
