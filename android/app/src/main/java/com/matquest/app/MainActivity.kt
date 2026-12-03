/*
 * MainActivity.kt — MatQuest
 *
 * Giriş noktası. İçerik JSON'larını ve Room veritabanını arka planda yükler (açılış ekranı
 * gösterilirken), sonra oyun motorunu kurup arayüzü başlatır.
 */
package com.matquest.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.matquest.app.data.ContentStore
import com.matquest.app.data.MatQuestDatabase
import com.matquest.app.data.RoomRepository
import com.matquest.app.game.GameEngine
import com.matquest.app.ui.MatQuestTheme
import com.matquest.app.ui.RootScreen
import com.matquest.app.ui.SplashScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private var engine by mutableStateOf<GameEngine?>(null)
    private var loadError by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (engine == null) {
            lifecycleScope.launch {
                try {
                    val repo = RoomRepository(MatQuestDatabase.open(applicationContext))
                    val store = withContext(Dispatchers.Default) {
                        ContentStore(
                            assets.open("content.json").bufferedReader().use { it.readText() },
                            assets.open("questions.json").bufferedReader().use { it.readText() },
                        )
                    }
                    val snapshot = repo.load()
                    engine = GameEngine(store, snapshot, repo, lifecycleScope)
                } catch (e: Exception) {
                    loadError = e.message ?: e.toString()
                }
            }
        }

        setContent {
            MatQuestTheme {
                val e = engine
                if (e == null) SplashScreen(loadError) else RootScreen(e, onExit = { finish() })
            }
        }
    }
}
