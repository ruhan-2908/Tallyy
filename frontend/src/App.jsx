import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import './App.css'

const API_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080'
const SESSION_KEY = 'tallyy.session'
const SESSION_EXPIRED_EVENT = 'tallyy:session-expired'
const CASHIER_MAX_DISCOUNT_PERCENT = 10
const ROLE_HOME_PATHS = {
  ROLE_ADMIN: '/admin',
  ROLE_STORE_ADMIN: '/store',
  ROLE_STORE_MANAGER: '/store',
  ROLE_BRANCH_MANAGER: '/branch',
  ROLE_BRANCH_CASHIER: '/cashier',
}
const ROLE_NAV_ITEMS = {
  ROLE_ADMIN: [
    { id: 'overview', label: 'Overview', icon: 'grid' },
    { id: 'stores', label: 'Stores', icon: 'box' },
    { id: 'pending', label: 'Pending requests', icon: 'clock' },
    { id: 'settings', label: 'Settings', icon: 'spark' },
  ],
  ROLE_STORE_ADMIN: [
    { id: 'overview', label: 'Overview', icon: 'grid' },
    { id: 'pos', label: 'Point of sale', icon: 'bag' },
    { id: 'branches', label: 'Branches', icon: 'layers' },
    { id: 'products', label: 'Products', icon: 'box' },
    { id: 'inventory', label: 'Inventory', icon: 'layers' },
    { id: 'orders', label: 'Orders', icon: 'receipt' },
    { id: 'refunds', label: 'Refunds', icon: 'refresh' },
    { id: 'reports', label: 'Reports', icon: 'chart' },
    { id: 'shift-reports', label: 'Shift reports', icon: 'clock' },
    { id: 'employees', label: 'Employees', icon: 'people' },
    { id: 'customers', label: 'Customers', icon: 'people' },
    { id: 'settings', label: 'Settings', icon: 'spark' },
  ],
  ROLE_STORE_MANAGER: [
    { id: 'overview', label: 'Overview', icon: 'grid' },
    { id: 'pos', label: 'Point of sale', icon: 'bag' },
    { id: 'branches', label: 'Branches', icon: 'layers' },
    { id: 'products', label: 'Products', icon: 'box' },
    { id: 'inventory', label: 'Inventory', icon: 'layers' },
    { id: 'orders', label: 'Orders', icon: 'receipt' },
    { id: 'refunds', label: 'Refunds', icon: 'refresh' },
    { id: 'reports', label: 'Reports', icon: 'chart' },
    { id: 'shift-reports', label: 'Shift reports', icon: 'clock' },
    { id: 'employees', label: 'Employees', icon: 'people' },
    { id: 'customers', label: 'Customers', icon: 'people' },
    { id: 'settings', label: 'Settings', icon: 'spark' },
  ],
  ROLE_BRANCH_MANAGER: [
    { id: 'overview', label: 'Overview', icon: 'grid' },
    { id: 'pos', label: 'Point of sale', icon: 'bag' },
    { id: 'inventory', label: 'Inventory', icon: 'layers' },
    { id: 'orders', label: 'Orders', icon: 'receipt' },
    { id: 'refunds', label: 'Refunds', icon: 'refresh' },
    { id: 'reports', label: 'Reports', icon: 'chart' },
    { id: 'shift-reports', label: 'Shift reports', icon: 'clock' },
    { id: 'employees', label: 'Employees', icon: 'people' },
    { id: 'customers', label: 'Customers', icon: 'people' },
    { id: 'settings', label: 'Settings', icon: 'spark' },
  ],
  ROLE_BRANCH_CASHIER: [
    { id: 'pos', label: 'Point of sale', icon: 'bag' },
    { id: 'orders', label: 'Orders', icon: 'receipt' },
    { id: 'customers', label: 'Customers', icon: 'people' },
    { id: 'shift', label: 'Shift summary', icon: 'clock' },
    { id: 'settings', label: 'Settings', icon: 'spark' },
  ],
}

function defaultScreenForRole(role) {
  return role === 'ROLE_BRANCH_CASHIER' ? 'pos' : 'overview'
}

function getStoredSession() {
  try {
    const stored = JSON.parse(localStorage.getItem(SESSION_KEY))
    return stored?.token ? stored : null
  } catch {
    return null
  }
}

async function apiRequest(path, { token, ...options } = {}) {
  const headers = new Headers(options.headers || {})
  if (options.body && !(options.body instanceof FormData)) {
    headers.set('Content-Type', 'application/json')
  }
  if (token) headers.set('Authorization', `Bearer ${token}`)

  let response
  try {
    response = await fetch(`${API_URL}${path}`, { ...options, headers })
  } catch {
    throw new Error(`Could not connect to the backend at ${API_URL}. Start the backend and try again.`)
  }

  const contentType = response.headers.get('content-type') || ''
  const body = contentType.includes('application/json')
    ? await response.json()
    : await response.text()

  if (!response.ok) {
    if (response.status === 401 && token) {
      localStorage.removeItem(SESSION_KEY)
      window.dispatchEvent(new Event(SESSION_EXPIRED_EVENT))
    }
    const message = typeof body === 'string'
      ? body
      : body?.message || body?.error || `Request failed (${response.status})`
    const error = new Error(message)
    error.status = response.status
    throw error
  }
  return body
}

function Icon({ name, size = 18 }) {
  const common = {
    width: size,
    height: size,
    viewBox: '0 0 24 24',
    fill: 'none',
    stroke: 'currentColor',
    strokeWidth: 1.8,
    strokeLinecap: 'round',
    strokeLinejoin: 'round',
    'aria-hidden': true,
  }
  const paths = {
    grid: <><rect x="3" y="3" width="7" height="7" rx="1.5" /><rect x="14" y="3" width="7" height="7" rx="1.5" /><rect x="3" y="14" width="7" height="7" rx="1.5" /><rect x="14" y="14" width="7" height="7" rx="1.5" /></>,
    bag: <><path d="M5 8h14l1 13H4L5 8Z" /><path d="M9 9V6a3 3 0 0 1 6 0v3" /></>,
    box: <><path d="m12 3 9 5-9 5-9-5 9-5Z" /><path d="m3 8 9 5 9-5M3 8v9l9 5 9-5V8M12 13v9" /></>,
    layers: <><path d="m12 3 9 5-9 5-9-5 9-5Z" /><path d="m3 12 9 5 9-5M3 16l9 5 9-5" /></>,
    receipt: <><path d="M5 3h14v18l-3-2-4 2-4-2-3 2V3Z" /><path d="M9 8h6M9 12h6M9 16h3" /></>,
    wallet: <><rect x="3" y="5" width="18" height="15" rx="2" /><path d="M3 9h18M16 15h2" /></>,
    chart: <><path d="M4 19V5M4 19h17" /><path d="m7 15 4-4 3 2 5-6" /></>,
    refresh: <><path d="M20 7v5h-5M4 17v-5h5" /><path d="M5.5 9A7 7 0 0 1 18 6l2 2M4 16l2 2a7 7 0 0 0 12.5-3" /></>,
    download: <><path d="M12 3v12m0 0 4-4m-4 4-4-4" /><path d="M5 17v3h14v-3" /></>,
    key: <><circle cx="8" cy="15" r="4" /><path d="m11 12 9-9m-3 3 3 3m-6 0 3 3" /></>,
    people: <><path d="M16 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2" /><circle cx="10" cy="7" r="4" /><path d="M20 21v-2a4 4 0 0 0-3-3.87M16 3.13a4 4 0 0 1 0 7.75" /></>,
    search: <><circle cx="11" cy="11" r="7" /><path d="m20 20-4-4" /></>,
    plus: <><path d="M12 5v14M5 12h14" /></>,
    arrow: <><path d="M5 12h14M13 6l6 6-6 6" /></>,
    chevron: <path d="m7 10 5 5 5-5" />,
    logout: <><path d="M10 17l5-5-5-5M15 12H3" /><path d="M12 3h6a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-6" /></>,
    close: <><path d="m18 6-12 12M6 6l12 12" /></>,
    trash: <><path d="M3 6h18M8 6V4h8v2m3 0-1 14H6L5 6m4 4v6m6-6v6" /></>,
    edit: <><path d="m15 5 4 4M4 20l4-.8L19 8a2.1 2.1 0 0 0-3-3L5 16l-1 4Z" /></>,
    clock: <><circle cx="12" cy="12" r="9" /><path d="M12 7v5l3 2" /></>,
    check: <path d="m5 12 4 4L19 6" />,
    menu: <><path d="M4 6h16M4 12h16M4 18h16" /></>,
    spark: <><path d="m12 3 1.8 5.2L19 10l-5.2 1.8L12 17l-1.8-5.2L5 10l5.2-1.8L12 3Z" /><path d="m19 15 .8 2.2L22 18l-2.2.8L19 21l-.8-2.2L16 18l2.2-.8L19 15Z" /></>,
  }
  return <svg {...common}>{paths[name] || paths.spark}</svg>
}

function formatMoney(value) {
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    maximumFractionDigits: 2,
  }).format(Number(value) || 0)
}

function formatDate(value) {
  if (!value) return '—'
  const date = new Date(value)
  return Number.isNaN(date.getTime())
    ? '—'
    : new Intl.DateTimeFormat('en-IN', { dateStyle: 'medium', timeStyle: 'short' }).format(date)
}

function buildSalesTrendData(orders, referenceDate, period) {
  const today = new Date(referenceDate)
  let intervals
  if (period === 'weekly') {
    const currentWeek = new Date(today)
    currentWeek.setHours(0, 0, 0, 0)
    currentWeek.setDate(currentWeek.getDate() - ((currentWeek.getDay() + 6) % 7))
    intervals = Array.from({ length: 7 }, (_, index) => {
      const start = new Date(currentWeek)
      start.setDate(start.getDate() - (6 - index) * 7)
      return { date: start, end: new Date(start.getFullYear(), start.getMonth(), start.getDate() + 7) }
    })
  } else if (period === 'monthly') {
    intervals = Array.from({ length: 6 }, (_, index) => {
      const date = new Date(today.getFullYear(), today.getMonth() - (5 - index), 1)
      return { date, end: new Date(date.getFullYear(), date.getMonth() + 1, 1) }
    })
  } else {
    intervals = Array.from({ length: 7 }, (_, index) => {
      const date = new Date(today)
      date.setHours(0, 0, 0, 0)
      date.setDate(today.getDate() - (6 - index))
      return { date, end: new Date(date.getFullYear(), date.getMonth(), date.getDate() + 1) }
    })
  }
  return intervals.map(({ date, end }) => {
    const matchingOrders = orders.filter((order) => {
      const createdAt = new Date(order.createdAt)
      return createdAt >= date && createdAt < end
    })
    return {
      date,
      label: period === 'monthly'
        ? new Intl.DateTimeFormat('en-IN', { month: 'short' }).format(date)
        : period === 'weekly'
          ? new Intl.DateTimeFormat('en-IN', { day: 'numeric', month: 'short' }).format(date)
          : new Intl.DateTimeFormat('en-IN', { weekday: 'short' }).format(date),
      total: matchingOrders.reduce((sum, order) => sum + Number(order.totalAmount || 0), 0),
      count: matchingOrders.length,
    }
  })
}

function downloadCsv(filename, headers, rows) {
  const cell = (value) => {
    const text = String(value ?? '')
    const safeText = /^[=+\-@]/.test(text) ? `'${text}` : text
    return `"${safeText.replaceAll('"', '""')}"`
  }
  const csv = [headers, ...rows].map((row) => row.map(cell).join(',')).join('\r\n')
  const url = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }))
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  link.click()
  URL.revokeObjectURL(url)
}

function AuthScreen({ onAuthenticated }) {
  const [mode, setMode] = useState('login')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  async function submit(event) {
    event.preventDefault()
    setBusy(true)
    setError('')
    const form = new FormData(event.currentTarget)
    const payload = {
      email: form.get('email').trim(),
      password: form.get('password'),
    }
    if (mode === 'signup') {
      payload.fullName = form.get('fullName').trim()
      payload.phone = form.get('phone').trim()
      payload.role = 'ROLE_STORE_ADMIN'
    }
    try {
      const result = await apiRequest(`/auth/${mode === 'signup' ? 'signup' : 'login'}`, {
        method: 'POST',
        body: JSON.stringify(payload),
      })
      if (!result?.jwt) throw new Error('The server did not return an authentication token.')
      onAuthenticated({ token: result.jwt, user: result.userDto })
    } catch (requestError) {
      setError(requestError.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <main className="auth-page">
      <section className="auth-art">
        <div className="brand brand-light"><span className="brand-mark">t</span><span>Tallyy</span></div>
        <div className="auth-art-copy">
          <div className="eyebrow"><span className="eyebrow-dot" /> RETAIL, IN GOOD ORDER</div>
          <h1>Make every<br />sale <span>count.</span></h1>
          <p>One calm place to run your store, keep stock in check, and serve customers better.</p>
        </div>
        <div className="art-dashboard" aria-hidden="true">
          <div className="art-card art-card-main">
            <div className="art-card-head"><span>Today&apos;s sales</span><span className="art-live">LIVE</span></div>
            <strong>₹24,680</strong>
            <div className="art-chart"><i /><i /><i /><i /><i /><i /><i /><i /><i /><i /><i /><i /></div>
          </div>
          <div className="art-card art-card-side"><span className="art-mini-icon"><Icon name="box" size={16} /></span><span><b>Stock in sync</b><small>Across every branch</small></span><span className="art-status" /></div>
        </div>
        <div className="auth-art-footer"><span>BUILT FOR YOUR NEXT CHAPTER</span><span>01 — 03</span></div>
      </section>
      <section className="auth-panel">
        <div className="auth-panel-inner">
          <div className="auth-mobile-brand brand"><span className="brand-mark">t</span><span>Tallyy</span></div>
          <div className="auth-heading">
            <span className="section-kicker">{mode === 'login' ? 'WELCOME BACK' : 'GET STARTED'}</span>
            <h2>{mode === 'login' ? 'Sign in to your store' : 'Create your workspace'}</h2>
            <p>{mode === 'login' ? 'Your business is right where you left it.' : 'Set up your store and start selling with confidence.'}</p>
          </div>
          <form className="form-stack" onSubmit={submit}>
            {mode === 'signup' && <>
              <label>Full name<input name="fullName" autoComplete="name" placeholder="Your name" required /></label>
              <label>Phone<input name="phone" type="tel" autoComplete="tel" placeholder="+91 98765 43210" required /></label>
            </>}
            <label>Email address<input name="email" type="email" autoComplete="email" placeholder="you@yourstore.com" required /></label>
            <label>Password<input name="password" type="password" autoComplete={mode === 'login' ? 'current-password' : 'new-password'} placeholder="At least 8 characters" minLength="8" required /></label>
            {error && <div className="alert alert-error" role="alert">{error}</div>}
            <button className="button button-primary button-wide" disabled={busy}>
              {busy ? 'Please wait…' : mode === 'login' ? 'Sign in' : 'Create account'} <Icon name="arrow" size={17} />
            </button>
          </form>
          <p className="auth-switch">
            {mode === 'login' ? 'New to Tallyy?' : 'Already have an account?'}
            <button type="button" onClick={() => { setMode(mode === 'login' ? 'signup' : 'login'); setError('') }}>
              {mode === 'login' ? 'Create an account' : 'Sign in'}
            </button>
          </p>
          <div className="auth-footnote"><span><Icon name="check" size={14} /> Secure sign-in</span><span>YOUR STORE, SIMPLIFIED</span></div>
        </div>
      </section>
    </main>
  )
}

function MetricCard({ label, value, note, icon, accent }) {
  return (
    <article className={`metric-card ${accent || ''}`}>
      <div className="metric-top"><span>{label}</span><span className="metric-icon"><Icon name={icon} size={18} /></span></div>
      <strong>{value}</strong>
      <small>{note}</small>
    </article>
  )
}

function EmptyState({ icon = 'spark', title, message, action }) {
  return (
    <div className="empty-state">
      <span className="empty-icon"><Icon name={icon} size={22} /></span>
      <h3>{title}</h3>
      <p>{message}</p>
      {action}
    </div>
  )
}

function Modal({ title, onClose, children }) {
  useEffect(() => {
    function onKeyDown(event) {
      if (event.key === 'Escape') onClose()
    }
    window.addEventListener('keydown', onKeyDown)
    return () => window.removeEventListener('keydown', onKeyDown)
  }, [onClose])

  return (
    <div className="modal-backdrop" role="presentation" onMouseDown={(event) => {
      if (event.target === event.currentTarget) onClose()
    }}>
      <section className="modal" role="dialog" aria-modal="true" aria-label={title}>
        <div className="modal-head"><div><span className="section-kicker">TALLYY WORKSPACE</span><h2>{title}</h2></div><button className="icon-button" onClick={onClose} aria-label="Close"><Icon name="close" /></button></div>
        {children}
      </section>
    </div>
  )
}

function StoreSetup({ token, onComplete, onLogout, existingStore }) {
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [step, setStep] = useState(existingStore ? 'branch' : 'store')
  const [store, setStore] = useState(existingStore)

  async function submitStore(event) {
    event.preventDefault()
    setBusy(true)
    setError('')
    const data = new FormData(event.currentTarget)
    try {
      const created = await apiRequest('/api/stores', {
        token,
        method: 'POST',
        body: JSON.stringify({
          brand: data.get('brand').trim(),
          description: data.get('description').trim(),
          storeType: data.get('storeType'),
          contact: {
            address: data.get('address').trim(),
            phone: data.get('phone').trim(),
            email: data.get('contactEmail').trim(),
          },
        }),
      })
      setStore(created)
      setStep(created.status === 'ACTIVE' ? 'branch' : 'pending')
    } catch (requestError) {
      setError(requestError.message)
    } finally {
      setBusy(false)
    }
  }

  async function submitBranch(event) {
    event.preventDefault()
    setBusy(true)
    setError('')
    const data = new FormData(event.currentTarget)
    try {
      await apiRequest('/api/branches', {
        token,
        method: 'POST',
        body: JSON.stringify({
          name: data.get('name').trim(),
          address: data.get('address').trim(),
          phone: data.get('phone').trim(),
          email: data.get('email').trim(),
          workingDays: ['Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday'],
          openTime: data.get('openTime'),
          closeTime: data.get('closeTime'),
          storeId: store?.id,
        }),
      })
      await onComplete()
    } catch (requestError) {
      setError(requestError.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <main className="setup-page">
      <header className="topbar"><div className="brand"><span className="brand-mark">t</span><span>Tallyy</span></div>{step === 'pending' ? <button className="text-button" onClick={onLogout}>Sign out</button> : <span className="setup-progress">WORKSPACE SETUP <b>{step === 'store' ? '01' : '02'} / 02</b></span>}</header>
      <section className="setup-card">
        <div className="setup-illustration"><div className="setup-orbit orbit-one" /><div className="setup-orbit orbit-two" /><div className="setup-cube"><Icon name="box" size={42} /></div><span className="setup-spark spark-one">✦</span><span className="setup-spark spark-two">✦</span></div>
        <div className="setup-content">
          <span className="section-kicker">{step === 'store' ? 'STEP 01 · YOUR BUSINESS' : step === 'branch' ? 'STEP 02 · YOUR FIRST LOCATION' : 'REQUEST SUBMITTED'}</span>
          <h1>{step === 'store' ? 'Let’s set up your store.' : step === 'branch' ? 'Add your first branch.' : 'Your store is under review.'}</h1>
          <p>{step === 'store' ? 'Tell us a little about your business to make this workspace yours.' : step === 'branch' ? 'A branch gives your team a place to manage stock and ring up sales.' : 'A platform administrator must approve your store before you can add branches or use store operations. Sign in again after approval to continue setup.'}</p>
          {step !== 'pending' && <form className="form-stack" onSubmit={step === 'store' ? submitStore : submitBranch}>
            {step === 'store' ? <>
              <label>Store name<input name="brand" placeholder="e.g. Sunday Market" required /></label>
              <label>Store type<select name="storeType" defaultValue="Retail"><option>Retail</option><option>Grocery</option><option>Fashion</option><option>Electronics</option><option>Other</option></select></label>
              <label>What do you sell?<textarea name="description" rows="2" maxLength="1000" placeholder="A short description of your business" /></label>
              <label>Store address<input name="address" placeholder="Street, city" required /></label>
              <div className="form-grid"><label>Phone<input name="phone" type="tel" placeholder="Phone number" /></label><label>Contact email<input name="contactEmail" type="email" placeholder="store@example.com" /></label></div>
            </> : <>
              <label>Branch name<input name="name" placeholder="e.g. Downtown" required /></label>
              <label>Address<input name="address" placeholder="Street, city" required /></label>
              <div className="form-grid"><label>Phone<input name="phone" type="tel" placeholder="Phone number" /></label><label>Email<input name="email" type="email" placeholder="branch@example.com" /></label></div>
              <div className="form-grid"><label>Opens<input name="openTime" type="time" defaultValue="09:00" required /></label><label>Closes<input name="closeTime" type="time" defaultValue="18:00" required /></label></div>
            </>}
            {error && <div className="alert alert-error" role="alert">{error}</div>}
            <button className="button button-primary button-wide" disabled={busy}>{busy ? 'Saving…' : step === 'store' ? 'Continue to branch' : 'Finish setup'} <Icon name="arrow" size={17} /></button>
          </form>}
          {step === 'branch' && !existingStore && <button className="text-button setup-back" onClick={() => setStep('store')}>Back to store details</button>}
        </div>
      </section>
    </main>
  )
}

function PlatformAdminDashboard({ profile, token, onLogout, onProfileUpdated }) {
  const [activePage, setActivePage] = useState('overview')
  const navigation = ROLE_NAV_ITEMS.ROLE_ADMIN
  const activeItem = navigation.find((item) => item.id === activePage) || navigation[0]
  const [stores, setStores] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [search, setSearch] = useState('')
  const [selectedStore, setSelectedStore] = useState(null)
  const [busyStoreId, setBusyStoreId] = useState(null)
  const [profileBusy, setProfileBusy] = useState(false)
  const [passwordBusy, setPasswordBusy] = useState(false)
  const [reloadKey, setReloadKey] = useState(0)

  useEffect(() => {
    let active = true
    setLoading(true)
    setError('')
    apiRequest('/api/stores', { token })
      .then((result) => {
        if (active) setStores(Array.isArray(result) ? result : [])
      })
      .catch((loadError) => {
        if (active) setError(`Could not load platform stores: ${loadError.message}`)
      })
      .finally(() => {
        if (active) setLoading(false)
      })
    return () => { active = false }
  }, [reloadKey, token])

  const counts = useMemo(() => stores.reduce((result, store) => {
    const status = store.status || 'ACTIVE'
    result[status] = (result[status] || 0) + 1
    return result
  }, {}), [stores])

  const registrationData = useMemo(() => {
    const today = new Date()
    today.setHours(0, 0, 0, 0)
    return Array.from({ length: 7 }, (_, index) => {
      const date = new Date(today)
      date.setDate(today.getDate() - (6 - index))
      const nextDay = new Date(date)
      nextDay.setDate(date.getDate() + 1)
      const total = stores.filter((store) => {
        const createdAt = new Date(store.createdAt)
        return !Number.isNaN(createdAt.getTime()) && createdAt >= date && createdAt < nextDay
      }).length
      return {
        date,
        total,
        label: new Intl.DateTimeFormat('en-IN', { weekday: 'short' }).format(date),
      }
    })
  }, [stores])

  const visibleStores = useMemo(() => {
    const normalized = search.trim().toLowerCase()
    return stores
      .filter((store) => activePage !== 'pending' || store.status === 'PENDING')
      .filter((store) => !normalized
        || [store.brand, store.storeAdmin?.fullName, store.storeAdmin?.email, store.storeType]
          .some((value) => String(value || '').toLowerCase().includes(normalized)))
      .slice()
      .sort((left, right) => new Date(right.createdAt || 0) - new Date(left.createdAt || 0))
  }, [activePage, search, stores])

  async function moderateStore(store, status) {
    const action = status === 'REJECTED' ? 'reject' : status === 'BLOCKED' ? 'block' : ''
    if (action && !window.confirm(`Are you sure you want to ${action} ${store.brand}?`)) return
    setBusyStoreId(store.id)
    setError('')
    setNotice('')
    try {
      const updated = await apiRequest(`/api/stores/${store.id}/moderate?storeStatus=${status}`, {
        token,
        method: 'PUT',
      })
      setStores((current) => current.map((item) => item.id === updated.id ? updated : item))
      setSelectedStore((current) => current?.id === updated.id ? updated : current)
      setNotice(`${updated.brand} is now ${updated.status.toLowerCase()}.`)
    } catch (actionError) {
      setError(`Could not update store status: ${actionError.message}`)
    } finally {
      setBusyStoreId(null)
    }
  }

  async function saveProfile(event) {
    event.preventDefault()
    setProfileBusy(true)
    setError('')
    setNotice('')
    const form = new FormData(event.currentTarget)
    try {
      const updated = await apiRequest('/api/users/profile', {
        token,
        method: 'PATCH',
        body: JSON.stringify({
          fullName: form.get('fullName'),
          phone: form.get('phone'),
        }),
      })
      onProfileUpdated(updated)
      setNotice('Profile saved.')
    } catch (saveError) {
      setError(`Could not save your profile: ${saveError.message}`)
    } finally {
      setProfileBusy(false)
    }
  }

  async function changePassword(event) {
    event.preventDefault()
    const formElement = event.currentTarget
    setPasswordBusy(true)
    setError('')
    setNotice('')
    const form = new FormData(formElement)
    try {
      await apiRequest('/api/users/profile/password', {
        token,
        method: 'PATCH',
        body: JSON.stringify({
          currentPassword: form.get('currentPassword'),
          newPassword: form.get('newPassword'),
        }),
      })
      formElement.reset()
      setNotice('Password changed successfully.')
    } catch (changeError) {
      setError(`Could not change your password: ${changeError.message}`)
    } finally {
      setPasswordBusy(false)
    }
  }

  function exportStores() {
    downloadCsv('tallyy-stores.csv',
      ['Store', 'Owner', 'Owner email', 'Type', 'Status', 'Registered'],
      stores.map((store) => [
        store.brand,
        store.storeAdmin?.fullName,
        store.storeAdmin?.email,
        store.storeType,
        store.status || 'ACTIVE',
        store.createdAt,
      ]))
  }

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <div className="sidebar-brand">
          <div className="brand"><span className="brand-mark">t</span><span>Tallyy</span></div>
          <span className="brand-caption">PLATFORM ADMIN</span>
        </div>
        <div className="nav-section-label">PLATFORM</div>
        <nav className="main-nav" aria-label="Platform navigation">
          {navigation.map((item) => (
            <button
              key={item.id}
              className={`nav-item ${activePage === item.id ? 'nav-item-active' : ''}`}
              onClick={() => setActivePage(item.id)}
            >
              <Icon name={item.icon} size={18} />
              <span>{item.label}</span>
            </button>
          ))}
        </nav>
        <div className="sidebar-profile">
          <span className="profile-avatar">{(profile.fullName || profile.email || 'A').slice(0, 1).toUpperCase()}</span>
          <span className="profile-details">
            <b>{profile.fullName || profile.email || 'Platform administrator'}</b>
            <small>PLATFORM ADMIN</small>
          </span>
          <button className="icon-button logout-button" title="Sign out" aria-label="Sign out" onClick={onLogout}>
            <Icon name="logout" size={17} />
          </button>
        </div>
      </aside>
      <main className="main-content">
        <header className="page-header">
          <div className="page-heading">
            <div>
              <div className="breadcrumb">Platform <span>/</span> {activeItem.label}</div>
              <h1>{activeItem.label}</h1>
            </div>
          </div>
          <span className="header-date">
            <Icon name="clock" size={15} />
            {new Intl.DateTimeFormat('en-IN', { dateStyle: 'medium' }).format(new Date())}
          </span>
        </header>
        <section className="page-body">
          {error && <div className="alert alert-warning data-warning" role="alert">{error}<button className="text-button" onClick={() => setReloadKey((current) => current + 1)}>Retry</button></div>}
          {notice && <div className="alert alert-success" role="status">{notice}</div>}
          {loading && <div className="sync-status"><span className="loading-indicator small" /> Loading platform data…</div>}

          {activePage === 'overview' && <div className="admin-page">
            <div className="metrics-grid admin-metrics">
              <MetricCard label="Total stores" value={stores.length} note="Across the platform" icon="layers" accent="metric-purple" />
              <MetricCard label="Active" value={counts.ACTIVE || 0} note="Approved and operational" icon="check" accent="metric-green" />
              <MetricCard label="Pending" value={counts.PENDING || 0} note="Awaiting review" icon="clock" accent="metric-orange" />
              <MetricCard label="Blocked" value={counts.BLOCKED || 0} note="Restricted from operations" icon="close" />
            </div>
            <div className="admin-chart-grid">
              <section className="surface admin-chart-card">
                <div className="surface-head"><div><span className="section-kicker">NEW ACCOUNTS</span><h2>Store registrations · last 7 days</h2></div></div>
                {loading ? <div className="sync-status">Loading registrations…</div> : stores.length
                  ? <div className="admin-registration-chart" aria-label="Store registrations in the last seven days">
                    {registrationData.map((item) => {
                      const max = Math.max(1, ...registrationData.map((entry) => entry.total))
                      return <div className="admin-registration-day" key={item.date.toISOString()}>
                        <span className="admin-registration-count">{item.total}</span>
                        <div className="admin-registration-track"><span style={{ height: `${Math.max(4, item.total / max * 100)}%` }} /></div>
                        <small>{item.label}</small>
                      </div>
                    })}
                  </div>
                  : <EmptyState icon="chart" title="No store data" message="Store registrations will appear when stores are created." />}
              </section>
              <section className="surface admin-chart-card">
                <div className="surface-head"><div><span className="section-kicker">CURRENT STATUS</span><h2>Store distribution</h2></div></div>
                {loading ? <div className="sync-status">Loading status distribution…</div> : stores.length
                  ? <div className="admin-status-chart">
                    <div className="admin-status-bar" role="img" aria-label={`${counts.ACTIVE || 0} active, ${counts.PENDING || 0} pending, ${counts.BLOCKED || 0} blocked, ${counts.REJECTED || 0} rejected stores`}>
                      {['ACTIVE', 'PENDING', 'BLOCKED', 'REJECTED'].map((status) => counts[status] > 0 && <span key={status} className={`admin-status-segment status-${status.toLowerCase()}`} style={{ width: `${counts[status] / stores.length * 100}%` }} />)}
                    </div>
                    {['ACTIVE', 'PENDING', 'BLOCKED', 'REJECTED'].map((status) => <div className="admin-status-row" key={status}><span><i className={`admin-status-dot status-${status.toLowerCase()}`} />{status.toLowerCase()}</span><b>{counts[status] || 0}</b></div>)}
                  </div>
                  : <EmptyState icon="chart" title="No status data" message="The status chart appears after stores register." />}
              </section>
            </div>
            <section className="surface admin-table-surface">
              <div className="surface-head"><div><span className="section-kicker">RECENT STORES</span><h2>Latest registrations</h2></div><button className="text-button" onClick={() => setActivePage('stores')}>View all <Icon name="arrow" size={15} /></button></div>
              {loading ? <div className="sync-status">Loading stores…</div> : <AdminStoresTable stores={visibleStores.slice(0, 5)} onView={setSelectedStore} onModerate={moderateStore} busyStoreId={busyStoreId} />}
            </section>
          </div>}

          {(activePage === 'stores' || activePage === 'pending') && <div className="admin-page">
            <div className="toolbar admin-store-toolbar">
              <div><span className="section-kicker">{activePage === 'pending' ? 'REVIEW QUEUE' : 'PLATFORM DIRECTORY'}</span><p>{visibleStores.length} store(s) {activePage === 'pending' ? 'awaiting review' : 'listed'}</p></div>
              <div className="toolbar-actions">
                <div className="search-field"><Icon name="search" size={17} /><input aria-label="Search stores" placeholder="Search name or owner…" value={search} onChange={(event) => setSearch(event.target.value)} /></div>
                <button className="button button-secondary" onClick={exportStores}><Icon name="download" size={16} /> Export CSV</button>
              </div>
            </div>
            <section className="surface table-surface admin-table-surface">
              {loading ? <div className="sync-status"><span className="loading-indicator small" /> Loading stores…</div>
                : visibleStores.length
                  ? <AdminStoresTable stores={visibleStores} onView={setSelectedStore} onModerate={moderateStore} busyStoreId={busyStoreId} />
                  : <EmptyState icon={activePage === 'pending' ? 'check' : 'layers'} title={activePage === 'pending' ? 'Nothing to review' : 'No matching stores'} message={activePage === 'pending' ? 'New store requests will appear here.' : search ? 'Try another search term.' : 'Stores will appear here when they register.'} />}
            </section>
          </div>}

          {activePage === 'settings' && <div className="admin-settings-grid">
            <section className="surface settings-surface">
              <div className="surface-head"><div><span className="section-kicker">YOUR ACCOUNT</span><h2>Profile</h2></div></div>
              <form className="form-stack" onSubmit={saveProfile}>
                <label>Full name<input name="fullName" defaultValue={profile.fullName || ''} maxLength="120" required /></label>
                <label>Email<input value={profile.email || ''} readOnly /></label>
                <label>Phone<input name="phone" type="tel" defaultValue={profile.phone || ''} maxLength="32" /></label>
                <button className="button button-primary" disabled={profileBusy}>{profileBusy ? 'Saving…' : 'Save profile'}</button>
              </form>
            </section>
            <section className="surface settings-surface">
              <div className="surface-head"><div><span className="section-kicker">ACCOUNT SECURITY</span><h2>Change password</h2></div></div>
              <form className="form-stack" onSubmit={changePassword}>
                <label>Current password<input name="currentPassword" type="password" autoComplete="current-password" required /></label>
                <label>New password<input name="newPassword" type="password" minLength="8" maxLength="72" autoComplete="new-password" required /><small className="field-help">Use 8–72 characters.</small></label>
                <button className="button button-primary" disabled={passwordBusy}>{passwordBusy ? 'Updating…' : 'Update password'}</button>
              </form>
            </section>
          </div>}
        </section>
        <footer className="page-footer"><span>Platform administration</span><span>TALLYY</span></footer>
      </main>
      {selectedStore && <Modal title={selectedStore.brand || 'Store details'} onClose={() => setSelectedStore(null)}>
        <div className="modal-body admin-store-details">
          <div className="admin-detail-heading"><span className={`admin-store-status status-${(selectedStore.status || 'ACTIVE').toLowerCase()}`}>{(selectedStore.status || 'ACTIVE').toLowerCase()}</span><span>Registered {formatDate(selectedStore.createdAt)}</span></div>
          <dl><dt>Owner</dt><dd>{selectedStore.storeAdmin?.fullName || '—'}</dd><dt>Owner email</dt><dd>{selectedStore.storeAdmin?.email || '—'}</dd><dt>Store type</dt><dd>{selectedStore.storeType || '—'}</dd><dt>Description</dt><dd>{selectedStore.description || '—'}</dd><dt>Address</dt><dd>{selectedStore.contact?.address || '—'}</dd><dt>Phone</dt><dd>{selectedStore.contact?.phone || '—'}</dd></dl>
          <AdminStoreActions store={selectedStore} onModerate={moderateStore} busy={busyStoreId === selectedStore.id} />
        </div>
      </Modal>}
    </div>
  )
}

function AdminStoresTable({ stores, onView, onModerate, busyStoreId }) {
  if (!stores.length) return <EmptyState icon="layers" title="No stores to show" message="Store records will appear here when they register." />
  return <div className="table-scroll"><table><thead><tr><th>STORE</th><th>OWNER</th><th>REGISTERED</th><th>STATUS</th><th>REVIEW</th><th aria-label="Actions" /></tr></thead><tbody>
    {stores.map((store) => <tr key={store.id}>
      <td><b>{store.brand}</b><small className="admin-store-type">{store.storeType || 'Store'}</small></td>
      <td><span>{store.storeAdmin?.fullName || '—'}</span><small className="admin-store-type">{store.storeAdmin?.email || '—'}</small></td>
      <td className="muted-cell">{formatDate(store.createdAt)}</td>
      <td><span className={`admin-store-status status-${(store.status || 'ACTIVE').toLowerCase()}`}>{(store.status || 'ACTIVE').toLowerCase()}</span></td>
      <td><AdminStoreActions store={store} onModerate={onModerate} busy={busyStoreId === store.id} /></td>
      <td><button className="icon-button" onClick={() => onView(store)} title={`View ${store.brand}`} aria-label={`View ${store.brand}`}><Icon name="search" size={16} /></button></td>
    </tr>)}
  </tbody></table></div>
}

function AdminStoreActions({ store, onModerate, busy }) {
  const status = store.status || 'ACTIVE'
  return <div className="row-actions admin-store-actions">
    {status === 'PENDING' && <>
      <button className="button button-primary button-small" disabled={busy} onClick={() => onModerate(store, 'ACTIVE')}>Approve</button>
      <button className="button button-secondary button-small" disabled={busy} onClick={() => onModerate(store, 'REJECTED')}>Reject</button>
    </>}
    {status === 'ACTIVE' && <button className="button button-secondary button-small" disabled={busy} onClick={() => onModerate(store, 'BLOCKED')}>Block</button>}
    {(status === 'BLOCKED' || status === 'REJECTED') && <button className="button button-primary button-small" disabled={busy} onClick={() => onModerate(store, 'ACTIVE')}>{status === 'BLOCKED' ? 'Unblock' : 'Approve'}</button>}
  </div>
}

function App() {
  const [session, setSession] = useState(getStoredSession)
  const [screen, setScreen] = useState(() => defaultScreenForRole(getStoredSession()?.user?.role))
  const [pathname, setPathname] = useState(window.location.pathname)
  const [workspace, setWorkspace] = useState({ profile: null, store: null, branches: [], branch: null })
  const [workspaceLoading, setWorkspaceLoading] = useState(Boolean(getStoredSession()))
  const [workspaceError, setWorkspaceError] = useState('')
  const [dataError, setDataError] = useState('')
  const [dataLoading, setDataLoading] = useState(false)
  const [products, setProducts] = useState([])
  const [categories, setCategories] = useState([])
  const [inventory, setInventory] = useState([])
  const [orders, setOrders] = useState([])
  const [customers, setCustomers] = useState([])
  const [employees, setEmployees] = useState([])
  const [refunds, setRefunds] = useState([])
  const [shiftReports, setShiftReports] = useState([])
  const [search, setSearch] = useState('')
  const [productModal, setProductModal] = useState(null)
  const [categoryModal, setCategoryModal] = useState(false)
  const [customerModal, setCustomerModal] = useState(false)
  const [customerModalForCheckout, setCustomerModalForCheckout] = useState(false)
  const [editingCustomer, setEditingCustomer] = useState(null)
  const [employeeModal, setEmployeeModal] = useState(null)
  const [passwordResetEmployee, setPasswordResetEmployee] = useState(null)
  const [branchModal, setBranchModal] = useState(null)
  const [reportStartDate, setReportStartDate] = useState('')
  const [reportEndDate, setReportEndDate] = useState('')
  const [reportBranchId, setReportBranchId] = useState('all')
  const [shiftReportBranchId, setShiftReportBranchId] = useState('all')
  const [salesTrendPeriod, setSalesTrendPeriod] = useState('daily')
  const [cart, setCart] = useState([])
  const [heldCarts, setHeldCarts] = useState([])
  const [selectedCustomerId, setSelectedCustomerId] = useState('')
  const [paymentType, setPaymentType] = useState('CASH')
  const [discountType, setDiscountType] = useState('RUPEES')
  const [discountValue, setDiscountValue] = useState('0')
  const [orderNote, setOrderNote] = useState('')
  const [receiptOrder, setReceiptOrder] = useState(null)
  const [orderDetails, setOrderDetails] = useState(null)
  const [refundOrder, setRefundOrder] = useState(null)
  const [orderRefunds, setOrderRefunds] = useState([])
  const [refundError, setRefundError] = useState('')
  const [refundLoading, setRefundLoading] = useState(false)
  const [refundProductId, setRefundProductId] = useState('')
  const [refundQuantity, setRefundQuantity] = useState(1)
  const [shiftReport, setShiftReport] = useState(null)
  const [shiftError, setShiftError] = useState('')
  const [shiftLoading, setShiftLoading] = useState(false)
  const [checkoutBusy, setCheckoutBusy] = useState(false)
  const [profileBusy, setProfileBusy] = useState(false)
  const [passwordBusy, setPasswordBusy] = useState(false)
  const [inventoryTableKey, setInventoryTableKey] = useState(0)
  const [notice, setNotice] = useState('')
  const [mobileNavOpen, setMobileNavOpen] = useState(false)
  const productSearchRef = useRef(null)
  const customerSelectRef = useRef(null)
  const discountInputRef = useRef(null)
  const checkoutFormRef = useRef(null)
  const checkoutInFlightRef = useRef(false)

  const token = session?.token
  const profile = workspace.profile || session?.user || {}
  const isStoreAdmin = profile.role === 'ROLE_STORE_ADMIN'
  const isStoreOperator = profile.role === 'ROLE_STORE_ADMIN' || profile.role === 'ROLE_STORE_MANAGER'
  const isPlatformAdmin = profile.role === 'ROLE_ADMIN'
  const isCashier = profile.role === 'ROLE_BRANCH_CASHIER'
  const hasOpenShift = Boolean(shiftReport && !shiftReport.shiftEnd)
  const canRefund = profile.role === 'ROLE_STORE_ADMIN'
    || profile.role === 'ROLE_STORE_MANAGER'
    || profile.role === 'ROLE_BRANCH_MANAGER'
    || isCashier && hasOpenShift
  const roleNavigation = ROLE_NAV_ITEMS[profile.role] || []
  const store = workspace.store
  const branch = workspace.branch
  const heldCartStorageKey = useMemo(
    () => `tallyy.held-orders.${profile.id || 'user'}.${branch?.id || 'branch'}`,
    [profile.id, branch?.id],
  )

  useEffect(() => {
    try {
      const saved = JSON.parse(localStorage.getItem(heldCartStorageKey) || '[]')
      setHeldCarts(Array.isArray(saved) ? saved : [])
    } catch {
      setHeldCarts([])
      setNotice('Saved held sales could not be read from this browser.')
    }
  }, [heldCartStorageKey])

  useEffect(() => {
    function handleSessionExpired() {
      localStorage.removeItem('tallyy.branch')
      setSession(null)
      setWorkspace({ profile: null, store: null, branches: [], branch: null })
      setProducts([])
      setCategories([])
      setInventory([])
      setOrders([])
      setCustomers([])
      setEmployees([])
      setRefunds([])
      setShiftReports([])
      setCart([])
      setSelectedCustomerId('')
      setOrderRefunds([])
      setRefundError('')
      setRefundProductId('')
      setRefundQuantity(1)
      setReceiptOrder(null)
      setOrderDetails(null)
      setRefundOrder(null)
      setPaymentType('CASH')
      setDiscountType('RUPEES')
      setDiscountValue('0')
      setOrderNote('')
      setShiftReport(null)
      setShiftError('')
      setSearch('')
      setNotice('')
      setScreen('overview')
    }
    window.addEventListener(SESSION_EXPIRED_EVENT, handleSessionExpired)
    return () => window.removeEventListener(SESSION_EXPIRED_EVENT, handleSessionExpired)
  }, [])

  useEffect(() => {
    function syncPathname() {
      setPathname(window.location.pathname)
    }
    window.addEventListener('popstate', syncPathname)
    return () => window.removeEventListener('popstate', syncPathname)
  }, [])

  useEffect(() => {
    const expectedPath = session?.token
      ? ROLE_HOME_PATHS[profile.role] || '/login'
      : '/login'
    if (pathname !== expectedPath) {
      window.history.replaceState(null, '', expectedPath)
      setPathname(expectedPath)
    }
  }, [session?.token, profile.role, pathname])

  useEffect(() => {
    if (!session?.token) {
      setWorkspaceLoading(false)
      setWorkspace({ profile: null, store: null, branches: [], branch: null })
      return
    }
    let active = true
    setWorkspaceLoading(true)
    setWorkspaceError('')
    async function loadWorkspace() {
      try {
        const currentProfile = await apiRequest('/api/users/profile', { token: session.token })
        if (currentProfile.role === 'ROLE_ADMIN') {
          if (!active) return
          setWorkspace({ profile: currentProfile, store: null, branches: [], branch: null })
          setSession((previous) => {
            const updated = { ...previous, user: currentProfile }
            localStorage.setItem(SESSION_KEY, JSON.stringify(updated))
            return updated
          })
          return
        }
        let currentStore = null
        let storeFailure = ''
        try {
          currentStore = await apiRequest(
            currentProfile.role === 'ROLE_STORE_ADMIN' || currentProfile.role === 'ROLE_ADMIN'
              ? '/api/stores/admin'
              : '/api/stores/employee',
            { token: session.token },
          )
        } catch (error) {
          storeFailure = error.message
        }
        if (!currentStore && currentProfile.storeId) {
          try {
            currentStore = await apiRequest(`/api/stores/${currentProfile.storeId}`, { token: session.token })
            storeFailure = ''
          } catch (error) {
            storeFailure = error.message
          }
        }

        let currentBranches = []
        if (currentProfile.branchId) {
          try {
            const assignedBranch = await apiRequest(`/api/branches/${currentProfile.branchId}`, { token: session.token })
            if (assignedBranch) currentBranches = [assignedBranch]
          } catch (error) {
            storeFailure = storeFailure || error.message
          }
        } else if (currentStore?.id) {
          try {
            currentBranches = await apiRequest(`/api/branches/store/${currentStore.id}`, { token: session.token })
          } catch (error) {
            storeFailure = storeFailure || error.message
          }
        }
        if (!active) return
        const preferredId = localStorage.getItem('tallyy.branch')
        const selected = currentBranches.find((item) => String(item.id) === preferredId)
          || currentBranches[0]
          || null
        setWorkspace({ profile: currentProfile, store: currentStore, branches: currentBranches, branch: selected })
        if ((currentStore && storeFailure)
          || (!currentStore && currentProfile.role !== 'ROLE_STORE_ADMIN' && currentProfile.role !== 'ROLE_ADMIN')) {
          setWorkspaceError(storeFailure || 'No store is assigned to this account. Ask your store administrator for access.')
        }
        setSession((previous) => {
          const updated = { ...previous, user: currentProfile }
          localStorage.setItem(SESSION_KEY, JSON.stringify(updated))
          return updated
        })
      } catch (error) {
        if (!active) return
        if (error.status === 401) {
          localStorage.removeItem(SESSION_KEY)
          setSession(null)
        } else {
          setWorkspaceError(error.message)
        }
      } finally {
        if (active) setWorkspaceLoading(false)
      }
    }
    loadWorkspace()
    return () => { active = false }
  }, [session?.token])

  const loadData = useCallback(async () => {
    if (!token || !store?.id) return
    setDataLoading(true)
    setDataError('')
    const isBranchManager = profile.role === 'ROLE_BRANCH_MANAGER'
    const isStoreOperator = profile.role === 'ROLE_STORE_ADMIN' || profile.role === 'ROLE_STORE_MANAGER'
    const managedBranches = isStoreOperator
      ? workspace.branches
      : branch ? [branch] : []
    const inventoryRequest = Promise.all(managedBranches.map(async (managedBranch) => {
      const branchInventory = await apiRequest(`/api/inventories/branch/${managedBranch.id}`, { token })
      return branchInventory.map((item) => ({
        ...item,
        branchId: item.branchId ?? managedBranch.id,
        branchName: managedBranch.name,
      }))
    })).then((items) => items.flat())
    const ordersRequest = Promise.all(managedBranches.map(async (managedBranch) => {
      const branchOrders = await apiRequest(`/api/orders/branch/${managedBranch.id}`, { token })
      return branchOrders.map((order) => ({
        ...order,
        branchId: order.branchId ?? managedBranch.id,
        branchName: managedBranch.name,
      }))
    })).then((items) => items.flat())
    const refundRequest = Promise.all(managedBranches.map(async (managedBranch) => {
      const branchRefunds = await apiRequest(`/api/refunds/branch/${managedBranch.id}`, { token })
      return branchRefunds.map((refund) => ({
        ...refund,
        branchId: refund.branchId ?? managedBranch.id,
        branchName: managedBranch.name,
      }))
    })).then((items) => items.flat())
    const shiftReportRequest = isStoreOperator || isBranchManager
      ? Promise.all(managedBranches.map(async (managedBranch) => {
        const branchReports = await apiRequest(`/api/shift-reports/branch/${managedBranch.id}`, { token })
        return branchReports.map((report) => ({
          ...report,
          branchId: report.branchId ?? managedBranch.id,
          branchName: report.branch?.name || managedBranch.name,
        }))
      })).then((items) => items.flat())
      : Promise.resolve([])
    const requests = [
      apiRequest(`/api/products/store/${store.id}`, { token }),
      apiRequest(`/api/categories/store/${store.id}`, { token }),
      inventoryRequest,
      ordersRequest,
      apiRequest('/api/customers', { token }),
      isStoreOperator
        ? apiRequest(`/api/employees/store/${store.id}`, { token })
        : isBranchManager && branch?.id
          ? apiRequest(`/api/employees/branch/${branch.id}?userRole=ROLE_BRANCH_CASHIER`, { token })
        : Promise.resolve([]),
      isStoreOperator || isBranchManager ? refundRequest : Promise.resolve([]),
      shiftReportRequest,
    ]
    const results = await Promise.allSettled(requests)
    const setters = [setProducts, setCategories, setInventory, setOrders, setCustomers, setEmployees, setRefunds, setShiftReports]
    const labels = ['products', 'categories', 'inventory', 'orders', 'customers', 'employees', 'refunds', 'shift reports']
    const failures = []
    results.forEach((result, index) => {
      if (result.status === 'fulfilled') setters[index](Array.isArray(result.value) ? result.value : [])
      else failures.push(`${labels[index]}: ${result.reason.message}`)
    })
    if (failures.length) setDataError(failures.join(' · '))
    setDataLoading(false)
  }, [token, store?.id, branch, profile.role, workspace.branches])

  const loadShift = useCallback(async () => {
    if (!token || profile.role !== 'ROLE_BRANCH_CASHIER') return
    setShiftLoading(true)
    try {
      const current = await apiRequest('/api/shift-reports/current', { token })
      setShiftReport(current)
      setShiftError('')
    } catch (error) {
      if (error.status === 404) {
        setShiftReport(null)
        setShiftError('')
      } else {
        setShiftError(error.message)
      }
    } finally {
      setShiftLoading(false)
    }
  }, [token, profile.role])

  useEffect(() => {
    if (profile.role === 'ROLE_BRANCH_CASHIER') loadShift()
  }, [profile.role, loadShift])

  useEffect(() => {
    if (store?.id) loadData()
  }, [store?.id, branch?.id, loadData])

  useEffect(() => {
    if (!notice) return
    const timeout = window.setTimeout(() => setNotice(''), 3500)
    return () => window.clearTimeout(timeout)
  }, [notice])

  useEffect(() => {
    if (profile.role !== 'ROLE_BRANCH_CASHIER') return
    function handleCashierShortcut(event) {
      if (productModal || categoryModal || customerModal || refundOrder || orderDetails || receiptOrder) return
      if (event.key === 'F1') {
        event.preventDefault()
        setScreen('pos')
        window.setTimeout(() => productSearchRef.current?.focus(), 0)
      } else if (event.key === 'F2') {
        event.preventDefault()
        setScreen('pos')
        window.setTimeout(() => discountInputRef.current?.focus(), 0)
      } else if (event.key === 'F3') {
        event.preventDefault()
        setScreen('pos')
        window.setTimeout(() => customerSelectRef.current?.focus(), 0)
      } else if (event.ctrlKey && event.key === 'Enter' && !refundOrder) {
        event.preventDefault()
        checkoutFormRef.current?.requestSubmit()
      }
    }
    window.addEventListener('keydown', handleCashierShortcut)
    return () => window.removeEventListener('keydown', handleCashierShortcut)
  }, [profile.role, productModal, categoryModal, customerModal, refundOrder, orderDetails, receiptOrder])

  const inventoryByProduct = useMemo(
    () => new Map(inventory
      .filter((item) => String(item.branchId ?? item.branchDto?.id) === String(branch?.id))
      .map((item) => [String(item.productId ?? item.productDto?.id), item])),
    [inventory, branch?.id],
  )
  const cartTotal = cart.reduce((total, item) => total + Number(item.product.sellingPrice || 0) * item.quantity, 0)
  const parsedDiscountValue = discountValue.trim() === '' ? 0 : Number(discountValue)
  const discountCandidate = Number.isFinite(parsedDiscountValue) && parsedDiscountValue >= 0
    ? discountType === 'PERCENTAGE' ? cartTotal * (parsedDiscountValue / 100) : parsedDiscountValue
    : 0
  const previewDiscountAmount = Math.min(cartTotal, discountCandidate)
  const amountDue = Math.max(0, cartTotal - previewDiscountAmount)
  const selectedCustomer = customers.find((customer) => String(customer.id) === selectedCustomerId)
  const refundItems = (refundOrder?.items || []).map((item) => ({
    ...item,
    productId: item.productId ?? item.productDto?.id,
    productName: item.productDto?.name || `Product #${item.productId}`,
  }))
  const refundableItems = refundItems.filter((item) => {
    const refunded = orderRefunds
      .filter((refund) => String(refund.productId) === String(item.productId))
      .reduce((sum, refund) => sum + Number(refund.quantity || 0), 0)
    return Number(item.quantity || 0) > refunded
  })
  const selectedRefundItem = refundableItems.find((item) => String(item.productId) === refundProductId)
  const filteredProducts = products.filter((product) => {
    const term = search.trim().toLowerCase()
    return !term || `${product.name} ${product.sku || ''} ${product.brand || ''}`.toLowerCase().includes(term)
  })
  const filteredCustomers = customers.filter((customer) =>
    `${customer.fullName || ''} ${customer.email || ''} ${customer.phone || ''}`.toLowerCase().includes(search.trim().toLowerCase()),
  )
  const today = new Date()
  const todayOrders = orders.filter((order) => new Date(order.createdAt).toDateString() === today.toDateString())
  const todaySales = todayOrders.reduce((sum, order) => sum + Number(order.totalAmount || 0), 0)
  const todayRefunds = refunds
    .filter((refund) => new Date(refund.createdAt).toDateString() === today.toDateString())
    .reduce((sum, refund) => sum + Number(refund.amount || 0), 0)
  const paymentBreakdown = ['CASH', 'UPI', 'CARD'].map((type) => ({
    type,
    count: todayOrders.filter((order) => order.paymentType === type).length,
    amount: todayOrders.filter((order) => order.paymentType === type)
      .reduce((sum, order) => sum + Number(order.totalAmount || 0), 0),
  }))
  const dailySales = buildSalesTrendData(orders, today, 'daily')
  const productPerformance = Array.from(orders.reduce((totals, order) => {
    for (const item of order.items || []) {
      const productId = item.productId ?? item.productDto?.id
      const productName = item.productDto?.name || `Product #${productId}`
      const entry = totals.get(productId) || { name: productName, quantity: 0 }
      entry.quantity += Number(item.quantity || 0)
      totals.set(productId, entry)
    }
    return totals
  }, new Map()).values()).sort((left, right) => right.quantity - left.quantity).slice(0, 5)
  const reportStart = reportStartDate ? new Date(`${reportStartDate}T00:00:00`) : null
  const reportEnd = reportEndDate ? new Date(`${reportEndDate}T23:59:59.999`) : null
  const reportOrders = orders.filter((order) => {
    const date = new Date(order.createdAt)
    return (!reportStart || date >= reportStart)
      && (!reportEnd || date <= reportEnd)
      && (reportBranchId === 'all' || String(order.branchId) === reportBranchId)
  })
  const reportRefunds = refunds.filter((refund) => {
    const date = new Date(refund.createdAt)
    return (!reportStart || date >= reportStart)
      && (!reportEnd || date <= reportEnd)
      && (reportBranchId === 'all' || String(refund.branchId) === reportBranchId)
  })
  const reportSales = reportOrders.reduce((sum, order) => sum + Number(order.totalAmount || 0), 0)
  const reportRefundTotal = reportRefunds.reduce((sum, refund) => sum + Number(refund.amount || 0), 0)
  const visibleShiftReports = shiftReports.filter((report) =>
    shiftReportBranchId === 'all' || String(report.branchId) === shiftReportBranchId,
  )
  const salesTrendData = buildSalesTrendData(orders, today, salesTrendPeriod)
  const lowStock = inventory.filter((item) => Number(item.quantity || 0) <= 5).length

  function authenticate(newSession) {
    localStorage.setItem(SESSION_KEY, JSON.stringify(newSession))
    setSession(newSession)
    setScreen(defaultScreenForRole(newSession.user?.role))
    setWorkspaceLoading(true)
  }

  function logout() {
    if (profile.role === 'ROLE_BRANCH_CASHIER' && shiftReport && !shiftReport.shiftEnd) {
      setScreen('shift')
      setNotice('End your active shift before signing out.')
      return
    }
    localStorage.removeItem(SESSION_KEY)
    localStorage.removeItem('tallyy.branch')
    setSession(null)
    setWorkspace({ profile: null, store: null, branches: [], branch: null })
    setProducts([])
    setCategories([])
    setInventory([])
    setOrders([])
    setCustomers([])
    setEmployees([])
    setRefunds([])
    setShiftReports([])
    setCart([])
    setSelectedCustomerId('')
    setPaymentType('CASH')
    setDiscountType('RUPEES')
    setDiscountValue('0')
    setOrderNote('')
    setReceiptOrder(null)
    setOrderDetails(null)
    setRefundOrder(null)
    setOrderRefunds([])
    setRefundError('')
    setRefundProductId('')
    setRefundQuantity(1)
    setShiftReport(null)
    setShiftError('')
    setSearch('')
    setNotice('')
    setScreen('overview')
  }

  function selectBranch(id) {
    const selected = workspace.branches.find((item) => String(item.id) === id)
    if (!selected || String(selected.id) === String(branch?.id)) return
    if (cart.length && !window.confirm(`Switching to ${selected.name} will clear the current sale. Continue?`)) return
    if (cart.length) clearSaleDraft()
    localStorage.setItem('tallyy.branch', String(selected.id))
    setWorkspace((current) => ({ ...current, branch: selected }))
    setMobileNavOpen(false)
  }

  async function setupComplete() {
    const currentProfile = await apiRequest('/api/users/profile', { token })
    const currentStore = await apiRequest('/api/stores/admin', { token })
    const currentBranches = await apiRequest(`/api/branches/store/${currentStore.id}`, { token })
    const selected = currentBranches[0] || null
    if (selected) localStorage.setItem('tallyy.branch', String(selected.id))
    setWorkspace({ profile: currentProfile, store: currentStore, branches: currentBranches, branch: selected })
    setWorkspaceError('')
    setNotice('Your workspace is ready.')
  }

  async function saveProduct(event) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const product = {
      name: form.get('name').trim(),
      sku: form.get('sku').trim(),
      description: form.get('description').trim(),
      brand: form.get('brand').trim(),
      mrp: Number(form.get('mrp')),
      sellingPrice: Number(form.get('sellingPrice')),
      image: form.get('image').trim(),
      categoryId: Number(form.get('categoryId')),
      storeId: store.id,
    }
    try {
      await apiRequest(productModal?.id ? `/api/products/${productModal.id}` : '/api/products', {
        token,
        method: productModal?.id ? 'PATCH' : 'POST',
        body: JSON.stringify(product),
      })
      setProductModal(null)
      setNotice(productModal?.id ? 'Product updated.' : 'Product added.')
      await loadData()
    } catch (error) {
      setNotice(`Could not save product: ${error.message}`)
    }
  }

  async function deleteProduct(product) {
    if (!window.confirm(`Delete ${product.name}? This cannot be undone.`)) return
    try {
      await apiRequest(`/api/products/${product.id}`, { token, method: 'DELETE' })
      setNotice('Product deleted.')
      await loadData()
    } catch (error) {
      setNotice(`Could not delete product: ${error.message}`)
    }
  }

  async function saveStock(item, quantity) {
    const nextQuantity = Number(quantity)
    if (!Number.isInteger(nextQuantity) || nextQuantity < 0) {
      setNotice('Stock quantity must be a whole number greater than or equal to zero.')
      return false
    }
    try {
      const savedInventory = await apiRequest(item.id ? `/api/inventories/${item.id}` : '/api/inventories', {
        token,
        method: item.id ? 'PUT' : 'POST',
        body: JSON.stringify({
          id: item.id,
          branchId: item.branchId ?? branch.id,
          productId: item.productId ?? item.productDto?.id,
          quantity: nextQuantity,
        }),
      })
      const updatedInventory = {
        ...savedInventory,
        branchId: savedInventory.branchId ?? item.branchId ?? branch.id,
        productId: savedInventory.productId ?? item.productId ?? item.productDto?.id,
      }
      setInventory((current) => {
        const index = current.findIndex((entry) => updatedInventory.id != null && entry.id === updatedInventory.id
          || String(entry.branchId ?? entry.branchDto?.id) === String(updatedInventory.branchId)
            && String(entry.productId ?? entry.productDto?.id) === String(updatedInventory.productId))
        if (index < 0) return [...current, updatedInventory]
        return current.map((entry, entryIndex) => entryIndex === index ? updatedInventory : entry)
      })
      setNotice('Stock updated.')
      await loadData()
      return true
    } catch (error) {
      setNotice(`Could not update stock: ${error.message}`)
      return false
    }
  }

  async function refreshStock() {
    setInventoryTableKey((current) => current + 1)
    await loadData()
  }

  async function saveCustomer(event) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    try {
      const savedCustomer = await apiRequest(editingCustomer ? `/api/customers/${editingCustomer.id}` : '/api/customers', {
        token,
        method: editingCustomer ? 'PUT' : 'POST',
        body: JSON.stringify({
          fullName: form.get('fullName').trim(),
          email: form.get('email').trim(),
          phone: form.get('phone').trim(),
        }),
      })
      if (!savedCustomer?.id) throw new Error('The saved customer response did not include an ID.')
      setCustomers((current) => editingCustomer
        ? current.map((customer) => String(customer.id) === String(savedCustomer.id) ? savedCustomer : customer)
        : [...current.filter((customer) => String(customer.id) !== String(savedCustomer.id)), savedCustomer])
      if (!editingCustomer && customerModalForCheckout) {
        setSelectedCustomerId(String(savedCustomer.id))
      }
      setCustomerModal(false)
      setEditingCustomer(null)
      setCustomerModalForCheckout(false)
      setNotice(editingCustomer ? 'Customer updated.' : 'Customer added.')
    } catch (error) {
      setNotice(`Could not save customer: ${error.message}`)
    }
  }

  async function saveEmployee(event) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const editing = employeeModal?.id
    const employeeRole = employeeModal.role || 'ROLE_BRANCH_CASHIER'
    const employeeBranchId = employeeRole === 'ROLE_STORE_MANAGER'
      ? ''
      : form.get('branchId') || employeeModal.branchId || branch?.id
    const endpoint = editing
      ? `/api/employees/${employeeModal.id}`
      : employeeRole === 'ROLE_BRANCH_CASHIER'
        ? `/api/employees/branch/${employeeBranchId}`
        : `/api/employees/store/${store.id}`
    try {
      await apiRequest(endpoint, {
        token,
        method: editing ? 'PUT' : 'POST',
        body: JSON.stringify({
          fullName: form.get('fullName').trim(),
          email: form.get('email').trim(),
          phone: form.get('phone').trim(),
          ...(editing
            ? isStoreOperator && employeeBranchId ? { branchId: Number(employeeBranchId) } : {}
            : {
              password: form.get('password'),
              role: employeeRole,
              ...(employeeBranchId ? { branchId: Number(employeeBranchId) } : {}),
            }),
        }),
      })
      setEmployeeModal(null)
      setNotice(editing ? 'Employee details updated.' : 'Employee added.')
      await loadData()
    } catch (error) {
      setNotice(`Could not save employee: ${error.message}`)
    }
  }

  async function deactivateEmployee(employee) {
    if (!window.confirm(`Deactivate ${employee.fullName}? They will no longer be able to sign in.`)) return
    try {
      await apiRequest(`/api/employees/${employee.id}`, { token, method: 'DELETE' })
      setNotice('Employee deactivated.')
      await loadData()
    } catch (error) {
      setNotice(`Could not deactivate employee: ${error.message}`)
    }
  }

  async function reactivateEmployee(employee) {
    if (!window.confirm(`Reactivate ${employee.fullName}? They will be able to sign in again.`)) return
    try {
      await apiRequest(`/api/employees/${employee.id}/reactivate`, { token, method: 'PATCH' })
      setNotice('Employee reactivated.')
      await loadData()
    } catch (error) {
      setNotice(`Could not reactivate employee: ${error.message}`)
    }
  }

  async function resetEmployeePassword(event) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    try {
      await apiRequest(`/api/employees/${passwordResetEmployee.id}/password`, {
        token,
        method: 'PATCH',
        body: JSON.stringify({ newPassword: form.get('newPassword') }),
      })
      setPasswordResetEmployee(null)
      setNotice(`Password reset for ${passwordResetEmployee.fullName}.`)
    } catch (error) {
      setNotice(`Could not reset password: ${error.message}`)
    }
  }

  async function refreshBranches() {
    const updatedBranches = await apiRequest(`/api/branches/store/${store.id}`, { token })
    setWorkspace((current) => {
      const selected = updatedBranches.find((item) => String(item.id) === String(current.branch?.id))
        || updatedBranches[0]
        || null
      if (selected) localStorage.setItem('tallyy.branch', String(selected.id))
      else localStorage.removeItem('tallyy.branch')
      return { ...current, branches: updatedBranches, branch: selected }
    })
  }

  async function saveBranch(event) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const workingDays = form.get('workingDays').split(',').map((day) => day.trim()).filter(Boolean)
    try {
      await apiRequest(branchModal.id ? `/api/branches/${branchModal.id}` : '/api/branches', {
        token,
        method: branchModal.id ? 'PUT' : 'POST',
        body: JSON.stringify({
          name: form.get('name').trim(),
          address: form.get('address').trim(),
          phone: form.get('phone').trim(),
          email: form.get('email').trim(),
          openTime: form.get('openTime') || null,
          closeTime: form.get('closeTime') || null,
          workingDays,
          storeId: store.id,
        }),
      })
      setBranchModal(null)
      setNotice(branchModal.id ? 'Branch details updated.' : 'Branch added.')
      await refreshBranches()
    } catch (error) {
      setNotice(`Could not save branch: ${error.message}`)
    }
  }

  async function deleteBranch(targetBranch) {
    if (!window.confirm(`Delete ${targetBranch.name}? Existing sales or inventory may prevent deletion.`)) return
    try {
      await apiRequest(`/api/branches/${targetBranch.id}`, { token, method: 'DELETE' })
      setNotice('Branch deleted.')
      await refreshBranches()
    } catch (error) {
      setNotice(`Could not delete branch: ${error.message}`)
    }
  }

  async function saveStoreDetails(event) {
    event.preventDefault()
    if (!isStoreAdmin) return
    const form = new FormData(event.currentTarget)
    try {
      const updated = await apiRequest(`/api/stores/${store.id}`, {
        token,
        method: 'PUT',
        body: JSON.stringify({
          brand: form.get('brand').trim(),
          description: form.get('description').trim(),
          storeType: form.get('storeType').trim(),
          contact: {
            address: form.get('address').trim(),
            phone: form.get('phone').trim(),
            email: form.get('email').trim(),
          },
        }),
      })
      setWorkspace((current) => ({ ...current, store: updated }))
      setNotice('Store details updated.')
    } catch (error) {
      setNotice(`Could not update store details: ${error.message}`)
    }
  }

  async function deleteStore() {
    if (!store?.id) return
    if (workspace.branches.length) {
      setNotice('Delete all branches before deleting the store.')
      return
    }
    if (!window.confirm(`Permanently delete ${store.brand}? Any remaining staff accounts will be deactivated and unassigned. Remove all branches, products, categories, and customers first. This cannot be undone.`)) return
    try {
      await apiRequest(`/api/stores/${store.id}`, { token, method: 'DELETE' })
      localStorage.removeItem('tallyy.branch')
      setWorkspace({ profile, store: null, branches: [], branch: null })
      setProducts([])
      setCategories([])
      setInventory([])
      setOrders([])
      setCustomers([])
      setEmployees([])
      setRefunds([])
      setShiftReports([])
      setWorkspaceError('')
      setNotice('Store deleted. Complete setup to create another store.')
    } catch (error) {
      setNotice(`Could not delete the store: ${error.message}`)
    }
  }

  async function saveOwnProfile(event) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    setProfileBusy(true)
    try {
      const updatedProfile = await apiRequest('/api/users/profile', {
        token,
        method: 'PATCH',
        body: JSON.stringify({
          fullName: form.get('fullName').trim(),
          phone: form.get('phone').trim(),
        }),
      })
      setWorkspace((current) => ({ ...current, profile: updatedProfile }))
      setSession((current) => {
        if (!current) return current
        const updated = { ...current, user: updatedProfile }
        localStorage.setItem(SESSION_KEY, JSON.stringify(updated))
        return updated
      })
      setNotice('Profile saved.')
    } catch (error) {
      setNotice(`Could not save your profile: ${error.message}`)
    } finally {
      setProfileBusy(false)
    }
  }

  async function changeOwnPassword(event) {
    event.preventDefault()
    const formElement = event.currentTarget
    const form = new FormData(formElement)
    setPasswordBusy(true)
    try {
      await apiRequest('/api/users/profile/password', {
        token,
        method: 'PATCH',
        body: JSON.stringify({
          currentPassword: form.get('currentPassword'),
          newPassword: form.get('newPassword'),
        }),
      })
      formElement.reset()
      setNotice('Password changed successfully.')
    } catch (error) {
      setNotice(`Could not change your password: ${error.message}`)
    } finally {
      setPasswordBusy(false)
    }
  }

  async function saveCategory(event) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    try {
      await apiRequest('/api/categories', {
        token,
        method: 'POST',
        body: JSON.stringify({ name: form.get('name').trim(), storeId: store.id }),
      })
      setCategoryModal(false)
      setNotice('Category added.')
      await loadData()
    } catch (error) {
      setNotice(`Could not add category: ${error.message}`)
    }
  }

  function addToCart(product) {
    const item = inventoryByProduct.get(String(product.id))
    const currentQuantity = cart.find((entry) => entry.product.id === product.id)?.quantity || 0
    if (!item) {
      setNotice('Add stock for this product before selling it.')
      return
    }
    if (currentQuantity >= Number(item.quantity || 0)) {
      setNotice('There is not enough stock for that quantity.')
      return
    }
    setCart((current) => {
      const existing = current.find((entry) => entry.product.id === product.id)
      if (existing) return current.map((entry) => entry.product.id === product.id ? { ...entry, quantity: entry.quantity + 1 } : entry)
      return [...current, { product, quantity: 1 }]
    })
  }

  function adjustCart(productId, delta) {
    setCart((current) => current.flatMap((entry) => {
      if (entry.product.id !== productId) return [entry]
      const quantity = entry.quantity + delta
      if (quantity <= 0) return []
      const available = Number(inventoryByProduct.get(String(productId))?.quantity || 0)
      if (quantity > available) {
        setNotice('There is not enough stock for that quantity.')
        return [entry]
      }
      return [{ ...entry, quantity }]
    }))
  }

  function clearSaleDraft() {
    setCart([])
    setSelectedCustomerId('')
    setPaymentType('CASH')
    setDiscountType('RUPEES')
    setDiscountValue('0')
    setOrderNote('')
  }

  function holdCurrentSale() {
    if (!cart.length) return
    const held = createHeldSale()
    const updated = [held, ...heldCarts]
    try {
      localStorage.setItem(heldCartStorageKey, JSON.stringify(updated))
      setHeldCarts(updated)
      clearSaleDraft()
      setNotice('Sale held. Resume it from the held sales list.')
      return true
    } catch {
      setNotice('Could not hold this sale in this browser. Check available local storage.')
      return false
    }
  }

  function resumeHeldSale(heldId) {
    const held = heldCarts.find((item) => item.id === heldId)
    if (!held) return
    const currentSale = cart.length ? createHeldSale() : null
    const updated = [
      ...(currentSale ? [currentSale] : []),
      ...heldCarts.filter((item) => item.id !== heldId),
    ]
    try {
      localStorage.setItem(heldCartStorageKey, JSON.stringify(updated))
    } catch {
      setNotice('Could not update held sales in this browser. Check available local storage.')
      return
    }
    setHeldCarts(updated)
    const resumedItems = held.items || []
    setCart(resumedItems)
    setSelectedCustomerId(held.customerId || '')
    setPaymentType(held.paymentType || 'CASH')
    setDiscountType(held.discountType || 'RUPEES')
    setDiscountValue(held.discountValue || '0')
    setOrderNote(held.note || '')
    const overStock = resumedItems
      .filter((item) => item.quantity > Number(inventoryByProduct.get(String(item.product.id))?.quantity || 0))
      .map((item) => item.product.name)
    setNotice(overStock.length
      ? `Sale resumed. Review stock for: ${overStock.join(', ')}.`
      : 'Held sale resumed.')
  }

  function createHeldSale() {
    return {
      id: `${Date.now()}`,
      items: cart,
      customerId: selectedCustomerId,
      paymentType,
      discountType,
      discountValue,
      note: orderNote,
      createdAt: new Date().toISOString(),
    }
  }

  async function openRefund(order) {
    if (isCashier && !hasOpenShift) {
      setNotice('Start your shift to sell or refund.')
      setPage('shift')
      return
    }
    setRefundOrder(order)
    setOrderRefunds([])
    setRefundError('')
    setRefundProductId(String(order.items?.[0]?.productId || order.items?.[0]?.productDto?.id || ''))
    setRefundQuantity(1)
    setRefundLoading(true)
    try {
      const refunds = await apiRequest(`/api/refunds/order/${order.id}`, { token })
      setOrderRefunds(Array.isArray(refunds) ? refunds : [])
    } catch (error) {
      setRefundError(error.message)
    } finally {
      setRefundLoading(false)
    }
  }

  async function submitRefund(event) {
    event.preventDefault()
    if (!refundOrder) return
    if (isCashier && !hasOpenShift) {
      setRefundOrder(null)
      setNotice('Start your shift to sell or refund.')
      setPage('shift')
      return
    }
    const form = new FormData(event.currentTarget)
    setRefundError('')
    try {
      const refund = await apiRequest('/api/refunds', {
        token,
        method: 'POST',
        body: JSON.stringify({
          orderId: refundOrder.id,
          productId: Number(form.get('productId')),
          quantity: Number(form.get('quantity')),
          returnToStock: form.get('returnToStock') === 'on',
          reason: form.get('reason').trim(),
        }),
      })
      setRefundOrder(null)
      setNotice(`Refund of ${formatMoney(refund.amount)} recorded.`)
      await loadData()
      if (profile.role === 'ROLE_BRANCH_CASHIER') await loadShift()
    } catch (error) {
      setRefundError(error.message)
    }
  }

  async function startShift() {
    setShiftError('')
    try {
      await apiRequest('/api/shift-reports/start', { token, method: 'POST' })
      await loadShift()
      setNotice('Shift started.')
    } catch (error) {
      setShiftError(error.message)
    }
  }

  async function endShift() {
    setShiftError('')
    try {
      const ended = await apiRequest('/api/shift-reports/end', { token, method: 'PATCH' })
      setShiftReport(ended)
      setNotice('Shift ended. Review your shift summary before signing out.')
    } catch (error) {
      setShiftError(error.message)
    }
  }

  async function checkout(event) {
    event.preventDefault()
    if (checkoutInFlightRef.current) return
    checkoutInFlightRef.current = true
    try {
      if (!branch?.id) {
        setNotice('Choose a branch before creating a sale.')
        return
      }
      if (!cart.length) return
      if (isCashier && !hasOpenShift) {
        setNotice('Start your shift to sell or refund.')
        setPage('shift')
        return
      }
      if (!selectedCustomer) {
        setNotice('Select a registered customer before placing the order.')
        customerSelectRef.current?.focus()
        return
      }
      if (!Number.isFinite(parsedDiscountValue) || parsedDiscountValue < 0
        || (discountType === 'PERCENTAGE' && parsedDiscountValue > 100)
        || (discountType === 'RUPEES' && parsedDiscountValue > cartTotal)) {
        setNotice('Enter a valid discount that does not exceed the sale total.')
        return
      }
      const cashierDiscountExceedsLimit = profile.role === 'ROLE_BRANCH_CASHIER'
        && (discountType === 'PERCENTAGE'
          ? parsedDiscountValue > CASHIER_MAX_DISCOUNT_PERCENT
          : parsedDiscountValue > cartTotal * (CASHIER_MAX_DISCOUNT_PERCENT / 100))
      if (cashierDiscountExceedsLimit) {
        setNotice(`Cashier discounts are limited to ${CASHIER_MAX_DISCOUNT_PERCENT}% of the subtotal.`)
        return
      }
      setCheckoutBusy(true)
      const order = await apiRequest('/api/orders', {
        token,
        method: 'POST',
        body: JSON.stringify({
          branchId: branch.id,
          paymentType,
          discountType,
          discountValue: parsedDiscountValue,
          note: orderNote.trim(),
          customer: selectedCustomer || null,
          items: cart.map(({ product, quantity }) => ({ productId: product.id, quantity })),
        }),
      })
      clearSaleDraft()
      setReceiptOrder(order)
      setNotice(`Sale ${order.id ? `#${order.id} ` : ''}completed successfully.`)
      await loadData()
      if (profile.role === 'ROLE_BRANCH_CASHIER') await loadShift()
    } catch (error) {
      setNotice(`Checkout failed: ${error.message}`)
    } finally {
      setCheckoutBusy(false)
      checkoutInFlightRef.current = false
    }
  }

  if (!session) return <AuthScreen onAuthenticated={authenticate} />
  if (workspaceLoading) {
    return <main className="loading-screen"><div className="brand"><span className="brand-mark">t</span><span>Tallyy</span></div><div className="loading-indicator" /><p>Opening your workspace…</p></main>
  }
  if (isPlatformAdmin) {
    return <PlatformAdminDashboard
      profile={profile}
      token={token}
      onLogout={logout}
      onProfileUpdated={(updatedProfile) => {
        setWorkspace((current) => ({ ...current, profile: updatedProfile }))
        setSession((current) => {
          if (!current) return current
          const updated = { ...current, user: updatedProfile }
          localStorage.setItem(SESSION_KEY, JSON.stringify(updated))
          return updated
        })
      }}
    />
  }
  if (store && store.status && store.status !== 'ACTIVE') {
    const statusMessage = store.status === 'PENDING'
      ? 'This store is waiting for platform approval. Store operations will be available after approval.'
      : store.status === 'REJECTED'
        ? 'This store request was rejected. Contact platform support if you believe this is a mistake.'
        : 'This store is blocked from operations. Contact platform support for assistance.'
    return <main className="setup-page">
      <header className="topbar"><div className="brand"><span className="brand-mark">t</span><span>Tallyy</span></div><button className="text-button" onClick={logout}>Sign out</button></header>
      <div className="setup-card setup-error"><span className="empty-icon"><Icon name="layers" size={22} /></span><span className="section-kicker">STORE ACCESS</span><h1>{store.brand} · {store.status.toLowerCase()}</h1><p>{statusMessage}</p></div>
    </main>
  }
  if (workspaceError) {
   return <main className="setup-page"><header className="topbar"><div className="brand"><span className="brand-mark">t</span><span>Tallyy</span></div><button className="text-button" onClick={logout}>Sign out</button></header><div className="setup-card setup-error"><span className="empty-icon"><Icon name="layers" size={22} /></span><span className="section-kicker">WORKSPACE ACCESS</span><h1>We couldn’t load your workspace.</h1><p>{workspaceError}</p><button className="button button-secondary" onClick={() => window.location.reload()}>Try again</button></div></main>
  }
  if (store && isStoreAdmin && store.status === 'ACTIVE' && workspace.branches.length === 0) {
    return <StoreSetup token={token} onComplete={setupComplete} onLogout={logout} existingStore={store} />
  }
  if (!store && isStoreAdmin) {
    return <StoreSetup token={token} onComplete={setupComplete} onLogout={logout} />
  }

  const activeNav = roleNavigation.find((item) => item.id === screen)
  const pageTitle = activeNav?.label || 'Overview'
  const setPage = (page) => {
    if (!roleNavigation.some((item) => item.id === page)) return
    setScreen(page)
    setSearch('')
    setMobileNavOpen(false)
  }

  return (
    <div className="app-shell">
      <aside className={`sidebar ${mobileNavOpen ? 'sidebar-open' : ''}`}>
        <div className="sidebar-brand">
          <div className="brand"><span className="brand-mark">t</span><span>Tallyy</span></div>
          <span className="brand-caption">STORE OPERATIONS</span>
        </div>
        <div className="store-switcher">
          <span className="store-avatar">{(store?.brand || 'T').slice(0, 1).toUpperCase()}</span>
          <span className="store-switcher-copy"><b>{store?.brand || 'Your store'}</b><small>{branch?.name || 'Choose a branch'}</small></span>
          {workspace.branches.length <= 1 && <span className="store-chevron"><Icon name="chevron" size={15} /></span>}
        </div>
        <div className="nav-section-label">WORKSPACE</div>
        <nav className="main-nav" aria-label="Main navigation">
          {roleNavigation.map((item) => <button key={item.id} className={`nav-item ${screen === item.id ? 'nav-item-active' : ''}`} onClick={() => setPage(item.id)}><Icon name={item.icon} size={18} /><span>{item.label}</span></button>)}
        </nav>
        {isStoreAdmin && <div className="sidebar-bottom"><span className="nav-section-label">YOUR PLAN</span><div className="plan-card"><span className="plan-icon"><Icon name="spark" size={17} /></span><b>Everyday, made easier.</b><p>Your store is set up and ready to grow.</p></div></div>}
        <div className="sidebar-profile">
          <span className="profile-avatar">{(profile.fullName || profile.email || 'U').slice(0, 1).toUpperCase()}</span>
          <span className="profile-details"><b>{profile.fullName || 'Team member'}</b><small>{(profile.role || 'TEAM MEMBER').replace('ROLE_', '').replaceAll('_', ' ')}</small></span>
          <button className="icon-button logout-button" title="Sign out" aria-label="Sign out" onClick={logout}><Icon name="logout" size={17} /></button>
        </div>
      </aside>
      {mobileNavOpen && <button className="mobile-backdrop" onClick={() => setMobileNavOpen(false)} aria-label="Close navigation" />}

      <main className="main-content">
        <header className="page-header">
          <div className="page-heading">
            <button className="mobile-menu icon-button" onClick={() => setMobileNavOpen(true)} aria-label="Open navigation"><Icon name="menu" /></button>
            <div><div className="breadcrumb">Workspace <span>/</span> {pageTitle}</div><h1>{screen === 'overview' ? `Good ${new Date().getHours() < 12 ? 'morning' : new Date().getHours() < 18 ? 'afternoon' : 'evening'}, ${(profile.fullName || 'there').split(' ')[0]}.` : pageTitle}</h1></div>
          </div>
          <div className="header-actions">
            {workspace.branches.length > 1 && <label className="header-branch"><Icon name="layers" size={16} /><select aria-label="Select active branch" value={branch?.id || ''} onChange={(event) => selectBranch(event.target.value)}>{workspace.branches.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}</select><Icon name="chevron" size={14} /></label>}
            <span className="header-date"><Icon name="clock" size={15} />{new Intl.DateTimeFormat('en-IN', { dateStyle: 'medium' }).format(new Date())}</span>
            <button className="profile-avatar header-avatar" title={profile.fullName || 'Profile'} aria-label="Open account settings" onClick={() => setPage('settings')}>{(profile.fullName || 'U').slice(0, 1).toUpperCase()}</button>
          </div>
        </header>

        {workspaceError && <div className="alert alert-warning">{workspaceError}</div>}
        {dataError && <div className="alert alert-warning data-warning"><span>{dataError}</span><button className="text-button" onClick={loadData}>Retry</button></div>}
        {dataLoading && <div className="sync-status"><span className="loading-indicator small" /> Syncing store data…</div>}

        {screen === 'overview' && <section className="page-body">
          <div className="welcome-banner"><div><span className="banner-kicker">YOUR STORE AT A GLANCE</span><h2>{store?.brand || 'Your store'}</h2><p>Sales and operations {isStoreOperator ? 'across your branches' : `at ${branch?.name || 'your branch'}`} today.</p></div><button className="button button-light" onClick={() => setPage('pos')}>Start a sale <Icon name="arrow" size={16} /></button><div className="banner-orb" /></div>
          <div className="metrics-grid">
            {profile.role === 'ROLE_BRANCH_MANAGER' ? <>
              <MetricCard label="Net sales today" value={formatMoney(todaySales - todayRefunds)} note="After recorded refunds" icon="receipt" accent="metric-purple" />
              <MetricCard label="Orders today" value={todayOrders.length} note="Completed branch orders" icon="bag" accent="metric-green" />
              <MetricCard label="Refunds today" value={formatMoney(todayRefunds)} note="Recorded branch returns" icon="refresh" accent="metric-orange" />
              <MetricCard label="Low stock" value={lowStock} note="Products at 5 units or fewer" icon="layers" />
            </> : isStoreOperator ? <>
              <MetricCard label="Sales today" value={formatMoney(todaySales)} note={`${todayOrders.length} order(s) across branches`} icon="receipt" accent="metric-purple" />
              <MetricCard label="Branches" value={workspace.branches.length} note="Store locations" icon="layers" accent="metric-green" />
              <MetricCard label="Products" value={products.length} note="Store catalog" icon="box" />
              <MetricCard label="Active employees" value={employees.filter((employee) => employee.active !== false).length} note="Across all branches" icon="people" accent="metric-orange" />
            </> : <>
              <MetricCard label="Sales today" value={formatMoney(todaySales)} note={`${todayOrders.length} order${todayOrders.length === 1 ? '' : 's'} recorded`} icon="receipt" accent="metric-purple" />
              <MetricCard label="Products" value={products.length.toLocaleString('en-IN')} note={`${categories.length} categories in your catalog`} icon="box" />
              <MetricCard label="Items in stock" value={inventory.reduce((total, item) => total + Number(item.quantity || 0), 0).toLocaleString('en-IN')} note={`${lowStock} item${lowStock === 1 ? '' : 's'} running low`} icon="layers" accent="metric-green" />
              <MetricCard label="Customers" value={customers.length.toLocaleString('en-IN')} note="In your customer list" icon="people" accent="metric-orange" />
            </>}
          </div>
          <div className="dashboard-grid">
            <section className="surface recent-orders">
              <div className="surface-head"><div><span className="section-kicker">{isStoreOperator ? 'ALL BRANCHES' : 'YOUR BRANCH'}</span><h2>Recent orders</h2></div><button className="text-button" onClick={() => setPage('orders')}>View all <Icon name="arrow" size={15} /></button></div>
              <OrdersTable orders={orders.slice().sort((a, b) => new Date(b.createdAt) - new Date(a.createdAt)).slice(0, 5)} compact showBranch={isStoreOperator} />
              {!orders.length && <EmptyState icon="receipt" title="No sales just yet" message="Your completed sales will show up here." action={<button className="button button-secondary" onClick={() => setPage('pos')}>Make your first sale</button>} />}
            </section>
            <section className="surface stock-panel">
              <div className="surface-head"><div><span className="section-kicker">STOCK WATCH</span><h2>Needs a look</h2></div><button className="text-button" onClick={() => setPage('inventory')}>Inventory <Icon name="arrow" size={15} /></button></div>
              {inventory.filter((item) => Number(item.quantity || 0) <= 5).slice(0, 5).map((item) => {
                const product = item.productDto || products.find((entry) => entry.id === item.productId)
                return <div className="stock-item" key={item.id || `${item.branchId}-${item.productId}`}><span className="stock-item-thumb">{product?.name?.slice(0, 1) || 'P'}</span><span className="stock-item-name"><b>{product?.name || `Product #${item.productId}`}</b><small>{product?.sku || 'No SKU'}{isStoreOperator && item.branchName ? ` · ${item.branchName}` : ''}</small></span><span className={`stock-count ${item.quantity <= 2 ? 'stock-critical' : ''}`}>{item.quantity} left</span></div>
              })}
              {!inventory.some((item) => Number(item.quantity || 0) <= 5) && <EmptyState icon="check" title="All stocked up" message="No low-stock products to flag." />}
            </section>
          </div>
          {isStoreOperator && <section className="surface store-trend-panel">
            <div className="surface-head"><div><span className="section-kicker">STORE-WIDE SALES</span><h2>Sales trend</h2></div><label className="trend-period">View by<select value={salesTrendPeriod} onChange={(event) => setSalesTrendPeriod(event.target.value)}><option value="daily">Daily · 7 days</option><option value="weekly">Weekly · 7 weeks</option><option value="monthly">Monthly · 6 months</option></select></label></div>
            <SalesTrendChart data={salesTrendData} period={salesTrendPeriod} />
          </section>}
          {profile.role === 'ROLE_BRANCH_MANAGER' && <div className="branch-insights-grid">
            <section className="surface branch-chart-card"><div className="surface-head"><div><span className="section-kicker">LAST 7 DAYS</span><h2>Daily sales</h2></div></div><SalesTrendChart data={dailySales} /></section>
            <section className="surface branch-chart-card"><div className="surface-head"><div><span className="section-kicker">TODAY</span><h2>Payment breakdown</h2></div></div><PaymentBreakdown data={paymentBreakdown} /></section>
            <section className="surface branch-chart-card"><div className="surface-head"><div><span className="section-kicker">ALL RECORDED ORDERS</span><h2>Top products</h2></div></div><ProductPerformanceChart products={productPerformance} /></section>
          </div>}
          <div className="quick-actions"><span className="section-kicker">QUICK ACTIONS</span><div className="quick-action-grid"><button onClick={() => setPage('pos')}><span className="quick-icon quick-violet"><Icon name="bag" /></span><span><b>New sale</b><small>Ring up a customer</small></span><Icon name="arrow" size={16} /></button>{isStoreOperator && <button onClick={() => { setProductModal({}); setScreen('products') }}><span className="quick-icon quick-peach"><Icon name="plus" /></span><span><b>Add a product</b><small>Grow your catalog</small></span><Icon name="arrow" size={16} /></button>}<button onClick={() => setPage('inventory')}><span className="quick-icon quick-mint"><Icon name="layers" /></span><span><b>Update stock</b><small>Keep counts accurate</small></span><Icon name="arrow" size={16} /></button></div></div>
        </section>}

        {screen === 'pos' && <section className="page-body pos-layout">
          {isCashier && !hasOpenShift && <div className="alert alert-warning shift-required-notice" role="status"><span>Start your shift to sell or refund.</span><button type="button" className="button button-secondary button-small" onClick={() => setPage('shift')}>Shift summary</button></div>}
          <div className="pos-catalog">
            <div className="pos-heading"><div><span className="section-kicker">THE COUNTER</span><h2>What are we selling?</h2></div><div className="search-field"><Icon name="search" size={17} /><input ref={productSearchRef} placeholder="Find by product name or SKU…" value={search} onChange={(event) => setSearch(event.target.value)} /></div></div>
            {!branch && <div className="alert alert-warning">You need an active branch to create sales. Ask your administrator to assign a branch.</div>}
            {filteredProducts.length ? <div className="pos-products">{filteredProducts.map((product) => {
              const stockItem = inventoryByProduct.get(String(product.id))
              return <button className="pos-product" key={product.id} onClick={() => addToCart(product)} disabled={!branch || !stockItem?.quantity}>
                <span className="product-art">{product.image ? <img src={product.image} alt="" /> : <span>{product.name?.slice(0, 1) || 'P'}</span>}</span>
                <span className="pos-product-info"><b>{product.name}</b><small>{product.categoryDto?.name || product.brand || 'Product'}</small><strong>{formatMoney(product.sellingPrice)}</strong></span>
                <span className={`product-stock ${stockItem?.quantity <= 5 ? 'product-stock-low' : ''}`}>{stockItem ? `${stockItem.quantity} in stock` : 'No stock'}</span>
              </button>
            })}</div> : <EmptyState icon="box" title="No products found" message={search ? 'Try another search or clear the search box.' : 'Add products to your catalog before making a sale.'} action={!search && isStoreOperator && <button className="button button-secondary" onClick={() => { setProductModal({}); setScreen('products') }}>Add a product</button>} />}
          </div>
          <aside className="cart-panel">
            <div className="cart-head"><div><span className="section-kicker">CURRENT SALE</span><h2>Your basket</h2></div><div className="cart-head-actions"><span className="cart-count">{cart.reduce((sum, item) => sum + item.quantity, 0)} items</span><button type="button" className="text-button" disabled={!cart.length} onClick={clearSaleDraft}>Clear</button><button type="button" className="text-button" disabled={!cart.length} onClick={holdCurrentSale}>Hold</button></div></div>
            {heldCarts.length > 0 && <div className="held-orders"><b>Held sales</b>{heldCarts.map((held) => <button type="button" key={held.id} onClick={() => resumeHeldSale(held.id)}><span>{held.items.reduce((sum, item) => sum + item.quantity, 0)} items · {formatMoney(held.items.reduce((sum, item) => sum + Number(item.product.sellingPrice || 0) * item.quantity, 0))}</span><small>Resume</small></button>)}</div>}
            <div className="cart-items">{cart.map(({ product, quantity }) => <div className="cart-item" key={product.id}><span className="cart-item-thumb">{product.name?.slice(0, 1) || 'P'}</span><span className="cart-item-copy"><b>{product.name}</b><small>{formatMoney(product.sellingPrice)} each</small></span><div className="quantity-control"><button onClick={() => adjustCart(product.id, -1)} aria-label={`Remove one ${product.name}`}>−</button><span>{quantity}</span><button onClick={() => adjustCart(product.id, 1)} aria-label={`Add one ${product.name}`}>+</button></div><b className="cart-line-total">{formatMoney(product.sellingPrice * quantity)}</b><button type="button" className="icon-button danger-icon cart-remove" onClick={() => setCart((current) => current.filter((entry) => entry.product.id !== product.id))} aria-label={`Remove ${product.name} from sale`}><Icon name="trash" size={15} /></button></div>)}
              {!cart.length && <div className="cart-empty"><span className="cart-empty-icon"><Icon name="bag" size={22} /></span><b>Your basket is empty</b><p>Choose a product to get started.</p></div>}
            </div>
            <form ref={checkoutFormRef} className="checkout-form" onSubmit={checkout}>
              <div className="checkout-customer-row">
                <label>Customer<select ref={customerSelectRef} name="customerId" value={selectedCustomerId} onChange={(event) => setSelectedCustomerId(event.target.value)} required><option value="" disabled>Select customer</option>{customers.map((customer) => <option key={customer.id} value={customer.id}>{customer.fullName}</option>)}</select></label>
                <button type="button" className="button button-secondary button-small" onClick={() => { setEditingCustomer(null); setCustomerModalForCheckout(true); setCustomerModal(true) }}>New customer</button>
              </div>
              {!selectedCustomer && <p className="checkout-note">Select a registered customer before completing the sale.</p>}
              <div className="form-grid">
                <label>Discount type<select value={discountType} onChange={(event) => setDiscountType(event.target.value)}><option value="RUPEES">Rupees</option><option value="PERCENTAGE">Percent</option></select></label>
                <label>Discount<input ref={discountInputRef} type="number" min="0" max={discountType === 'PERCENTAGE' ? (profile.role === 'ROLE_BRANCH_CASHIER' ? CASHIER_MAX_DISCOUNT_PERCENT : 100) : (profile.role === 'ROLE_BRANCH_CASHIER' ? cartTotal * (CASHIER_MAX_DISCOUNT_PERCENT / 100) : cartTotal)} step="0.01" value={discountValue} onChange={(event) => setDiscountValue(event.target.value)} /></label>
              </div>
              {profile.role === 'ROLE_BRANCH_CASHIER' && <p className="checkout-note">Cashier discounts are limited to {CASHIER_MAX_DISCOUNT_PERCENT}% of the subtotal.</p>}
              <label>Order note<input maxLength="500" value={orderNote} onChange={(event) => setOrderNote(event.target.value)} placeholder="Optional note for this sale" /></label>
              <label>Payment method<select name="paymentType" value={paymentType} onChange={(event) => setPaymentType(event.target.value)}><option value="CASH">Cash</option><option value="UPI">UPI</option><option value="CARD">Card</option></select></label>
              <div className="cart-total"><span>Subtotal</span><strong>{formatMoney(cartTotal)}</strong></div>
              {previewDiscountAmount > 0 && <div className="cart-total"><span>Discount</span><strong>-{formatMoney(previewDiscountAmount)}</strong></div>}
              <div className="cart-total"><span>Total</span><strong>{formatMoney(amountDue)}</strong></div>
              <button className="button button-primary button-wide checkout-button" disabled={!cart.length || checkoutBusy || !branch || !selectedCustomer || (isCashier && !hasOpenShift)}>{checkoutBusy ? 'Processing…' : <>Complete sale <Icon name="arrow" size={16} /></>}</button>
              <p className="checkout-note"><Icon name="check" size={14} /> Stock is checked before each item is added</p>
            </form>
          </aside>
        </section>}

        {screen === 'products' && <section className="page-body">
          <div className="toolbar"><div><span className="section-kicker">YOUR CATALOG</span><p>{products.length} products · {categories.length} categories</p></div><div className="toolbar-actions"><div className="search-field"><Icon name="search" size={17} /><input placeholder="Search products…" value={search} onChange={(event) => setSearch(event.target.value)} /></div><button className="button button-secondary" onClick={() => setCategoryModal(true)}><Icon name="plus" size={16} /> Category</button><button className="button button-primary" onClick={() => setProductModal({})}><Icon name="plus" size={16} /> Add product</button></div></div>
          <section className="surface table-surface"><ProductsTable products={filteredProducts} inventoryByProduct={inventoryByProduct} onEdit={(product) => setProductModal(product)} onDelete={deleteProduct} /></section>
        </section>}

        {screen === 'inventory' && <section className="page-body">
          <div className="toolbar"><div><span className="section-kicker">STOCK CONTROL</span><p>{branch?.name || 'No branch selected'} · {inventory.length} tracked items</p></div><button className="button button-secondary" onClick={refreshStock}>Refresh stock</button></div>
          {!branch ? <section className="surface"><EmptyState icon="layers" title="No branch assigned" message="Inventory is tracked separately for each branch." /></section> : <section className="surface table-surface"><InventoryTable key={inventoryTableKey} inventory={inventory} products={products} branches={workspace.branches} showBranch={isStoreOperator} onSave={saveStock} /></section>}
        </section>}

        {screen === 'branches' && <section className="page-body">
          <div className="toolbar"><div><span className="section-kicker">STORE LOCATIONS</span><p>{workspace.branches.length} branch(es) serving your customers</p></div><button className="button button-primary" onClick={() => setBranchModal({})}><Icon name="plus" size={16} /> Add branch</button></div>
          <section className="surface table-surface"><BranchesTable branches={workspace.branches} onEdit={setBranchModal} onDelete={deleteBranch} canDelete={isStoreAdmin} /></section>
        </section>}

        {screen === 'orders' && <section className="page-body">
          {isCashier && !hasOpenShift && <div className="alert alert-warning shift-required-notice" role="status"><span>Start your shift to sell or refund.</span><button type="button" className="button button-secondary button-small" onClick={() => setPage('shift')}>Shift summary</button></div>}
          <div className="toolbar"><div><span className="section-kicker">SALES HISTORY</span><p>{orders.length} orders · {formatMoney(orders.reduce((sum, order) => sum + Number(order.totalAmount || 0), 0))} in recorded sales</p></div><button className="button button-primary" onClick={() => setPage('pos')}><Icon name="plus" size={16} /> New sale</button></div>
          <section className="surface table-surface">{orders.length ? <OrdersTable orders={orders.slice().sort((a, b) => new Date(b.createdAt) - new Date(a.createdAt))} onView={setOrderDetails} onReceipt={setReceiptOrder} onRefund={canRefund ? openRefund : undefined} showBranch={isStoreOperator} /> : <EmptyState icon="receipt" title="Your first sale is just around the corner" message="Once you complete a checkout, the order history will appear here." action={<button className="button button-secondary" onClick={() => setPage('pos')}>Start a sale</button>} />}</section>
        </section>}

        {screen === 'refunds' && <section className="page-body">
          <div className="toolbar"><div><span className="section-kicker">RETURNS & ADJUSTMENTS</span><p>{refunds.length} refunds recorded {isStoreOperator ? 'across your store' : `for ${branch?.name || 'this branch'}`}</p></div><button className="button button-secondary" onClick={loadData}>Refresh refunds</button></div>
          <section className="surface table-surface">{refunds.length ? <RefundsTable refunds={refunds.slice().sort((a, b) => new Date(b.createdAt) - new Date(a.createdAt))} showBranch={isStoreOperator} /> : <EmptyState icon="refresh" title="No refunds recorded" message="Refunds created from an order will appear here." />}</section>
        </section>}

        {screen === 'reports' && <section className="page-body">
          <div className="toolbar report-toolbar"><div><span className="section-kicker">{isStoreOperator ? 'STORE PERFORMANCE' : 'BRANCH PERFORMANCE'}</span><p>Transactions and refunds {isStoreOperator ? 'across your store' : `for ${branch?.name || 'this branch'}`}</p></div><div className="report-filters">{isStoreOperator && <label>Branch<select value={reportBranchId} onChange={(event) => setReportBranchId(event.target.value)}><option value="all">All branches</option>{workspace.branches.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}</select></label>}<label>From<input type="date" value={reportStartDate} onChange={(event) => setReportStartDate(event.target.value)} /></label><label>To<input type="date" value={reportEndDate} onChange={(event) => setReportEndDate(event.target.value)} /></label><button className="button button-secondary" disabled={!reportOrders.length} onClick={() => downloadCsv(`tallyy-${branch?.name || 'store'}-transactions.csv`, ['Order', 'Branch', 'Date', 'Customer', 'Payment', 'Subtotal', 'Discount', 'Total'], reportOrders.map((order) => [order.id, order.branchName || workspace.branches.find((item) => String(item.id) === String(order.branchId))?.name, order.createdAt, order.customer?.fullName || 'Walk-in', order.paymentType, order.subtotalAmount ?? order.totalAmount, order.discountAmount ?? 0, order.totalAmount]))}><Icon name="download" size={16} /> Export CSV</button></div></div>
          {reportStartDate && reportEndDate && reportStartDate > reportEndDate && <div className="alert alert-error" role="alert">The start date must be on or before the end date.</div>}
          <div className="metrics-grid report-metrics"><MetricCard label="TRANSACTIONS" value={reportOrders.length} note="Orders in selected period" icon="receipt" accent="metric-purple" /><MetricCard label="NET SALES" value={formatMoney(reportSales - reportRefundTotal)} note="After recorded refunds" icon="chart" accent="metric-green" /><MetricCard label="REFUNDS" value={formatMoney(reportRefundTotal)} note={`${reportRefunds.length} refund${reportRefunds.length === 1 ? '' : 's'} recorded`} icon="refresh" accent="metric-orange" /></div>
          <section className="surface table-surface">{reportOrders.length ? <OrdersTable orders={reportOrders.slice().sort((a, b) => new Date(b.createdAt) - new Date(a.createdAt))} onView={setOrderDetails} onReceipt={setReceiptOrder} showBranch={isStoreOperator} /> : <EmptyState icon="receipt" title="No transactions in this period" message="Change the dates or complete a sale to populate this report." />}</section>
        </section>}

        {screen === 'shift-reports' && <section className="page-body">
          <div className="toolbar report-toolbar">
            <div><span className="section-kicker">{isStoreOperator ? 'STORE-WIDE CLOSEOUTS' : 'BRANCH CLOSEOUTS'}</span><p>{visibleShiftReports.length} shift report(s) {isStoreOperator ? 'across your store' : `for ${branch?.name || 'this branch'}`}</p></div>
            <div className="report-filters">
              {isStoreOperator && <label>Branch<select value={shiftReportBranchId} onChange={(event) => setShiftReportBranchId(event.target.value)}><option value="all">All branches</option>{workspace.branches.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}</select></label>}
              <button className="button button-secondary" onClick={loadData} disabled={dataLoading}>{dataLoading ? 'Refreshing…' : 'Refresh reports'}</button>
            </div>
          </div>
          <section className="surface table-surface"><ShiftReportsTable reports={visibleShiftReports} showBranch={isStoreOperator} /></section>
        </section>}

        {screen === 'employees' && <section className="page-body">
          <div className="toolbar"><div><span className="section-kicker">{isStoreOperator ? 'STORE TEAM' : 'BRANCH TEAM'}</span><p>{employees.filter((employee) => employee.active !== false).length} active employee(s) {isStoreOperator ? `across ${workspace.branches.length} branch(es)` : `at ${branch?.name || 'this branch'}`}</p></div><button className="button button-primary" onClick={() => setEmployeeModal({ role: 'ROLE_BRANCH_CASHIER', branchId: branch?.id })}><Icon name="plus" size={16} /> Add employee</button></div>
          <section className="surface table-surface"><EmployeesTable employees={employees} branches={workspace.branches} showBranch={isStoreOperator} canManageStoreManagers={isStoreAdmin} onEdit={(employee) => setEmployeeModal(employee)} onDeactivate={deactivateEmployee} onReactivate={reactivateEmployee} onResetPassword={setPasswordResetEmployee} /></section>
        </section>}

        {screen === 'settings' && <section className="page-body">
          {store && <><div className="toolbar"><div><span className="section-kicker">STORE PROFILE</span><p>{isStoreAdmin ? 'Update your store details and contact information.' : 'Store details are maintained by the owner.'}</p></div></div>
            <section className="surface settings-surface"><form className="form-stack" onSubmit={saveStoreDetails}>
              <label>Store name<input name="brand" defaultValue={store.brand || ''} readOnly={!isStoreAdmin} required /></label>
              <label>Description<textarea name="description" rows="3" maxLength="1000" defaultValue={store.description || ''} readOnly={!isStoreAdmin} /></label>
              <label>Store type<input name="storeType" defaultValue={store.storeType || ''} readOnly={!isStoreAdmin} /></label>
              <label>Address<input name="address" defaultValue={store.contact?.address || ''} readOnly={!isStoreAdmin} /></label>
              <div className="form-grid"><label>Contact phone<input name="phone" type="tel" defaultValue={store.contact?.phone || ''} readOnly={!isStoreAdmin} /></label><label>Contact email<input name="email" type="email" defaultValue={store.contact?.email || ''} readOnly={!isStoreAdmin} /></label></div>
              {isStoreAdmin && <button className="button button-primary">Save store details</button>}
            </form></section></>}
          {isStoreAdmin && store && <section className="surface settings-surface settings-danger-zone">
            <div><span className="section-kicker">DANGER ZONE</span><h2>Delete store</h2><p>Delete all branches and store products, categories, and customers first. Any remaining staff accounts will be deactivated and unassigned.</p></div>
            <button className="button button-danger" onClick={deleteStore} disabled={workspace.branches.length > 0}>Delete store</button>
          </section>}
          <section className="surface settings-surface">
            <div className="surface-head"><div><span className="section-kicker">YOUR ACCOUNT</span><h2>Profile</h2></div></div>
            <form className="form-stack" onSubmit={saveOwnProfile}>
              <label>Full name<input name="fullName" defaultValue={profile.fullName || ''} maxLength="120" required /></label>
              <label>Email<input value={profile.email || ''} readOnly /></label>
              <label>Phone<input name="phone" type="tel" defaultValue={profile.phone || ''} maxLength="32" /></label>
              <button className="button button-primary" disabled={profileBusy}>{profileBusy ? 'Saving…' : 'Save profile'}</button>
            </form>
          </section>
          <section className="surface settings-surface">
            <div className="surface-head"><div><span className="section-kicker">ACCOUNT SECURITY</span><h2>Change your password</h2></div></div>
            <form className="form-stack" onSubmit={changeOwnPassword}>
              <label>Current password<input name="currentPassword" type="password" autoComplete="current-password" required /></label>
              <label>New password<input name="newPassword" type="password" minLength="8" maxLength="72" autoComplete="new-password" required /><small className="field-help">Use 8–72 characters.</small></label>
              <button className="button button-primary" disabled={passwordBusy}>{passwordBusy ? 'Updating…' : 'Update password'}</button>
            </form>
          </section>
        </section>}

        {screen === 'customers' && <section className="page-body">
          <div className="toolbar"><div><span className="section-kicker">PEOPLE WHO KEEP YOU GOING</span><p>{customers.length} customers in your list</p></div><div className="toolbar-actions"><div className="search-field"><Icon name="search" size={17} /><input placeholder="Search customers…" value={search} onChange={(event) => setSearch(event.target.value)} /></div><button className="button button-primary" onClick={() => { setEditingCustomer(null); setCustomerModalForCheckout(false); setCustomerModal(true) }}><Icon name="plus" size={16} /> Add customer</button></div></div>
          <section className="surface table-surface"><CustomersTable customers={filteredCustomers} onEdit={(customer) => { setEditingCustomer(customer); setCustomerModalForCheckout(false); setCustomerModal(true) }} /></section>
        </section>}

        {screen === 'shift' && <section className="page-body shift-page">
          <div className="toolbar"><div><span className="section-kicker">CASHIER CLOSEOUT</span><p>Review your sales and payment totals for this shift.</p></div><button className="button button-secondary" onClick={loadShift} disabled={shiftLoading}>{shiftLoading ? 'Refreshing…' : 'Refresh summary'}</button></div>
          {shiftError && <div className="alert alert-error" role="alert">{shiftError}</div>}
          {shiftLoading && !shiftReport ? <div className="surface"><div className="loading-indicator" /></div> : !shiftReport ? <section className="surface shift-empty"><EmptyState icon="clock" title="No shift is open" message="Start a shift before processing sales so the cashier closeout can capture them." action={<button className="button button-primary" onClick={startShift}>Start shift</button>} /></section> : <>
            <section className="metrics-grid shift-metrics">
              <MetricCard icon="receipt" label="SALES" value={shiftReport.totalOrders ?? 0} note="Completed orders" accent="metric-purple" />
              <MetricCard icon="wallet" label="GROSS SALES" value={formatMoney(shiftReport.totalSales ?? 0)} note="Before refunds" accent="metric-green" />
              <MetricCard icon="refresh" label="REFUNDS" value={formatMoney(shiftReport.totalRefunds ?? 0)} note="Recorded this shift" accent="metric-orange" />
              <MetricCard icon="chart" label="NET SALES" value={formatMoney(shiftReport.netSale ?? ((shiftReport.totalSales ?? 0) - (shiftReport.totalRefunds ?? 0)))} note={shiftReport.shiftEnd ? 'Shift closed' : 'Current shift'} />
            </section>
            <section className="surface shift-summary">
              <div className="surface-head"><div><span className="section-kicker">PAYMENT BREAKDOWN</span><h2>Sales by payment method</h2></div><span className={`status-pill ${shiftReport.shiftEnd ? 'status-pill-closed' : 'status-pill-active'}`}>{shiftReport.shiftEnd ? 'Closed' : 'Open'}</span></div>
              {shiftReport.paymentSummaries?.length ? <div className="payment-breakdown">{shiftReport.paymentSummaries.map((payment) => {
                const sales = Number(shiftReport.totalSales ?? shiftReport.totalAmount ?? 0)
                const amount = Number(payment.totalAmount ?? payment.amount ?? 0)
                const share = sales > 0 ? Math.min(100, amount / sales * 100) : 0
                return <div className="payment-breakdown-row" key={payment.type || payment.paymentType}><div className="payment-breakdown-label"><span>{payment.type || payment.paymentType || 'Other'}</span><b>{formatMoney(amount)}</b></div><div className="payment-breakdown-track"><span style={{ width: `${share}%` }} /></div><small>{payment.transactionCount ?? payment.count ?? 0} transactions</small></div>
              })}</div> : <EmptyState icon="chart" title="No payments recorded" message="Payment totals will appear after you complete sales." />}
              <div className="shift-meta"><span>Started <b>{formatDate(shiftReport.shiftStart)}</b></span>{shiftReport.shiftEnd && <span>Ended <b>{formatDate(shiftReport.shiftEnd)}</b></span>}<span>Cashier <b>{shiftReport.cashier?.fullName || profile.fullName || profile.email}</b></span></div>
              {!shiftReport.shiftEnd ? <button className="button button-primary" onClick={endShift}>End shift</button> : <button className="button button-primary" onClick={startShift}>Start new shift</button>}
            </section>
          </>}
        </section>}
        <footer className="page-footer"><span>Made for the people behind the counter.</span><span>TALLYY <b>·</b> {store?.brand || 'YOUR STORE'}</span></footer>
      </main>

      {notice && <div className="toast" role="status">{notice}<button className="icon-button" onClick={() => setNotice('')} aria-label="Dismiss"><Icon name="close" size={16} /></button></div>}

      {productModal && <Modal title={productModal.id ? 'Edit product' : 'Add a product'} onClose={() => setProductModal(null)}>
        {!categories.length ? <div className="modal-body"><EmptyState icon="layers" title="Create a category first" message="Products need a category. Add one to organize your catalog." action={<button className="button button-secondary" onClick={() => { setProductModal(null); setCategoryModal(true) }}>Add a category</button>} /></div> : <form className="form-stack modal-body" onSubmit={saveProduct}>
          <label>Product name<input name="name" defaultValue={productModal.name || ''} required /></label>
          <div className="form-grid"><label>SKU<input name="sku" defaultValue={productModal.sku || ''} /></label><label>Brand<input name="brand" defaultValue={productModal.brand || ''} /></label></div>
          <div className="form-grid"><label>Price<input name="sellingPrice" type="number" step="0.01" min="0" defaultValue={productModal.sellingPrice ?? ''} required /></label><label>MRP<input name="mrp" type="number" step="0.01" min="0" defaultValue={productModal.mrp ?? ''} required /></label></div>
          <label>Category<select name="categoryId" defaultValue={productModal.categoryId || productModal.categoryDto?.id || ''} required><option value="" disabled>Select category</option>{categories.map((category) => <option key={category.id} value={category.id}>{category.name}</option>)}</select></label>
          <label>Description<textarea name="description" rows="3" maxLength="1000" defaultValue={productModal.description || ''} /></label>
          <label>Image URL<input name="image" type="url" maxLength="2048" defaultValue={productModal.image || ''} placeholder="https://…" /></label>
          <div className="modal-actions"><button type="button" className="button button-secondary" onClick={() => setProductModal(null)}>Cancel</button><button className="button button-primary">{productModal.id ? 'Save changes' : 'Add product'}</button></div>
        </form>}
      </Modal>}

      {categoryModal && <Modal title="Add a category" onClose={() => setCategoryModal(false)}><form className="form-stack modal-body" onSubmit={saveCategory}><label>Category name<input name="name" placeholder="e.g. Pantry, Accessories" required autoFocus /></label><div className="modal-actions"><button type="button" className="button button-secondary" onClick={() => setCategoryModal(false)}>Cancel</button><button className="button button-primary">Add category</button></div></form></Modal>}

      {customerModal && <Modal title={editingCustomer ? 'Edit customer' : 'Add a customer'} onClose={() => { setCustomerModal(false); setEditingCustomer(null); setCustomerModalForCheckout(false) }}><form className="form-stack modal-body" onSubmit={saveCustomer}><label>Full name<input name="fullName" defaultValue={editingCustomer?.fullName || ''} required autoFocus /></label><label>Email<input name="email" type="email" defaultValue={editingCustomer?.email || ''} /></label><label>Phone<input name="phone" type="tel" defaultValue={editingCustomer?.phone || ''} /></label><div className="modal-actions"><button type="button" className="button button-secondary" onClick={() => { setCustomerModal(false); setEditingCustomer(null); setCustomerModalForCheckout(false) }}>Cancel</button><button className="button button-primary">{editingCustomer ? 'Save changes' : 'Add customer'}</button></div></form></Modal>}

      {employeeModal && <Modal title={employeeModal.id ? 'Edit employee' : 'Add an employee'} onClose={() => setEmployeeModal(null)}><form className="form-stack modal-body" onSubmit={saveEmployee}>
        <label>Full name<input name="fullName" defaultValue={employeeModal.fullName || ''} required autoFocus /></label>
        <label>Email<input name="email" type="email" defaultValue={employeeModal.email || ''} required /></label>
        <label>Phone<input name="phone" type="tel" defaultValue={employeeModal.phone || ''} /></label>
        {!employeeModal.id && isStoreOperator && <label>Role<select name="role" value={employeeModal.role || 'ROLE_BRANCH_CASHIER'} onChange={(event) => setEmployeeModal((current) => ({ ...current, role: event.target.value }))}><option value="ROLE_BRANCH_CASHIER">Cashier</option><option value="ROLE_BRANCH_MANAGER">Branch manager</option>{isStoreAdmin && <option value="ROLE_STORE_MANAGER">Store manager</option>}</select></label>}
        {!employeeModal.id && isStoreOperator && employeeModal.role !== 'ROLE_STORE_MANAGER' && <label>Assigned branch<select name="branchId" value={employeeModal.branchId || ''} onChange={(event) => setEmployeeModal((current) => ({ ...current, branchId: event.target.value }))} required><option value="" disabled>Select branch</option>{workspace.branches.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}</select></label>}
        {employeeModal.id && isStoreOperator && employeeModal.role !== 'ROLE_STORE_MANAGER' && <label>Assigned branch<select name="branchId" defaultValue={employeeModal.branchId || ''} required><option value="" disabled>Select branch</option>{workspace.branches.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}</select></label>}
        {!employeeModal.id && <label>Temporary password<input name="password" type="password" minLength="8" maxLength="72" required autoComplete="new-password" /><small className="field-help">Share this securely with the employee; they can sign in using this email.</small></label>}
        <div className="modal-actions"><button type="button" className="button button-secondary" onClick={() => setEmployeeModal(null)}>Cancel</button><button className="button button-primary">{employeeModal.id ? 'Save changes' : 'Create employee'}</button></div>
      </form></Modal>}

      {branchModal && <Modal title={branchModal.id ? 'Edit branch' : 'Add a branch'} onClose={() => setBranchModal(null)}><form className="form-stack modal-body" onSubmit={saveBranch}>
        <label>Branch name<input name="name" defaultValue={branchModal.name || ''} required autoFocus /></label>
        <label>Address<input name="address" defaultValue={branchModal.address || ''} /></label>
        <div className="form-grid"><label>Phone<input name="phone" type="tel" defaultValue={branchModal.phone || ''} /></label><label>Email<input name="email" type="email" defaultValue={branchModal.email || ''} /></label></div>
        <div className="form-grid"><label>Opens<input name="openTime" type="time" defaultValue={branchModal.openTime?.slice(0, 5) || ''} /></label><label>Closes<input name="closeTime" type="time" defaultValue={branchModal.closeTime?.slice(0, 5) || ''} /></label></div>
        <label>Working days<input name="workingDays" defaultValue={branchModal.workingDays?.join(', ') || 'Monday, Tuesday, Wednesday, Thursday, Friday, Saturday'} placeholder="Monday, Tuesday, …" /></label>
        <div className="modal-actions"><button type="button" className="button button-secondary" onClick={() => setBranchModal(null)}>Cancel</button><button className="button button-primary">{branchModal.id ? 'Save changes' : 'Create branch'}</button></div>
      </form></Modal>}

      {passwordResetEmployee && <Modal title={`Reset password · ${passwordResetEmployee.fullName}`} onClose={() => setPasswordResetEmployee(null)}><form className="form-stack modal-body" onSubmit={resetEmployeePassword}>
        <label>New password<input name="newPassword" type="password" minLength="8" maxLength="72" required autoComplete="new-password" autoFocus /></label>
        <div className="modal-actions"><button type="button" className="button button-secondary" onClick={() => setPasswordResetEmployee(null)}>Cancel</button><button className="button button-primary">Reset password</button></div>
      </form></Modal>}

      {orderDetails && <Modal title={`Order #${orderDetails.id}`} onClose={() => setOrderDetails(null)}><div className="modal-body order-detail">
        <div className="order-detail-meta"><span>{formatDate(orderDetails.createdAt)}</span><span>{orderDetails.customer?.fullName || 'Walk-in customer'}</span><span>{orderDetails.paymentType || 'Payment not recorded'}</span></div>
        <div className="receipt-lines">{(orderDetails.items || []).map((item) => <div className="receipt-line" key={item.id || item.productId}><span>{item.productDto?.name || `Product #${item.productId}`} <small>× {item.quantity}</small></span><b>{formatMoney(item.price)}</b></div>)}</div>
        <div className="receipt-totals"><div><span>Subtotal</span><b>{formatMoney(orderDetails.subtotalAmount ?? orderDetails.totalAmount)}</b></div>{Number(orderDetails.discountAmount) > 0 && <div><span>Discount</span><b>-{formatMoney(orderDetails.discountAmount)}</b></div>}<div className="receipt-grand-total"><span>Total</span><b>{formatMoney(orderDetails.totalAmount)}</b></div></div>
        {orderDetails.note && <p className="order-note"><b>Note:</b> {orderDetails.note}</p>}
        <div className="modal-actions"><button className="button button-secondary" onClick={() => { setReceiptOrder(orderDetails); setOrderDetails(null) }}>Print receipt</button>{canRefund && <button className="button button-primary" onClick={() => { setRefundOrder(orderDetails); setOrderDetails(null); openRefund(orderDetails) }}>Refund items</button>}</div>
      </div></Modal>}

      {receiptOrder && <Modal title={`Receipt · Order #${receiptOrder.id}`} onClose={() => setReceiptOrder(null)}><section id="tallyy-receipt" className="receipt-print">
        <div className="receipt-brand">{store?.brand || 'Tallyy'}</div><p>{branch?.name || receiptOrder.branch?.name || 'Store branch'}</p><p>{branch?.address || ''}{branch?.phone ? ` · ${branch.phone}` : ''}</p>
        <hr /><div className="receipt-order-meta"><span>Receipt #{receiptOrder.id}</span><span>{formatDate(receiptOrder.createdAt)}</span></div><p>Customer: {receiptOrder.customer?.fullName || 'Walk-in'}</p>
        <div className="receipt-lines">{(receiptOrder.items || []).map((item) => <div className="receipt-line" key={item.id || item.productId}><span>{item.productDto?.name || `Product #${item.productId}`} <small>× {item.quantity}</small></span><b>{formatMoney(item.price)}</b></div>)}</div>
        <div className="receipt-totals"><div><span>Subtotal</span><b>{formatMoney(receiptOrder.subtotalAmount ?? receiptOrder.totalAmount)}</b></div>{Number(receiptOrder.discountAmount) > 0 && <div><span>Discount</span><b>-{formatMoney(receiptOrder.discountAmount)}</b></div>}<div className="receipt-grand-total"><span>Total paid</span><b>{formatMoney(receiptOrder.totalAmount)}</b></div></div>
        <p>Payment: {receiptOrder.paymentType || '—'}</p>{receiptOrder.note && <p>Note: {receiptOrder.note}</p>}<p className="receipt-thanks">Thank you for shopping with us.</p>
        <button className="button button-primary receipt-print-button" onClick={() => window.print()}><Icon name="receipt" size={16} /> Print receipt</button>
      </section></Modal>}

      {refundOrder && <Modal title={`Refund order #${refundOrder.id}`} onClose={() => setRefundOrder(null)}><div className="modal-body refund-body">
        {refundLoading && <div className="sync-status"><span className="loading-indicator small" /> Loading previous refunds…</div>}
        {refundError && <div className="alert alert-error" role="alert">{refundError}</div>}
        {!refundLoading && !refundError && !refundableItems.length && <EmptyState icon="refresh" title="Nothing left to refund" message="All order items have already been refunded or this order has no refundable item details." />}
        {!refundLoading && !refundError && refundableItems.length > 0 && <form className="form-stack" onSubmit={submitRefund}>
          <label>Product<select name="productId" value={refundProductId} onChange={(event) => { setRefundProductId(event.target.value); setRefundQuantity(1) }}>{refundableItems.map((item) => {
            const refunded = orderRefunds.filter((refund) => String(refund.productId) === String(item.productId)).reduce((sum, refund) => sum + Number(refund.quantity || 0), 0)
            return <option key={item.productId} value={item.productId}>{item.productName} · {Number(item.quantity) - refunded} left to refund</option>
          })}</select></label>
          <label>Quantity<input name="quantity" type="number" min="1" max={selectedRefundItem ? selectedRefundItem.quantity - orderRefunds.filter((refund) => String(refund.productId) === String(selectedRefundItem.productId)).reduce((sum, refund) => sum + Number(refund.quantity || 0), 0) : 1} value={refundQuantity} onChange={(event) => setRefundQuantity(event.target.value)} required /></label>
          <label>Reason<textarea name="reason" rows="2" maxLength="1000" placeholder="Optional reason for this refund" /></label>
          <label className="checkbox-label"><input type="checkbox" name="returnToStock" defaultChecked /> Return item to branch stock</label>
          <p className="refund-help">The refund amount is calculated from the original discounted sale price.</p>
          <div className="modal-actions"><button type="button" className="button button-secondary" onClick={() => setRefundOrder(null)}>Cancel</button><button className="button button-primary" disabled={refundLoading}>Record refund</button></div>
        </form>}
      </div></Modal>}

      <div className="sr-only" aria-live="polite">{dataLoading ? 'Updating store data' : ''}</div>
    </div>
  )
}

function ProductsTable({ products, inventoryByProduct, onEdit, onDelete }) {
  if (!products.length) return <EmptyState icon="box" title="Your catalog is ready for its first product" message="Add the things you sell to keep them organized and ready at checkout." />
  return <div className="table-scroll"><table><thead><tr><th>PRODUCT</th><th>SKU</th><th>CATEGORY</th><th>PRICE</th><th>STOCK</th><th aria-label="Actions" /></tr></thead><tbody>{products.map((product) => {
    const stock = inventoryByProduct.get(String(product.id))
    return <tr key={product.id}><td><div className="table-product"><span className="product-thumb">{product.image ? <img src={product.image} alt="" /> : product.name?.slice(0, 1)}</span><span><b>{product.name}</b><small>{product.brand || 'No brand'}</small></span></div></td><td className="muted-cell">{product.sku || '—'}</td><td><span className="category-pill">{product.categoryDto?.name || 'Uncategorized'}</span></td><td className="price-cell">{formatMoney(product.sellingPrice)}</td><td><span className={`stock-pill ${stock?.quantity <= 5 ? 'stock-pill-low' : ''}`}>{stock ? `${stock.quantity} units` : 'Not tracked'}</span></td><td><div className="row-actions"><button className="icon-button" onClick={() => onEdit(product)} title="Edit product" aria-label={`Edit ${product.name}`}><Icon name="edit" size={16} /></button><button className="icon-button danger-icon" onClick={() => onDelete(product)} title="Delete product" aria-label={`Delete ${product.name}`}><Icon name="trash" size={16} /></button></div></td></tr>
  })}</tbody></table></div>
}

function InventoryTable({ inventory, products, branches, showBranch = false, onSave }) {
  const [quantities, setQuantities] = useState({})
  if (!products.length) return <EmptyState icon="box" title="Add products to start tracking stock" message="Your catalog is empty. Add products first, then set the quantity available at this branch." />
  const rows = branches.flatMap((managedBranch) => products.map((product) => {
    const stock = inventory.find((item) => String(item.branchId ?? item.branchDto?.id) === String(managedBranch.id)
      && String(item.productId ?? item.productDto?.id) === String(product.id))
    return stock || { productId: product.id, productDto: product, branchId: managedBranch.id, branchName: managedBranch.name, quantity: 0 }
  }))
  return <div className="table-scroll"><table><thead><tr>{showBranch && <th>BRANCH</th>}<th>PRODUCT</th><th>SKU</th><th>ON HAND</th><th>STATUS</th><th /></tr></thead><tbody>{rows.map((item) => {
    const product = item.productDto || products.find((entry) => entry.id === item.productId)
    const productId = item.productId ?? product?.id
    const branchId = item.branchId ?? item.branchDto?.id
    const quantityKey = `${branchId}.${productId}`
    const value = quantities[quantityKey] ?? item.quantity ?? 0
    async function saveRow() {
      const saved = await onSave({ ...item, productId, branchId }, value)
      if (saved) {
        setQuantities((current) => {
          const updated = { ...current }
          delete updated[quantityKey]
          return updated
        })
      }
    }
    return <tr key={item.id || quantityKey}>{showBranch && <td>{item.branchName || item.branchDto?.name || branches.find((entry) => String(entry.id) === String(branchId))?.name || 'Branch'}</td>}<td><div className="table-product"><span className="product-thumb">{product?.name?.slice(0, 1) || 'P'}</span><span><b>{product?.name || 'Product'}</b><small>{product?.brand || '—'}</small></span></div></td><td className="muted-cell">{product?.sku || '—'}</td><td><input className="stock-input" type="number" min="0" step="1" value={value} onChange={(event) => setQuantities((current) => ({ ...current, [quantityKey]: event.target.value }))} aria-label={`Quantity for ${product?.name || 'product'} at ${item.branchName || 'branch'}`} /></td><td><span className={`stock-pill ${Number(value) <= 5 ? 'stock-pill-low' : ''}`}>{Number(value) <= 5 ? 'Low stock' : 'In stock'}</span></td><td><button className="button button-secondary button-small" onClick={saveRow}>Save</button></td></tr>
  })}</tbody></table></div>
}

function OrdersTable({ orders, compact = false, showBranch = false, onView, onReceipt, onRefund }) {
  if (!orders.length) return null
  const hasActions = onView || onReceipt || onRefund
  return <div className="table-scroll"><table><thead><tr><th>ORDER</th><th>DATE</th><th>CUSTOMER</th>{showBranch && <th>BRANCH</th>}<th>PAYMENT</th><th className="align-right">TOTAL</th>{hasActions && <th aria-label="Actions" />}</tr></thead><tbody>{orders.map((order) => <tr key={order.id}><td><span className="order-id">#{order.id}</span></td><td className="muted-cell">{formatDate(order.createdAt)}</td><td>{order.customer?.fullName || 'Walk-in'}</td>{showBranch && <td>{order.branchName || `Branch #${order.branchId}`}</td>}<td><span className="payment-pill">{order.paymentType || '—'}</span></td><td className="align-right price-cell">{formatMoney(order.totalAmount)}</td>{hasActions && <td><div className="row-actions">{onView && <button className="icon-button" onClick={() => onView(order)} title="View order" aria-label={`View order ${order.id}`}><Icon name="search" size={16} /></button>}{onReceipt && <button className="icon-button" onClick={() => onReceipt(order)} title="Print receipt" aria-label={`Print receipt for order ${order.id}`}><Icon name="receipt" size={16} /></button>}{onRefund && <button className="icon-button" onClick={() => onRefund(order)} title="Refund items" aria-label={`Refund order ${order.id}`}><Icon name="refresh" size={16} /></button>}</div></td>}</tr>)}</tbody></table>{compact && <div className="table-fade" />}</div>
}

function CustomersTable({ customers, onEdit }) {
  if (!customers.length) return <EmptyState icon="people" title="Your regulars will be right here" message="Add customers to keep their contact details handy at checkout." />
  return <div className="table-scroll"><table><thead><tr><th>CUSTOMER</th><th>EMAIL</th><th>PHONE</th><th>ADDED</th>{onEdit && <th aria-label="Actions" />}</tr></thead><tbody>{customers.map((customer) => <tr key={customer.id}><td><div className="table-product"><span className="customer-avatar">{customer.fullName?.slice(0, 1) || 'C'}</span><span><b>{customer.fullName}</b></span></div></td><td className="muted-cell">{customer.email || '—'}</td><td>{customer.phone || '—'}</td><td className="muted-cell">{formatDate(customer.createdAt)}</td>{onEdit && <td><button className="icon-button" onClick={() => onEdit(customer)} title="Edit customer" aria-label={`Edit ${customer.fullName}`}><Icon name="edit" size={16} /></button></td>}</tr>)}</tbody></table></div>
}

function SalesTrendChart({ data, period = 'daily' }) {
  const maximum = Math.max(1, ...data.map((item) => item.total))
  const points = data.map((item, index) => {
    const x = data.length <= 1 ? 320 : 24 + index * (592 / (data.length - 1))
    const y = 158 - (item.total / maximum) * 126
    return `${x},${y}`
  }).join(' ')
  return <div className="sales-trend">
    <svg viewBox="0 0 640 190" role="img" aria-label={`${period} sales trend`}>
      <line x1="20" y1="160" x2="620" y2="160" className="chart-axis" />
      <polyline points={points} className="sales-line" />
      {data.map((item, index) => {
        const x = data.length <= 1 ? 320 : 24 + index * (592 / (data.length - 1))
        const y = 158 - (item.total / maximum) * 126
        return <circle key={item.date.toISOString()} cx={x} cy={y} r="4" className="sales-dot"><title>{formatDate(item.date)}: {formatMoney(item.total)}</title></circle>
      })}
    </svg>
    <div className="sales-trend-labels">{data.map((item) => <span key={item.date.toISOString()}><b>{item.label || new Intl.DateTimeFormat('en-IN', { weekday: 'short' }).format(item.date)}</b><small>{formatMoney(item.total)}</small></span>)}</div>
  </div>
}

function PaymentBreakdown({ data }) {
  const total = data.reduce((sum, item) => sum + item.amount, 0)
  return <div className="manager-payment-list">{data.map((item) => <div className="manager-payment-item" key={item.type}>
    <div><span className={`payment-type-dot payment-${item.type.toLowerCase()}`} /><b>{item.type}</b><span>{item.count} order{item.count === 1 ? '' : 's'}</span><strong>{formatMoney(item.amount)}</strong></div>
    <div className="payment-breakdown-track"><span style={{ width: `${total ? item.amount / total * 100 : 0}%` }} /></div>
  </div>)}</div>
}

function ProductPerformanceChart({ products }) {
  if (!products.length) return <EmptyState icon="box" title="No product sales yet" message="Product performance will appear after the first order." />
  const maximum = Math.max(1, ...products.map((product) => product.quantity))
  return <div className="product-performance">{products.map((product, index) => <div className="performance-item" key={product.name}>
    <div className="performance-label"><span><i>{index + 1}</i>{product.name}</span><b>{product.quantity} sold</b></div>
    <div className="payment-breakdown-track"><span style={{ width: `${product.quantity / maximum * 100}%` }} /></div>
  </div>)}</div>
}

function RefundsTable({ refunds, showBranch = false }) {
  if (!refunds.length) return <EmptyState icon="refresh" title="No refunds recorded" message="Refunds created for this branch will be listed here." />
  return <div className="table-scroll"><table><thead><tr><th>REFUND</th><th>DATE</th><th>PRODUCT</th>{showBranch && <th>BRANCH</th>}<th>QTY</th><th>CASHIER</th><th className="align-right">AMOUNT</th></tr></thead><tbody>{refunds.map((refund) => <tr key={refund.id}><td><span className="order-id">#{refund.id}</span></td><td className="muted-cell">{formatDate(refund.createdAt)}</td><td>Order #{refund.orderId} · Product #{refund.productId}</td>{showBranch && <td>{refund.branchName || `Branch #${refund.branchId}`}</td>}<td>{refund.quantity ?? '—'}</td><td>{refund.cashierName || '—'}</td><td className="align-right price-cell">{formatMoney(refund.amount)}</td></tr>)}</tbody></table></div>
}

function ShiftReportsTable({ reports, showBranch = false }) {
  if (!reports.length) return <EmptyState icon="clock" title="No shift reports yet" message="Cashier shifts will appear here after they are started." />
  const sortedReports = reports.slice().sort((left, right) => new Date(right.shiftStart) - new Date(left.shiftStart))
  return <div className="table-scroll"><table><thead><tr><th>CASHIER</th>{showBranch && <th>BRANCH</th>}<th>STARTED</th><th>ENDED</th><th className="align-right">SALES</th><th className="align-right">REFUNDS</th><th className="align-right">NET</th></tr></thead><tbody>{sortedReports.map((report) => <tr key={report.id}><td><b>{report.cashier?.fullName || `Cashier #${report.cashierId}`}</b></td>{showBranch && <td>{report.branchName || `Branch #${report.branchId}`}</td>}<td className="muted-cell">{formatDate(report.shiftStart)}</td><td className="muted-cell">{report.shiftEnd ? formatDate(report.shiftEnd) : 'In progress'}</td><td className="align-right">{formatMoney(report.totalSales || 0)}</td><td className="align-right">{formatMoney(report.totalRefunds || 0)}</td><td className="align-right price-cell">{formatMoney(report.netSale ?? (Number(report.totalSales || 0) - Number(report.totalRefunds || 0)))}</td></tr>)}</tbody></table></div>
}

function EmployeesTable({ employees, branches = [], showBranch = false, canManageStoreManagers = false, onEdit, onDeactivate, onReactivate, onResetPassword }) {
  if (!employees.length) return <EmptyState icon="people" title="No employees assigned" message="Add the employees who work in your store." />
  return <div className="table-scroll"><table><thead><tr><th>EMPLOYEE</th><th>ROLE</th>{showBranch && <th>BRANCH</th>}<th>EMAIL</th><th>PHONE</th><th>STATUS</th><th aria-label="Actions" /></tr></thead><tbody>{employees.map((employee) => <tr key={employee.id}>
    <td><div className="table-product"><span className="customer-avatar">{employee.fullName?.slice(0, 1) || 'C'}</span><span><b>{employee.fullName}</b></span></div></td>
    <td><span className="category-pill">{(employee.role || '').replace('ROLE_BRANCH_', '').replace('ROLE_STORE_', '').replaceAll('_', ' ')}</span></td>
    {showBranch && <td>{branches.find((item) => String(item.id) === String(employee.branchId))?.name || '—'}</td>}
    <td className="muted-cell">{employee.email}</td><td>{employee.phone || '—'}</td>
    <td><span className={`status-pill ${employee.active === false ? 'status-pill-closed' : 'status-pill-active'}`}>{employee.active === false ? 'Inactive' : 'Active'}</span></td>
    <td><div className="row-actions">{employee.active !== false && (employee.role !== 'ROLE_STORE_MANAGER' || canManageStoreManagers) && <><button className="icon-button" onClick={() => onEdit(employee)} title="Edit employee" aria-label={`Edit ${employee.fullName}`}><Icon name="edit" size={16} /></button><button className="icon-button" onClick={() => onResetPassword(employee)} title="Reset password" aria-label={`Reset password for ${employee.fullName}`}><Icon name="key" size={16} /></button><button className="icon-button danger-icon" onClick={() => onDeactivate(employee)} title="Deactivate employee" aria-label={`Deactivate ${employee.fullName}`}><Icon name="close" size={16} /></button></>}{employee.active === false && (employee.role !== 'ROLE_STORE_MANAGER' || canManageStoreManagers) && <><button className="icon-button" onClick={() => onEdit(employee)} title="Edit employee" aria-label={`Edit ${employee.fullName}`}><Icon name="edit" size={16} /></button><button className="icon-button" onClick={() => onReactivate(employee)} title="Reactivate employee" aria-label={`Reactivate ${employee.fullName}`}><Icon name="check" size={16} /></button></>}</div></td>
  </tr>)}</tbody></table></div>
}

function BranchesTable({ branches, onEdit, onDelete, canDelete = false }) {
  if (!branches.length) return <EmptyState icon="layers" title="No branches yet" message="Add your first branch to begin tracking local sales and inventory." />
  return <div className="table-scroll"><table><thead><tr><th>BRANCH</th><th>ADDRESS</th><th>PHONE</th><th>HOURS</th><th>MANAGER</th><th aria-label="Actions" /></tr></thead><tbody>{branches.map((item) => <tr key={item.id}>
    <td><div className="table-product"><span className="customer-avatar">{item.name?.slice(0, 1) || 'B'}</span><span><b>{item.name}</b><small>{item.workingDays?.join(', ') || 'Working days not set'}</small></span></div></td>
    <td>{item.address || '—'}</td><td>{item.phone || '—'}</td><td>{item.openTime && item.closeTime ? `${item.openTime.slice(0, 5)}–${item.closeTime.slice(0, 5)}` : '—'}</td><td>{item.manager?.fullName || 'Unassigned'}</td>
    <td><div className="row-actions"><button className="icon-button" onClick={() => onEdit(item)} title="Edit branch" aria-label={`Edit ${item.name}`}><Icon name="edit" size={16} /></button>{canDelete && <button className="icon-button danger-icon" onClick={() => onDelete(item)} title="Delete branch" aria-label={`Delete ${item.name}`}><Icon name="trash" size={16} /></button>}</div></td>
  </tr>)}</tbody></table></div>
}

export default App
