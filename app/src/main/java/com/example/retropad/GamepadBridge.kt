package com.example.retropad

fun interface StickReporter {
    fun submit(snapshot: ControllerSnapshot)
}

object GamepadBridge {
    @Volatile private var reporter: StickReporter? = null
    @Volatile private var latest = ControllerSnapshot()

    fun attach(reporter: StickReporter) {
        this.reporter = reporter
    }

    fun detach(reporter: StickReporter) {
        if (this.reporter === reporter) {
            this.reporter = null
        }
    }

    fun submit(snapshot: ControllerSnapshot) {
        latest = snapshot
        reporter?.submit(snapshot)
    }

    fun latestSnapshot(): ControllerSnapshot = latest

    fun flush() {
        reporter?.submit(latest)
    }
}
