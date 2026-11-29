// MR-21: waiting-list UI helpers. The API lives in the backend WaitingListController.
import { api, isAuthenticated, isTokenValid } from '../api/auth.js'
import { showToast } from './alert.js'

const joinedIds = new Set()
let loadingPromise = null
let listenerInstalled = false

export function isJoined(productId) {
    return joinedIds.has(Number(productId))
}

/** Fetch the caller's entries once per page load so buttons show the joined state. */
export function ensureWaitlistLoaded() {
    if (!loadingPromise) {
        loadingPromise = (async () => {
            joinedIds.clear()
            if (!isAuthenticated() || !isTokenValid()) return joinedIds
            try {
                const entries = await api('/waitlist/me')
                if (Array.isArray(entries)) {
                    entries.forEach(entry => joinedIds.add(Number(entry.productId)))
                }
            } catch (_) {
                // The waiting-list block simply stays empty if the call fails.
            }
            return joinedIds
        })()
    }
    return loadingPromise
}

/** HTML for a Notify me / On waiting list button. */
export function waitlistButtonHtml(productId, extraClass = '') {
    const id = Number(productId)
    const joined = isJoined(id)
    return `
      <button type="button" data-waitlist-id="${id}" aria-pressed="${joined}"
        class="btn-waitlist ${extraClass} px-4 py-2 border text-[0.62rem] font-semibold uppercase tracking-widest transition-all
               ${joined
                 ? 'border-secondary bg-secondary/15 text-line-bright'
                 : 'border-line-bright/60 text-line-bright hover:bg-line-bright/10'}">
        ${joined ? 'On waiting list' : 'Notify me'}
      </button>`
}

/** Keep every rendered button in sync after a join or leave. */
export function syncWaitlistButtons() {
    document.querySelectorAll('[data-waitlist-id]').forEach(btn => {
        const joined = isJoined(btn.dataset.waitlistId)
        btn.textContent = joined ? 'On waiting list' : 'Notify me'
        btn.setAttribute('aria-pressed', String(joined))
        btn.classList.toggle('border-secondary', joined)
        btn.classList.toggle('bg-secondary/15', joined)
        btn.classList.toggle('border-line-bright/60', !joined)
        btn.classList.toggle('hover:bg-line-bright/10', !joined)
    })
}

/**
 * One capture-phase listener for all waitlist buttons. Capture runs before a
 * product card's own click handler, so clicking Notify me cannot navigate away.
 */
export function bindWaitlistEvents() {
    if (listenerInstalled) return
    listenerInstalled = true

    document.addEventListener('click', async event => {
        const btn = event.target.closest?.('[data-waitlist-id]')
        if (!btn) return

        event.preventDefault()
        event.stopPropagation()

        if (!isAuthenticated() || !isTokenValid()) {
            showToast('Log in to join the waiting list', 'error')
            window.location.href = '/login'
            return
        }

        const id = Number(btn.dataset.waitlistId)
        btn.disabled = true
        try {
            if (isJoined(id)) {
                await api(`/waitlist/products/${id}`, { method: 'DELETE' })
                joinedIds.delete(id)
                showToast('Removed from the waiting list')
            } else {
                await api(`/waitlist/products/${id}`, { method: 'POST' })
                joinedIds.add(id)
                showToast("You're on the waiting list. We'll notify you when it's back.")
            }
            syncWaitlistButtons()
        } catch (err) {
            showToast(err?.message || 'Waiting list update failed', 'error')
        } finally {
            btn.disabled = false
        }
    }, true)
}
