export function expiresAt(value) {
  if (typeof value !== 'string' || !value) return NaN
  // 接口序列化格式为 yyyy-MM-dd HH:mm:ss，时区固定 GMT+8。
  return Date.parse(value.replace(' ', 'T') + '+08:00')
}

export function expiryStatus({ validDateType, validDate }, now) {
  if (validDateType === 0 && !validDate) return 'permanent'
  const remaining = expiresAt(validDate) - now
  if (validDateType !== 1 || !Number.isFinite(remaining)) return 'unknown'
  if (remaining <= 0) return 'expired'
  return remaining <= 86400000 ? 'soon' : 'active'
}
