# Allsent 修图

Android 原生图片编辑器基础工程，Kotlin + Jetpack Compose，最低支持 Android 10（API 29）。

## 当前实现
- 主页：开始编辑、裁剪、滤镜、调色、拼图入口
- 图片导入：系统图片选择器
- 编辑页：图片预览、工具切换、保存到 Pictures/Allsent
- 裁剪：自由、原始、1:1、4:3、3:4、16:9、9:16 居中裁剪
- 滤镜：原图、鲜明、胶片、暖阳、冷调、黑白
- 调色：亮度、对比度、饱和度，实时预览
- 拼图：多图选择，2–9 张横向拼接，可调整间距

## 构建
需要 JDK 17、Android SDK 35 和 Gradle 8.9 或兼容版本：

```bash
gradle assembleDebug
```

APK 输出：`app/build/outputs/apk/debug/app-debug.apk`。

GitHub Actions 会在 push / pull request 时自动构建并上传 APK artifact。

## 后续完善方向
精细裁剪框拖动、旋转与翻转、更多滤镜预设、HSL/曲线/色调分离、拼图网格模板与长图、撤销重做、编辑历史与高分辨率分块处理。
