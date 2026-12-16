import { NextRequest, NextResponse } from "next/server";

const BACKEND_BASE = process.env.SMARTPARK_API_URL ?? "http://127.0.0.1:8080";

async function proxyRequest(
  request: NextRequest,
  context: { params: Promise<{ path: string[] }> }
): Promise<NextResponse> {
  const { path } = await context.params;
  const targetPath = path.join("/");
  const search = request.nextUrl.search;
  const targetUrl = `${BACKEND_BASE}/${targetPath}${search}`;

  const forwardHeaders = new Headers();
  for (const name of ["authorization", "content-type", "if-match", "idempotency-key", "x-request-id", "cookie"]) {
    const val = request.headers.get(name);
    if (val) forwardHeaders.set(name, val);
  }

  try {
    const body =
      request.method === "GET" || request.method === "HEAD" ? undefined : await request.text();
    const upstream = await fetch(targetUrl, {
      method: request.method,
      headers: forwardHeaders,
      body,
      cache: "no-store",
    });

    const respText = await upstream.text();
    const resHeaders = new Headers();
    const ct = upstream.headers.get("content-type");
    if (ct) resHeaders.set("content-type", ct);
    const etag = upstream.headers.get("etag");
    if (etag) resHeaders.set("ETag", etag);
    const reqId = upstream.headers.get("x-request-id");
    if (reqId) resHeaders.set("X-Request-Id", reqId);
    const setCookie = upstream.headers.get("set-cookie");
    if (setCookie) {
      resHeaders.set("Set-Cookie", setCookie.replace(/Path=\/api\/v1\/auth/gi, "Path=/api/backend/api/v1/auth"));
    }

    return new NextResponse(respText, { status: upstream.status, headers: resHeaders });
  } catch {
    return NextResponse.json(
      { offline: true, message: "Backend chưa khởi chạy" },
      { status: 200, headers: { "X-SmartPark-Backend": "offline" } }
    );
  }
}

export const GET = proxyRequest;
export const POST = proxyRequest;
export const PATCH = proxyRequest;
export const PUT = proxyRequest;
export const DELETE = proxyRequest;
