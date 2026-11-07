package com.kaiec.stickerapp

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.kaiec.stickerapp.editor.EditorScreen
import com.kaiec.stickerapp.editor.EditorViewModel
import com.kaiec.stickerapp.ui.HomeScreen
import com.kaiec.stickerapp.ui.SnippTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(0), navigationBarStyle = SystemBarStyle.dark(0))
        super.onCreate(savedInstanceState)
        val sharedImage: Uri? = if (savedInstanceState == null && intent?.action == Intent.ACTION_SEND) {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
        } else null

        setContent {
            SnippTheme {
                val nav = rememberNavController()
                var message by remember { mutableStateOf<String?>(null) }
                var openSticker by remember { mutableStateOf<String?>(null) }

                fun openEditor(uri: Uri?) = nav.navigate("editor?uri=" + Uri.encode(uri?.toString() ?: ""))

                LaunchedEffect(Unit) { sharedImage?.let { openEditor(it) } }

                NavHost(
                    nav, startDestination = "home",
                    enterTransition = { slideInVertically { it / 6 } + fadeIn() },
                    exitTransition = { fadeOut() },
                    popEnterTransition = { fadeIn() },
                    popExitTransition = { slideOutVertically { it / 6 } + fadeOut() },
                ) {
                    composable("home") {
                        HomeScreen(
                            onCreate = ::openEditor,
                            message = message, onMessageShown = { message = null },
                            openStickerId = openSticker, onOpenedSticker = { openSticker = null },
                        )
                    }
                    composable(
                        "editor?uri={uri}",
                        arguments = listOf(navArgument("uri") { type = NavType.StringType; defaultValue = "" }),
                    ) {
                        val vm: EditorViewModel = viewModel()
                        EditorScreen(
                            vm,
                            onClose = { nav.popBackStack() },
                            onSaved = { sticker, share ->
                                if (share) openSticker = sticker.id else message = "Sticker saved ✨"
                                nav.popBackStack()
                            },
                        )
                    }
                }
            }
        }
    }
}
