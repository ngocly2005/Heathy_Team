import { pathToFileURL } from 'node:url';

export function validateDeployEnv(env = process.env) {
    let url;
    try { url = new URL(env.VITE_API_BASE_URL || ''); } catch { throw new Error('Set VITE_API_BASE_URL to the real backend HTTPS origin'); }
    const host = url.hostname.toLowerCase().replace(/\.$/, '');
    if (url.protocol !== 'https:' || !host || host.endsWith('.invalid') || host.endsWith('.localhost') ||
        ['localhost','127.0.0.1','[::1]'].includes(host) || url.username || url.password ||
        url.pathname !== '/' || url.search || url.hash) {
        throw new Error('VITE_API_BASE_URL must be a real HTTPS origin without api/v1, credentials or query');
    }
    return url.origin;
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
    try { validateDeployEnv(); } catch (error) { console.error(error.message); process.exitCode = 1; }
}
