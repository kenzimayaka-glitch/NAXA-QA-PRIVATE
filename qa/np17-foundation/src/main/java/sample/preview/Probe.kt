package sample.preview

import androidx.compose.runtime.Composable
import androidx.compose.material3.Text
import androidx.navigation3.runtime.*
import androidx.navigation3.ui.NavDisplay
import kotlinx.serialization.Serializable

@Serializable data object Root : NavKey

@Composable
fun Probe() {
    val stack = rememberNavBackStack(Root)
    NavDisplay(backStack = stack, predictivePopTransformSpec = { event -> cm.naxa.app.presentation.returningSheet(event,true,false) }, entryProvider = entryProvider {
        entry<Root> { Text("Sample") }
    })
}
