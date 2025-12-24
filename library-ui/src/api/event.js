import request from '@/utils/request'

export function sendEvent(data) {
  return request({
    url: '/events',
    method: 'post',
    data
  })
}
