package uz.itcode.ogoh.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import uz.itcode.ogoh.core.designsystem.gallery.ComponentGalleryScreen

/** Debug builds only: opens the design-system component gallery. */
class GalleryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { ComponentGalleryScreen() }
    }
}
