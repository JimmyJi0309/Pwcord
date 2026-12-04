package com.jimmyji.pwcord.ui.nav

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.jimmyji.pwcord.ui.about.AboutScreen
import com.jimmyji.pwcord.ui.editor.SnippetEditorScreen
import com.jimmyji.pwcord.ui.list.ListScreen
import kotlinx.serialization.Serializable

/** 启动目标，唯一主界面。 */
@Serializable
data object ListRoute

/** 新建与修改共用：id 为 null 即新建。 */
@Serializable
data class EditorRoute(val id: Long? = null)

@Serializable
data object AboutRoute

/**
 * 预留：设置页。实现时只需新增一个 composable 与溢出菜单项，不要提前创建空屏幕或空菜单项。
 */
@Serializable
data object SettingsRoute

@Composable
fun PwcordNavHost(navController: NavHostController = rememberNavController()) {
    NavHost(navController = navController, startDestination = ListRoute) {
        composable<ListRoute> {
            ListScreen(
                onAddSnippet = { navController.navigate(EditorRoute()) },
                onEditSnippet = { id -> navController.navigate(EditorRoute(id)) },
                onOpenAbout = { navController.navigate(AboutRoute) },
            )
        }
        composable<EditorRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<EditorRoute>()
            SnippetEditorScreen(
                snippetId = route.id,
                onBack = { navController.popBackStack() },
            )
        }
        composable<AboutRoute> {
            AboutScreen(onBack = { navController.popBackStack() })
        }
    }
}
