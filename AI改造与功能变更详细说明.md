# 图书馆系统 AI 改造与功能变更详细说明

> 说明：本文件基于当前 VS Code 会话中由 AI 助手（GitHub Copilot）所做的代码改动整理而成，用于帮助你整体把握这次改造涉及的文件与功能变化。由于仓库未使用 Git 记录历史，本清单以本次会话中的修改为准，可能不包含你之前手工做的改动。

---

## 一、总体功能改造概览

本次改造主要围绕以下几个方面：

1. **智能推荐 / AI 集成**  
   - 新增基于借阅记录的“智能荐书”后台服务，并接入 DeepSeek 模型用于生成推荐列表。  
   - 提供管理端接口触发 AI 推荐任务，可按用户历史导入新书。  

2. **外部书目抓取（Open Library）增强**  
   - 使用 Open Library 的 `search.json` 与封面服务 `covers.openlibrary.org`，在本地库搜索未命中时自动从外部导入书目。  
   - 增强封面下载逻辑：增加重试、缓存与统一文件命名，避免重复请求与 404。  

3. **封面图片本地缓存与补全**  
   - 新增后台管理接口：对已有书目中“外链封面或缺失封面”进行批量回填，将封面下载到本地 `upload` 目录，并更新数据库记录。  
   - 文件服务增加“缺失封面占位图”（SVG），避免前端出现破图。  

4. **文件上传/访问路径统一与配置化**  
   - 增加 `upload.path` 配置项，统一控制封面等上传文件的存储目录。  
   - 新增静态资源映射 `/api/upload/files/**`，保证无论工作目录如何变化，前端都可以稳定访问封面。  

5. **错误处理与稳定性**  
   - 增强与外部服务交互时（Open Library / DeepSeek）的异常捕获与重试逻辑，减少偶发 500。  
   - 在图书列表查询接口中增加兜底异常处理，防止未捕获异常导致前端看到 "Request failed with status code 500"。

---

## 二、后端改动文件一览

后端模块根路径：`library/`

### 1. 配置相关

#### 1.1 `library/src/main/resources/application.yml`

**主要改动：**
- 新增上传目录配置：
  - `upload.path: ${UPLOAD_PATH:upload}`  
    - 默认使用工作目录下的 `upload` 文件夹；也可通过环境变量 `UPLOAD_PATH` 覆盖。  
- 新增/确认 AI 相关配置（DeepSeek）：
  - `ai.deepseek.api-key`：DeepSeek API Key（已按你的要求填写）。
  - `ai.deepseek.api-url`：DeepSeek 接口地址，默认为 `https://api.deepseek.com/v1/chat/completions`。
  - `ai.deepseek.model`、`ai.request.timeout`、`ai.request.max-tokens` 等：控制 AI 请求模型、超时、最大 tokens、温度等。

**影响：**
- 封面上传、封面缓存与回填、文件访问都通过 `upload.path` 进行统一控制。  
- AI 推荐逻辑会读取 DeepSeek 配置，如果未配置 Key，则自动降级为“仅按关键词本地导入”。

---

### 2. 静态资源与文件服务

#### 2.1 `library/src/main/java/com/library/subscription/config/UploadResourceConfig.java`

**新增/改动内容：**
- 实现 `WebMvcConfigurer`，在 `addResourceHandlers` 中增加静态资源映射：
  - `registry.addResourceHandler("/api/upload/files/**").addResourceLocations("file:" + resolvedPath + "/");`
- 支持 `upload.path` 为相对路径或绝对路径：
  - 若相对路径，则基于 `System.getProperty("user.dir")` 进行解析。  
- 使用 `Logger` 记录实际映射位置，例如：
  - `Mapped /api/upload/files/** to: file:E:\all (2)\upload/ (configured upload.path=upload)`。

**作用：**
- 确保前端访问 `/api/upload/files/xxx.jpg` 时，始终能映射到正确的文件系统目录（无论是 IDE 启动还是命令行启动）。

---

#### 2.2 `library/src/main/java/com/library/subscription/controller/FileController.java`

**主要改动：**
1. 添加 `Logger` 日志：`private static final Logger logger = LoggerFactory.getLogger(FileController.class);`
2. `uploadDir` 改为从配置中注入：`@Value("${upload.path}") private String uploadDir;`
3. 上传逻辑统一到配置目录：
   - 根据 `user.dir` + `upload.path` 解析出真正的上传目录。  
   - 保存文件时统一放在该目录下，并返回 URL：`/api/upload/files/{newFilename}`。
4. 文件读取逻辑增强：
   - 同样通过 `upload.path` 解析出真实目录，并使用 `UrlResource` 返回资源。  
   - 优先使用 `Files.probeContentType`，失败时根据扩展名推断 `Content-Type`（jpg/png/webp/gif）。
5. **缺省封面占位图**：
   - 若文件不存在：
     - 记录日志：`logger.info("File not found for {}. resolved upload dir={}", filename, resolvedDir);`  
     - 返回一张内联 SVG 占位图（简单的 "No Cover" 图像），`Content-Type` 为 `image/svg+xml`，避免前端显示破图。  
6. 全局异常处理：
   - 捕获任何异常，记录 `logger.error("Unexpected error serving file {}", filename, e);`，并返回 `500`。

**作用：**
- 统一了上传/访问路径，解决此前因工作目录不同导致的封面 404 问题。  
- 在缺少封面文件时给出友好的占位图而非直接 404。  

---

### 3. 外部书目抓取与封面缓存（Open Library）

#### 3.1 `library/src/main/java/com/library/subscription/service/ExternalBookService.java`

**新增方法：**
- `Book fetchAndImportByKeyword(String keyword);`（原有）
- `CompletableFuture<Book> fetchAndImportByKeywordAsync(String keyword);`（原有）
- **新增**：`String downloadAndCacheCover(String coverUrl);`
  - 用于对封面 URL 进行下载并缓存到本地，返回缓存文件名。  
  - 这样控制器可以通过接口注入调用，而无需依赖具体实现类，避免 JDK 动态代理带来的 `externalBookServiceImpl` 注入问题。

---

#### 3.2 `library/src/main/java/com/library/subscription/service/impl/ExternalBookServiceImpl.java`

**关键改动点：**
1. **引入日志记录：**
   - `private static final Logger logger = LoggerFactory.getLogger(ExternalBookServiceImpl.class);`

2. **`fetchAndImportByKeyword` 实现增强：**
   - 调用 Open Library `search.json`，取第一条结果：
     - 字段解析：`title`、`author_name`、`isbn`、`cover_edition_key`、`edition_key` 等。  
   - 构造本地 `Book` 实体：
     - `bookName`、`author`、`bookCode`（优先使用 ISBN，其次 OLID，最后时间戳占位）。  
     - 初始化 `createTime`、`updateTime`、`status`、`borrowCount` 等。  
   - 去重逻辑：
     - 以 `book_name + author` 为键查询数据库，若已存在则直接返回原有记录。  
   - **封面下载优先级**：
     - 通过 `cover_edition_key` 或 `edition_key` 构造封面 URL：`https://covers.openlibrary.org/b/olid/{OLID}-M.jpg`。  
     - 调用 `saveCoverFromUrl` → `downloadAndCacheCover` 下载封面，成功后设置 `cover` 字段为 `/api/upload/files/{filename}`。  

3. **`httpGet` 增强（对 Open Library 的访问）：**
   - 增加重试逻辑（最多 3 次）：
     - 每次失败（非 2xx 状态码或网络异常）会记录 `logger.warn` 日志。  
     - 在最后一次失败时抛出异常，让调用方有机会捕获并记录。  
   - 使用统一的 `CONNECT_TIMEOUT_MS` / `READ_TIMEOUT_MS` 常量。  

4. **`downloadAndCacheCover(String coverUrl)` 封面缓存实现：**
   - 根据 URL 推断初始扩展名（jpg/png/webp/gif）。  
   - 对 URL 进行 SHA-1 摘要，生成稳定文件名：`cover_{sha1}.{ext}`。  
   - 使用 `upload.path` 解析出实际存储目录，并确保目录存在。  
   - 若文件已存在，则直接返回缓存文件名（避免重复下载）。  
   - 否则使用 `HttpURLConnection` 下载：
     - 根据 `Content-Type` 再次校正扩展名（如 image/webp → .webp）；如有变化则重建文件名。  
     - 带有重试与轻量 backoff；遇到异常时记录堆栈日志以便排查。  

5. **`fetchAndImportByKeywordAsync`**：
   - 标记 `@Async`，内部直接调用同步方法并包装为 `CompletableFuture`。  

**作用：**
- 保证从 Open Library 抓取的书目在本地有稳定的封面文件名与缓存机制。  
- 通过接口方法 `downloadAndCacheCover` 供管理端批量补全封面使用。  
- 对网络抖动或 Open Library 临时失败具有一定容错能力。

---

### 4. 管理端封面回填接口

#### 4.1 `library/src/main/java/com/library/subscription/controller/CoverAdminController.java`

**新增控制器：**
- 路径：`/admin/cover`
- 主要依赖：
  - `BookMapper`：访问 `bs_book` 表。  
  - `ExternalBookService`：调用 `downloadAndCacheCover`。  

**核心接口：**
- `POST /api/admin/cover/backfill?limit=50`
  - 逻辑：
    1. 查询 `bs_book` 中 `cover` 为空或以 `http` 开头的记录。  
    2. 截取前 `limit` 条（默认 50）。  
    3. 对每条记录：
       - 若 `cover` 是外部 URL，则调用 `externalBookService.downloadAndCacheCover(source)` 下载到本地。  
       - 成功后把 `cover` 更新为 `/api/upload/files/{localFilename}`，并通过 `bookMapper.updateById` 写回数据库。  
    4. 返回 JSON：`{ processed: x, updated: y }`。  

**作用：**
- 对历史数据中仍指向外部图片或缺失封面的书目进行一次性批量修复，将封面完全本地化。  

---

### 5. 图书查询接口的稳健性增强

#### 5.1 `library/src/main/java/com/library/subscription/controller/BookController.java`

**改动方法：**
- `@GetMapping("/list") public R<List<Book>> list(String keyword)`：
  - 外层新增 `try/catch`：
    - 正常情况：调用 `bookService.getBookList(keyword)` 并返回 `R.success(list)`。  
    - 如发生任何异常：打印堆栈，并返回 `R.error("查询图书失败: " + e.getMessage())`。  

**原因：**
- 部分情况下，当本地搜索未命中且外部抓取/封面下载发生异常时，会抛出未捕获异常，导致前端看到 `Request failed with status code 500`。  
- 通过在控制器层增加兜底，提高接口层的稳定性，也便于前端显示更友好的错误信息。

---

### 6. 智能推荐 / AI 集成

#### 6.1 `library/src/main/java/com/library/subscription/service/AiRecommendationService.java`

**新增接口（如果不存在则创建）：**
- `CompletableFuture<Void> analyzeAndImportForUserAsync(Long userId);`  
- `CompletableFuture<Void> analyzeAndImportForAllUsersAsync();`  

**作用：**
- 抽象 AI 推荐导入服务，供任务调度和管理端调用。

---

#### 6.2 `library/src/main/java/com/library/subscription/service/impl/AiRecommendationServiceImpl.java`

**核心功能：**
- 基于用户借阅记录，提取关键词，生成推荐书单并导入。  
- 若配置了 DeepSeek，则调用 DeepSeek 接口获取更智能的推荐列表。

**关键实现点：**
1. **依赖注入：**
   - `UserMapper`、`BorrowMapper`：用于查询用户与其借阅历史。  
   - `ExternalBookService`：用于根据推荐标题导入书目（同时会从 Open Library 拉取封面）。  

2. **关键词提取逻辑：**
   - 从用户的借阅记录中取出书名，拆分词语并统计词频，过滤常见停用词（例如“的”“了”“和”等）。
   - 取 Top N（默认 5）作为“用户兴趣关键词”。

3. **DeepSeek 推荐：**
   - 根据关键词构造提示词 `prompt`，调用 DeepSeek ChatCompletions 风格接口（URL、Key、模型等从配置读取）。  
   - 期望返回一个 JSON 数组，每项包含 `title` 和可选 `author` 字段。如返回为纯文本，则尝试行解析。  
   - 解析失败时会记录 `logger.warn`，并回退到直接用关键词导入。  

4. **导入逻辑：**
   - 对每个推荐项或关键词，调用 `externalBookService.fetchAndImportByKeyword`：
     - 成功时记录 `logger.info("Imported recommendation for user {} ...")`。  
     - 失败时记录 `logger.warn("... failed for {}: {}")`。  
   - 在循环之间加入 `Thread.sleep(200)` 小间隔，避免外部请求过于频繁。

5. **异步执行：**
   - `analyzeAndImportForUserAsync` 与 `analyzeAndImportForAllUsersAsync` 均标记为 `@Async`，避免阻塞请求线程或定时任务调度线程。  

**作用：**
- 为系统增加自动“智能荐书”能力，可结合用户借阅记录 + 外部书目服务，为用户导入可能感兴趣的新书。  

---

#### 6.3 `library/src/main/java/com/library/subscription/task/AiRecommendationTask.java`

**新增定时任务组件：**
- `@Component` + `@Scheduled(cron = "0 0 0/6 * * ?")`。
- 每 6 小时调用一次 `aiRecommendationService.analyzeAndImportForAllUsersAsync()`。
- 使用 `Logger` 记录任务开始与异常情况。

**作用：**
- 定期为全体用户刷新智能推荐结果，自动导入新书，保持书库的“活性”。

---

#### 6.4 `library/src/main/java/com/library/subscription/controller/AiAdminController.java`

**新增管理端控制器（如果已存在则扩展）：**
- 路径：`/admin/ai/recommend`。

**核心接口：**
- `POST /api/admin/ai/recommend/run`
  - 逻辑：
    - 异步触发 `aiRecommendationService.analyzeAndImportForAllUsersAsync()`。  
    - 立即返回 `202 Accepted` + `{ "status": "started" }`，表示任务已启动。  

**作用：**
- 允许管理员在页面上手动点击按钮，立刻触发一次 AI 推荐导入，而不必等待定时任务。

---

## 三、前端改动文件一览

前端模块根路径：`library-ui/`

### 1. 管理端触发 AI 推荐

#### 1.1 `library-ui/src/api/aiAssistant.js`

**新增 API 方法：**
- `runAiRecommendation()`：
  - 使用 axios 直接 POST 到 `/api/admin/ai/recommend/run`。  
  - 之所以单独写，而不是复用通用 request 封装，是为了保留 HTTP 202 的语义，不强制认为 200 才是“成功”。

---

#### 1.2 `library-ui/src/views/admin/Dashboard.vue`

**主要改动：**
- 在管理后台看板页面新增一个“触发 AI 推荐”按钮：
  - 点击时调用 `runAiRecommendation()`。  
  - 增加 loading 状态与结果提示（如“任务已启动”或错误提示）。

**作用：**
- 管理员可以在后台快速触发一次 AI 推荐导入任务，而无需调用后端接口或定时任务。

---

## 四、错误修复与稳定性说明

1. **`externalBookServiceImpl` 注入失败（JDK 动态代理）问题**  
   - 现象：Spring 报错 "The bean 'externalBookServiceImpl' could not be injected because it is a JDK dynamic proxy"。  
   - 解决：
     - 把控制器中对 `ExternalBookServiceImpl` 的直接注入改为对接口 `ExternalBookService` 的注入。  
     - 同时把 `downloadAndCacheCover` 方法签名上移到接口中，避免强依赖实现类。  

2. **搜索命中 Open Library 但接口偶发 500**  
   - 现象：数据库中没有，但 Open Library 有时会 500，前端出现 "Request failed with status code 500"。  
   - 处理：
     - 在 `BookController.list` 外层增加 try/catch，统一返回 `R.error("查询图书失败: ...")`。  
     - 在 `ExternalBookServiceImpl.httpGet` 和 `downloadAndCacheCover` 中加入重试与详细日志（含堆栈），降低一次性失败造成 500 的概率，同时便于后续排查。  

3. **封面 404 / 前端破图问题**  
   - 通过以下手段综合解决：
     - `upload.path` 配置化 + `UploadResourceConfig` 静态资源映射，保证路径统一。  
     - `FileController` 中增加 SVG 占位图逻辑，当文件不存在时仍然返回一张有效图片。  
     - `CoverAdminController` 回填接口将旧数据中引用外链的封面下载到本地并替换为 `/api/upload/files/...`。  

---

## 五、使用与运维建议

1. **部署/运行前检查：**
   - 确认 `application.yml` 中数据库连接可用。  
   - 检查 `upload.path` 目录存在且应用有写入权限（Windows 下注意磁盘与路径空格）。  
   - 如需启用 DeepSeek 推荐，请确保 `ai.deepseek.api-key` 合法。  

2. **推荐的使用顺序：**
   1. 正常启动后端与前端。  
   2. 在管理后台：
      - 先执行一次 `封面回填` 接口（可用 Postman/浏览器 调用 `/api/admin/cover/backfill`）。  
      - 再在后台“仪表盘”页面点击“触发 AI 推荐”按钮，观察日志与新增图书。  

3. **排查问题时可重点查看的类：**
   - 网络/外部服务问题：`ExternalBookServiceImpl`、`AiRecommendationServiceImpl`。  
   - 封面访问问题：`FileController`、`UploadResourceConfig`。  
   - AI 触发逻辑：`AiAdminController`、`AiRecommendationTask`。  

---

如你之后继续对这些功能做调整，建议：
- 若引入 Git，可将本说明文件与相应提交关联，作为一次“AI 改造里程碑”的文档基础。  
- 若需要，我也可以帮你把这份说明拆成更面向用户的“操作手册”和更面向开发的“技术文档”。
