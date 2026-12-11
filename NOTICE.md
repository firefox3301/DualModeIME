# 第三方组件与数据说明

本项目源码使用 MIT 许可证（见 `LICENSE`）。拼音候选词表在开发阶段由以下 MIT 许可的开源项目生成，运行时不再依赖这些库：

## jieba

- 用途：中文词频词典，用于生成词语候选及排序。
- 项目：https://github.com/fxsjy/jieba
- 许可证：MIT
- 说明：`app/src/main/assets/pinyin_words.tsv` 中的词语及排序源自 jieba 词典的词条与词频。

## pypinyin

- 用途：把汉字/词语转换为无声调拼音，生成 `pinyin_words.tsv` 和 `pinyin_chars.tsv` 的索引键。
- 项目：https://github.com/mozillazg/python-pinyin
- 许可证：MIT
- 说明：仅使用其拼音转换结果；运行时未打包 pypinyin。

## Android / WebView

- Android SDK、AndroidX 未作为第三方库打包（本项目仅使用平台 API）。
- WebView 由设备上的 Android System WebView / Chrome 提供，遵循相应系统组件许可。

## 字体与图标

- 界面图标为项目内绘制的 vector drawable。
- 键盘文字使用 Android 系统 sans-serif / monospace 字体，不随 APK 分发字体文件。

## 生成脚本

`tools/generate_pinyin_dict.py` 仅用于开发期生成词表；构建 APK 不执行该脚本，也不联网。
