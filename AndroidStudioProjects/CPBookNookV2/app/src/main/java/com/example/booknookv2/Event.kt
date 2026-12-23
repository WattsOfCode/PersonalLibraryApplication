package com.example.booknookv2

/** A one-time message from a ViewModel, so a toast or dialog doesn't repeat after rotation. */
class Event<out T>(private val content: T) {
    private var handled = false

    fun getIfNotHandled(): T? = if (handled) null else { handled = true; content }
}
