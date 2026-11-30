package com.fastnote.app

data class Note(
    val id: String? = null,
    val title: String? = null,
    val content: String? = null,
    val alarmTimeMillis: Long? = null,
    val isCompleted: Boolean = false
)