#include <jni.h>
#include <string>

extern "C" JNIEXPORT jstring JNICALL
Java_com_m3_widget_glance_widget_NativeWidgetDataProvider_getNativeGreeting(
        JNIEnv* env,
        jobject /* this */) {
    std::string greeting = "M3 Glance Widget (Powered by C++ & Jetpack Glance)";
    return env->NewStringUTF(greeting.c_str());
}
