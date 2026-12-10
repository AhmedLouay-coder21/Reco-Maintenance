// MR-20: a relative base works in the unified JAR; VITE_API_URL overrides it in development.
// A bare origin is accepted too: http://host:8080 becomes http://host:8080/api/v1.
const configuredBase = (import.meta.env.VITE_API_URL || '').trim().replace(/\/+$/, '');
const BASE = !configuredBase
    ? '/api/v1'
    : (/^https?:\/\/[^/]+$/i.test(configuredBase) ? `${configuredBase}/api/v1` : configuredBase);

export const login = async (creds) => {
    const res = await fetch(`${BASE}/auth/login`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(creds)
    });
    
    const data = await res.json();
    if (!res.ok) {
        throw new Error(data.message || "Invalid credentials");
    }
    localStorage.setItem("auth_token", data.accessToken);
    localStorage.setItem("firstName", data.firstName);
    localStorage.setItem("lastName", data.lastName);
    localStorage.setItem("role", data.role);
    return data;
};

export const register = async (creds) => {
    const res = await fetch(`${BASE}/auth/register`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(creds)
    });
    const data = await res.json().catch(() => null);
    if (!res.ok)
    {
        throw new Error(data?.message || `Registration failed (${res.status})`);
    }
    localStorage.setItem("id", data.userId);
    localStorage.setItem("auth_token", data.accessToken);
    localStorage.setItem("firstName", data.firstName);
    localStorage.setItem("lastName", data.lastName);
    localStorage.setItem("role", data.role);
    return data;
};
// Generic API wrapper for authenticated requests
export async function api(path, opts = {}) {
    const token = localStorage.getItem("auth_token");
    const res = await fetch(`${BASE}${path}`, {
        ...opts,
        headers: { 
            'Content-Type': 'application/json', 
            ...(token ? { Authorization: `Bearer ${token}` } : {}),
            ...(opts.headers || {}) 
        },
    });
    
    // Attempt to parse JSON body (some responses may be empty)
    const data = await res.json().catch(() => null);

    // A 401 means the token is missing, invalid or expired, so the session is
    // gone. A 403 means the token is valid but the role is not allowed to call
    // this endpoint (for example an admin hitting a customer-only cart route);
    // that must not sign the user out.
    if (res.status === 401) {
        ['auth_token', 'firstName', 'lastName', 'role', 'user_id', 'id'].forEach(k => localStorage.removeItem(k));
        throw new Error('Your session has expired. Please sign in again.');
    }

    if (!res.ok) {
        throw new Error(data?.message || `${res.status} ${res.statusText}`);
    }
    return data;
}

// this function checks whether the user is logged in or not by checking the authorization token
export function isAuthenticated() 
{
    return localStorage.getItem("auth_token") !== null;
}

export function getUserFirstName() 
{
    return localStorage.getItem("firstName") || "User"; 
}
export function getUserRole()
{
    const token = localStorage.getItem('auth_token');
    if (token) {
        const payload = parseJwt(token);
        if (payload && payload.role) {
            // keep localStorage in sync with token claims
            localStorage.setItem('role', payload.role);
            return payload.role;
        }
    }
    return localStorage.getItem("role") || "User"; 
}
// parse a JWT without verifying signature
export function parseJwt(token) {
    if (!token) return null;
    try {
        const payload = token.split('.')[1];
        const json = atob(payload.replace(/-/g, '+').replace(/_/g, '/'));
        return JSON.parse(json);
    } catch (e) {
        return null;
    }
}

export function isTokenValid() {
    const token = localStorage.getItem('auth_token');
    if (!token) return false;

    const payload = parseJwt(token);
    if (!payload) return false;

    if (payload.exp && Date.now() >= payload.exp * 1000) {
        ['auth_token', 'firstName', 'lastName', 'role', 'user_id'].forEach(k => localStorage.removeItem(k));
        return false;
    }

    return true;
}
