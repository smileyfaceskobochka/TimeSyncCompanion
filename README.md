# M3 Widget Development Studio (Jetpack Glance)

Modern, production-ready template and scaffold for building **Material 3 (M3) Home Screen Widgets** on Android using the new **Jetpack Glance** declarative API and native C++ NDK acceleration.

---

## 🚀 Tech Stack & Versions

| Layer | Component | Version | Description |
| :--- | :--- | :--- | :--- |
| **SDK** | Android Compile / Target SDK | `35` (Android 15) | Latest platform APIs |
| **Min SDK** | Android Min SDK | `26` (Android 8.0) | Covers 95%+ active devices |
| **Build Tools** | Android Build Tools | `35.0.0` | Latest build-tools |
| **Gradle / AGP**| Gradle / AGP | `8.11.1` / `8.8.2` | Fast configuration cache & Kotlin 2.x |
| **Kotlin** | Kotlin Compiler | `2.1.10` | Compose Compiler plugin included |
| **JVM** | Java Runtime | `21` (LTS) | Modern Java 21 toolchain |
| **Widget Engine**| `androidx.glance:glance-appwidget` | `1.1.1` | Declarative widget composition |
| **Widget M3** | `androidx.glance:glance-material3` | `1.1.1` | Material You dynamic theming |
| **Native / NDK** | CMake & C++20 | `3.22.1` / `-std=c++20` | High-perf native data pipelines via JNI |

---

## 📂 Project Structure

```
m3-widget-glance/
├── app/
│   ├── src/main/
│   │   ├── cpp/
│   │   │   ├── CMakeLists.txt              # Native build definitions
│   │   │   └── native-lib.cpp              # C++20 JNI data provider
│   │   ├── java/com/smileyfaceskobochka/timesynccompanion/
│   │   │   ├── MainActivity.kt             # In-app companion control panel
│   │   │   └── widget/
│   │   │       ├── TimeSyncCompanionWidget.kt       # GlanceAppWidget, ActionCallbacks, & Receiver
│   │   │       └── NativeWidgetDataProvider.kt # JNI bridge
│   │   ├── res/
│   │   │   ├── values/                     # strings.xml, themes.xml
│   │   │   └── xml/
│   │   │       └── time_sync_companion_widget_info.xml # AppWidgetProvider sizing & metadata
│   │   └── AndroidManifest.xml
│   └── build.gradle.kts                    # App-level dependencies & NDK config
├── gradle/wrapper/                         # Gradle 8.11.1 wrapper
├── build.gradle.kts                        # Root project plugins
├── settings.gradle.kts                     # Repositories & project include
├── gradle.properties                       # Memory & toolchain settings
└── local.properties                        # Android SDK path configuration
```

---

## 🛠️ Highlights & Best Practices Implemented

1. **Declarative M3 Compose for Widgets**:
   - Uses `GlanceTheme` and `GlanceTheme.colors.*` for system Material You dynamic palette support.
   - Rounded corners (`cornerRadius(24.dp)`) matching Android 12+ home screen grid guidelines.

2. **Responsive Widget Sizing**:
   - Configured with `SizeMode.Responsive` defining 3 breakpoints:
     - `120x100 dp` (2x2 grid)
     - `250x100 dp` (4x2 horizontal strip)
     - `250x250 dp` (4x4 full card)

3. **In-Widget Interactive Callbacks (`ActionCallback`)**:
   - Implements `IncrementCounterAction` and `ResetCounterAction` using `actionRunCallback<T>()`.
   - Modifies widget DataStore preferences and updates the view **without launching the host app or incurring Activity startup latency**.

4. **Native NDK Integration**:
   - Configured with CMake `3.22.1` and C++20 for performance-sensitive tasks (algorithms, cryptography, telemetry formatting).
   - JNI bridge via [`NativeWidgetDataProvider.kt`](app/src/main/java/com/smileyfaceskobochka/timesynccompanion/widget/NativeWidgetDataProvider.kt).

---

## 💻 Commands

### Check / Build Project
```bash
./gradlew tasks
./gradlew assembleDebug
```

### Install onto Device / Emulator
```bash
./gradlew installDebug
```

### Install NDK via SDK Manager (if native compilation required)
```bash
sdkmanager "ndk;28.2.13676358" "cmake;3.22.1"
```
