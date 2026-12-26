import { useEffect, useState } from 'react'
import { api, clearSession, readSession, saveSession } from './api.js'
import './App.css'

const TERMINAL = ['COMPLETED', 'REJECTED', 'FAILED', 'CANCELLED']

export default function App() {
  const session = readSession()
  const [token, setToken] = useState(session.token)
  const [displayName, setDisplayName] = useState(session.displayName)
  const [username, setUsername] = useState('demo')
  const [password, setPassword] = useState('demo123')
  const [loginError, setLoginError] = useState('')
  const [repositories, setRepositories] = useState([])
  const [repositoryId, setRepositoryId] = useState('')
  const [title, setTitle] = useState('给事项列表增加筛选')
  const [rawRequest, setRawRequest] = useState('给示例事项列表增加按状态筛选')
  const [submitError, setSubmitError] = useState('')
  const [requests, setRequests] = useState([])
  const [requestId, setRequestId] = useState('')
  const [detail, setDetail] = useState(null)
  const [planText, setPlanText] = useState('暂无计划')
  const [artifacts, setArtifacts] = useState([])
  const [diffText, setDiffText] = useState('暂无代码改动')
  const [auditText, setAuditText] = useState('暂无审计')
  const [replyAnswer, setReplyAnswer] = useState('')
  const [confirmComment, setConfirmComment] = useState('')
  const [editedContent, setEditedContent] = useState('')

  const loggedIn = Boolean(token)

  useEffect(() => {
    if (!loggedIn) {
      return
    }
    loadWorkspace().catch(() => logout())
    // 登录态变化时重新加载仓库和请求列表。
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [loggedIn])

  useEffect(() => {
    if (!requestId) {
      return undefined
    }
    let cancelled = false
    async function poll() {
      const current = await refreshDetail(requestId)
      if (!cancelled && current && !TERMINAL.includes(current.status)) {
        timer = window.setTimeout(poll, 1500)
      }
    }
    let timer = window.setTimeout(poll, 0)
    return () => {
      cancelled = true
      window.clearTimeout(timer)
    }
  }, [requestId])

  async function loadWorkspace() {
    const repoList = await api('/api/v1/repositories')
    setRepositories(repoList)
    if (repoList[0] && !repositoryId) {
      setRepositoryId(repoList[0].id)
    }
    await loadRequests()
  }

  async function loadRequests() {
    const list = await api('/api/v1/requests')
    setRequests(list)
  }

  async function login(event) {
    event.preventDefault()
    setLoginError('')
    try {
      const body = await api('/api/v1/auth/login', {
        method: 'POST',
        body: JSON.stringify({ username, password }),
      })
      saveSession(body.token, body.displayName)
      setToken(body.token)
      setDisplayName(body.displayName)
    } catch (ex) {
      setLoginError(ex.message)
    }
  }

  async function logout() {
    try {
      await api('/api/v1/auth/logout', { method: 'POST' })
    } catch {
      // 退出失败时也清掉本地令牌，避免卡在旧会话。
    }
    clearSession()
    setToken('')
    setDisplayName('')
    setRequestId('')
    setDetail(null)
    setRequests([])
  }

  async function submitRequest(event) {
    event.preventDefault()
    setSubmitError('')
    try {
      const created = await api('/api/v1/requests', {
        method: 'POST',
        body: JSON.stringify({ repositoryId, title, rawRequest }),
      })
      await loadRequests()
      setRequestId(created.id)
    } catch (ex) {
      setSubmitError(ex.message)
    }
  }

  async function refreshDetail(id) {
    const current = await api('/api/v1/requests/' + id)
    setDetail(current)
    await loadRequests()
    await loadPlan(id)
    await loadArtifacts(id)
    await loadDiff(id)
    await loadAudit(id)
    return current
  }

  async function loadPlan(id) {
    try {
      const plan = await api('/api/v1/requests/' + id + '/plan')
      const tasks = (plan.tasks || [])
        .map((task) => task.sortNo + '. ' + task.role + ' ' + task.title + ' [' + task.status + ']')
        .join('\n')
      setPlanText((plan.summary || '') + '\n' + tasks)
    } catch {
      setPlanText('暂无计划')
    }
  }

  async function loadArtifacts(id) {
    const list = await api('/api/v1/requests/' + id + '/artifacts')
    setArtifacts(list)
  }

  async function loadDiff(id) {
    try {
      const body = await api('/api/v1/requests/' + id + '/diff')
      setDiffText(body.diff || '暂无代码改动')
    } catch {
      setDiffText('暂无代码改动')
    }
  }

  async function loadAudit(id) {
    const logs = await api('/api/v1/requests/' + id + '/audit')
    setAuditText(
      logs.map((log) => log.createdAt + ' ' + log.action + ' ' + (log.detailJson || '')).join('\n') || '暂无审计',
    )
  }

  async function cancelRequest() {
    await api('/api/v1/requests/' + requestId + '/cancel', { method: 'POST' })
    await refreshDetail(requestId)
  }

  async function replyRequest() {
    await api('/api/v1/requests/' + requestId + '/reply', {
      method: 'POST',
      body: JSON.stringify({ answer: replyAnswer }),
    })
    await refreshDetail(requestId)
  }

  async function confirmRequest() {
    await api('/api/v1/requests/' + requestId + '/confirm', {
      method: 'POST',
      body: JSON.stringify({ comment: confirmComment, editedContentMd: editedContent }),
    })
    await refreshDetail(requestId)
  }

  async function rejectRequest() {
    await api('/api/v1/requests/' + requestId + '/reject-confirm', {
      method: 'POST',
      body: JSON.stringify({ comment: confirmComment || '方案需要调整' }),
    })
    await refreshDetail(requestId)
  }

  const actions = detail?.availableActions || []

  return (
    <div className="page">
      <header>
        <h1>研发小队处理台</h1>
        <div className="header-actions">
          <span className="muted">{loggedIn ? displayName : ''}</span>
          <a href="/sample/item-list" target="_blank" rel="noreferrer">示例事项列表</a>
          {loggedIn ? <button className="secondary" onClick={logout}>退出</button> : null}
        </div>
      </header>
      <main>
        <aside>
          {!loggedIn ? (
            <form onSubmit={login}>
              <h2>登录</h2>
              <p className="muted">演示账号 demo / demo123</p>
              <label htmlFor="username">账号</label>
              <input id="username" value={username} onChange={(event) => setUsername(event.target.value)} />
              <label htmlFor="password">密码</label>
              <input id="password" type="password" value={password} onChange={(event) => setPassword(event.target.value)} />
              <button type="submit">登录</button>
              <p className="error">{loginError}</p>
            </form>
          ) : (
            <>
              <form onSubmit={submitRequest}>
                <h2>提交请求</h2>
                <label htmlFor="repositoryId">目标仓库</label>
                <select id="repositoryId" value={repositoryId} onChange={(event) => setRepositoryId(event.target.value)}>
                  {repositories.map((repository) => (
                    <option key={repository.id} value={repository.id}>{repository.name}</option>
                  ))}
                </select>
                <label htmlFor="title">标题</label>
                <input id="title" value={title} onChange={(event) => setTitle(event.target.value)} />
                <label htmlFor="rawRequest">需求说明</label>
                <textarea id="rawRequest" value={rawRequest} onChange={(event) => setRawRequest(event.target.value)} />
                <button type="submit">提交</button>
                <p className="error">{submitError}</p>
              </form>
              <h2>我的请求</h2>
              {requests.map((request) => (
                <button
                  key={request.id}
                  type="button"
                  className={'request-item' + (request.id === requestId ? ' active' : '')}
                  onClick={() => setRequestId(request.id)}
                >
                  <strong>{request.title}</strong>
                  <div className="muted">{request.status}</div>
                </button>
              ))}
            </>
          )}
        </aside>
        <section>
          {!detail ? (
            <div className="muted">登录后选择或提交一条研发请求。</div>
          ) : (
            <>
              <h2>{detail.title}</h2>
              <p>
                状态：<span className="status">{detail.status}</span>
                测试：<span className="status">{detail.testStatus || '尚未执行'}</span>
              </p>
              <p className="muted">{detail.workBranch ? '工作分支 ' + detail.workBranch : '尚未创建工作分支'}</p>
              <p>{detail.rawRequest}</p>
              {detail.directAnswer ? <pre>{detail.directAnswer}</pre> : null}
              <div className="action-bar">
                {actions.includes('CANCEL') ? <button className="secondary" onClick={cancelRequest}>取消请求</button> : null}
              </div>
              {actions.includes('REPLY') ? (
                <div>
                  <label htmlFor="replyAnswer">补充回答</label>
                  <textarea id="replyAnswer" value={replyAnswer} onChange={(event) => setReplyAnswer(event.target.value)} />
                  <button onClick={replyRequest}>提交补充</button>
                </div>
              ) : null}
              {actions.includes('CONFIRM') ? (
                <div>
                  <label htmlFor="confirmComment">确认说明</label>
                  <textarea id="confirmComment" value={confirmComment} onChange={(event) => setConfirmComment(event.target.value)} />
                  <label htmlFor="editedContent">改稿正文，可空</label>
                  <textarea id="editedContent" value={editedContent} onChange={(event) => setEditedContent(event.target.value)} />
                  <button onClick={confirmRequest}>确认方案</button>
                  <button className="danger" onClick={rejectRequest}>退回方案</button>
                </div>
              ) : null}
              <h3>当前计划</h3>
              <pre>{planText}</pre>
              <h3>产物</h3>
              {artifacts.length === 0 ? <p className="muted">暂无产物</p> : artifacts.map((artifact) => (
                <div key={artifact.id}>
                  <h4>{artifact.title} · {artifact.artifactType} · {artifact.status}</h4>
                  <pre>{artifact.contentMd || ''}</pre>
                </div>
              ))}
              <h3>变更说明 / Diff</h3>
              <pre>{diffText}</pre>
              <h3>审计</h3>
              <pre>{auditText}</pre>
            </>
          )}
        </section>
      </main>
    </div>
  )
}
