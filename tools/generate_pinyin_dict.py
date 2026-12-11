#!/usr/bin/env python3
# Generates compact pinyin -> candidate tables for the demo IME.
# Sources: jieba's MIT-licensed frequency dictionary + pypinyin (MIT).
# This is a build-time helper; the app only reads the generated TSV assets.
import re
from collections import OrderedDict

import jieba
from pypinyin import Style, lazy_pinyin

CJK = re.compile(r"^[\u4e00-\u9fff]+$")

CURATED_WORDS = [
    "你好", "您好", "世界", "中国", "中文", "英文", "输入法", "输入框", "键盘",
    "网页", "浏览器", "地址", "网址", "搜索", "返回", "前进", "刷新", "切换",
    "输入", "符号", "空格", "删除", "回车", "完成", "打开", "关闭", "页面",
    "加载", "浏览", "手机", "电脑", "软件", "系统", "功能", "模式", "窗口",
    "密码", "账号", "登录", "网络", "设置", "应用", "安卓", "测试", "键盘输入",
    "双模", "网页模式", "键盘模式", "在线", "离线", "主页", "链接", "点击",
    "复制", "粘贴", "剪切", "选择", "全选", "发送", "消息", "聊天", "邮件",
    "文件", "图片", "视频", "音乐", "天气", "地图", "翻译", "计算器", "日历",
    "相机", "蓝牙", "无线网络", "电池", "屏幕", "音量", "亮度", "通知",
    "今天", "明天", "现在", "时间", "日期", "星期", "早上", "中午", "晚上",
    "谢谢", "对不起", "没关系", "再见", "请问", "可以", "知道", "不知道",
    "什么", "为什么", "怎么样", "哪里", "这个", "那个", "我们", "你们",
    "他们", "自己", "朋友", "家人", "工作", "学习", "生活", "喜欢", "需要",
    "问题", "方法", "地方", "东西", "事情", "时候", "已经", "还是", "但是",
    "因为", "所以", "如果", "然后", "现在", "一定", "可能", "应该", "希望",
]


def pinyin_of(word: str) -> str:
    # Style.NORMAL is toneless; ü is rendered as v by pypinyin.
    return "".join(lazy_pinyin(word, style=Style.NORMAL, errors="ignore")).lower()


def add_candidate(table: "OrderedDict[str, list[str]]", key: str, value: str, limit: int) -> None:
    if not key or not value:
        return
    bucket = table.setdefault(key, [])
    if value not in bucket and len(bucket) < limit:
        bucket.append(value)


def main() -> None:
    jieba.initialize()
    freq = jieba.dt.FREQ

    chars = sorted(
        ((w, f) for w, f in freq.items() if len(w) == 1 and CJK.match(w) and f > 0),
        key=lambda item: -item[1],
    )
    words = sorted(
        (
            (w, f)
            for w, f in freq.items()
            if 2 <= len(w) <= 4 and CJK.match(w) and f >= 200
        ),
        key=lambda item: -item[1],
    )

    char_table: "OrderedDict[str, list[str]]" = OrderedDict()
    for ch, _ in chars[:6000]:
        py = pinyin_of(ch)
        add_candidate(char_table, py, ch, 10)
        if "v" in py:
            add_candidate(char_table, py.replace("v", "u"), ch, 10)

    word_table: "OrderedDict[str, list[str]]" = OrderedDict()
    word_keys: "OrderedDict[str, None]" = OrderedDict()
    for word, _ in words[:7000]:
        py = pinyin_of(word)
        if not py:
            continue
        word_keys.setdefault(py, None)
        add_candidate(word_table, py, word, 8)
        if "v" in py:
            word_keys.setdefault(py.replace("v", "u"), None)
            add_candidate(word_table, py.replace("v", "u"), word, 8)

    # Curated vocabulary is guaranteed to be present even when jieba's
    # frequency for a UI/IME term is low.
    for word in CURATED_WORDS:
        py = pinyin_of(word)
        if not py:
            continue
        word_keys.setdefault(py, None)
        add_candidate(word_table, py, word, 12)
        if "v" in py:
            word_keys.setdefault(py.replace("v", "u"), None)
            add_candidate(word_table, py.replace("v", "u"), word, 12)

    out_dir = "../app/src/main/assets"
    import os

    os.makedirs(out_dir, exist_ok=True)
    with open(os.path.join(out_dir, "pinyin_chars.tsv"), "w", encoding="utf-8", newline="\n") as fh:
        for py, values in char_table.items():
            fh.write(py + "\t" + " ".join(values) + "\n")
    with open(os.path.join(out_dir, "pinyin_words.tsv"), "w", encoding="utf-8", newline="\n") as fh:
        # Preserve global frequency order: this is also the prefix-suggestion order.
        for py in word_keys:
            values = word_table.get(py)
            if values:
                fh.write(py + "\t" + " ".join(values) + "\n")

    print(f"chars: {len(char_table)} pinyin keys; words: {sum(len(v) for v in word_table.values())} candidates in {len(word_table)} keys")


if __name__ == "__main__":
    main()
