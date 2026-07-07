import fs from 'node:fs'

const FRONTEND = process.env.FRONTEND_URL || 'http://127.0.0.1:5173'
const GATEWAY = process.env.GATEWAY_URL || 'http://127.0.0.1:8080'
const BASE = `${FRONTEND}/api`
const results = []

function record(name, ok, detail = '') {
  results.push({ name, ok, detail })
  console.log(`${ok ? 'PASS' : 'FAIL'} ${name}${detail ? ` - ${detail}` : ''}`)
}

async function waitFor(url, predicate = response => response.ok, timeoutMs = 90000) {
  const deadline = Date.now() + timeoutMs
  while (Date.now() < deadline) {
    try {
      const response = await fetch(url)
      if (await predicate(response)) return
    } catch {}
    await new Promise(resolve => setTimeout(resolve, 1000))
  }
  throw new Error(`Timeout waiting for ${url}`)
}

async function request(method, path, token, body) {
  const headers = {}
  if (token) headers.Authorization = `Bearer ${token}`
  const init = { method, headers }
  if (body !== undefined) {
    headers['Content-Type'] = 'application/json'
    init.body = JSON.stringify(body)
  }
  const response = await fetch(`${BASE}${path}`, init)
  const text = await response.text()
  let json = null
  try {
    json = text ? JSON.parse(text) : null
  } catch {}
  return { status: response.status, json, text }
}

async function rootRequest(url) {
  const response = await fetch(url)
  return { status: response.status, text: await response.text() }
}

async function expect(name, promise, predicate, describe = defaultDescribe) {
  try {
    const result = await promise
    const ok = Boolean(predicate(result))
    record(name, ok, describe(result))
    if (!ok) throw new Error(`${name} failed`)
    return result
  } catch (error) {
    record(name, false, error.message)
    throw error
  }
}

function defaultDescribe(result) {
  if (result.json) return JSON.stringify(result.json).slice(0, 180)
  return String(result.text || '').slice(0, 180)
}

function data(result) {
  return result.json?.data
}

function pageContent(result) {
  return data(result)?.content || []
}

async function login(username) {
  const result = await request('POST', '/auth/login', null, { username, password: '123456' })
  if (result.status !== 200 || result.json?.code !== 200 || !result.json?.data?.token) {
    throw new Error(`Login failed for ${username}: ${result.text}`)
  }
  return result.json.data.token
}

async function main() {
  await waitFor(`${GATEWAY}/actuator/health`)
  await waitFor(`${FRONTEND}/`)
  await expect(
    'frontend runtime mock disabled',
    rootRequest(`${FRONTEND}/src/utils/runtimeMode.ts`),
    result => result.status === 200 &&
      result.text.includes('"VITE_USE_MOCK": "false"') &&
      result.text.includes('"VITE_PUBLIC_FALLBACK": "false"'),
    result => result.text.match(/VITE_USE_MOCK.{0,20}/)?.[0] || 'runtime ok',
  )

  const admin = await login('admin')
  const client = await login('client01')
  const hunter = await login('hunter01')
  const hunter2 = await login('hunter02')
  const jury = await login('jury01')
  const newbie = await login('newbie')
  const pending = await login('pending01')

  await expect('auth/me client', request('GET', '/auth/me', client), r => r.status === 200 && data(r).username === 'client01')
  await expect('users/profile client', request('GET', '/users/profile', client), r => r.status === 200 && data(r).nickname === '星野委托人')
  await expect('users/3 public', request('GET', '/users/3', null), r => r.status === 200 && data(r).nickname === '铃音猎人')
  await expect('certifications/me pending', request('GET', '/certifications/me', pending), r => r.status === 200 && data(r)?.status === 'PENDING')
  await expect('newbie cannot publish', request('POST', '/tasks', newbie, {
    title: '未认证发布测试',
    description: '未认证用户不能发布任务',
    category: 'ERRAND',
    difficulty: 'F',
    bountyAmount: 10,
    bountyType: 'CASH',
  }), r => r.status === 403)

  await expect('tasks public list includes mock seeds', request('GET', '/tasks?size=20', null), r => {
    const ids = pageContent(r).map(item => item.id)
    return r.status === 200 && ids.includes(101) && ids.includes(102) && ids.includes(108)
  })
  await expect('task 101 detail public', request('GET', '/tasks/101', null), r => r.status === 200 && data(r).title.includes('南门咖啡'))
  await expect('task 103 protected when anonymous', request('GET', '/tasks/103', null), r => r.status === 403)
  await expect('task 103 visible to publisher', request('GET', '/tasks/103', client), r => r.status === 200 && data(r).status === 'PENDING_REVIEW')
  await expect('client my published contains seed set', request('GET', '/tasks/my-published?size=20', client), r => {
    const ids = pageContent(r).map(item => item.id)
    return r.status === 200 && [101, 102, 103, 104, 105, 106, 107].every(id => ids.includes(id))
  })
  await expect('hunter accepted tasks contains 104/105/106/107', request('GET', '/tasks/my-accepted?size=20', hunter), r => {
    const ids = pageContent(r).map(item => item.id)
    return r.status === 200 && [104, 105, 106, 107].every(id => ids.includes(id))
  })
  await expect('task 101 applications as publisher', request('GET', '/tasks/101/applications', client), r => r.status === 200 && data(r).some(item => item.id === 201))
  await expect('hunter applications include accepted seeds', request('GET', '/applications/my?size=20', hunter), r => {
    const ids = pageContent(r).map(item => item.id)
    return r.status === 200 && [202, 203, 204, 205].every(id => ids.includes(id))
  })
  await expect('task favorites seed for hunter', request('GET', '/task-favorites?size=20', hunter), r => r.status === 200 && pageContent(r).some(item => item.id === 102))
  await expect('task history seed for client', request('GET', '/task-history?size=20', client), r => r.status === 200 && pageContent(r).some(item => item.id === 107))

  await expect('contract 302 wait confirm', request('GET', '/contracts/302', client), r => r.status === 200 && data(r).status === 'WAIT_CONFIRM')
  await expect('contract 302 evidences include mock image', request('GET', '/contracts/302/evidences', client), r => r.status === 200 && data(r).some(item => item.id === 502))
  await expect('review contract 303 has hunter to publisher', request('GET', '/reviews/contract/303', client), r => r.status === 200 && data(r).hunterToPublisher?.id === 601)
  await expect('hunter leaderboard uses mock names', request('GET', '/hunters/leaderboard', null), r => r.status === 200 && data(r).some(item => item.userId === 3 && item.nickname === '铃音猎人'))
  await expect('hunter 3 credit logs include seed', request('GET', '/hunters/3/credit-logs?size=20', hunter), r => r.status === 200 && pageContent(r).some(item => item.id === 1001))

  await expect('court case 401 visible to client', request('GET', '/court-cases/401', client), r => r.status === 200 && data(r).courtCase.caseTitle === '字幕校对交付范围争议')
  await expect('court vote stats seed', request('GET', '/court-cases/401/votes/stats', client), r => r.status === 200 && data(r).totalVotes === 2)
  await expect('court party cannot vote', request('POST', '/court-cases/401/votes', client, { option: 'SUPPORT_PUBLISHER', reason: 'party blocked' }), r => r.status === 403)
  await expect('court duplicate juror vote blocked', request('POST', '/court-cases/401/votes', jury, { option: 'SUGGEST_SETTLEMENT', reason: 'duplicate' }), r => r.status === 409)
  await expect('court precedents public include mock', request('GET', '/court-precedents?size=20', null), r => r.status === 200 && pageContent(r).some(item => item.id === 1600))

  await expect('messages client include seed application notice', request('GET', '/messages?size=20', client), r => r.status === 200 && pageContent(r).some(item => item.id === 1101))
  await expect('messages unread count client', request('GET', '/messages/unread-count', client), r => r.status === 200 && typeof data(r) === 'number')
  await expect('admin users include pending01', request('GET', '/admin/users?size=20', admin), r => r.status === 200 && pageContent(r).some(item => item.username === 'pending01'))
  await expect('admin certifications include pending mock', request('GET', '/admin/certifications?size=20', admin), r => r.status === 200 && pageContent(r).some(item => item.id === 1305 && item.status === 'PENDING'))
  await expect('admin tasks include blocked mock task', request('GET', '/admin/tasks?size=20', admin), r => r.status === 200 && pageContent(r).some(item => item.id === 109 && item.safetyStatus === 'BLOCKED'))
  await expect('admin audit logs include mock audit', request('GET', '/admin/audit-logs?size=20', admin), r => r.status === 200 && pageContent(r).some(item => item.id === 1202))
  await expect('admin ops config mock values', request('GET', '/admin/ops-config', admin), r => r.status === 200 && data(r).juryMinReputation === 750)

  const unique = Date.now()
  const createdTask = await expect('flow create task', request('POST', '/tasks', client, {
    title: `联调跑腿任务 ${unique}`,
    description: '真实前后端联调创建的任务，用于验证发布、审核、申请、契约、履约和评价。',
    category: 'ERRAND',
    difficulty: 'F',
    bountyAmount: 25,
    bountyType: 'CASH',
    location: '图书馆',
    deadline: new Date(Date.now() + 86400000).toISOString(),
    completionStandard: '送达并确认。',
    evidenceRequirement: '文字说明即可。',
  }), r => r.status === 200 && data(r).status === 'PENDING_REVIEW', r => `task=${data(r)?.id}`)
  const taskId = data(createdTask).id

  await expect('flow admin approve task', request('PUT', `/admin/tasks/${taskId}/review`, admin, { approved: true, comment: '联调审核通过' }), r => r.status === 200 && data(r).status === 'PUBLISHED')
  const app = await expect('flow hunter apply task', request('POST', `/tasks/${taskId}/applications`, hunter2, {
    applyMessage: '我可以马上处理。',
    expectedFinishTime: new Date(Date.now() + 7200000).toISOString(),
  }), r => r.status === 200 && data(r).status === 'APPLIED', r => `application=${data(r)?.id}`)
  const appId = data(app).id
  const contract = await expect('flow client accept application', request('PUT', `/applications/${appId}/accept`, client), r => r.status === 200 && data(r).status === 'IN_PROGRESS', r => `contract=${data(r)?.id}`)
  const contractId = data(contract).id
  await expect('flow hunter submit evidence', request('POST', `/contracts/${contractId}/evidences`, hunter2, { type: 'TEXT', content: '已完成并送达。' }), r => r.status === 200 && data(r).contractId === contractId)
  await expect('flow hunter submit completion', request('PUT', `/contracts/${contractId}/submit-completion`, hunter2), r => r.status === 200 && data(r).status === 'WAIT_CONFIRM')
  await expect('flow client confirm completion', request('PUT', `/contracts/${contractId}/confirm-completion`, client), r => r.status === 200 && data(r).status === 'COMPLETED')
  await expect('flow client review hunter', request('POST', '/reviews', client, { contractId, rating: 5, tags: ['准时'], content: '联调评价：完成顺利。' }), r => r.status === 200 && data(r).rating === 5)
  await expect('flow review query by contract', request('GET', `/reviews/contract/${contractId}`, client), r => r.status === 200 && data(r).publisherToHunter?.rating === 5)

  await expect('gateway blocks internal path', rootRequest(`${GATEWAY}/internal/contracts/302/brief`), r => r.status === 403)
  await expect('gateway blocks api internal path', rootRequest(`${GATEWAY}/api/internal/contracts/302/brief`), r => r.status === 403)

  const failed = results.filter(result => !result.ok)
  const summary = {
    total: results.length,
    passed: results.length - failed.length,
    failed: failed.length,
    failedNames: failed.map(result => result.name),
    skipped: ['AI APIs'],
  }
  fs.writeFileSync(
    new URL('./integration-real-no-ai-result.json', import.meta.url),
    JSON.stringify({ summary, results }, null, 2),
  )
  console.log(`SUMMARY ${summary.passed}/${summary.total} passed; skipped: AI APIs`)
  if (failed.length) process.exit(1)
}

main().catch(error => {
  console.error(error)
  process.exit(1)
})
