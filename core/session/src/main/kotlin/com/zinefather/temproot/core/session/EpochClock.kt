package com.zinefather.temproot.core.session

fun interface EpochClock {
    fun now(): Long
}

object SystemEpochClock : EpochClock {
    override fun now(): Long = System.currentTimeMillis()
}
