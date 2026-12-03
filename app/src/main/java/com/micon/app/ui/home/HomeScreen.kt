package com.micon.app.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.micon.app.AppContainer
import com.micon.domain.progress.CourseOverview
import com.micon.domain.progress.LessonOverview
import com.micon.domain.progress.LessonStatus

/** The first screen: every course with its units and lessons. */
@Composable
fun HomeScreen(
    container: AppContainer,
    onOpenLesson: (courseId: String, lessonId: String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val viewModel: HomeViewModel = viewModel(factory = HomeViewModel.factory(container))
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when (val current = state) {
                HomeUiState.Loading -> Text("Loading…", modifier = Modifier.padding(20.dp))
                is HomeUiState.Failed -> Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text("The lessons could not be loaded", style = MaterialTheme.typography.headlineSmall)
                    Text(current.message, color = MaterialTheme.colorScheme.error)
                    Button(onClick = viewModel::load) { Text("Try again") }
                }
                is HomeUiState.Ready -> CourseList(current.courses, onOpenLesson, onOpenSettings)
            }
        }
    }
}

@Composable
private fun CourseList(
    courses: List<CourseOverview>,
    onOpenLesson: (String, String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
    }

    // LazyColumn is a scrolling list that only draws the rows on the screen.
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "settings") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onOpenSettings) { Text("Settings") }
            }
        }
        courses.forEach { course ->
            item(key = "course/${course.id}") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(course.title, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Level ${course.level} · ${course.completedCount} of ${course.lessonCount} lessons completed",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            course.units.forEach { unit ->
                item(key = "unit/${course.id}/${unit.id}") {
                    Text(
                        unit.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
                items(unit.lessons, key = { "lesson/${course.id}/${it.id}" }) { lesson ->
                    LessonRow(lesson, onClick = { onOpenLesson(course.id, lesson.id) })
                }
            }
        }
        item(key = "version") {
            Text(
                "MicOn ${version ?: ""}",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}

@Composable
private fun LessonRow(lesson: LessonOverview, onClick: () -> Unit) {
    val locked = lesson.status == LessonStatus.LOCKED
    val textColor = if (locked) {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Card(modifier = Modifier.fillMaxWidth().clickable(enabled = !locked, onClick = onClick)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(lesson.title, style = MaterialTheme.typography.titleMedium, color = textColor)
            lesson.summary?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = textColor)
            }
            when (lesson.status) {
                LessonStatus.COMPLETED -> Text(
                    "Completed · tap to practise again",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                LessonStatus.OPEN -> Text(
                    "Tap to start",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                LessonStatus.LOCKED -> Text(
                    "Locked · finish the lesson before this one",
                    style = MaterialTheme.typography.labelLarge,
                    color = textColor,
                )
            }
        }
    }
}
