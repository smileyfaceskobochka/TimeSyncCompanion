#include <jni.h>
#include <string>

extern "C" JNIEXPORT jstring JNICALL
Java_com_smileyfaceskobochka_timesynccompanion_widget_NativeWidgetDataProvider_getNativeGreeting(
        JNIEnv* env,
        jobject /* this */) {
    std::string greeting = "TimeSync Companion (Powered by C++ & Jetpack Glance)";
    return env->NewStringUTF(greeting.c_str());
}
