const realm = 'uce-day-hospital'
const patientRole = 'PATIENT'
const roleNames = [patientRole, 'PROFESSIONAL', 'ADMIN']
const baseUrl = process.env.KEYCLOAK_URL ?? `http://localhost:${process.env.KEYCLOAK_PORT ?? 8081}`

const demoUsers = [
  { email: 'sofia.student@uce-demo.test', firstName: 'Sofía', lastName: 'Estudiante', role: 'PATIENT' },
  { email: 'andrea.salazar@uce-demo.test', firstName: 'Andrea', lastName: 'Salazar', role: 'PROFESSIONAL' },
  { email: 'admin.demo@uce-demo.test', firstName: 'Admin', lastName: 'Demo', role: 'ADMIN' },
]

function requiredEnv(name) {
  const value = process.env[name]
  if (!value) {
    console.error(`Set ${name} before running this script.`)
    process.exit(1)
  }
  return value
}

async function call(path, token, { method = 'GET', body } = {}) {
  const response = await fetch(`${baseUrl}${path}`, {
    method,
    headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' },
    body: body && JSON.stringify(body),
  })
  if (!response.ok) {
    throw new Error(`${method} ${path} answered ${response.status}`)
  }
  return response.status === 204 || method !== 'GET' ? null : response.json()
}

async function adminToken() {
  const response = await fetch(`${baseUrl}/realms/master/protocol/openid-connect/token`, {
    method: 'POST',
    body: new URLSearchParams({
      client_id: 'admin-cli',
      grant_type: 'password',
      username: requiredEnv('KEYCLOAK_ADMIN'),
      password: requiredEnv('KEYCLOAK_ADMIN_PASSWORD'),
    }),
  })
  if (!response.ok) {
    throw new Error(`The admin sign-in answered ${response.status}`)
  }
  return (await response.json()).access_token
}

async function findUserId(token, email) {
  const users = await call(`/admin/realms/${realm}/users?username=${encodeURIComponent(email)}&exact=true`, token)
  return users[0]?.id
}

function findRole(token, name) {
  return call(`/admin/realms/${realm}/roles/${name}`, token)
}

async function ensureUser(token, user, password) {
  const profile = {
    username: user.email,
    email: user.email,
    firstName: user.firstName,
    lastName: user.lastName,
    enabled: true,
    emailVerified: true,
  }
  let id = await findUserId(token, user.email)
  if (id) {
    await call(`/admin/realms/${realm}/users/${id}`, token, { method: 'PUT', body: profile })
  } else {
    await call(`/admin/realms/${realm}/users`, token, { method: 'POST', body: profile })
    id = await findUserId(token, user.email)
  }
  await call(`/admin/realms/${realm}/users/${id}/reset-password`, token, {
    method: 'PUT',
    body: { type: 'password', value: password, temporary: false },
  })
  const mappings = `/admin/realms/${realm}/users/${id}/role-mappings/realm`
  const unwanted = roleNames.filter((name) => name !== user.role)
  if (user.role !== patientRole) {
    unwanted.push(`default-roles-${realm}`)
  }
  await call(mappings, token, { method: 'POST', body: [await findRole(token, user.role)] })
  await call(mappings, token, {
    method: 'DELETE',
    body: await Promise.all(unwanted.map((name) => findRole(token, name))),
  })
}

const password = requiredEnv('DEMO_USER_PASSWORD')
const token = await adminToken()
for (const user of demoUsers) {
  await ensureUser(token, user, password)
  console.log(`${user.role.padEnd(12)} ${user.email}`)
}
