<template>
  <div class="ai-assistant">
    <!-- 悬浮球 -->
    <div
      v-if="!showChat"
      class="floating-ball"
      @click="toggleChat"
      :class="{ 'has-notification': hasNewMessage }"
    >
      <div class="robot-icon">🤖</div>
      <div class="pulse-ring"></div>
    </div>

    <!-- 聊天窗口 -->
    <transition name="slide-up">
      <div v-show="showChat" class="chat-window">
        <!-- 头部 -->
        <div class="chat-header">
          <div class="header-left">
            <span class="robot-avatar">🤖</span>
            <div class="header-info">
              <div class="header-title">书小智</div>
              <div class="header-subtitle">AI图书助手</div>
            </div>
          </div>
          <div class="header-actions">
            <el-tooltip content="新建会话" placement="bottom">
              <el-button
                size="small"
                circle
                @click="handleNewSession"
                icon="Plus"
              />
            </el-tooltip>
            <el-tooltip content="清空聊天" placement="bottom">
              <el-button
                size="small"
                circle
                @click="handleClearChat"
                icon="Delete"
              />
            </el-tooltip>
            <el-button size="small" circle @click="toggleChat" icon="Close" />
          </div>
        </div>

        <!-- 消息区域 -->
        <div class="chat-messages" ref="messagesContainer">
          <!-- 欢迎消息 -->
          <div v-if="messages.length === 0" class="welcome-message">
            <div class="welcome-icon">👋</div>
            <div class="welcome-text">你好！我是书小智</div>
            <div class="welcome-subtitle">我可以帮你：</div>
            <div class="quick-actions">
              <el-button
                size="small"
                @click="sendQuickMessage('帮我找科幻类的书')"
              >
                搜索图书
              </el-button>
              <el-button
                size="small"
                @click="sendQuickMessage('我的信用分是多少？')"
              >
                查询借阅
              </el-button>
              <el-button
                size="small"
                @click="sendQuickMessage('推荐一些好书给我')"
              >
                推荐图书
              </el-button>
            </div>
          </div>

          <!-- 消息列表 -->
          <div
            v-for="(msg, index) in messages"
            :key="index"
            :class="['message-item', msg.role]"
          >
            <div class="message-avatar">
              <span v-if="msg.role === 'user'">👤</span>
              <span v-else>🤖</span>
            </div>
            <div class="message-content">
              <div class="message-text">{{ msg.content }}</div>
              <div class="message-time">{{ msg.timestamp }}</div>
            </div>
          </div>

          <!-- 加载中 -->
          <div v-if="loading" class="message-item assistant">
            <div class="message-avatar">🤖</div>
            <div class="message-content">
              <div class="typing-indicator">
                <span></span>
                <span></span>
                <span></span>
              </div>
            </div>
          </div>
        </div>

        <!-- 输入区域 -->
        <div class="chat-input">
          <el-input
            v-model="inputText"
            type="textarea"
            :rows="2"
            placeholder="输入你的问题..."
            @keydown.enter.exact="handleSend"
            @keydown.enter.shift.exact.prevent="inputText += '\n'"
            :disabled="loading"
          />
          <div class="input-actions">
            <div class="input-hint">
              <span>按Enter发送，Shift+Enter换行</span>
            </div>
            <el-button
              type="primary"
              @click="handleSend"
              :loading="loading"
              :disabled="!inputText.trim()"
            >
              发送
            </el-button>
          </div>
        </div>
      </div>
    </transition>
  </div>
</template>

<script setup>
import { ref, nextTick, onMounted } from "vue";
import { ElMessage } from "element-plus";
import {
  sendMessage,
  getHistory,
  createNewSession,
  clearSession,
} from "@/api/aiAssistant";

// 响应式数据
const showChat = ref(false);
const messages = ref([]);
const inputText = ref("");
const loading = ref(false);
const sessionId = ref("");
const hasNewMessage = ref(false);
const messagesContainer = ref(null);

// 切换聊天窗口
const toggleChat = () => {
  showChat.value = !showChat.value;
  if (showChat.value) {
    hasNewMessage.value = false;
    // 如果没有会话，创建新会话
    if (!sessionId.value) {
      initNewSession();
    }
  }
};

// 初始化新会话
const initNewSession = async () => {
  try {
    const response = await createNewSession();
    sessionId.value = response.data;
  } catch (error) {
    console.error("创建会话失败", error);
  }
};

// 发送消息
const handleSend = async () => {
  if (!inputText.value.trim() || loading.value) {
    return;
  }

  const userMessage = inputText.value.trim();
  inputText.value = "";

  // 添加用户消息到界面
  messages.value.push({
    role: "user",
    content: userMessage,
    timestamp: getCurrentTime(),
  });

  // 滚动到底部
  scrollToBottom();

  // 调用API
  loading.value = true;
  try {
    const response = await sendMessage({
      message: userMessage,
      sessionId: sessionId.value,
    });

    // 添加AI回复
    messages.value.push({
      role: "assistant",
      content: response.data.message,
      timestamp: getCurrentTime(),
    });

    // 更新sessionId
    if (response.data.sessionId) {
      sessionId.value = response.data.sessionId;
    }

    // 滚动到底部
    scrollToBottom();
  } catch (error) {
    ElMessage.error("发送消息失败，请稍后重试");
    console.error("发送消息失败", error);
  } finally {
    loading.value = false;
  }
};

// 快速发送
const sendQuickMessage = (message) => {
  inputText.value = message;
  handleSend();
};

// 新建会话
const handleNewSession = async () => {
  try {
    await createNewSession();
    messages.value = [];
    sessionId.value = "";
    await initNewSession();
    ElMessage.success("已创建新会话");
  } catch (error) {
    ElMessage.error("创建新会话失败");
  }
};

// 清空聊天
const handleClearChat = async () => {
  try {
    if (sessionId.value) {
      await clearSession(sessionId.value);
    }
    messages.value = [];
    sessionId.value = "";
    await initNewSession();
    ElMessage.success("已清空聊天记录");
  } catch (error) {
    ElMessage.error("清空失败");
  }
};

// 滚动到底部
const scrollToBottom = () => {
  nextTick(() => {
    if (messagesContainer.value) {
      messagesContainer.value.scrollTop = messagesContainer.value.scrollHeight;
    }
  });
};

// 获取当前时间
const getCurrentTime = () => {
  const now = new Date();
  const hours = String(now.getHours()).padStart(2, "0");
  const minutes = String(now.getMinutes()).padStart(2, "0");
  return `${hours}:${minutes}`;
};

// 组件挂载
onMounted(() => {
  // 可以在这里加载历史会话等
});
</script>

<style scoped>
.ai-assistant {
  position: fixed;
  z-index: 9999;
}

/* 悬浮球 */
.floating-ball {
  position: fixed;
  right: 30px;
  bottom: 80px;
  width: 60px;
  height: 60px;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  border-radius: 50%;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 4px 20px rgba(102, 126, 234, 0.4);
  transition: all 0.3s ease;
}

.floating-ball:hover {
  transform: translateY(-5px);
  box-shadow: 0 6px 30px rgba(102, 126, 234, 0.6);
}

.robot-icon {
  font-size: 30px;
  animation: wave 1s ease-in-out infinite;
}

@keyframes wave {
  0%,
  100% {
    transform: rotate(0deg);
  }
  25% {
    transform: rotate(-10deg);
  }
  75% {
    transform: rotate(10deg);
  }
}

.pulse-ring {
  position: absolute;
  width: 100%;
  height: 100%;
  border-radius: 50%;
  border: 2px solid #667eea;
  animation: pulse 2s ease-out infinite;
}

@keyframes pulse {
  0% {
    transform: scale(1);
    opacity: 1;
  }
  100% {
    transform: scale(1.5);
    opacity: 0;
  }
}

/* 聊天窗口 */
.chat-window {
  position: fixed;
  right: 30px;
  bottom: 30px;
  width: 400px;
  height: 600px;
  background: white;
  border-radius: 16px;
  box-shadow: 0 10px 40px rgba(0, 0, 0, 0.2);
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

/* 滑入动画 */
.slide-up-enter-active,
.slide-up-leave-active {
  transition: all 0.3s ease;
}

.slide-up-enter-from {
  transform: translateY(100%);
  opacity: 0;
}

.slide-up-leave-to {
  transform: translateY(100%);
  opacity: 0;
}

/* 头部 */
.chat-header {
  padding: 16px 20px;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  color: white;
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.robot-avatar {
  font-size: 32px;
}

.header-info {
  display: flex;
  flex-direction: column;
}

.header-title {
  font-size: 16px;
  font-weight: 600;
}

.header-subtitle {
  font-size: 12px;
  opacity: 0.9;
}

.header-actions {
  display: flex;
  gap: 8px;
}

/* 消息区域 */
.chat-messages {
  flex: 1;
  overflow-y: auto;
  padding: 20px;
  background: #f5f7fa;
}

/* 欢迎消息 */
.welcome-message {
  text-align: center;
  padding: 40px 20px;
}

.welcome-icon {
  font-size: 48px;
  margin-bottom: 16px;
}

.welcome-text {
  font-size: 20px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 8px;
}

.welcome-subtitle {
  font-size: 14px;
  color: #909399;
  margin-bottom: 20px;
}

.quick-actions {
  display: flex;
  flex-direction: column;
  gap: 10px;
  max-width: 250px;
  margin: 0 auto;
}

/* 消息项 */
.message-item {
  display: flex;
  gap: 12px;
  margin-bottom: 20px;
}

.message-item.user {
  flex-direction: row-reverse;
}

.message-avatar {
  font-size: 24px;
  flex-shrink: 0;
}

.message-content {
  max-width: 70%;
}

.message-text {
  background: white;
  padding: 12px 16px;
  border-radius: 12px;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.06);
  white-space: pre-wrap;
  word-break: break-word;
  line-height: 1.6;
}

.message-item.user .message-text {
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  color: white;
}

.message-time {
  font-size: 11px;
  color: #909399;
  margin-top: 4px;
  padding: 0 4px;
}

/* 输入中动画 */
.typing-indicator {
  display: flex;
  gap: 4px;
  padding: 12px 16px;
  background: white;
  border-radius: 12px;
}

.typing-indicator span {
  width: 8px;
  height: 8px;
  background: #667eea;
  border-radius: 50%;
  animation: typing 1.4s infinite;
}

.typing-indicator span:nth-child(2) {
  animation-delay: 0.2s;
}

.typing-indicator span:nth-child(3) {
  animation-delay: 0.4s;
}

@keyframes typing {
  0%,
  60%,
  100% {
    transform: translateY(0);
  }
  30% {
    transform: translateY(-10px);
  }
}

/* 输入区域 */
.chat-input {
  padding: 16px 20px;
  background: white;
  border-top: 1px solid #e4e7ed;
}

.chat-input :deep(.el-textarea__inner) {
  resize: none;
  border-radius: 8px;
}

.input-actions {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 8px;
}

.input-hint {
  font-size: 12px;
  color: #909399;
}

/* 滚动条样式 */
.chat-messages::-webkit-scrollbar {
  width: 6px;
}

.chat-messages::-webkit-scrollbar-track {
  background: #f1f1f1;
}

.chat-messages::-webkit-scrollbar-thumb {
  background: #c0c4cc;
  border-radius: 3px;
}

.chat-messages::-webkit-scrollbar-thumb:hover {
  background: #909399;
}

/* 响应式 */
@media (max-width: 768px) {
  .chat-window {
    right: 10px;
    bottom: 10px;
    width: calc(100vw - 20px);
    height: calc(100vh - 20px);
  }

  .floating-ball {
    right: 20px;
    bottom: 60px;
  }
}
</style>


