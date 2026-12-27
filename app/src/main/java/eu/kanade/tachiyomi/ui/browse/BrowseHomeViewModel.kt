package eu.kanade.tachiyomi.ui.browse

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.domain.source.interactor.GetEnabledSources
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.stateIn
import tachiyomi.domain.source.model.Source
import kotlin.time.Duration.Companion.seconds

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class BrowseHomeViewModel(
    getEnabledSources: GetEnabledSources,
) : ViewModel() {

    val sources: StateFlow<List<Source>> = getEnabledSources.subscribe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), emptyList())
}
