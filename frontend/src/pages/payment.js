import {
  api,
  getUserFirstName,
  isAuthenticated,
  isTokenValid,
} from "../api/auth.js"
import { renderLayout } from "../layout.js"
import { Login } from "./login.js"
import { DashboardView } from "./dashboard.js"
import { escapeHtml } from "../utils/escape.js"

const paymentState = {
  cart: null,
  loading: false,
  orderId: null,
  order: null,
  discount: null,
  discountMessage: "",
}

function setupNav() {
  const nav = document.getElementById("nav-slot")
  if (nav && nav.innerHTML.trim() === "") {
    renderLayout()
  }

  const loginBtn = document.getElementById("loginBtn")
  if (loginBtn && isAuthenticated() && isTokenValid()) {
    loginBtn.className =
      "cart-btn group flex items-center justify-center w-12 h-12 rounded-full border border-line-bright text-line-bright transition-all hover:bg-secondary/10 hover:shadow-[0_0_20px_var(--color-pulse-glow1)]"
    loginBtn.textContent = getUserFirstName()[0].toUpperCase()
    loginBtn.addEventListener("click", () => {
      DashboardView()
    })
    return
  }

  if (loginBtn) {
    loginBtn.addEventListener("click", Login)
  }
}

function fmtMoney(v) {
  const n = typeof v === "number" ? v : Number(v)
  return Number.isFinite(n) ? n.toFixed(2) : "0.00"
}

function paymentShell() {
  return `
    <section class="relative pt-28 pb-10 px-6 lg:px-20 overflow-hidden">
      <div class="absolute -top-32 right-0 w-[420px] h-[420px] bg-secondary/10 blur-3xl rounded-full"></div>
      <div class="absolute -bottom-32 left-10 w-[320px] h-[320px] bg-line-dim/40 blur-3xl rounded-full"></div>

      <div class="relative z-10 flex flex-col gap-6">
        <div class="flex flex-col gap-2">
          <p class="font-space text-[0.6rem] tracking-[0.35em] uppercase text-secondary">Secure transfer</p>
          <h1 class="font-bebas text-[clamp(2.8rem,8vw,5rem)] tracking-[0.15em] leading-none text-line-bright">PAYMENT NODE</h1>
          <p class="text-[0.8rem] text-muted max-w-[520px]">Complete your order and send the signal through. This page uses the backend checkout flow to create the order and process payment.</p>
        </div>

        <div class="grid grid-cols-1 lg:grid-cols-[1.3fr_1fr] gap-8">
          <form id="payment-form" class="border border-border bg-surface2 p-6 lg:p-8">
            <div class="flex items-center justify-between mb-6">
              <div>
                <div class="font-bebas text-2xl tracking-[0.2em] text-line-bright">Transfer Details</div>
                <div class="text-[0.62rem] tracking-[0.2em] uppercase text-muted">Step 2 of 2</div>
              </div>
              <div class="px-3 py-1 border border-secondary/40 text-[0.6rem] tracking-[0.2em] uppercase text-secondary">LIVE</div>
            </div>

            <div class="grid gap-4">
              <label class="block">
                <span class="text-[0.62rem] tracking-[0.2em] uppercase text-muted">Payment Method</span>
                <select id="payment-method" class="mt-2 w-full bg-surface border border-border text-[0.75rem] text-(--color-white) px-3 py-2 font-josefin outline-none focus:border-secondary">
                  <option value="MOCK_GATEWAY">Mock Gateway</option>
                  <option value="CREDIT_CARD">Credit Card</option>
                </select>
              </label>

              <div id="card-fields" class="grid gap-3 hidden">
                <div class="grid grid-cols-1 md:grid-cols-2 gap-3">
                  <label class="block">
                    <span class="text-[0.6rem] tracking-[0.2em] uppercase text-muted">Cardholder</span>
                    <input id="card-name" class="mt-2 w-full bg-surface border border-border text-[0.75rem] text-(--color-white) px-3 py-2 font-josefin outline-none focus:border-secondary" placeholder="Name on card" />
                  </label>
                  <label class="block">
                    <span class="text-[0.6rem] tracking-[0.2em] uppercase text-muted">Card Number</span>
                    <input id="card-number" class="mt-2 w-full bg-surface border border-border text-[0.75rem] text-(--color-white) px-3 py-2 font-josefin outline-none focus:border-secondary" placeholder="1111 2222 3333 4444" />
                  </label>
                </div>
                <div class="grid grid-cols-2 gap-3">
                  <label class="block">
                    <span class="text-[0.6rem] tracking-[0.2em] uppercase text-muted">Expiry</span>
                    <input id="card-exp" class="mt-2 w-full bg-surface border border-border text-[0.75rem] text-(--color-white) px-3 py-2 font-josefin outline-none focus:border-secondary" placeholder="MM/YY" />
                  </label>
                  <label class="block">
                    <span class="text-[0.6rem] tracking-[0.2em] uppercase text-muted">CVC</span>
                    <input id="card-cvc" class="mt-2 w-full bg-surface border border-border text-[0.75rem] text-(--color-white) px-3 py-2 font-josefin outline-none focus:border-secondary" placeholder="123" />
                  </label>
                </div>
              </div>

              <div id="payment-status" class="text-[0.7rem] tracking-[0.15em] uppercase text-muted"></div>

              <button id="payment-submit" type="submit" class="mt-2 px-6 py-3 border border-secondary bg-secondary/10 text-line-bright text-[0.7rem] tracking-[0.2em] uppercase font-semibold hover:bg-secondary/20 hover:shadow-[0_0_24px_rgba(155,89,247,.35)] transition-all">
                Place Order and Pay
              </button>
              <button id="payment-later" type="button" class="px-6 py-3 border border-border text-muted text-[0.7rem] tracking-[0.2em] uppercase hover:text-line-bright transition-all">
                Place Order, Pay Later
              </button>
            </div>
          </form>

          <aside class="border border-border bg-surface2 p-6 lg:p-8">
            <div class="font-bebas text-2xl tracking-[0.2em] text-line-bright mb-4">Cart Summary</div>
            <div id="payment-summary" class="text-[0.72rem] tracking-[0.2em] uppercase text-muted">Loading cart...</div>
            <div id="payment-items" class="mt-4 flex flex-col gap-3"></div>

            <div class="mt-6 border-t border-border pt-4">
              <label class="block text-[0.6rem] tracking-[0.2em] uppercase text-muted mb-2" for="promo-code">Promo code</label>
              <div class="flex gap-2">
                <input id="promo-code" class="flex-1 min-w-0 bg-surface border border-border text-[0.72rem] text-(--color-white) px-3 py-2 font-josefin outline-none focus:border-secondary" placeholder="SAVE10" />
                <button id="promo-apply" type="button" class="px-3 py-2 border border-secondary/60 bg-secondary/10 text-line-bright text-[0.6rem] tracking-[0.15em] uppercase hover:bg-secondary/20 transition-all">Apply</button>
              </div>
              <div id="promo-message" class="mt-1.5 text-[0.6rem] tracking-[0.12em] uppercase text-muted"></div>
            </div>

            <div class="mt-5 space-y-2">
              <div class="flex items-center justify-between text-[0.62rem] tracking-[0.2em] uppercase text-muted">
                <span>Subtotal</span><span id="payment-subtotal">$0.00</span>
              </div>
              <div id="payment-discount-row" class="hidden items-center justify-between text-[0.62rem] tracking-[0.2em] uppercase text-emerald-300">
                <span id="payment-discount-label">Discount</span><span id="payment-discount">-$0.00</span>
              </div>
              <div class="flex items-center justify-between border-t border-border pt-3">
                <span class="text-[0.65rem] tracking-[0.2em] uppercase text-muted">Total</span>
                <span id="payment-total" class="font-bebas text-3xl text-line-bright">$0.00</span>
              </div>
            </div>
            <div class="mt-6 text-[0.62rem] tracking-[0.18em] uppercase text-muted">Orders are created from the active cart in the backend.</div>
          </aside>
        </div>
      </div>
    </section>
  `
}

function setStatus(message, type = "muted") {
  const el = document.getElementById("payment-status")
  if (!el) return
  const color =
    type === "error"
      ? "text-red-300"
      : type === "success"
        ? "text-emerald-300"
        : "text-muted"
  el.className = `text-[0.7rem] tracking-[0.15em] uppercase ${color}`
  el.textContent = message || ""
}

function currentBreakdown() {
  const cart = paymentState.cart
  const order = paymentState.order
  const subtotal = Number(order?.subtotal ?? cart?.subtotal) || 0
  const discountAmount =
    Number(order?.discountAmount ?? paymentState.discount?.discountAmount) || 0
  const code = order?.discountCode ?? paymentState.discount?.code ?? ""
  const total =
    Number(order?.totalAmount) || Math.max(0, subtotal - discountAmount)
  return { subtotal, discountAmount, code, total }
}

function renderPromo() {
  const input = document.getElementById("promo-code")
  const apply = document.getElementById("promo-apply")
  const message = document.getElementById("promo-message")
  if (!input || !apply || !message) return

  const { code } = currentBreakdown()
  const locked = paymentState.orderId != null

  apply.disabled = locked
  input.disabled = locked
  apply.classList.toggle("opacity-50", locked)
  if (code) input.value = code

  if (locked) {
    message.className =
      "mt-1.5 text-[0.6rem] tracking-[0.12em] uppercase text-emerald-300"
    message.textContent = code
      ? `Discount ${code} applied to order #${paymentState.orderId}.`
      : `Order #${paymentState.orderId} is ready for payment.`
    return
  }

  const eligible = !!(paymentState.discount && paymentState.discount.eligible)
  message.className = `mt-1.5 text-[0.6rem] tracking-[0.12em] uppercase ${eligible ? "text-emerald-300" : "text-muted"}`
  message.textContent =
    paymentState.discountMessage ||
    (eligible ? "Discount applied to this checkout." : "")
}

function renderSummary() {
  const summary = document.getElementById("payment-summary")
  const itemsEl = document.getElementById("payment-items")
  const subtotalEl = document.getElementById("payment-subtotal")
  const discountRow = document.getElementById("payment-discount-row")
  const discountLabel = document.getElementById("payment-discount-label")
  const discountEl = document.getElementById("payment-discount")
  const totalEl = document.getElementById("payment-total")
  if (!summary || !itemsEl || !totalEl) return

  const { subtotal, discountAmount, code, total } = currentBreakdown()

  if (subtotalEl) subtotalEl.textContent = `$${fmtMoney(subtotal)}`
  if (discountRow && discountLabel && discountEl) {
    const hasDiscount = discountAmount > 0
    discountRow.classList.toggle("hidden", !hasDiscount)
    discountRow.classList.toggle("flex", hasDiscount)
    if (hasDiscount) {
      discountLabel.textContent = code ? `Discount (${code})` : "Discount"
      discountEl.textContent = `-$${fmtMoney(discountAmount)}`
    }
  }
  totalEl.textContent = `$${fmtMoney(total)}`
  renderPromo()

  const order = paymentState.order
  const submitBtn = document.getElementById("payment-submit")
  if (submitBtn)
    submitBtn.textContent = order
      ? `Pay Order #${order.id}`
      : "Place Order and Pay"
  document.getElementById("payment-later")?.classList.toggle("hidden", !!order)

  // A pending order is shown with its own items, not the current cart.
  const cart = order
    ? {
        items: order.items || [],
        totalQuantity: (order.items || []).reduce((n, i) => n + i.quantity, 0),
      }
    : paymentState.cart
  if (!cart || !Array.isArray(cart.items)) {
    summary.textContent = "Cart not available."
    itemsEl.innerHTML = ""
    return
  }

  if (cart.items.length === 0) {
    summary.textContent = "Your cart is empty."
    itemsEl.innerHTML =
      '<div class="text-[0.7rem] tracking-[0.2em] uppercase text-muted">Add items from the catalog first.</div>'
    return
  }

  summary.textContent = `${cart.totalQuantity} item${cart.totalQuantity !== 1 ? "s" : ""} ready for transfer.`
  itemsEl.innerHTML = cart.items
    .map(
      (item) => `
    <div class="flex items-center justify-between border border-border bg-surface px-3 py-2">
      <div>
        <div class="font-josefin text-[0.78rem] tracking-[0.1em] uppercase text-line-bright">${escapeHtml(item.productName)}</div>
        <div class="text-[0.62rem] tracking-[0.2em] uppercase text-muted">Qty ${escapeHtml(item.quantity)}</div>
      </div>
      <div class="font-bebas text-lg text-lavender">$${escapeHtml(fmtMoney(item.lineTotal))}</div>
    </div>
  `,
    )
    .join("")
}

async function loadCart() {
  try {
    const cart = await api("/cart")
    paymentState.cart = cart
    renderSummary()
  } catch (err) {
    paymentState.cart = null
    renderSummary()
    setStatus(err?.message || "Unable to load cart", "error")
  }
}

async function loadPendingOrder() {
  try {
    const pending = await api("/orders?status=PENDING")
    const wanted = new URLSearchParams(window.location.search).get("orderId")
    const newest = [...pending].sort((a, b) => b.id - a.id)[0]
    const order = wanted ? pending.find((o) => String(o.id) === wanted) : newest
    if (order) {
      paymentState.orderId = order.id
      paymentState.order = order
      renderSummary()
      setStatus(
        `Order #${order.id} is waiting for payment. Pay it, or cancel it under Dashboard > Orders.`,
      )
    } else if (wanted) {
      setStatus(`Order #${wanted} is no longer pending`, "error")
    }
  } catch (err) {
    setStatus(err?.message || "Unable to load pending orders", "error")
  }
}

async function placeOrder() {
  const discountCode = paymentState.discount?.eligible
    ? paymentState.discount.code
    : null
  const order = await api("/orders", {
    method: "POST",
    ...(discountCode ? { body: JSON.stringify({ discountCode }) } : {}),
  })
  if (order?.id == null) {
    throw new Error("Could not create an order.")
  }
  paymentState.orderId = order.id
  paymentState.order = order
  renderSummary()
  return order
}

async function placeOrderOnly() {
  if (paymentState.loading || paymentState.orderId != null) return
  if (!paymentState.cart?.items?.length) {
    setStatus("Cart is empty", "error")
    return
  }
  paymentState.loading = true
  try {
    const order = await placeOrder()
    setStatus(
      `Order #${order.id} placed. Pay or cancel it under Dashboard > Orders.`,
      "success",
    )
  } catch (err) {
    setStatus(err?.message || "Could not place the order", "error")
  } finally {
    paymentState.loading = false
  }
}

async function applyPromo() {
  if (paymentState.orderId != null) return

  const input = document.getElementById("promo-code")
  const code = input?.value?.trim()
  if (!code) {
    paymentState.discount = null
    paymentState.discountMessage = "Enter a promo code"
    renderSummary()
    return
  }

  if (!isAuthenticated() || !isTokenValid()) {
    setStatus("Login required to apply a promo code", "error")
    return
  }

  try {
    const result = await api("/discounts/validate", {
      method: "POST",
      body: JSON.stringify({ code }),
    })
    paymentState.discount = result?.eligible ? result : null
    paymentState.discountMessage = result?.message || ""
    setStatus(
      result?.message ||
        (result?.eligible ? "Promo code applied" : "Invalid promo code"),
      result?.eligible ? "success" : "error",
    )
  } catch (err) {
    paymentState.discount = null
    paymentState.discountMessage = err?.message || "Could not check that code"
    setStatus(paymentState.discountMessage, "error")
  }
  renderSummary()
}

function bindPaymentForm() {
  const methodSelect = document.getElementById("payment-method")
  const cardFields = document.getElementById("card-fields")
  if (methodSelect && cardFields) {
    methodSelect.addEventListener("change", () => {
      cardFields.classList.toggle(
        "hidden",
        methodSelect.value !== "CREDIT_CARD",
      )
    })
  }

  document
    .getElementById("payment-later")
    ?.addEventListener("click", placeOrderOnly)
  document.getElementById("promo-apply")?.addEventListener("click", applyPromo)
  document
    .getElementById("promo-code")
    ?.addEventListener("keydown", (event) => {
      if (event.key === "Enter") {
        event.preventDefault()
        applyPromo()
      }
    })

  const form = document.getElementById("payment-form")
  if (!form) return

  form.addEventListener("submit", async (e) => {
    e.preventDefault()
    if (paymentState.loading) return

    if (!isAuthenticated() || !isTokenValid()) {
      setStatus("Login required to pay", "error")
      return
    }

    const cart = paymentState.cart
    if (paymentState.orderId == null && !cart?.items?.length) {
      setStatus("Cart is empty", "error")
      return
    }

    paymentState.loading = true
    const submitBtn = document.getElementById("payment-submit")
    if (submitBtn) submitBtn.textContent = "Processing..."

    const method = methodSelect?.value || "MOCK_GATEWAY"
    let details = "Mock gateway"
    if (method === "CREDIT_CARD") {
      const name = document.getElementById("card-name")?.value || "Cardholder"
      const number = document.getElementById("card-number")?.value || "0000"
      const last4 = number.slice(-4).padStart(4, "0")
      details = `${name} - ${last4}`
    }

    try {
      if (paymentState.orderId == null) {
        await placeOrder()
      }

      const orderId = paymentState.orderId
      const amount =
        Number(paymentState.order?.totalAmount ?? cart?.subtotal) || 0
      const payment = await api(`/orders/${orderId}/payment`, {
        method: "POST",
        body: JSON.stringify({
          amount,
          paymentMethod: method,
          paymentMethodDetails: details,
        }),
      })

      // MR-13 fix: style the status line by the actual payment status — FAILED must not render in success style
      const succeeded = payment.status === "SUCCESS"
      setStatus(
        `Payment ${payment.status} for order #${orderId}${succeeded ? "" : ". You can try again."}`,
        succeeded ? "success" : "error",
      )
      if (succeeded) {
        paymentState.orderId = null
        paymentState.order = null
        paymentState.discount = null
        paymentState.discountMessage = ""
      }
      await loadCart()
    } catch (err) {
      setStatus(err?.message || "Payment failed", "error")
    } finally {
      paymentState.loading = false
      renderSummary()
    }
  })
}

export async function PaymentView() {
  setupNav()
  // Drop state from an earlier visit: that order may have been paid or cancelled since.
  Object.assign(paymentState, {
    cart: null,
    loading: false,
    orderId: null,
    order: null,
    discount: null,
    discountMessage: "",
  })
  const app = document.getElementById("app")
  app.innerHTML = paymentShell()
  bindPaymentForm()
  await loadCart()
  await loadPendingOrder()
}
