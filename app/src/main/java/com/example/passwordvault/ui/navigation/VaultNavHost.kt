package com.example.passwordvault.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.passwordvault.ui.backup.BackupScreen
import com.example.passwordvault.ui.category.CategoryScreen
import com.example.passwordvault.ui.detail.DetailScreen
import com.example.passwordvault.ui.editor.EditorScreen
import com.example.passwordvault.ui.generator.GeneratorScreen
import com.example.passwordvault.ui.list.HomeScreen
import com.example.passwordvault.ui.search.SearchQueryHolder
import com.example.passwordvault.ui.search.SearchScreen
import com.example.passwordvault.ui.settings.AboutScreen
import com.example.passwordvault.ui.settings.PrivacyScreen
import com.example.passwordvault.ui.settings.SettingsScreen
import com.example.passwordvault.ui.trash.TrashScreen
import com.example.passwordvault.ui.unlock.UnlockScreen
import com.example.passwordvault.util.LockEventBus

/** 应用导航图：未解锁时仅展示 setup/unlock，锁定事件清空返回栈 */
@Composable
fun VaultNavHost(
    lockEventBus: LockEventBus,
    session: VaultSession,
    searchQueryHolder: SearchQueryHolder
) {
    val context = LocalContext.current
    val activity = context as FragmentActivity
    val unlocked by session.unlocked.collectAsStateWithLifecycle()
    val navController = rememberNavController()

    LaunchedEffect(lockEventBus, navController, session) {
        lockEventBus.events.collect {
            // 解锁页由 unlocked 状态直接渲染，NavHost 内没有 UNLOCK 路由；
            // 若把 UNLOCK 压入导航栈，解锁后返回栈会残留无效路由，导致首页一闪即空。
            session.lock()
        }
    }

    LaunchedEffect(unlocked) {
        if (unlocked && session.consumeResetToHome()) {
            navController.navigate(Routes.HOME) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    if (!unlocked) {
        UnlockScreen(activity = activity)
        return
    }

    // 底部导航仅保留「密码 / 设置」两个一级入口；分类管理已降级为首页「管理」进入的二级页面
    val onSelectTab: (com.example.passwordvault.ui.components.VaultTab) -> Unit = { tab ->
        val route = when (tab) {
            com.example.passwordvault.ui.components.VaultTab.HOME -> Routes.HOME
            com.example.passwordvault.ui.components.VaultTab.SETTINGS -> Routes.SETTINGS
        }
        navController.navigate(route) {
            popUpTo(Routes.HOME) { inclusive = false }
            launchSingleTop = true
        }
    }

    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                onOpenSearch = { navController.navigate(Routes.SEARCH) },
                onAddEntry = { navController.navigate(Routes.editor()) },
                onOpenEntry = { navController.navigate(Routes.detail(it)) },
                onEditEntry = { navController.navigate(Routes.editor(it)) },
                onSelectTab = onSelectTab,
                onManageCategories = { navController.navigate(Routes.CATEGORIES) },
                searchQueryHolder = searchQueryHolder
            )
        }

        composable(Routes.SEARCH) {
            SearchScreen(
                onBack = { navController.popBackStack() },
                onOpenEntry = { navController.navigate(Routes.detail(it)) },
                onEditEntry = { navController.navigate(Routes.editor(it)) },
                queryHolder = searchQueryHolder
            )
        }

        composable(Routes.CATEGORIES) {
            CategoryScreen(onBack = { navController.popBackStack() })
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                onSelectTab = onSelectTab,
                onNavigateBackup = { navController.navigate(Routes.BACKUP) },
                onNavigateTrash = { navController.navigate(Routes.TRASH) },
                onNavigateGenerator = { navController.navigate(Routes.generator(false)) },
                onNavigateAbout = { navController.navigate(Routes.ABOUT) },
                onNavigatePrivacy = { navController.navigate(Routes.PRIVACY) },
                onCleared = { session.lockAndResetToHome() }
            )
        }

        composable(
            route = Routes.DETAIL,
            arguments = listOf(navArgument("entryId") { type = NavType.StringType })
        ) { backStackEntry ->
            val entryId = backStackEntry.arguments?.getString("entryId").orEmpty()
            DetailScreen(
                entryId = entryId,
                onBack = { navController.popBackStack() },
                onEdit = { navController.navigate(Routes.editor(it)) },
                onDeleted = {
                    navController.popBackStack(Routes.HOME, inclusive = false)
                }
            )
        }

        composable(
            route = Routes.EDITOR,
            arguments = listOf(navArgument("entryId") { type = NavType.StringType; nullable = true; defaultValue = null })
        ) { backStackEntry ->
            val entryId = backStackEntry.arguments?.getString("entryId")
            EditorScreen(
                entryId = entryId,
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
                onOpenGenerator = { navController.navigate(Routes.generator(true)) }
            )
        }

        composable(
            route = Routes.GENERATOR,
            arguments = listOf(navArgument("returnTo") { type = NavType.StringType; nullable = true; defaultValue = null })
        ) { backStackEntry ->
            val returnToEditor = backStackEntry.arguments?.getString("returnTo") == "editor"
            GeneratorScreen(
                onBack = { navController.popBackStack() },
                returnToEditor = returnToEditor
            )
        }

        composable(Routes.BACKUP) { BackupScreen(onBack = { navController.popBackStack() }) }
        composable(Routes.TRASH) { TrashScreen(onBack = { navController.popBackStack() }) }
        composable(Routes.ABOUT) { AboutScreen(onBack = { navController.popBackStack() }) }
        composable(Routes.PRIVACY) { PrivacyScreen(onBack = { navController.popBackStack() }) }
    }
}
