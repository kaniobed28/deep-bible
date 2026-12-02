import androidx.compose.ui.window.ComposeUIViewController
import com.deepbible.App
import platform.UIKit.UIViewController

// Called from iosApp/iosApp/ContentView.swift as Main_iosKt.MainViewController()
fun MainViewController(): UIViewController = ComposeUIViewController { App() }
