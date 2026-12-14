export class ApiError extends Error {
  status: number;
  errorCode: string;
  errors?: Record<string, string>;

  constructor(status: number, errorCode: string, message: string, errors?: Record<string, string>) {
    super(message);
    this.status = status;
    this.errorCode = errorCode;
    this.errors = errors;
  }
}

function getCookie(name: string): string | null {
  if (typeof document === "undefined") return null;
  const match = document.cookie.match(new RegExp("(^| )" + name + "=([^;]+)"));
  return match ? decodeURIComponent(match[2]) : null;
}

async function ensureCsrfToken(): Promise<string | null> {
  const existing = getCookie("XSRF-TOKEN");
  if (existing) return existing;
  try {
    const res = await fetch("/api/v1/auth/csrf", { credentials: "include" });
    if (res.ok) {
      const data = await res.json();
      return data.token || getCookie("XSRF-TOKEN");
    }
  } catch {
    // fallback handled by server
  }
  return getCookie("XSRF-TOKEN");
}

export async function apiFetch<T>(path: string, options: RequestInit = {}, retryOn401 = true): Promise<T> {
  const method = (options.method || "GET").toUpperCase();
  const headers = new Headers(options.headers || {});

  if (!(options.body instanceof FormData) && !headers.has("Content-Type") && method !== "GET") {
    headers.set("Content-Type", "application/json");
  }

  if (["POST", "PUT", "PATCH", "DELETE"].includes(method)) {
    const csrf = await ensureCsrfToken();
    if (csrf) {
      headers.set("X-XSRF-TOKEN", csrf);
    }
  }

  const response = await fetch(path, {
    ...options,
    headers,
    credentials: "include",
  });

  if (response.status === 401 && retryOn401 && !path.includes("/auth/login") && !path.includes("/auth/refresh")) {
    const refreshRes = await fetch("/api/v1/auth/refresh", {
      method: "POST",
      credentials: "include",
    });
    if (refreshRes.ok) {
      return apiFetch<T>(path, options, false);
    }
  }

  if (!response.ok) {
    let errorCode = "REQUEST_FAILED";
    let message = response.statusText || "Request failed";
    let fieldErrors: Record<string, string> | undefined;
    try {
      const problem = await response.json();
      errorCode = problem.errorCode || problem.title || errorCode;
      message = problem.detail || problem.message || message;
      fieldErrors = problem.errors;
    } catch {
      // non-json error response
    }
    throw new ApiError(response.status, errorCode, message, fieldErrors);
  }

  if (response.status === 204) {
    return undefined as T;
  }

  const contentType = response.headers.get("Content-Type") || "";
  if (contentType.includes("application/json")) {
    return response.json() as Promise<T>;
  }
  return response.text() as unknown as T;
}
