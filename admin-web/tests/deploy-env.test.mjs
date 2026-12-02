import test from 'node:test';
import assert from 'node:assert/strict';
import { validateDeployEnv } from '../scripts/validate-deploy-env.mjs';

test('deployment accepts HTTPS backend origins', () => {
    assert.equal(validateDeployEnv({ VITE_API_BASE_URL: 'https://apphealth.up.railway.app/' }), 'https://apphealth.up.railway.app');
    assert.equal(validateDeployEnv({ VITE_API_BASE_URL: 'https://apphealth.up.railway.app' }), 'https://apphealth.up.railway.app');
});

test('deployment rejects missing, local, placeholder and non-origin URLs', () => {
    for (const value of ['', 'http://backend.example.com', 'https://api.example.invalid/',
        'https://API.EXAMPLE.INVALID./', 'https://localhost/', 'https://[::1]/',
        'https://user:secret@api.example.com/', 'https://api.example.com/api/v1',
        'https://api.example.com/?token=private', 'https://api.example.com/#fragment']) {
        assert.throws(() => validateDeployEnv({ VITE_API_BASE_URL: value }), /HTTPS/);
    }
});
