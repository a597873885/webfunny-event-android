# Webfunny Event Android SDK

Webfunny 埋点 SDK Android 版，对标 H5 SDK 的初始化风格，零第三方依赖，纯系统 API 实现。

## 接入方式

### 1. 添加 JitPack 仓库

在项目根目录 `settings.gradle.kts` 中添加：

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
    }
}
```

### 2. 添加依赖

```kotlin
dependencies {
    implementation("com.github.a597873885:webfunny-event-android:1.0.0")
}
```

### 3. 初始化 SDK

在自定义 `Application` 的 `onCreate()` 中初始化：

```kotlin
class MyApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        WFEvent.initEvent(
            this,
            WFEventConfig(
                webfunnyDomain = "https://your-server.com/",
                projectId      = "your-project-id",
                env            = "pro",
                projectVersion = "1.0.0",
                initPoints = WFInitPoints(
                    heatBeat  = 732,
                    mouseStop = 733,
                    click     = 734,
                    browsing  = 736
                ),
                setting = WFSetting(
                    heartBeat = WFHeartBeatSetting(enable = true, gap = 15)
                )
            )
        )
    }
}
```

### 4. 设置用户信息（登录后调用）

```kotlin
WFEvent.setUser(userId = "user_001", nickname = "张三")
```

### 5. 上报埋点事件

```kotlin
WFEvent.track(
    pointIds = mapOf("pro" to "747", "dev" to "xxx"),
    params   = mapOf("buttonName" to "立即购买"),
    upNow    = true
)
```

## 环境要求

- minSdk 21+
- Kotlin 1.9+
