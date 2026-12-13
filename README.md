<div align="center">

# aigc-detect

**AIGC 检测 API 的 Java SDK —— 文本 / 图片 AI 生成内容检测**

提交 · 幂等重试 · 自动轮询 · 结果解析 · 错误分类，几行代码拿到检测结果

[![Java](https://img.shields.io/badge/Java-8+-ED8B00?style=flat-square&logo=openjdk&logoColor=white)](https://openjdk.org)
[![Maven](https://img.shields.io/badge/Maven-top.sbnew%3Aaigc--detect-C71A36?style=flat-square&logo=apachemaven&logoColor=white)](https://central.sonatype.com)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow?style=flat-square)](LICENSE)

[官网与在线体验](https://sbnew.top) · [接口文档](https://sbnew.top/docs) · [获取 API Key](https://sbnew.top/console/keys)

</div>

## 这是什么

这是 [sbnew.top](https://sbnew.top) 提供的 AIGC 检测 API 的 Java 客户端。它把「提交检测 → 轮询结果」的异步流程、幂等重试与错误处理封装好，你只需要关心检测结果本身：

- **AI 文本检测**：三分类逐段标注（人工 / AI / 疑似 AI），返回整体置信度与每段在原文中的位置
- **AI 图片检测**：返回 AI 生成置信度，支持公网 URL 与 Base64 两种传参

> **声明**：本 SDK 对接的是 [sbnew.top](https://sbnew.top) 的第三方接口服务。该服务不是腾讯官方产品，也不代表腾讯；它基于腾讯云 EdgeOne（Makers Model Pro AI 网关）接入的朱雀 AIGC 检测能力，在其之上实现了 API Key 鉴权、异步任务队列、按量计费与用量查询。

## 安装

**运行时零第三方依赖**：只用 JDK 自带的 `HttpURLConnection` 与内置 JSON 编解码器，不引入 Jackson / Gson / OkHttp，Java 8 及以上即可。

Maven：

```xml
<dependency>
  <groupId>top.sbnew</groupId>
  <artifactId>aigc-detect</artifactId>
  <version>0.1.0</version>
</dependency>
```

尚未发布到 Maven Central 时，可以先本地安装（`git clone` 后执行 `mvn install`），或直接用 JitPack：

```xml
<repositories>
  <repository>
    <id>jitpack.io</id>
    <url>https://jitpack.io</url>
  </repository>
</repositories>

<dependency>
  <groupId>com.github.sjzjia</groupId>
  <artifactId>zhuque-detect-api-java</artifactId>
  <version>v0.1.0</version>
</dependency>
```

## 快速开始

先到 [控制台 - API 密钥](https://sbnew.top/console/keys) 创建一个 Key（形如 `sk-zq-xxxx`），注册即有体验金：

```java
import top.sbnew.aigcdetect.AigcDetectClient;
import top.sbnew.aigcdetect.ImageRequest;
import top.sbnew.aigcdetect.SegmentLabel;
import top.sbnew.aigcdetect.Task;
import top.sbnew.aigcdetect.TextResult;

AigcDetectClient client = AigcDetectClient.of("sk-zq-xxxx");

// 文本检测：第二个参数 false 得到细分段（每段独立置信度）
Task task = client.detectText("把待检测的文本粘在这里，支持中英文混排。", false);
TextResult result = task.textResult();

System.out.println("整体 AI 置信度: " + result.getSoftmaxConfidence());
System.out.println("标签占比: " + result.getLabelsRatio()); // {0=0.3, 1=0.55, 2=0.15}
for (SegmentLabel seg : result.getSegmentLabels()) {
    System.out.println("[" + seg.getLabelName() + "] " + seg.getText()); // [人工] / [AI] / [疑似AI]
}

// 图片检测：URL 或 Base64 二选一
Task imageTask = client.detectImage(ImageRequest.ofUrl("https://example.com/a.png"));
System.out.println(imageTask.imageResult().getConfidence()); // AI 生成置信度
```

`detectText` / `detectImage` 默认会**自动轮询直到出结果**，不用自己写循环。需要自行控制节奏时：

```java
Task task = client.submitText(TextRequest.of("文本"));       // 只提交，立即返回
Task latest = client.getTask(task.getTaskId());              // 幂等查询，可无限次
Task done = client.waitForTask(task.getTaskId());             // 或交给 SDK 等到终态
```

细粒度参数用 `TextRequest` / `ImageRequest` 链式构造：

```java
Task task = client.detectText(TextRequest.of("文本")
        .isMerge(false)                       // false 才是细分段
        .idempotencyKey("my-key-001")         // 不传则自动生成
        .raiseOnFailure(false)                // 失败不抛异常，自己处理
        .maxPollTime(Duration.ofMinutes(3))   // 覆盖等待上限
        .noWait());                           // 等价 submitText
```

## 返回字段怎么读

### labelsRatio（标签占比）

三分类，键是**字符串**数字：`"0"` 人工、`"1"` AI、`"2"` 疑似 AI，值相加为 1。**实际出现哪几个键取决于本次检测命中了哪些标签**——可能只有两个键，不要写死取值逻辑，遍历即可。`result.getAiRatio()` 已经帮你把 `"1"` 与 `"2"` 合计好（缺失的键按 0 计）。

### segmentLabels（分段标注）

`position` 是 `[start, length]`：第一项是段落在全文中的起始位置（按 Unicode 字符计），**第二项是段长而不是结束下标**。已经封装成 `getStart()` / `getLength()`：

```java
int start = seg.getStart();
int end = start + seg.getLength();
String original = fullText.substring(start, end);
```

### softmaxConfidence 与 ratioConfidence

都是整体置信度但口径不同：前者是模型对整篇的分类输出，后者与分段标签占比相关。两者明显不一致时，通常说明文本里人工与 AI 内容混杂。上游未公开这两个值的具体计算方式，请以返回值为准，不要当作精确统计公式。

## 幂等与扣费（重要）

两个提交接口**提交即扣费**（按量：文本按千字、图片按张，见[价格](https://sbnew.top/#pricing)）。SDK 的保护机制：

- 每次提交自动生成 `Idempotency-Key`，**网络超时自动重试时复用同一个 Key**，服务端会返回同一个任务，不会重复扣费
- 轮询超时抛出的 `TaskTimeoutException` 任务并没有丢——拿 `getTaskId()` 稍后继续 `getTask()` 即可，**不要重新提交**
- 换内容检测时让 Key 换新的（不传即自动生成）；复用旧 Key 会直接返回上一次的任务
- `cost` 保持十进制字符串（如 `"0.0100"`），不转 `double`，避免浮点误差影响对账

## 错误处理

```java
import top.sbnew.aigcdetect.AigcDetectException;
import top.sbnew.aigcdetect.InsufficientBalanceException;
import top.sbnew.aigcdetect.RateLimitException;
import top.sbnew.aigcdetect.ServerException;
import top.sbnew.aigcdetect.TaskFailedException;
import top.sbnew.aigcdetect.TaskTimeoutException;
import top.sbnew.aigcdetect.ValidationException;

try {
    Task task = client.detectText("文本");
} catch (InsufficientBalanceException e) {      // 402 余额不足（未产生任务）
    // 去充值
} catch (RateLimitException e) {                 // 429 触发限流配额
    // 稍后重试
} catch (TaskFailedException e) {                // 任务终态 failed（服务端按规则处理退款）
    System.out.println(e.getTaskId() + " " + e.getCode()); // 如 "timeout"
} catch (TaskTimeoutException e) {               // 轮询超时（任务未丢，继续查询即可）
    client.getTask(e.getTaskId());
} catch (AigcDetectException e) {                // 其余错误（400/401/403/404/5xx）
    System.out.println(e.getCode() + " " + e.getHttpStatus() + " " + e.getMessage());
}
```

任务失败默认抛异常；想拿到失败任务对象自己处理，用 `raiseOnFailure(false)`。

## API 一览

| 方法 | 对应接口 | 说明 |
|---|---|---|
| `detectText(text, isMerge)` / `detectText(TextRequest)` | `POST /v1/text/classify` | 提交 + 自动等待 |
| `detectImage(ImageRequest)` | `POST /v1/image/classify` | 提交 + 自动等待 |
| `submitText` / `submitImage` | 同上 | 只提交不等待 |
| `getTask(taskId)` | `GET /v1/tasks/{id}` | 查询状态与结果 |
| `waitForTask(taskId, maxPollTime, raiseOnFailure)` | — | 轮询到终态 |
| `listUsage(limit, offset)` | `GET /v1/usage` | 分页调用记录（含 total） |
| `getPricing()` | `GET /v1/pricing` | 当前计价规则 |

文本上限 20000 字符（按 Unicode 字符计）；图片需 >300×300 像素、≤10MB（jpg/png/webp）。

## 配置项

```java
AigcDetectClient client = AigcDetectClient.builder("sk-zq-xxxx")
        .baseUrl("https://sbnew.top")            // 自建 / 私有部署时改这里
        .timeout(Duration.ofSeconds(30))         // 单次请求超时
        .pollInterval(Duration.ofSeconds(2))     // 轮询间隔
        .maxPollTime(Duration.ofSeconds(180))    // 单次等待上限
        .build();
```

## 本地开发

```bash
git clone https://github.com/sjzjia/zhuque-detect-api-java.git
cd zhuque-detect-api-java
mvn test        # 单元测试，用 JDK 自带 HttpServer 起本地假服务，不访问真实接口
```

不想装 Maven 也可以直接用 JDK 编译（运行时零依赖）：

```bash
javac -encoding UTF-8 -d out src/main/java/top/sbnew/aigcdetect/*.java
javac -encoding UTF-8 -cp out -d out examples/*.java
java -cp out DetectText
```

## License

[MIT](LICENSE)
