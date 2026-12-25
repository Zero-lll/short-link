import test from 'node:test'
import assert from 'node:assert/strict'
import { expiryStatus, expiresAt } from '../src/features/expiry/status.mjs'

const link = { validDateType: 1, validDate: '2027-01-02 08:00:00' }
const end = Date.UTC(2027, 0, 2)
test('北京时间与 UTC 的换算不依赖客户端时区', () => {
  assert.equal(expiresAt(link.validDate), end)
})
test('到期瞬间和到期后的状态', () => {
  assert.equal(expiryStatus(link, end), 'expired')
  assert.equal(expiryStatus(link, end + 1), 'expired')
})
test('24 小时提醒包含边界', () => {
  assert.equal(expiryStatus(link, end - 1), 'soon')
  assert.equal(expiryStatus(link, end - 86400000), 'soon')
  assert.equal(expiryStatus(link, end - 86400001), 'active')
})
test('只有明确标记永久且没有日期时才显示永久', () => {
  assert.equal(expiryStatus({ validDateType: 0, validDate: null }, end), 'permanent')
  for (const row of [{}, { validDateType: 1 }, { ...link, validDate: 'bad' }, { ...link, validDateType: 0 }]) {
    assert.equal(expiryStatus(row, end), 'unknown')
  }
})
