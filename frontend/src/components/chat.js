// CR-03: floating assistant widget. All model text is escaped (MR-09) and
// state-changing results are only executed after an explicit Confirm click.
import { escapeHtml } from '../utils/escape.js';
import { isAuthenticated, getUserRole } from '../api/auth.js';
import { showToast } from '../utils/alert.js';
import {
    sendChatMessage, confirmChatAction, discardChatAction, deleteChatSession
} from '../api/chat.js';

let sessionId = null;
let messages = [];
let busy = false;

export function ChatWidget() {
    return `
    <div id="chat-widget" class="fixed bottom-5 right-4 sm:bottom-6 sm:right-6 z-[80] flex flex-col items-end gap-3">
      <section id="chat-panel"
        class="hidden w-[min(92vw,22rem)] h-[min(70vh,32rem)] flex-col overflow-hidden border border-secondary/40 bg-void/95 shadow-[0_0_40px_rgba(155,89,247,.22)] backdrop-blur">
        <header class="flex items-center justify-between border-b border-secondary/30 px-4 py-3">
          <div>
            <p class="font-bebas tracking-[0.18em] text-[1.1rem] text-line-bright">RECO ASSISTANT</p>
            <p class="font-josefin text-[0.6rem] uppercase tracking-[0.14em] text-secondary">Ask · Discover · Act</p>
          </div>
          <div class="flex items-center gap-3">
            <button id="chat-clear" type="button" title="Clear conversation"
              class="font-josefin text-[0.62rem] uppercase tracking-[0.12em] text-line-bright/70 hover:text-secondary">Clear</button>
            <button id="chat-close" type="button" aria-label="Close chat"
              class="text-lg leading-none text-line-bright/70 hover:text-secondary">×</button>
          </div>
        </header>
        <p class="border-b border-secondary/20 px-4 py-2 font-josefin text-[0.62rem] leading-relaxed text-line-bright/60">
          I can look up products and make changes for you — but I always ask before changing anything.
        </p>
        <div id="chat-log" class="flex-1 space-y-3 overflow-y-auto px-4 py-3 font-josefin text-[0.76rem]"></div>
        <form id="chat-form" class="flex items-center gap-2 border-t border-secondary/30 px-3 py-3">
          <input id="chat-input" type="text" maxlength="1000" autocomplete="off"
            placeholder="Ask about products or your cart…"
            class="min-w-0 flex-1 border border-secondary/30 bg-surface/60 px-3 py-2 font-josefin text-[0.76rem] text-white outline-none focus:border-secondary" />
          <button id="chat-send" type="submit"
            class="border border-secondary/60 px-3 py-2 font-josefin text-[0.65rem] uppercase tracking-[0.14em] text-secondary hover:bg-secondary/10">Send</button>
        </form>
      </section>
      <button id="chat-toggle" type="button" aria-label="Open RECO assistant"
        class="group flex items-center gap-2 rounded-full border border-secondary/60 bg-void/90 px-4 py-3 font-josefin text-[0.68rem] uppercase tracking-[0.16em] text-secondary shadow-[0_0_22px_rgba(155,89,247,.25)] transition-all hover:bg-secondary/10">
        <span class="text-base leading-none">✦</span><span>Ask RECO</span>
      </button>
    </div>`;
}

export function initChatWidget() {
    if (!isAuthenticated() || getUserRole() !== 'CUSTOMER') {
        return;
    }
    let slot = document.getElementById('chat-slot');
    if (!slot) {
        slot = document.createElement('div');
        slot.id = 'chat-slot';
        document.body.appendChild(slot);
    }
    if (slot.dataset.bound === 'true') {
        return;
    }
    slot.innerHTML = ChatWidget();
    slot.dataset.bound = 'true';
    bind();
}

function bind() {
    const panel = document.getElementById('chat-panel');
    const toggle = document.getElementById('chat-toggle');
    const form = document.getElementById('chat-form');
    const input = document.getElementById('chat-input');
    const log = document.getElementById('chat-log');

    toggle.addEventListener('click', () => setOpen(panel.classList.contains('hidden')));
    document.getElementById('chat-close').addEventListener('click', () => setOpen(false));
    document.getElementById('chat-clear').addEventListener('click', clearConversation);
    form.addEventListener('submit', send);

    log.addEventListener('click', (event) => {
        const confirmButton = event.target.closest('[data-action-confirm]');
        if (confirmButton) {
            confirm(confirmButton.dataset.actionConfirm, confirmButton.dataset.key);
            return;
        }
        const cancelButton = event.target.closest('[data-action-cancel]');
        if (cancelButton) {
            cancel(cancelButton.dataset.actionCancel);
        }
    });

    render();
}

function setOpen(open) {
    const panel = document.getElementById('chat-panel');
    if (!panel) return;
    panel.classList.toggle('hidden', !open);
    if (open) {
        document.getElementById('chat-input').focus();
        scrollToBottom();
    }
}

function setBusy(value) {
    busy = value;
    const send = document.getElementById('chat-send');
    if (send) send.disabled = value;
}

async function send(event) {
    event.preventDefault();
    if (busy) return;
    const input = document.getElementById('chat-input');
    const text = input.value.trim();
    if (!text) return;
    input.value = '';
    setBusy(true);
    try {
        const result = await sendChatMessage(sessionId, text);
        sessionId = result.sessionId;
        messages.push({ role: 'USER', content: text });
        messages.push({
            role: 'ASSISTANT',
            content: result.reply,
            pendingAction: result.pendingAction || null
        });
        render();
    } catch (error) {
        showToast(error.message || 'The assistant is unavailable right now', 'error');
    } finally {
        setBusy(false);
        input.focus();
    }
}

async function confirm(actionId, key) {
    if (busy) return;
    setBusy(true);
    try {
        const result = await confirmChatAction(Number(actionId), key);
        clearPending(actionId);
        messages.push({
            role: 'ASSISTANT',
            content: `${result.status === 'EXECUTED' ? 'Done' : 'Not completed'}: ${result.details}`
        });
        render();
        showToast(result.status === 'EXECUTED' ? 'Action completed' : 'Action could not be completed',
            result.status === 'EXECUTED' ? 'success' : 'error');
    } catch (error) {
        showToast(error.message || 'Could not confirm the action', 'error');
    } finally {
        setBusy(false);
    }
}

async function cancel(actionId) {
    if (busy) return;
    setBusy(true);
    try {
        await discardChatAction(Number(actionId));
        clearPending(actionId);
        render();
        showToast('Action cancelled');
    } catch (error) {
        showToast(error.message || 'Could not cancel the action', 'error');
    } finally {
        setBusy(false);
    }
}

function clearPending(actionId) {
    messages.forEach(message => {
        if (message.pendingAction && String(message.pendingAction.id) === String(actionId)) {
            message.pendingAction = null;
        }
    });
}

async function clearConversation() {
    if (busy) return;
    setBusy(true);
    try {
        if (sessionId) await deleteChatSession(sessionId);
        sessionId = null;
        messages = [];
        render();
        showToast('Conversation cleared');
    } catch (error) {
        showToast(error.message || 'Could not clear the conversation', 'error');
    } finally {
        setBusy(false);
    }
}

function render() {
    const log = document.getElementById('chat-log');
    if (!log) return;
    if (messages.length === 0) {
        log.innerHTML = `<p class="py-6 text-center leading-relaxed text-line-bright/50">
            Try “find something under 50”, “add 2 of … to my cart”, “my orders” or “cancel my order”.
        </p>`;
        return;
    }
    log.innerHTML = messages.map(message => {
        const mine = message.role === 'USER';
        const alignment = mine ? 'items-end' : 'items-start';
        const bubble = mine
            ? 'border-secondary/25 bg-secondary/10'
            : 'border-secondary/40 bg-surface/50';
        let html = `<div class="flex ${alignment}">
            <div class="max-w-[94%] border ${bubble} px-3 py-2">
              <p class="mb-1 font-josefin text-[0.57rem] uppercase tracking-[0.16em] text-secondary">${mine ? 'You' : 'RECO'}</p>
              <div class="whitespace-pre-wrap break-words text-line-bright">${escapeHtml(message.content)}</div>`;
        if (message.pendingAction) {
            html += actionCard(message.pendingAction);
        }
        html += `</div></div>`;
        return html;
    }).join('');
    scrollToBottom();
}

function actionCard(action) {
    const key = escapeHtml(action.idempotencyKey || '');
    return `<div class="mt-3 border border-secondary/50 bg-void/70 px-3 py-2">
        <p class="font-josefin text-[0.55rem] uppercase tracking-[0.16em] text-secondary">Needs your confirmation</p>
        <p class="mt-1 text-line-bright">${escapeHtml(action.summary)}</p>
        <div class="mt-2 flex gap-2">
          <button type="button" data-action-confirm="${escapeHtml(action.id)}" data-key="${key}"
            class="border border-secondary/70 px-3 py-1 font-josefin text-[0.6rem] uppercase tracking-[0.12em] text-secondary hover:bg-secondary/15">Confirm</button>
          <button type="button" data-action-cancel="${escapeHtml(action.id)}"
            class="border border-line-bright/30 px-3 py-1 font-josefin text-[0.6rem] uppercase tracking-[0.12em] text-line-bright/70 hover:border-line-bright/60">Cancel</button>
        </div>
      </div>`;
}

function scrollToBottom() {
    const log = document.getElementById('chat-log');
    if (log) log.scrollTop = log.scrollHeight;
}
