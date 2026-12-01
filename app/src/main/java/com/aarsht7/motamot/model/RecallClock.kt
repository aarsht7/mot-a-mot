package com.aarsht7.motamot.model

/** Measures active recall only. Reading the answer, background time and sheets are excluded. */
class RecallClock(private val now: () -> Long) {
    private var started: Long? = null
    private var accumulated = 0L
    private var frozen = false
    fun reset() { started = null; accumulated = 0; frozen = false }
    fun start() { if (!frozen && started == null) started = now() }
    fun pause() { started?.let { accumulated += (now() - it).coerceAtLeast(0) }; started = null }
    fun reveal() { pause(); frozen = true }
    fun elapsed(): Long = accumulated + (started?.let { (now() - it).coerceAtLeast(0) } ?: 0)
}
