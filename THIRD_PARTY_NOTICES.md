# 第三方组件与数据声明

本应用（乐学英语 / LexueEnglish）在代码之外还包含若干第三方组件与数据。它们的版权归各自作者所有，
按下列许可分发。本仓库 `LICENSE` 中的 MIT 许可**不覆盖**这些内容。

| 组件 / 数据 | 用途 | 许可 | 许可全文 |
| --- | --- | --- | --- |
| [ECDICT](https://github.com/skywind3000/ECDICT) | 离线词库（音标、中文释义、词频、考纲标签），由 `tools/build_dict.py` 生成为 `app/assets/data/words.json`、`books.json` | MIT（Copyright © 2025 Linwei） | [`LICENSES/ECDICT-LICENSE.txt`](LICENSES/ECDICT-LICENSE.txt) |
| [Tesseract4Android](https://github.com/adaptech-cz/Tesseract4Android) 4.9.0 | 离线 OCR 的 Java 封装（`libs/tesseract4android.jar`） | Apache-2.0 | [`LICENSES/Tesseract4Android-LICENSE.txt`](LICENSES/Tesseract4Android-LICENSE.txt) |
| [Tesseract OCR](https://github.com/tesseract-ocr/tesseract) | OCR 引擎本体（`libtesseract.so`） | Apache-2.0 | [`LICENSES/Tesseract-LICENSE.txt`](LICENSES/Tesseract-LICENSE.txt) |
| [Leptonica](http://www.leptonica.org/) | Tesseract 依赖的图像处理库（`libleptonica.so`） | BSD-2-Clause | [`LICENSES/Leptonica-LICENSE.txt`](LICENSES/Leptonica-LICENSE.txt) |
| [tessdata_fast](https://github.com/tesseract-ocr/tessdata_fast) | OCR 模型 `app/assets/tessdata/eng.traineddata` 与 2.4 新增中文模型 `chi_sim.traineddata`（tessdata_fast，Apache-2.0） | Apache-2.0 | [`LICENSES/tessdata_fast-LICENSE.txt`](LICENSES/tessdata_fast-LICENSE.txt) |
| [libjpeg-turbo](https://github.com/libjpeg-turbo/libjpeg-turbo) | JPEG 编解码（`libjpeg.so`，由 Tesseract4Android 预编译提供） | BSD-3-Clause / IJG | [`LICENSES/libjpeg-turbo-LICENSE.md`](LICENSES/libjpeg-turbo-LICENSE.md) |
| [libpng](http://www.libpng.org/pub/png/libpng.html) | PNG 编解码（`libpngx.so`，由 Tesseract4Android 预编译提供） | libpng-2.0 | [`LICENSES/libpng-LICENSE.txt`](LICENSES/libpng-LICENSE.txt) |
| [TodayInHistory](https://github.com/PrintNow/TodayInHistory) | 「历史上的今天」条目（`app/assets/data/history_today.json`，经筛选/清洗） | MIT（Copyright © 2020 Chuwen，数据源自维基百科） | [`LICENSES/TodayInHistory-LICENSE.txt`](LICENSES/TodayInHistory-LICENSE.txt) |
| [Vosk API / vosk-android](https://github.com/alphacep/vosk-api) 0.3.47 | 离线语音识别引擎（Gradle 依赖 `com.alphacephei:vosk-android:0.3.47` 与 `net.java.dev.jna:jna:5.13.0`） | Apache-2.0（JNA 为 LGPL-2.1/Apache-2.0 双许可） | [`LICENSES/Vosk-LICENSE.txt`](LICENSES/Vosk-LICENSE.txt)、[`LICENSES/JNA-LICENSE.txt`](LICENSES/JNA-LICENSE.txt) |
| [Vosk 模型 vosk-model-small-en-us-0.15](https://alphacephei.com/vosk/models) | 离线英文识别模型 `app/assets/model-en-us/`（68MB，随 APK 打包，校验来源为官方 alphacephei.com 同尺寸 41,205,931 字节 zip） | Apache-2.0 | 同 Vosk-LICENSE |
| [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) v1.13.8 | 离线神经网络语音合成推理（`libs/sherpa-onnx-1.13.8.aar`，含 onnxruntime） | Apache-2.0 | [`LICENSES/sherpa-onnx-LICENSE.txt`](LICENSES/sherpa-onnx-LICENSE.txt) |
| [Piper 语音模型 `vits-piper-en_US-amy-medium`](https://github.com/k2-fsa/sherpa-onnx/releases/tag/tts-models) | 自然语音模型 `app/assets/tts-model-en-us/`（en_US-amy-medium.onnx 61MB + tokens.txt + espeak-ng-data 19MB） | 模型源自 Piper / MycroftAI mimic3-voices（许可见模型 MODEL_CARD 说明） | 见模型 MODEL_CARD |
| [espeak-ng](https://github.com/espeak-ng/espeak-ng) | 音素化数据 `app/assets/tts-model-en-us/espeak-ng-data/` | GPL-3.0 | [`LICENSES/espeak-ng-COPYING.txt`](LICENSES/espeak-ng-COPYING.txt) |

## 说明

- 上述 `.so` 原生库与 `tesseract4android.jar` 由 `tools/fetch_deps.sh` 从 Tesseract4Android 的
  JitPack 分发（AAR）中解包得到，未做任何修改；`eng.traineddata` 直接取自 tessdata_fast 仓库。
- `app/assets/data/words.json` 与 `books.json` 是基于 ECDICT 的 **衍生数据**（筛选常用词、清洗释义、
  重排为列式结构、按考纲标签生成词书索引），按 ECDICT 的 MIT 许可分发，并在此保留其版权声明。
- 15 篇分级短文（`app/assets/data/articles.json`）为本项目原创。
- 订阅源目录（`app/assets/data/feeds.json`）只包含 RSS 地址与分类，不包含任何第三方文章正文。
  文章内容在运行时由用户设备直接向原站点请求，版权归原发布者所有，应用内保留原链接与来源。
- 在线查词使用公开接口（有道词典公开接口、dictionaryapi.dev）与公开翻译接口，
  仅用于用户主动查询，不缓存、不再分发其内容。
- 应用图标由 `tools/make_icon.py` 脚本绘制生成，为原创作品。
- 离线语音合成：`app/assets/tts-model-en-us/` 来自 Piper 语音 `vits-piper-en_US-amy-medium`（Official sherpa-onnx tts-models 发布包，未修改）；`espeak-ng-data` 为 espeak-ng 的 GPL-3.0 数据，仅随本机离线使用。
- 离线语音识别模型 `app/assets/model-en-us/` 来自 Vosk 官方发布的 `vosk-model-small-en-us-0.15`（Apache-2.0），未修改模型内容，仅附加 `uuid` 版本标记文件供 Vosk 的 StorageService 做解包缓存。
- `app/assets/data/history_today.json` 由 TodayInHistory 的 `history_in_today.json` 筛选生成（仅保留事件类、1600–2025 年、科技/文化/体育/地理等中性题材，去除时政军事内容），`quotes.json` 与 `facts.json` 为本项目整理编写（名言归原作者，事实为百科常识条目的概述）。

## 商标

「乐学英语」「LexueEnglish」为本项目自用名称，未在任何商标机关注册；如与他人商标冲突，
请自行改名（改名不影响功能，但会导致覆盖安装失效，见 README 第十二节）。
