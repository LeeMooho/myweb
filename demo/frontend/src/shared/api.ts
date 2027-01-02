export type User = { id: string; username: string; displayName: string; email: string; phone: string };
export type FileInfo = { id: string; originalName: string; contentType: string; size: number; downloadUrl: string; previewUrl: string | null };
export type Post = { id: string; title: string; content: string; author: Pick<User, 'id' | 'username' | 'displayName'>;
  createdAt: string; updatedAt: string; version: number; views: number; attachments: FileInfo[] };
export type Page = { items: Post[]; page: number; size: number; totalElements: number; totalPages: number };
export class ApiError extends Error {
  code: string;
  status: number;
  constructor(code: string, status: number) { super(code); this.code=code; this.status=status; }
}
let csrf: { headerName: string; token: string } | undefined;
export function clearCsrf() { csrf = undefined; }
export async function api<T>(path: string, options: RequestInit = {}): Promise<T> {
  const method = options.method ?? 'GET';
  const headers = new Headers(options.headers);
  if (method !== 'GET' && method !== 'HEAD') {
    if (!csrf) {
      const response = await fetch('/api/v1/auth/csrf', { credentials: 'same-origin', cache: 'no-store' });
      if (!response.ok) throw new ApiError('NETWORK_ERROR', response.status);
      csrf = await response.json();
    }
    headers.set(csrf!.headerName, csrf!.token);
  }
  if (options.body && !(options.body instanceof FormData)) headers.set('Content-Type', 'application/json');
  let response: Response;
  try { response = await fetch('/api/v1' + path, { ...options, headers, credentials: 'same-origin', cache: 'no-store' }); }
  catch { throw new ApiError('NETWORK_ERROR', 0); }
  if (!response.ok) {
    const body = await response.json().catch(() => ({}));
    if (response.status === 401 || response.status === 403) clearCsrf();
    throw new ApiError(body.code ?? (response.status === 429 ? 'RATE_LIMITED' : 'NETWORK_ERROR'), response.status);
  }
  return response.status === 204 ? undefined as T : response.json();
}
export const send = (method: string, body?: unknown): RequestInit => ({
  method, ...(body === undefined ? {} : { body: JSON.stringify(body) })
});
