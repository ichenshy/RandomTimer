# 随机定时器 1.1

[下载 v1.1 测试安装包](https://github.com/ichenshy/RandomTimer/releases/download/v1.1/RandomTimer-1.1.apk)

## 使用说明

适配目标为小米 8 SE、MIUI 12.5.1、Android 10。原生 Java，无联网权限。安装后添加任务，允许通知和自启动，按需允许后台弹出界面。允许锁屏显示、锁屏通知，并保持“锁屏定时提醒”通知类别开启。点 30 秒测试后按电源键熄屏。测试独立于周期任务，新测试替换旧测试。若系统仍拦截，可手动开启悬浮窗权限再测，程序不绘制窗口。熄屏或锁屏时尝试显示全屏定时提醒并点亮屏幕。无安全锁或系统信任状态下请求直接解锁，否则由系统验证身份。45 秒内解锁成功后自动尝试打开应用，取消或超时后可点击通知。MIUI 若拦截启动，请检查权限。小米 8 SE 在仅需上滑解锁的配置下已通过用户实测。

分别设置小时、分钟范围和秒范围。两端都包含，每个选中日从尚未过去的有效时间中等概率抽取一次。保存编辑会重新抽取。当天执行后再编辑不会重复执行。手机重启后收到开机广播时恢复未来任务，错过的任务不补开。系统休眠、省电策略和相邻闹钟限流可能导致延迟。强行停止后请重新打开并关开任务开关。

## 本地构建

macOS 或 Linux，JDK 21、Android SDK Platform 29 和 Build Tools 34.0.0。设置 ANDROID_HOME 后运行 ./build.sh。也可指定 BUILD_TOOLS 目录和 ANDROID_JAR 文件。输出为 build/RandomTimer.apk，首次构建生成本机测试签名，禁止作为正式发行密钥。重新构建使用不同密钥时需要先卸载旧包，会清除任务。

## 排程测试

    mkdir -p build/tests
    javac -d build/tests src/Plan.java test/PlanTest.java
    java -cp build/tests cn.local.weeklytimer.PlanTest
