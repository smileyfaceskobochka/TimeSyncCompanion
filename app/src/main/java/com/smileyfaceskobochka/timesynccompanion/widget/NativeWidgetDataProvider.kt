package com.smileyfaceskobochka.timesynccompanion.widget

/**
 * JNI wrapper providing native C++ engine data to the Material 3 Glance widget.
 */
object NativeWidgetDataProvider {
    init {
        try {
            System.loadLibrary("timesynccompanion")
        } catch (e: UnsatisfiedLinkError) {
            e.printStackTrace()
        }
    }

    external fun getNativeGreeting(): String
}
