// 后端按 GMT+8 解析日期，避免浏览器所在时区改变校验结果。
export const validDateRule = {
  trigger: 'change',
  validator(_rule, value, callback) {
    const expiresAt = value && Date.parse(value.replace(' ', 'T') + '+08:00')
    if (!(expiresAt > Date.now())) {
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
