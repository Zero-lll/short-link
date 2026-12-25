import { expiresAt } from './status.mjs'

export const validDateRule = {
  trigger: 'change',
  validator(_rule, value, callback) {
    if (!(expiresAt(value) > Date.now())) {
      return callback(new Error('请选择未来的失效时间'))
    }
    callback()
  }
}

export const disabledDate = (date) => {
  const today = new Date()
  today.setHours(0, 0, 0, 0)
  return date < today
}
