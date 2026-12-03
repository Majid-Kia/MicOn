package com.micon.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.micon.app.AppContainer
import com.micon.domain.progress.CourseOverview
import com.micon.domain.progress.CourseProgress
import com.micon.domain.repo.CourseRepository
import com.micon.domain.repo.ProgressRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data class Failed(val message: String) : HomeUiState
    data class Ready(val courses: List<CourseOverview>) : HomeUiState
}

/**
 * Loads the courses and watches the saved progress. When a lesson is
 * completed, the database sends a new set and the list updates by itself.
 */
class HomeViewModel(
    private val courseRepository: CourseRepository,
    private val progressRepository: ProgressRepository,
) : ViewModel() {

    private val _state = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private var job: Job? = null

    init {
        load()
    }

    fun load() {
        job?.cancel()
        job = viewModelScope.launch {
            _state.value = HomeUiState.Loading
            try {
                val courses = courseRepository.courses()
                if (courses.isEmpty()) error("There is no course in the app.")

                // Lesson titles are in the lesson files, so every lesson file is read once.
                val lessonsByCourse = courses.associate { course ->
                    course.id to course.units.flatMap { it.lessons }
                        .associateWith { lessonId -> courseRepository.lesson(course.id, lessonId) }
                }

                val overviews = courses.map { course ->
                    progressRepository.completedLessons(course.id).map { completed ->
                        CourseProgress.overview(course, lessonsByCourse.getValue(course.id), completed)
                    }
                }
                combine(overviews) { it.toList() }.collect { _state.value = HomeUiState.Ready(it) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = HomeUiState.Failed(e.message ?: e.toString())
            }
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { HomeViewModel(container.courseRepository, container.progressRepository) }
        }
    }
}
