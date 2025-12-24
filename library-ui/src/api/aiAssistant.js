import request from '@/utils/request'
import axios from 'axios'

// 发送消息
export function sendMessage(data) {
  return request({
    url: '/ai-assistant/chat',
    method: 'post',
    data
  })
}

// 管理员触发：一次性运行 AI 推荐导入（直接使用 axios，绕过全局响应拦截器以便处理 202 Accepted）
export function runAiRecommendation() {
  // 使用相对路径，开发环境下 vite 会通过 proxy 转发 /api
  return axios.post('/api/admin/ai/recommend/run');
}

// 获取会话历史
export function getHistory(sessionId) {
  return request({
    url: `/ai-assistant/history/${sessionId}`,
    method: 'get'
  })
}

// 创建新会话
export function createNewSession() {
  return request({
    url: '/ai-assistant/session/new',
    method: 'post'
  })
}

// 清除会话
export function clearSession(sessionId) {
  return request({
    url: `/ai-assistant/session/${sessionId}`,
    method: 'delete'
  })
}


