---
translation_source: tutorials/navigation.md
translation_source_hash: 659ebcee8f0e6cd03741a4e11143e3c445f866c2ff2877ea0d878d2721a2126a
translation_status: current
---

# 使用导航

## 必需依赖

本页可以独立使用。Android 导航产物会传递引入平台无关的 Route 模型。

{/* compiled-region source="samples/tutorials/src/main/java/com/viewcompose/samples/tutorials/TutorialDependencySnippets.kt" region="navigation-dependencies" sample_id="tutorial.navigation-dependencies" build_target=":samples:tutorials:compileDebugKotlin" */}
```kotlin title="build.gradle.kts"
repositories { mavenCentral() }

dependencies {
    implementation("com.viewcompose:viewcompose-material3-android:0.1.0-alpha02")
    implementation("com.viewcompose:viewcompose-navigation-android:0.1.0-alpha02")
    implementation("com.viewcompose:viewcompose-viewmodel-androidx:0.1.0-alpha02")
    implementation("androidx.activity:activity:1.12.4")
    implementation("com.google.android.material:material:1.13.0")
}
```

## 在两个目标页之间跳转

创建 `NavigationTutorialActivity.kt`：

{/* tutorial-sample sample_id="tutorial.navigation" source="samples/tutorials/src/main/java/com/viewcompose/samples/tutorials/NavigationTutorialActivity.kt" region="navigation" required_artifacts="viewcompose-navigation-android,viewcompose-viewmodel-androidx" */}
```kotlin
package com.viewcompose.samples.tutorials

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.ViewModel
import com.viewcompose.material3.android.setMaterial3UiContent
import com.viewcompose.navigation.NavHost
import com.viewcompose.navigation.rememberNavHostController
import com.viewcompose.navigation.core.NavRoute
import com.viewcompose.ui.modifier.Modifier
import com.viewcompose.ui.modifier.fillMaxSize
import com.viewcompose.ui.modifier.padding
import com.viewcompose.ui.unit.dp
import com.viewcompose.ui.foundation.Button
import com.viewcompose.ui.foundation.Column
import com.viewcompose.ui.foundation.Text
import com.viewcompose.ui.foundation.TextDefaults
import com.viewcompose.viewmodel.viewModel

private const val HOME = "home"
private const val DETAILS = "details"

class NavigationTutorialActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setMaterial3UiContent {
            val controller = rememberNavHostController(NavRoute(HOME))

            NavHost(controller = controller) { entry ->
                Column(
                    spacing = 12.dp,
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                ) {
                    when (entry.route.name) {
                        HOME -> {
                            Text("Home", style = TextDefaults.titleLargeStyle())
                            Button(
                                "Open details",
                                onClick = { controller.navigate(NavRoute(DETAILS)) },
                            )
                        }
                        DETAILS -> {
                            val model = viewModel<DetailsViewModel>()
                            Text(model.title, style = TextDefaults.titleLargeStyle())
                            Button("Back", onClick = controller::popBackStack)
                        }
                        else -> error("Unknown route ${entry.route.name}")
                    }
                }
            }
        }
    }
}

class DetailsViewModel : ViewModel() {
    val title: String = "Details"
}
```
{/* tutorial-sample-end */}

remember 的 Controller 持有已提交返回栈。`NavHost` 渲染当前 `NavRoute`，并把 Android 系统
返回接到同一个栈。Host 挂载后，从 UI 事件调用 `navigate` 或 `popBackStack`。

本示例运行于 Activity `setUiContent` 中，因此已经获得 `NavHost` 要求的 Lifecycle 与
`LocalViewModelStoreOwner`。如果改用底层 `renderInto` 挂载同一内容，必须显式提供这些 Owner
Local。每个 Destination 随后都会得到自己的 Lifecycle、Saved-state Namespace，以及从保留式
父 Store 租用的 ViewModelStore。

## 验证结果

点击 `Open details`，再通过界面上的 `Back` 返回。重新打开 Details，然后使用 Android 系统
返回。两条路径都必须只返回 Home 一次。使用
`./gradlew :samples:tutorials:assembleDebug` 完成编译。

在 `CapabilityTutorialsTest` 中，界面返回用例等到路由已提交、转场已完成且按钮可以接收输入后才点击。
`Details` 文字可能先于触摸权限出现。另一个用例在入栈转场期间通过主线程分发系统返回，
确认栈中只剩原来的首页条目，并等待首页重新接收输入。超时或操作未生效都会令本轮失败。
[设备检查](../project/capability-verification.md)应保留这两条路径。

需要验证恢复、显式失败处理和 Predictive Back 时，请继续阅读
[配置可上线的导航宿主](../guides/navigation.md)。
