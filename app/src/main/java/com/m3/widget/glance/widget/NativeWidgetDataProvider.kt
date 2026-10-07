package com.m3.widget.glance.widget

/**
 * JNI wrapper providing native C++ engine data to the Material 3 Glance widget.
 */
object NativeWidgetDataProvider {
    init {
        try {
            System.loadLibrary("m3widgetglance")
        } catch (e: UnsatisfiedLinkError) {
            e.printStackTrace()
        }
    }

    external fun getNativeGreeting(): String
}
