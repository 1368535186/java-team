const TOKEN_KEY = 'myagent.token'
const NAME_KEY = 'myagent.displayName'

export function readSession() {
  return {
    token: localStorage.getItem(TOKEN_KEY) || '',
    displayName: localStorage.getItem(NAME_KEY) || '',
  }
}

export function saveSession(token, displayName) {
  localStorage.setItem(TOKEN_KEY, token)
  localStorage.setItem(NAME_KEY, displayName)
}

export function clearSession() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(NAME_KEY)
}

export async function api(path, options = {}) {
  const session = readSession()
  const headers = {
    'Content-Type': 'application/json',
    ...(options.headers || {}),
  }
  if (session.token) {
    headers.Authorization = 'Bearer ' + session.token
  }
  const response = await fetch(path, { ...options, headers })
  const text = await response.text()
  let body = null
  try {
    body = text ? JSON.parse(text) : null
  } catch {
    body = text
  }
  if (!response.ok) {
    const message = body && body.message ? body.message : (typeof body === 'string' && body ? body : '请求失败')
    throw new Error(message)
  }
  return body
}
