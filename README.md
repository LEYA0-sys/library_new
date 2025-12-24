# 书籍订阅系统

书籍订阅系统是一个基于 Spring Boot 和 Vue 3 开发的现代化图书借阅和管理平台，实现了图书借阅、归还、用户管理、信用积分管理等核心功能。系统分为用户端和管理员端两个界面，为图书馆提供全面的数字化管理解决方案。

## 项目结构

本项目由两部分组成：

- `library`: 后端服务，基于 Spring Boot 开发
- `library-ui`: 前端应用，基于 Vue 3 开发

## 功能特性

### 用户端功能

- 账户注册与登录
- 图书浏览和搜索
- 图书分类浏览
- 图书详情查看
- 图书借阅和归还
- 借阅历史查询
- 借阅延期申请
- 个人信用积分查看

### 管理员功能

- 图书管理（新增、编辑、删除）
- 图书分类管理
- 用户管理
- 借阅记录管理
- 信用积分管理
- 系统统计信息

## 技术栈

### 后端技术栈

- Spring Boot 2.x: 应用程序框架
- Spring Security: 认证和授权
- MyBatis Plus: ORM 框架
- MySQL: 关系型数据库
- Druid: 数据库连接池
- Swagger/Knife4j: API 文档生成工具
- lombok: 减少模板代码

### 前端技术栈

- Vue 3: 渐进式 JavaScript 框架
- Vue Router: 前端路由
- Element Plus: UI 组件库
- Axios: HTTP 客户端
- Pinia: 状态管理

## 数据库设计

系统包含以下主要数据表：

- `bs_user`: 用户表
- `bs_book`: 图书表
- `bs_book_type`: 图书类型表
- `bs_book_type_relation`: 图书与类型关联表
- `bs_borrow`: 借阅记录表
- `bs_credit_record`: 信用记录表
- `bs_comment`: 留言表

## 安装部署

### 环境要求

- JDK 18+
- Maven 3.6+
- MySQL 5.7+
- Node.js 14+
- npm 6+

### 后端部署

1. 克隆仓库到本地
2. 配置 MySQL 数据库，创建名为`library_db`的数据库
3. 修改`library/src/main/resources/application.yml`中的数据库连接信息
4. 进入`library`目录，运行以下命令：

```bash
# Windows
mvnw spring-boot:run

# Linux/Mac
./mvnw spring-boot:run
```

服务将在默认的 8080 端口启动

### 前端部署

1. 进入`library-ui`目录
2. 安装依赖：

```bash
npm install
```

3. 开发模式运行：

```bash
npm run dev
```

4. 构建生产版本：

```bash
npm run build
```

构建产物将保存在`dist`目录，可部署到任意 Web 服务器

## 信用积分规则

系统实现了信用积分管理机制：

- 新用户初始积分为 100 分
- 按时归还图书：+2 分
- 逾期归还图书：-10 分
- 图书逾期未归还：-5 分/本/次（系统自动检测）
- 积分过低可能限制借阅权限

## 项目截图

(此处可添加系统主要功能界面截图)

## 运行与注意事项

- **Java 版本**: 后端在当前环境中需要 **Java 21**（请确认 `java -version` 显示 `21.x`）。使用 IDE 运行时请把项目的 JDK 配置为 Java 21。
- **端口占用**: 如端口 `8080` 被占用，可在 PowerShell 中运行：

```
# 查看占用 8080 的进程
netstat -ano | findstr :8080
# 杀掉进程（替换 <PID>）
taskkill /PID <PID> /F
```

或者直接在 PowerShell 中运行：

```
Get-NetTCPConnection -LocalPort 8080 | Select-Object -ExpandProperty OwningProcess | ForEach-Object { Stop-Process -Id $_ -Force }
```

- **上传文件目录**: 后端在运行时会在多个位置查找 `upload` 目录（运行目录下的 `upload`、项目根的 `library/upload`，以及上级目录的 `upload`），并通过静态映射 `GET /api/upload/files/**` 提供访问。如果前端出现封面图片 404，请检查这些目录是否存在并包含对应文件。
- **临时调试端点**:
	- `GET /api/debug/simple` — 返回运行时 `user.dir`、以及各个 `upload` 目录是否存在和文件数量（用于快速诊断）。
	- `GET /api/upload/debug/paths?filename=...` — 返回候选路径与指定文件的存在情况。
 这些调试端点仅用于开发与排查，建议在生产环境或验证完成后删除或保护。
- **搜索未命中时的行为**: 当在搜索时未命中（例如“西游记”）后端已实现自动从 Open Library 拉取书目与封面并导入，导入后的封面会保存到上述 `upload` 目录并通过 `/api/upload/files/` 访问。
- **前端运行**:

```
cd library-ui
npm install
npm run dev
```

- **后端运行（开发）**:

```
# 使用项目自带 mvnw（Windows）
cd library
mvnw spring-boot:run

# 或者在 IDE 中运行 `com.library.subscription.LibraryApplication`，确保使用 Java 21
```

- **建议**: 为避免不同工作目录导致的文件查找不一致，建议将上传目录路径统一到 `application.yml`（例如 `upload.path`）并在代码中引用。同时，调试端点在确认问题解决后应移除或受限访问。

## 智能推荐（AI）

- 本项目提供一个基础的 AI 推荐导入骨架：服务会根据用户的借阅历史提取关键词，并定期（默认每 6 小时）从外部书目源（当前使用 Open Library）拉取匹配书目并导入数据库。该功能位于后端服务中，使用 `AiRecommendationTask` 定时触发。
- 当前实现为本地启发式分析（基于借阅书名/作者的关键词频率）。你可以用已有的 `ai.deepseek` 配置将其替换为真正的 AI 模型接口（例如 DeepSeek/OpenAI）以获得更智能、更个性化的推荐。

配置与注意事项：
- 若要调整调度周期，请修改 `AiRecommendationTask` 中的 `@Scheduled` 表达式。
- 推荐在生产环境中限流和鉴权外部 API 请求，并对导入结果做更严格的去重与人工审核流程。

## 许可证

MIT License
