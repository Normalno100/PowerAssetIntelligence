import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { api } from './api';
import { getToken, setToken } from './auth';

function jsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' },
  });
}

const originalLocation = window.location;
let locationMock: { pathname: string; href: string };

beforeEach(() => {
  localStorage.clear();
  locationMock = { pathname: '/', href: '/' };
  Object.defineProperty(window, 'location', {
    configurable: true,
    value: locationMock,
  });
});

afterEach(() => {
  vi.unstubAllGlobals();
  Object.defineProperty(window, 'location', {
    configurable: true,
    value: originalLocation,
  });
});

describe('api', () => {
  it('sends Authorization header when a token is stored', async () => {
    setToken('jwt-123');
    const fetchMock = vi.fn().mockResolvedValue(jsonResponse({ content: [], totalElements: 0 }));
    vi.stubGlobal('fetch', fetchMock);

    await api.getAssets();

    expect(fetchMock).toHaveBeenCalledTimes(1);
    const [url, init] = fetchMock.mock.calls[0] as [string, RequestInit];
    expect(url).toBe('/api/v1/assets?size=50');
    expect(init.headers).toEqual({ Authorization: 'Bearer jwt-123' });
  });

  it('does not send Authorization header without a token', async () => {
    const fetchMock = vi.fn().mockResolvedValue(jsonResponse({ content: [], totalElements: 0 }));
    vi.stubGlobal('fetch', fetchMock);

    await api.getAssets();

    const [, init] = fetchMock.mock.calls[0] as [string, RequestInit];
    expect(init.headers).toEqual({});
  });

  it('clears token, redirects to /login and throws ApiError on 401', async () => {
    setToken('expired-token');
    const fetchMock = vi.fn().mockResolvedValue(
      jsonResponse({ detail: 'Unauthorized' }, 401),
    );
    vi.stubGlobal('fetch', fetchMock);

    await expect(api.getAssets()).rejects.toMatchObject({
      name: 'ApiError',
      status: 401,
      message: 'Unauthorized',
      detail: 'Unauthorized',
    });

    expect(getToken()).toBeNull();
    expect(locationMock.href).toBe('/login');
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  it('does not redirect loop when already on /login', async () => {
    setToken('expired-token');
    locationMock.pathname = '/login';
    const fetchMock = vi.fn().mockResolvedValue(jsonResponse({}, 401));
    vi.stubGlobal('fetch', fetchMock);

    await expect(api.getAssets()).rejects.toMatchObject({
      name: 'ApiError',
      status: 401,
      message: 'Request failed with status 401',
    });

    expect(locationMock.href).toBe('/');
    expect(getToken()).toBeNull();
  });

  it('surfaces 404 ProblemDetail without retrying', async () => {
    const fetchMock = vi.fn().mockResolvedValue(
      jsonResponse({ detail: 'Asset not found' }, 404),
    );
    vi.stubGlobal('fetch', fetchMock);

    await expect(api.getAsset('missing')).rejects.toMatchObject({
      name: 'ApiError',
      status: 404,
      message: 'Asset not found',
      detail: 'Asset not found',
    });
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  it('retries 503 and surfaces ApiError with ML detail after max retries', async () => {
    const detail = 'ML prediction service is temporarily unavailable';
    const fetchMock = vi.fn().mockImplementation(() =>
      Promise.resolve(jsonResponse({ detail }, 503)),
    );
    vi.stubGlobal('fetch', fetchMock);

    await expect(api.getLatestRisk('asset-1')).rejects.toMatchObject({
      name: 'ApiError',
      status: 503,
      message: detail,
      detail,
    });
    // Initial attempt + MAX_RETRIES (2)
    expect(fetchMock).toHaveBeenCalledTimes(3);
  });

  it('recovers when a 503 is followed by a successful response', async () => {
    const fetchMock = vi.fn()
      .mockResolvedValueOnce(jsonResponse({ detail: 'temporary' }, 503))
      .mockResolvedValueOnce(jsonResponse({ content: [], totalElements: 0 }));
    vi.stubGlobal('fetch', fetchMock);

    await expect(api.getAssets()).resolves.toEqual({ content: [], totalElements: 0 });
    expect(fetchMock).toHaveBeenCalledTimes(2);
  });

  it('retries network failures', async () => {
    const fetchMock = vi.fn()
      .mockRejectedValueOnce(new TypeError('Failed to fetch'))
      .mockResolvedValueOnce(jsonResponse({ content: [], totalElements: 0 }));
    vi.stubGlobal('fetch', fetchMock);

    await expect(api.getAssets()).resolves.toEqual({ content: [], totalElements: 0 });
    expect(fetchMock).toHaveBeenCalledTimes(2);
  });
});
