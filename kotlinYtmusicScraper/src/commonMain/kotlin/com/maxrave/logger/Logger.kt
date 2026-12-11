package com.maxrave.logger

// Minimal KMP Logger shim matching SimpMusic's com.maxrave.logger.Logger API (GPL-3.0).
object Logger {
    fun d(tag: String, message: String) {
        println("D/$tag: $message")
    }

    fun i(tag: String, message: String) {
        println("I/$tag: $message")
    }

    fun w(tag: String, message: String) {
        println("W/$tag: $message")
    }

    fun e(tag: String, message: String) {
        println("E/$tag: $message")
    }
}
