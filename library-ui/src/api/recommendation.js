import request from '@/utils/request'

export function getRecommendations(userId, context = 'home', limit = 6) {
  return request({
    url: `/recommendations/${userId}`,
    method: 'get',
    params: { context, limit }
  })
}
