package com.micon.domain.model

import kotlinx.serialization.Serializable

/** One course, read from `course.json`. See docs/LESSON_FORMAT.md. */
@Serializable
data class Course(
    val formatVersion: Int,
    val id: String,
    val title: String,
    val level: String,
    val topic: String,
    val language: String,
    val units: List<CourseUnit>,
)

/** A unit lists the ids of its lessons, in order. */
@Serializable
data class CourseUnit(
    val id: String,
    val title: String,
    val lessons: List<String>,
)
