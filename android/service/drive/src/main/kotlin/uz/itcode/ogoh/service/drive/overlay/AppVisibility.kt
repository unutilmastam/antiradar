package uz.itcode.ogoh.service.drive.overlay

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Whether an OGOH activity is on screen; the overlay hides then (07 §4). Set by the activity. */
@Singleton
class AppVisibility @Inject constructor() {
    private val _foreground = MutableStateFlow(false)
    val foreground: StateFlow<Boolean> = _foreground.asStateFlow()

    fun set(foreground: Boolean) {
        _foreground.value = foreground
    }
}
