// CR-03: all calls go through the shared authenticated API wrapper (MR-20).
import { api } from './auth.js';

export const sendChatMessage = (sessionId, message) => api('/chat/messages', {
    method: 'POST',
    body: JSON.stringify({ sessionId, message })
});

export const getChatHistory = (sessionId) => api(`/chat/sessions/${sessionId}/messages`);

export const confirmChatAction = (actionId, idempotencyKey) => api(`/chat/actions/${actionId}/confirm`, {
    method: 'POST',
    body: JSON.stringify({ idempotencyKey })
});

export const discardChatAction = (actionId) => api(`/chat/actions/${actionId}`, { method: 'DELETE' });

export const deleteChatSession = (sessionId) => api(`/chat/sessions/${sessionId}`, { method: 'DELETE' });
