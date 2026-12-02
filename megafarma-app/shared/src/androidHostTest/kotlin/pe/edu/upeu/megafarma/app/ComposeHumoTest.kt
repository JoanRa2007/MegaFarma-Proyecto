package pe.edu.upeu.megafarma.app

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import pe.edu.upeu.megafarma.app.presentation.tema.MegafarmaTema

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ComposeHumoTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun pinta_un_texto_con_el_tema() {
        compose.setContent {
            MegafarmaTema(oscuro = false) {
                Text("hola mundo")
            }
        }
        compose.onNodeWithText("hola mundo").assertExists()
    }
}
