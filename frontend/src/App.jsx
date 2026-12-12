import { useCallback, useEffect, useMemo, useState } from 'react'
import './App.css'

const API_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080'
const SESSION_KEY = 'tallyy.session'
const NAV_ITEMS = [
  { id: 'overview', label: 'Overview', icon: 'grid' },
  { id: 'pos', label: 'Point of sale', icon: 'bag' },
  { id: 'products', label: 'Products', icon: 'box' },
  { id: 'inventory', label: 'Inventory', icon: 'layers' },
  { id: 'orders', label: 'Orders', icon: 'receipt' },
  { id: 'customers', label: 'Customers', icon: 'people' },
]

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
    const message = typeof body === 'string'
      ? body
      : body?.message || body?.error || `Request failed (${response.status})`
    throw new Error(message)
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

function StoreSetup({ token, onComplete, existingStore }) {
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
      setStep('branch')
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
      <header className="topbar"><div className="brand"><span className="brand-mark">t</span><span>Tallyy</span></div><span className="setup-progress">WORKSPACE SETUP <b>{step === 'store' ? '01' : '02'} / 02</b></span></header>
      <section className="setup-card">
        <div className="setup-illustration"><div className="setup-orbit orbit-one" /><div className="setup-orbit orbit-two" /><div className="setup-cube"><Icon name="box" size={42} /></div><span className="setup-spark spark-one">✦</span><span className="setup-spark spark-two">✦</span></div>
        <div className="setup-content">
          <span className="section-kicker">{step === 'store' ? 'STEP 01 · YOUR BUSINESS' : 'STEP 02 · YOUR FIRST LOCATION'}</span>
          <h1>{step === 'store' ? 'Let’s set up your store.' : 'Add your first branch.'}</h1>
          <p>{step === 'store' ? 'Tell us a little about your business to make this workspace yours.' : 'A branch gives your team a place to manage stock and ring up sales.'}</p>
          <form className="form-stack" onSubmit={step === 'store' ? submitStore : submitBranch}>
            {step === 'store' ? <>
              <label>Store name<input name="brand" placeholder="e.g. Sunday Market" required /></label>
              <label>Store type<select name="storeType" defaultValue="Retail"><option>Retail</option><option>Grocery</option><option>Fashion</option><option>Electronics</option><option>Other</option></select></label>
              <label>What do you sell?<textarea name="description" rows="2" placeholder="A short description of your business" /></label>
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
          </form>
          {step === 'branch' && <button className="text-button setup-back" onClick={() => setStep('store')}>Back to store details</button>}
        </div>
      </section>
    </main>
  )
}

function App() {
  const [session, setSession] = useState(getStoredSession)
  const [screen, setScreen] = useState('overview')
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
  const [search, setSearch] = useState('')
  const [productModal, setProductModal] = useState(null)
  const [categoryModal, setCategoryModal] = useState(false)
  const [customerModal, setCustomerModal] = useState(false)
  const [cart, setCart] = useState([])
  const [checkoutBusy, setCheckoutBusy] = useState(false)
  const [notice, setNotice] = useState('')
  const [mobileNavOpen, setMobileNavOpen] = useState(false)

  const token = session?.token
  const profile = workspace.profile || session?.user || {}
  const isStoreAdmin = profile.role === 'ROLE_STORE_ADMIN' || profile.role === 'ROLE_ADMIN'
  const store = workspace.store
  const branch = workspace.branch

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
        if (!currentStore && currentProfile.role !== 'ROLE_STORE_ADMIN' && currentProfile.role !== 'ROLE_ADMIN') {
          setWorkspaceError(storeFailure || 'No store is assigned to this account. Ask your store administrator for access.')
        }
        setSession((previous) => {
          const updated = { ...previous, user: currentProfile }
          localStorage.setItem(SESSION_KEY, JSON.stringify(updated))
          return updated
        })
      } catch (error) {
        if (!active) return
        if (/401|403|unauthorized|invalid jwt/i.test(error.message)) {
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
    const requests = [
      apiRequest(`/api/products/store/${store.id}`, { token }),
      apiRequest(`/api/categories/store/${store.id}`, { token }),
      branch?.id ? apiRequest(`/api/inventories/branch/${branch.id}`, { token }) : Promise.resolve([]),
      branch?.id ? apiRequest(`/api/orders/branch/${branch.id}`, { token }) : Promise.resolve([]),
      apiRequest('/api/cutomers', { token }),
    ]
    const results = await Promise.allSettled(requests)
    const setters = [setProducts, setCategories, setInventory, setOrders, setCustomers]
    const labels = ['products', 'categories', 'inventory', 'orders', 'customers']
    const failures = []
    results.forEach((result, index) => {
      if (result.status === 'fulfilled') setters[index](Array.isArray(result.value) ? result.value : [])
      else failures.push(`${labels[index]}: ${result.reason.message}`)
    })
    if (failures.length) setDataError(failures.join(' · '))
    setDataLoading(false)
  }, [token, store?.id, branch?.id])

  useEffect(() => {
    if (store?.id) loadData()
  }, [store?.id, branch?.id, loadData])

  useEffect(() => {
    if (!notice) return
    const timeout = window.setTimeout(() => setNotice(''), 3500)
    return () => window.clearTimeout(timeout)
  }, [notice])

  const inventoryByProduct = useMemo(
    () => new Map(inventory.map((item) => [String(item.productId ?? item.productDto?.id), item])),
    [inventory],
  )
  const cartTotal = cart.reduce((total, item) => total + Number(item.product.sellingPrice || 0) * item.quantity, 0)
  const filteredProducts = products.filter((product) => {
    const term = search.trim().toLowerCase()
    return !term || `${product.name} ${product.sku || ''} ${product.brand || ''}`.toLowerCase().includes(term)
  })
  const filteredCustomers = customers.filter((customer) =>
    `${customer.fullName || ''} ${customer.email || ''} ${customer.phone || ''}`.toLowerCase().includes(search.trim().toLowerCase()),
  )
  const todaySales = orders.reduce((sum, order) => sum + Number(order.totalAmount || 0), 0)
  const lowStock = inventory.filter((item) => Number(item.quantity || 0) <= 5).length

  function authenticate(newSession) {
    localStorage.setItem(SESSION_KEY, JSON.stringify(newSession))
    setSession(newSession)
    setWorkspaceLoading(true)
  }

  function logout() {
    localStorage.removeItem(SESSION_KEY)
    localStorage.removeItem('tallyy.branch')
    setSession(null)
    setWorkspace({ profile: null, store: null, branches: [], branch: null })
    setProducts([])
    setInventory([])
    setOrders([])
    setCustomers([])
    setCart([])
    setScreen('overview')
  }

  function selectBranch(id) {
    const selected = workspace.branches.find((item) => String(item.id) === id)
    if (!selected) return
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
      return
    }
    try {
      await apiRequest(item.id ? `/api/inventories/${item.id}` : '/api/inventories', {
        token,
        method: item.id ? 'PUT' : 'POST',
        body: JSON.stringify({
          id: item.id,
          branchId: branch.id,
          productId: item.productId ?? item.productDto?.id,
          quantity: nextQuantity,
        }),
      })
      setNotice('Stock updated.')
      await loadData()
    } catch (error) {
      setNotice(`Could not update stock: ${error.message}`)
    }
  }

  async function saveCustomer(event) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    try {
      await apiRequest('/api/cutomers', {
        token,
        method: 'POST',
        body: JSON.stringify({
          fullName: form.get('fullName').trim(),
          email: form.get('email').trim(),
          phone: form.get('phone').trim(),
        }),
      })
      setCustomerModal(false)
      setNotice('Customer added.')
      await loadData()
    } catch (error) {
      setNotice(`Could not add customer: ${error.message}`)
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

  async function checkout(event) {
    event.preventDefault()
    if (!branch?.id) {
      setNotice('Choose a branch before creating a sale.')
      return
    }
    if (!cart.length) return
    setCheckoutBusy(true)
    const form = new FormData(event.currentTarget)
    const selectedCustomer = customers.find((customer) => String(customer.id) === form.get('customerId'))
    try {
      const order = await apiRequest('/api/orders', {
        token,
        method: 'POST',
        body: JSON.stringify({
          paymentType: form.get('paymentType'),
          customer: selectedCustomer || null,
          items: cart.map(({ product, quantity }) => ({ productId: product.id, quantity })),
        }),
      })
      setCart([])
      setNotice(`Sale ${order.id ? `#${order.id} ` : ''}completed successfully.`)
      await loadData()
    } catch (error) {
      setNotice(`Checkout failed: ${error.message}`)
    } finally {
      setCheckoutBusy(false)
    }
  }

  if (!session) return <AuthScreen onAuthenticated={authenticate} />
  if (workspaceLoading) {
    return <main className="loading-screen"><div className="brand"><span className="brand-mark">t</span><span>Tallyy</span></div><div className="loading-indicator" /><p>Opening your workspace…</p></main>
  }
  if (workspaceError && !store && !isStoreAdmin) {
    return <main className="setup-page"><header className="topbar"><div className="brand"><span className="brand-mark">t</span><span>Tallyy</span></div><button className="text-button" onClick={logout}>Sign out</button></header><div className="setup-card setup-error"><span className="empty-icon"><Icon name="layers" size={22} /></span><span className="section-kicker">WORKSPACE ACCESS</span><h1>We couldn’t find your store.</h1><p>{workspaceError}</p><button className="button button-secondary" onClick={() => window.location.reload()}>Try again</button></div></main>
  }
  if (!store && isStoreAdmin) {
    return <StoreSetup token={token} onComplete={setupComplete} />
  }

  const activeNav = NAV_ITEMS.find((item) => item.id === screen)
  const pageTitle = activeNav?.label || 'Overview'
  const setPage = (page) => {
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
          {workspace.branches.length > 1 && <select aria-label="Select branch" value={branch?.id || ''} onChange={(event) => selectBranch(event.target.value)}><option value="" disabled>Branch</option>{workspace.branches.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}</select>}
          {workspace.branches.length <= 1 && <span className="store-chevron"><Icon name="chevron" size={15} /></span>}
        </div>
        <div className="nav-section-label">WORKSPACE</div>
        <nav className="main-nav" aria-label="Main navigation">
          {NAV_ITEMS.map((item) => <button key={item.id} className={`nav-item ${screen === item.id ? 'nav-item-active' : ''}`} onClick={() => setPage(item.id)}><Icon name={item.icon} size={18} /><span>{item.label}</span>{item.id === 'pos' && <span className="nav-shortcut">⌘1</span>}</button>)}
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
            <button className="profile-avatar header-avatar" title={profile.fullName || 'Profile'}>{(profile.fullName || 'U').slice(0, 1).toUpperCase()}</button>
          </div>
        </header>

        {workspaceError && <div className="alert alert-warning">{workspaceError}</div>}
        {dataError && <div className="alert alert-warning data-warning"><span>{dataError}</span><button className="text-button" onClick={loadData}>Retry</button></div>}
        {dataLoading && <div className="sync-status"><span className="loading-indicator small" /> Syncing store data…</div>}

        {screen === 'overview' && <section className="page-body">
          <div className="welcome-banner"><div><span className="banner-kicker">YOUR STORE AT A GLANCE</span><h2>{store?.brand || 'Your store'} <span>is in good shape.</span></h2><p>Here&apos;s what&apos;s happening at {branch?.name || 'your branch'} today.</p></div><button className="button button-light" onClick={() => setPage('pos')}>Start a sale <Icon name="arrow" size={16} /></button><div className="banner-orb" /></div>
          <div className="metrics-grid">
            <MetricCard label="Sales today" value={formatMoney(todaySales)} note={`${orders.length} order${orders.length === 1 ? '' : 's'} recorded`} icon="receipt" accent="metric-purple" />
            <MetricCard label="Products" value={products.length.toLocaleString('en-IN')} note={`${categories.length} categories in your catalog`} icon="box" />
            <MetricCard label="Items in stock" value={inventory.reduce((total, item) => total + Number(item.quantity || 0), 0).toLocaleString('en-IN')} note={`${lowStock} item${lowStock === 1 ? '' : 's'} running low`} icon="layers" accent="metric-green" />
            <MetricCard label="Customers" value={customers.length.toLocaleString('en-IN')} note="In your customer list" icon="people" accent="metric-orange" />
          </div>
          <div className="dashboard-grid">
            <section className="surface recent-orders">
              <div className="surface-head"><div><span className="section-kicker">YOUR BRANCH</span><h2>Recent orders</h2></div><button className="text-button" onClick={() => setPage('orders')}>View all <Icon name="arrow" size={15} /></button></div>
              <OrdersTable orders={orders.slice().sort((a, b) => new Date(b.createdAt) - new Date(a.createdAt)).slice(0, 5)} compact />
              {!orders.length && <EmptyState icon="receipt" title="No sales just yet" message="Your completed sales will show up here." action={<button className="button button-secondary" onClick={() => setPage('pos')}>Make your first sale</button>} />}
            </section>
            <section className="surface stock-panel">
              <div className="surface-head"><div><span className="section-kicker">STOCK WATCH</span><h2>Needs a look</h2></div><button className="text-button" onClick={() => setPage('inventory')}>Inventory <Icon name="arrow" size={15} /></button></div>
              {inventory.filter((item) => Number(item.quantity || 0) <= 5).slice(0, 5).map((item) => {
                const product = item.productDto || products.find((entry) => entry.id === item.productId)
                return <div className="stock-item" key={item.id || item.productId}><span className="stock-item-thumb">{product?.name?.slice(0, 1) || 'P'}</span><span className="stock-item-name"><b>{product?.name || `Product #${item.productId}`}</b><small>{product?.sku || 'No SKU'}</small></span><span className={`stock-count ${item.quantity <= 2 ? 'stock-critical' : ''}`}>{item.quantity} left</span></div>
              })}
              {!inventory.some((item) => Number(item.quantity || 0) <= 5) && <EmptyState icon="check" title="All stocked up" message="No low-stock products to flag." />}
            </section>
          </div>
          <div className="quick-actions"><span className="section-kicker">QUICK ACTIONS</span><div className="quick-action-grid"><button onClick={() => setPage('pos')}><span className="quick-icon quick-violet"><Icon name="bag" /></span><span><b>New sale</b><small>Ring up a customer</small></span><Icon name="arrow" size={16} /></button><button onClick={() => { setProductModal({}); setScreen('products') }}><span className="quick-icon quick-peach"><Icon name="plus" /></span><span><b>Add a product</b><small>Grow your catalog</small></span><Icon name="arrow" size={16} /></button><button onClick={() => setPage('inventory')}><span className="quick-icon quick-mint"><Icon name="layers" /></span><span><b>Update stock</b><small>Keep counts accurate</small></span><Icon name="arrow" size={16} /></button></div></div>
        </section>}

        {screen === 'pos' && <section className="page-body pos-layout">
          <div className="pos-catalog">
            <div className="pos-heading"><div><span className="section-kicker">THE COUNTER</span><h2>What are we selling?</h2></div><div className="search-field"><Icon name="search" size={17} /><input placeholder="Find a product…" value={search} onChange={(event) => setSearch(event.target.value)} /></div></div>
            {!branch && <div className="alert alert-warning">You need an active branch to create sales. Ask your administrator to assign a branch.</div>}
            {filteredProducts.length ? <div className="pos-products">{filteredProducts.map((product) => {
              const stockItem = inventoryByProduct.get(String(product.id))
              return <button className="pos-product" key={product.id} onClick={() => addToCart(product)} disabled={!branch || !stockItem?.quantity}>
                <span className="product-art">{product.image ? <img src={product.image} alt="" /> : <span>{product.name?.slice(0, 1) || 'P'}</span>}</span>
                <span className="pos-product-info"><b>{product.name}</b><small>{product.categoryDto?.name || product.brand || 'Product'}</small><strong>{formatMoney(product.sellingPrice)}</strong></span>
                <span className={`product-stock ${stockItem?.quantity <= 5 ? 'product-stock-low' : ''}`}>{stockItem ? `${stockItem.quantity} in stock` : 'No stock'}</span>
              </button>
            })}</div> : <EmptyState icon="box" title="No products found" message={search ? 'Try another search or clear the search box.' : 'Add products to your catalog before making a sale.'} action={!search && <button className="button button-secondary" onClick={() => { setProductModal({}); setScreen('products') }}>Add a product</button>} />}
          </div>
          <aside className="cart-panel">
            <div className="cart-head"><div><span className="section-kicker">CURRENT SALE</span><h2>Your basket</h2></div><span className="cart-count">{cart.reduce((sum, item) => sum + item.quantity, 0)} items</span></div>
            <div className="cart-items">{cart.map(({ product, quantity }) => <div className="cart-item" key={product.id}><span className="cart-item-thumb">{product.name?.slice(0, 1) || 'P'}</span><span className="cart-item-copy"><b>{product.name}</b><small>{formatMoney(product.sellingPrice)} each</small></span><div className="quantity-control"><button onClick={() => adjustCart(product.id, -1)} aria-label={`Remove one ${product.name}`}>−</button><span>{quantity}</span><button onClick={() => adjustCart(product.id, 1)} aria-label={`Add one ${product.name}`}>+</button></div><b className="cart-line-total">{formatMoney(product.sellingPrice * quantity)}</b></div>)}
              {!cart.length && <div className="cart-empty"><span className="cart-empty-icon"><Icon name="bag" size={22} /></span><b>Your basket is empty</b><p>Choose a product to get started.</p></div>}
            </div>
            <form className="checkout-form" onSubmit={checkout}>
              <label>Customer<select name="customerId" defaultValue=""><option value="">Walk-in customer</option>{customers.map((customer) => <option key={customer.id} value={customer.id}>{customer.fullName}</option>)}</select></label>
              <label>Payment method<select name="paymentType"><option value="CASH">Cash</option><option value="UPI">UPI</option><option value="CARD">Card</option></select></label>
              <div className="cart-total"><span>Total</span><strong>{formatMoney(cartTotal)}</strong></div>
              <button className="button button-primary button-wide checkout-button" disabled={!cart.length || checkoutBusy || !branch}>{checkoutBusy ? 'Processing…' : <>Complete sale <Icon name="arrow" size={16} /></>}</button>
              <p className="checkout-note"><Icon name="check" size={14} /> Stock is checked before each item is added</p>
            </form>
          </aside>
        </section>}

        {screen === 'products' && <section className="page-body">
          <div className="toolbar"><div><span className="section-kicker">YOUR CATALOG</span><p>{products.length} products · {categories.length} categories</p></div><div className="toolbar-actions"><div className="search-field"><Icon name="search" size={17} /><input placeholder="Search products…" value={search} onChange={(event) => setSearch(event.target.value)} /></div><button className="button button-secondary" onClick={() => setCategoryModal(true)}><Icon name="plus" size={16} /> Category</button><button className="button button-primary" onClick={() => setProductModal({})}><Icon name="plus" size={16} /> Add product</button></div></div>
          <section className="surface table-surface"><ProductsTable products={filteredProducts} inventoryByProduct={inventoryByProduct} onEdit={(product) => setProductModal(product)} onDelete={deleteProduct} /></section>
        </section>}

        {screen === 'inventory' && <section className="page-body">
          <div className="toolbar"><div><span className="section-kicker">STOCK CONTROL</span><p>{branch?.name || 'No branch selected'} · {inventory.length} tracked items</p></div><button className="button button-secondary" onClick={loadData}>Refresh stock</button></div>
          {!branch ? <section className="surface"><EmptyState icon="layers" title="No branch assigned" message="Inventory is tracked separately for each branch." /></section> : <section className="surface table-surface"><InventoryTable inventory={inventory} products={products} onSave={saveStock} /></section>}
        </section>}

        {screen === 'orders' && <section className="page-body">
          <div className="toolbar"><div><span className="section-kicker">SALES HISTORY</span><p>{orders.length} orders · {formatMoney(todaySales)} in recorded sales</p></div><button className="button button-primary" onClick={() => setPage('pos')}><Icon name="plus" size={16} /> New sale</button></div>
          <section className="surface table-surface">{orders.length ? <OrdersTable orders={orders.slice().sort((a, b) => new Date(b.createdAt) - new Date(a.createdAt))} /> : <EmptyState icon="receipt" title="Your first sale is just around the corner" message="Once you complete a checkout, the order history will appear here." action={<button className="button button-secondary" onClick={() => setPage('pos')}>Start a sale</button>} />}</section>
        </section>}

        {screen === 'customers' && <section className="page-body">
          <div className="toolbar"><div><span className="section-kicker">PEOPLE WHO KEEP YOU GOING</span><p>{customers.length} customers in your list</p></div><div className="toolbar-actions"><div className="search-field"><Icon name="search" size={17} /><input placeholder="Search customers…" value={search} onChange={(event) => setSearch(event.target.value)} /></div><button className="button button-primary" onClick={() => setCustomerModal(true)}><Icon name="plus" size={16} /> Add customer</button></div></div>
          <section className="surface table-surface"><CustomersTable customers={filteredCustomers} /></section>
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
          <label>Description<textarea name="description" rows="3" defaultValue={productModal.description || ''} /></label>
          <label>Image URL<input name="image" type="url" defaultValue={productModal.image || ''} placeholder="https://…" /></label>
          <div className="modal-actions"><button type="button" className="button button-secondary" onClick={() => setProductModal(null)}>Cancel</button><button className="button button-primary">{productModal.id ? 'Save changes' : 'Add product'}</button></div>
        </form>}
      </Modal>}

      {categoryModal && <Modal title="Add a category" onClose={() => setCategoryModal(false)}><form className="form-stack modal-body" onSubmit={saveCategory}><label>Category name<input name="name" placeholder="e.g. Pantry, Accessories" required autoFocus /></label><div className="modal-actions"><button type="button" className="button button-secondary" onClick={() => setCategoryModal(false)}>Cancel</button><button className="button button-primary">Add category</button></div></form></Modal>}

      {customerModal && <Modal title="Add a customer" onClose={() => setCustomerModal(false)}><form className="form-stack modal-body" onSubmit={saveCustomer}><label>Full name<input name="fullName" required autoFocus /></label><label>Email<input name="email" type="email" /></label><label>Phone<input name="phone" type="tel" /></label><div className="modal-actions"><button type="button" className="button button-secondary" onClick={() => setCustomerModal(false)}>Cancel</button><button className="button button-primary">Add customer</button></div></form></Modal>}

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

function InventoryTable({ inventory, products, onSave }) {
  const [quantities, setQuantities] = useState({})
  const rows = inventory.length ? inventory : products.map((product) => ({ productId: product.id, productDto: product, quantity: 0 }))
  if (!products.length) return <EmptyState icon="box" title="Add products to start tracking stock" message="Your catalog is empty. Add products first, then set the quantity available at this branch." />
  return <div className="table-scroll"><table><thead><tr><th>PRODUCT</th><th>SKU</th><th>ON HAND</th><th>STATUS</th><th /></tr></thead><tbody>{rows.map((item) => {
    const product = item.productDto || products.find((entry) => entry.id === item.productId)
    const value = quantities[item.productId ?? product?.id] ?? item.quantity ?? 0
    return <tr key={item.id || item.productId || product?.id}><td><div className="table-product"><span className="product-thumb">{product?.name?.slice(0, 1) || 'P'}</span><span><b>{product?.name || 'Product'}</b><small>{product?.brand || '—'}</small></span></div></td><td className="muted-cell">{product?.sku || '—'}</td><td><input className="stock-input" type="number" min="0" step="1" value={value} onChange={(event) => setQuantities((current) => ({ ...current, [item.productId ?? product?.id]: event.target.value }))} aria-label={`Quantity for ${product?.name || 'product'}`} /></td><td><span className={`stock-pill ${Number(value) <= 5 ? 'stock-pill-low' : ''}`}>{Number(value) <= 5 ? 'Low stock' : 'In stock'}</span></td><td><button className="button button-secondary button-small" onClick={() => onSave({ ...item, productId: item.productId ?? product?.id }, value)}>Save</button></td></tr>
  })}</tbody></table></div>
}

function OrdersTable({ orders, compact = false }) {
  if (!orders.length) return null
  return <div className="table-scroll"><table><thead><tr><th>ORDER</th><th>DATE</th><th>CUSTOMER</th><th>PAYMENT</th><th className="align-right">TOTAL</th></tr></thead><tbody>{orders.map((order) => <tr key={order.id}><td><span className="order-id">#{order.id}</span></td><td className="muted-cell">{formatDate(order.createdAt)}</td><td>{order.customer?.fullName || 'Walk-in'}</td><td><span className="payment-pill">{order.paymentType || '—'}</span></td><td className="align-right price-cell">{formatMoney(order.totalAmount)}</td></tr>)}</tbody></table>{compact && <div className="table-fade" />}</div>
}

function CustomersTable({ customers }) {
  if (!customers.length) return <EmptyState icon="people" title="Your regulars will be right here" message="Add customers to keep their contact details handy at checkout." />
  return <div className="table-scroll"><table><thead><tr><th>CUSTOMER</th><th>EMAIL</th><th>PHONE</th><th>ADDED</th></tr></thead><tbody>{customers.map((customer) => <tr key={customer.id}><td><div className="table-product"><span className="customer-avatar">{customer.fullName?.slice(0, 1) || 'C'}</span><span><b>{customer.fullName}</b></span></div></td><td className="muted-cell">{customer.email || '—'}</td><td>{customer.phone || '—'}</td><td className="muted-cell">{formatDate(customer.createdAt)}</td></tr>)}</tbody></table></div>
}

export default App
