package app.lifeback

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.lifeback.ui.Bg
import app.lifeback.ui.EmptyScreen
import app.lifeback.ui.IntroScreen
import app.lifeback.ui.LifeBackTheme
import app.lifeback.ui.LoadingScreen
import app.lifeback.ui.ReportScreen

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent { LifeBackTheme { App() } }
    }
}

@Composable
private fun App(vm: MainViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refresh() }

    Surface(Modifier.fillMaxSize(), color = Bg) {
        when (val s = state) {
            is UiState.NeedsAccess -> IntroScreen(
                showHelp = s.showHelp,
                onGrant = vm::requestAccess,
                onOpenAppInfo = vm.repo::openAppInfo,
            )
            UiState.Loading -> LoadingScreen()
            UiState.Empty -> EmptyScreen(onRetry = { vm.refresh(force = true) })
            is UiState.Ready -> ReportScreen(
                s.report,
                onRescan = { vm.refresh(force = true) },
                onSetLimit = vm.repo::openAppTimers,
            )
        }
    }
}
